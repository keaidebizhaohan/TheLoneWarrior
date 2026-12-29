"""无状态安全沙箱管理器（支持容器隔离+共享存储卷 & 本地受限工作区+Sticky Session 双模式）。

复刻并强化原 QwenPaw 沙箱改造的核心安全语义：
1. 用户上传文件直接落入当前用户专属沙箱工作区 `<shared_root>/sandboxes/<agent_code>/<user_id>_<fingerprint>/`
2. AI 在沙箱内看到的 `/workspace/xxx` 自动换算为宿主机/共享卷上的当前用户专属沙箱真实路径
3. 公共技能目录 `/skills/xxx` 只读映射到 `<shared_root>/skills/xxx`
4. 严格白名单门禁：写文件仅限当前用户专属沙箱；读/下载/打包上传仅限当前用户专属沙箱或当前公共 skills 目录，
   任何 `../` 目录穿越或跨用户沙箱访问一律抛出 `SandboxAccessDeniedError` 拒绝！
"""

import asyncio
import hashlib
import io
import os
import shutil
import stat
import sys
import uuid
import zipfile
from pathlib import Path

from agent_engine.config import EngineSettings
from agent_engine.schemas.sandbox import SandboxExecResult, SandboxFileInfo, SandboxFilePreview

MAX_SKILL_ZIP_ENTRIES = 500
MAX_SKILL_ZIP_FILE_BYTES = 10 * 1024 * 1024
MAX_SKILL_ZIP_TOTAL_BYTES = 50 * 1024 * 1024
MAX_PREVIEW_BYTES_LIMIT = 256 * 1024
RUNNER_SCRIPT_PREFIX = "_runner_"
BINARY_EXTENSIONS = {".zip", ".tar", ".gz", ".png", ".jpg", ".jpeg", ".gif", ".webp", ".pdf", ".whl", ".pyc"}
CODE_LANGUAGE_BY_EXT = {
    ".py": "python",
    ".js": "javascript",
    ".ts": "typescript",
    ".vue": "vue",
    ".java": "java",
    ".sql": "sql",
    ".sh": "bash",
    ".yaml": "yaml",
    ".yml": "yaml",
    ".xml": "xml",
    ".html": "html",
    ".css": "css",
}


class SandboxAccessDeniedError(PermissionError):
    """沙箱路径越界或跨用户非法访问异常。"""


class SandboxManager:
    """沙箱工作区文件与受限代码执行管理器。"""

    def __init__(self, settings: EngineSettings) -> None:
        self._settings = settings
        self._root_dir = Path(settings.shared_storage_root).resolve()
        self._sandboxes_root = (self._root_dir / "sandboxes").resolve()
        self._skills_root = (self._root_dir / "skills").resolve()
        self._sandboxes_root.mkdir(parents=True, exist_ok=True)
        self._skills_root.mkdir(parents=True, exist_ok=True)

    @property
    def skills_root(self) -> Path:
        return self._skills_root

    def get_user_workspace(self, agent_code: str, user_id: str, session_id: str) -> Path:
        """计算并初始化当前用户+会话的隔离沙箱目录。

        目录命名结构对齐：`sandboxes/<agent_code>/<user_id>_<8位会话指纹>/`
        在共享存储卷（NFS / PVC）下，任何 Python 节点均可无状态定位到同一沙箱目录。
        """
        safe_agent = _sanitize_segment(agent_code)
        safe_user = _sanitize_segment(user_id)
        fingerprint = hashlib.sha256(f"{safe_agent}:{safe_user}:{session_id}".encode("utf-8")).hexdigest()[:8]
        workspace = (self._sandboxes_root / safe_agent / f"{safe_user}_{fingerprint}").resolve()
        if not workspace.is_relative_to(self._sandboxes_root):
            raise SandboxAccessDeniedError("非法的沙箱标识参数")
        workspace.mkdir(parents=True, exist_ok=True)
        return workspace

    def resolve_sandbox_path(
        self,
        agent_code: str,
        user_id: str,
        session_id: str,
        raw_path: str,
        allow_skills_readonly: bool = False,
    ) -> Path:
        """将沙箱视角路径（如 `/workspace/report.csv` 或 `report.csv`）安全换算为真实宿主机/共享卷路径。"""
        workspace = self.get_user_workspace(agent_code, user_id, session_id)
        cleaned = raw_path.strip()
        if not cleaned:
            raise SandboxAccessDeniedError("文件路径不能为空")

        # 1. 处理显式指向公共只读 skills 目录的路径（仅在允许只读访问 skills 时放行）
        if cleaned == "/skills" or cleaned.startswith("/skills/") or cleaned.startswith("skills/"):
            if not allow_skills_readonly:
                raise SandboxAccessDeniedError("公共 skills 目录为只读，禁止写入或越权修改")
            rel_part = cleaned.removeprefix("/skills").removeprefix("skills").lstrip("/")
            target = (self._skills_root / rel_part).resolve()
            if not target.is_relative_to(self._skills_root):
                raise SandboxAccessDeniedError(f"检测到越出 skills 目录的非法路径: {raw_path}")
            return target

        # 2. 处理容器内虚拟挂载路径 `/workspace/...` 或普通相对文件名 `report.csv`
        if cleaned == "/workspace" or cleaned.startswith("/workspace/"):
            rel_part = cleaned.removeprefix("/workspace").lstrip("/")
            target = (workspace / rel_part).resolve()
        else:
            candidate = Path(cleaned)
            if candidate.is_absolute():
                # 若传入了宿主机绝对路径，也必须严格落在本用户专属沙箱白名单内，跨用户绝对路径一律拦截
                target = candidate.resolve()
            else:
                target = (workspace / candidate).resolve()

        if not target.is_relative_to(workspace):
            raise SandboxAccessDeniedError(f"沙箱门禁拦截：禁止访问当前用户沙箱工作区之外的路径 ({raw_path})")
        return target

    async def save_uploaded_file(
        self,
        agent_code: str,
        user_id: str,
        session_id: str,
        file_name: str,
        content: bytes,
    ) -> SandboxFileInfo:
        """将用户上传的文档/图片写入当前用户专属沙箱目录，使 AI 代码与工具可直接读取。"""
        safe_name = Path(file_name).name
        if not safe_name or safe_name in {".", ".."}:
            raise SandboxAccessDeniedError("非法的上传文件名")

        target = self.resolve_sandbox_path(agent_code, user_id, session_id, safe_name)
        # 文件磁盘写入可能涉及数十 MB 大附件，放入默认线程池执行，避免阻塞 FastAPI 主事件循环。
        await asyncio.to_thread(target.write_bytes, content)
        workspace = self.get_user_workspace(agent_code, user_id, session_id)
        return _to_file_info(workspace, target)

    def list_workspace_files(self, agent_code: str, user_id: str, session_id: str) -> list[SandboxFileInfo]:
        """列出当前用户沙箱工作区中的所有业务文件（排除内部临时执行脚本）。"""
        workspace = self.get_user_workspace(agent_code, user_id, session_id)
        files: list[SandboxFileInfo] = []
        for path in sorted(workspace.rglob("*")):
            if path.is_file() and not _is_internal_runner_script(path):
                files.append(_to_file_info(workspace, path))
        return files

    async def read_text_file(
        self,
        agent_code: str,
        user_id: str,
        session_id: str,
        file_path: str,
    ) -> str:
        """在安全门禁保护下读取沙箱或公共 skills 中的文本文件。"""
        target = self.resolve_sandbox_path(
            agent_code,
            user_id,
            session_id,
            file_path,
            allow_skills_readonly=True,
        )
        if not target.is_file():
            raise FileNotFoundError(f"沙箱内未找到文件: {file_path}")
        # 磁盘文件读取放到线程池，防止大文本读取卡住主事件循环。
        return await asyncio.to_thread(target.read_text, "utf-8")

    async def preview_file(
        self,
        agent_code: str,
        user_id: str,
        session_id: str,
        file_path: str,
        max_bytes: int = 65536,
    ) -> SandboxFilePreview:
        """在严格沙箱白名单门禁保护下读取文件预览（自动识别表格 CSV / JSON / Markdown / 代码 / 二进制）。"""
        target = self.resolve_sandbox_path(
            agent_code=agent_code,
            user_id=user_id,
            session_id=session_id,
            raw_path=file_path,
            allow_skills_readonly=True,
        )
        if not target.is_file():
            raise FileNotFoundError(f"沙箱文件不存在: {file_path}")

        workspace = self.get_user_workspace(agent_code, user_id, session_id)
        safe_limit = min(max(1024, max_bytes), MAX_PREVIEW_BYTES_LIMIT)
        # 磁盘文件按字节切片读取与编码检测属于同步阻塞 I/O，放入默认线程池执行，避免阻塞事件循环。
        return await asyncio.to_thread(_build_file_preview, workspace, self._skills_root, target, safe_limit)

    async def write_text_file(
        self,
        agent_code: str,
        user_id: str,
        session_id: str,
        file_path: str,
        content: str,
    ) -> SandboxFileInfo:
        """在安全门禁保护下向用户专属沙箱写入文件（例如编辑 skill.json / 生成报表）。"""
        target = self.resolve_sandbox_path(
            agent_code,
            user_id,
            session_id,
            file_path,
            allow_skills_readonly=False,
        )
        target.parent.mkdir(parents=True, exist_ok=True)
        # 同步磁盘写入放到线程池执行，避免阻塞异步事件循环。
        await asyncio.to_thread(target.write_text, content, "utf-8")
        workspace = self.get_user_workspace(agent_code, user_id, session_id)
        return _to_file_info(workspace, target)

    async def pack_skill_zip(
        self,
        agent_code: str,
        user_id: str,
        session_id: str,
        source_dir: str,
        zip_name: str,
    ) -> SandboxFileInfo:
        """使用 Python zipfile 将沙箱内的技能目录打包为 ZIP 归档（供回传发布到管理平台）。"""
        src_path = self.resolve_sandbox_path(agent_code, user_id, session_id, source_dir, allow_skills_readonly=True)
        if not src_path.is_dir():
            raise FileNotFoundError(f"待打包的技能目录不存在: {source_dir}")

        normalized_zip = zip_name if zip_name.endswith(".zip") else f"{zip_name}.zip"
        out_zip_path = self.resolve_sandbox_path(
            agent_code,
            user_id,
            session_id,
            normalized_zip,
            allow_skills_readonly=False,
        )

        # ZIP 压缩属于 CPU + 磁盘阻塞型操作，必须放到线程池执行，以免卡住其他并发 SSE 流。
        await asyncio.to_thread(_create_zip_archive, src_path, out_zip_path)
        workspace = self.get_user_workspace(agent_code, user_id, session_id)
        return _to_file_info(workspace, out_zip_path)

    async def materialize_skill_markdown(self, skill_code: str, skill_markdown: str) -> Path:
        """将纯文本 SKILL.md 同步物化至共享存储公共 skills 目录，供任意无状态引擎节点只读挂载。"""
        safe_code = _sanitize_segment(skill_code)
        skill_dir = (self._skills_root / safe_code).resolve()
        if not skill_dir.is_relative_to(self._skills_root):
            raise SandboxAccessDeniedError(f"非法的技能编码: {skill_code}")
        skill_dir.mkdir(parents=True, exist_ok=True)
        skill_md_path = skill_dir / "SKILL.md"
        # 磁盘写入放到线程池执行，避免阻塞 FastAPI 主事件循环。
        await asyncio.to_thread(skill_md_path.write_text, skill_markdown, "utf-8")
        return skill_dir

    async def extract_skill_zip(self, skill_code: str, zip_bytes: bytes) -> tuple[str, list[str], Path]:
        """安全解压 Skill ZIP 到共享存储 `/skills/<skill_code>/`，并提取 SKILL.md 与目录树。

        严格防御 Zip Slip 路径穿越、符号链接逃逸、炸弹压缩包（条目数/单文件/总解压上限）。
        """
        safe_code = _sanitize_segment(skill_code)
        skill_dir = (self._skills_root / safe_code).resolve()
        if not skill_dir.is_relative_to(self._skills_root):
            raise SandboxAccessDeniedError(f"非法的技能编码: {skill_code}")
        # ZIP 解压校验属于 CPU 与磁盘 I/O 阻塞型操作，放入默认线程池执行，以免卡住其他并发 SSE 流。
        skill_md, file_tree = await asyncio.to_thread(_safe_extract_skill_zip, zip_bytes, skill_dir)
        return skill_md, file_tree, skill_dir

    async def execute_python(
        self,
        agent_code: str,
        user_id: str,
        session_id: str,
        code: str,
        env_vars: dict[str, str] | None = None,
    ) -> SandboxExecResult:
        """在隔离沙箱中执行一段 Python 代码，并自动捕获新生成的产物文件。"""
        workspace = self.get_user_workspace(agent_code, user_id, session_id)
        before_files = {
            p.resolve() for p in workspace.rglob("*") if p.is_file() and not _is_internal_runner_script(p)
        }

        # 每次执行使用唯一随机文件名，避免同一会话并发运行多个沙箱节点时互相覆盖或误删脚本。
        script_name = f"{RUNNER_SCRIPT_PREFIX}{uuid.uuid4().hex[:10]}.py"
        script_path = workspace / script_name
        # 将临时执行脚本写入共享沙箱卷，使用线程池避免同步磁盘阻塞。
        await asyncio.to_thread(script_path.write_text, code, "utf-8")

        try:
            if self._settings.sandbox_mode == "docker_shared":
                cmd = self._build_docker_command(workspace, ["python3", f"/workspace/{script_name}"], env_vars)
            else:
                cmd = [sys.executable, str(script_path)]

            exit_code, stdout, stderr, timed_out = await self._run_isolated_process(
                cmd=cmd,
                cwd=workspace,
                extra_env=env_vars,
            )
        finally:
            if script_path.exists():
                script_path.unlink()

        created_files: list[SandboxFileInfo] = []
        for path in sorted(workspace.rglob("*")):
            if path.is_file() and not _is_internal_runner_script(path) and path.resolve() not in before_files:
                created_files.append(_to_file_info(workspace, path))

        return SandboxExecResult(
            exit_code=exit_code,
            stdout=stdout,
            stderr=stderr,
            timed_out=timed_out,
            created_files=created_files,
        )

    def _build_docker_command(
        self,
        workspace: Path,
        inner_cmd: list[str],
        env_vars: dict[str, str] | None,
    ) -> list[str]:
        """构建无特权、禁外网、限 CPU/内存的临时沙箱容器命令。"""
        docker_cmd = [
            "docker",
            "run",
            "--rm",
            "--network",
            "none",
            "--cpus",
            "1.0",
            "--memory",
            "512m",
            "--pids-limit",
            "64",
            "--security-opt",
            "no-new-privileges",
            "-v",
            f"{workspace}:/workspace:rw",
            "-v",
            f"{self._skills_root}:/skills:ro",
            "-w",
            "/workspace",
        ]
        if env_vars:
            for key, val in env_vars.items():
                docker_cmd.extend(["-e", f"{key}={val}"])
        docker_cmd.append(self._settings.sandbox_docker_image)
        docker_cmd.extend(inner_cmd)
        return docker_cmd

    async def _run_isolated_process(
        self,
        cmd: list[str],
        cwd: Path,
        extra_env: dict[str, str] | None,
    ) -> tuple[int, str, str, bool]:
        """启动受限异步子进程并在超时时强制终止回收。"""
        clean_env = {
            "PATH": os.environ.get("PATH", "/usr/bin:/bin"),
            "LANG": "C.UTF-8",
            "PYTHONIOENCODING": "utf-8",
            "HOME": str(cwd),
            "SANDBOX_WORKSPACE": str(cwd),
            "SANDBOX_SKILLS_DIR": str(self._skills_root),
        }
        if extra_env:
            clean_env.update(extra_env)

        # 使用 asyncio 原生异步子进程启动沙箱命令，当前协程通过 communicate 非阻塞等待标准输出；
        # 若超过 sandbox_timeout_seconds，外层 wait_for 触发 TimeoutError，立即 kill 并 await wait() 回收僵尸进程。
        proc = await asyncio.create_subprocess_exec(
            *cmd,
            cwd=str(cwd),
            env=clean_env,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        try:
            stdout_bytes, stderr_bytes = await asyncio.wait_for(
                proc.communicate(),
                timeout=float(self._settings.sandbox_timeout_seconds),
            )
            return (
                proc.returncode or 0,
                stdout_bytes.decode("utf-8", errors="replace")[:16000],
                stderr_bytes.decode("utf-8", errors="replace")[:16000],
                False,
            )
        except TimeoutError:
            proc.kill()
            await proc.wait()
            return (-1, "", f"沙箱执行超时（超过 {self._settings.sandbox_timeout_seconds} 秒已强制终止）", True)


def _sanitize_segment(raw: str) -> str:
    """将路径段清洗为安全的字母数字下划线中划线组合。"""
    cleaned = "".join(ch if (ch.isalnum() or ch in {"-", "_"}) else "_" for ch in raw.strip())
    return cleaned or "default"


def _to_file_info(workspace: Path, target: Path) -> SandboxFileInfo:
    rel = target.resolve().relative_to(workspace.resolve()).as_posix()
    return SandboxFileInfo(
        file_name=target.name,
        relative_path=rel,
        sandbox_view_path=f"/workspace/{rel}",
        size_bytes=target.stat().st_size,
    )


def _is_internal_runner_script(path: Path) -> bool:
    return path.name.startswith(RUNNER_SCRIPT_PREFIX) and path.suffix == ".py"


def _build_file_preview(
    workspace: Path,
    skills_root: Path,
    target: Path,
    max_bytes: int,
) -> SandboxFilePreview:
    """读取受限字节数的文件内容并识别前端最佳预览渲染模式。"""
    resolved = target.resolve()
    if resolved.is_relative_to(workspace.resolve()):
        rel_path = resolved.relative_to(workspace.resolve()).as_posix()
    else:
        rel_path = f"/skills/{resolved.relative_to(skills_root.resolve()).as_posix()}"

    total_size = resolved.stat().st_size
    ext = resolved.suffix.lower()
    if ext in BINARY_EXTENSIONS:
        return SandboxFilePreview(
            file_name=resolved.name,
            relative_path=rel_path,
            size_bytes=total_size,
            preview_kind="binary",
            language="binary",
            content=f"[二进制归档或媒体文件 ({ext or 'binary'}, {total_size} bytes)，请点击下载后在本地打开]",
            truncated=False,
        )

    with resolved.open("rb") as fh:
        sample = fh.read(max_bytes + 1)

    truncated = len(sample) > max_bytes
    raw_bytes = sample[:max_bytes]
    if b"\x00" in raw_bytes[:2048]:
        return SandboxFilePreview(
            file_name=resolved.name,
            relative_path=rel_path,
            size_bytes=total_size,
            preview_kind="binary",
            language="binary",
            content=f"[检测到二进制字节流 ({total_size} bytes)，不支持文本在线预览，请下载查看]",
            truncated=False,
        )

    text_content = raw_bytes.decode("utf-8", errors="replace")
    if ext == ".csv":
        preview_kind = "csv"
        language = "csv"
    elif ext == ".json":
        preview_kind = "json"
        language = "json"
    elif ext in {".md", ".markdown"}:
        preview_kind = "markdown"
        language = "markdown"
    elif ext in CODE_LANGUAGE_BY_EXT:
        preview_kind = "code"
        language = CODE_LANGUAGE_BY_EXT[ext]
    else:
        preview_kind = "text"
        language = "plaintext"

    return SandboxFilePreview(
        file_name=resolved.name,
        relative_path=rel_path,
        size_bytes=total_size,
        preview_kind=preview_kind,
        language=language,
        content=text_content,
        truncated=truncated,
    )


def _create_zip_archive(source_dir: Path, out_zip_path: Path) -> None:
    """将目录递归打包为标准 ZIP 文件（自动跳过内部临时执行脚本）。"""
    with zipfile.ZipFile(out_zip_path, mode="w", compression=zipfile.ZIP_DEFLATED) as zf:
        for file_path in sorted(source_dir.rglob("*")):
            if (
                file_path.is_file()
                and not _is_internal_runner_script(file_path)
                and file_path.resolve() != out_zip_path.resolve()
            ):
                arcname = file_path.relative_to(source_dir).as_posix()
                zf.write(file_path, arcname=arcname)


def _safe_extract_skill_zip(zip_bytes: bytes, skill_dir: Path) -> tuple[str, list[str]]:
    """校验并解压 Skill ZIP 至独立临时目录后原子替换目标目录，防止半写入污染共享存储。"""
    staging_dir = skill_dir.parent / f".staging_{skill_dir.name}_{uuid.uuid4().hex[:8]}"
    staging_dir.mkdir(parents=True, exist_ok=True)
    total_bytes = 0
    file_tree: list[str] = []

    try:
        with zipfile.ZipFile(io.BytesIO(zip_bytes), mode="r") as zf:
            infos = zf.infolist()
            if len(infos) > MAX_SKILL_ZIP_ENTRIES:
                raise SandboxAccessDeniedError(f"Skill ZIP 条目数超出限制（最大 {MAX_SKILL_ZIP_ENTRIES}）")

            for info in infos:
                # 拒绝 Unix 符号链接条目，防止软链逃逸读取宿主机任意文件。
                unix_mode = info.external_attr >> 16
                if stat.S_ISLNK(unix_mode):
                    raise SandboxAccessDeniedError(f"Skill ZIP 禁止包含符号链接: {info.filename}")

                entry_path = Path(info.filename)
                if entry_path.is_absolute() or ".." in entry_path.parts:
                    raise SandboxAccessDeniedError(f"检测到 Zip Slip 非法路径: {info.filename}")

                dest_path = (staging_dir / entry_path).resolve()
                if not dest_path.is_relative_to(staging_dir.resolve()):
                    raise SandboxAccessDeniedError(f"检测到越出技能目录的压缩包路径: {info.filename}")

                if info.is_dir():
                    dest_path.mkdir(parents=True, exist_ok=True)
                    continue

                if info.file_size > MAX_SKILL_ZIP_FILE_BYTES:
                    raise SandboxAccessDeniedError(f"单个文件超过 10MB 上限: {info.filename}")
                total_bytes += info.file_size
                if total_bytes > MAX_SKILL_ZIP_TOTAL_BYTES:
                    raise SandboxAccessDeniedError("Skill ZIP 解压总大小超过 50MB 上限")

                dest_path.parent.mkdir(parents=True, exist_ok=True)
                with zf.open(info, mode="r") as src_stream:
                    dest_path.write_bytes(src_stream.read())
                file_tree.append(dest_path.relative_to(staging_dir).as_posix())

        # 若压缩包内自带唯一顶层目录，则定位该子目录作为 SKILL.md 搜索基准。
        skill_md_content = ""
        for rel_path in sorted(file_tree):
            if Path(rel_path).name.upper() == "SKILL.MD":
                skill_md_content = (staging_dir / rel_path).read_text(encoding="utf-8", errors="replace")
                break

        if skill_dir.exists():
            shutil.rmtree(skill_dir)
        staging_dir.rename(skill_dir)
        return skill_md_content, sorted(file_tree)
    except Exception:
        if staging_dir.exists():
            shutil.rmtree(staging_dir)
        raise
