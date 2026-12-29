"""验证双模式安全沙箱的文件上下行、路径换算、跨用户越权拦截与 Skill ZIP 打包。"""

from pathlib import Path

import pytest

from agent_engine.config import EngineSettings
from agent_engine.sandbox.sandbox_manager import SandboxAccessDeniedError, SandboxManager


def _make_sandbox(tmp_path: Path) -> SandboxManager:
    settings = EngineSettings(
        node_id="test-node-1",
        database_url=f"sqlite+aiosqlite:///{tmp_path / 'test.db'}",
        shared_storage_root=str(tmp_path / "shared"),
        sandbox_mode="local_sticky",
    )
    return SandboxManager(settings)


async def test_upload_execute_and_artifact_detection(tmp_path: Path) -> None:
    mgr = _make_sandbox(tmp_path)
    uploaded = await mgr.save_uploaded_file(
        agent_code="finance-bot",
        user_id="user_alice",
        session_id="sess_001",
        file_name="sales.csv",
        content=b"item,amount\nA,100\nB,250\n",
    )
    assert uploaded.sandbox_view_path == "/workspace/sales.csv"

    code = """
from pathlib import Path
lines = Path("sales.csv").read_text(encoding="utf-8").strip().splitlines()[1:]
total = sum(int(line.split(",")[1]) for line in lines)
Path("summary.txt").write_text(f"TOTAL={total}", encoding="utf-8")
print(total)
"""
    res = await mgr.execute_python("finance-bot", "user_alice", "sess_001", code)
    assert res.exit_code == 0
    assert res.stdout.strip() == "350"
    assert any(f.file_name == "summary.txt" for f in res.created_files)

    resolved = mgr.resolve_sandbox_path("finance-bot", "user_alice", "sess_001", "/workspace/summary.txt")
    assert resolved.read_text(encoding="utf-8") == "TOTAL=350"


async def test_directory_traversal_and_cross_user_isolation(tmp_path: Path) -> None:
    mgr = _make_sandbox(tmp_path)
    alice_file = await mgr.write_text_file("bot1", "alice", "s1", "secret.txt", "alice-only")
    alice_real_path = mgr.resolve_sandbox_path("bot1", "alice", "s1", alice_file.sandbox_view_path)

    # 1. 拦截 ../ 目录穿越
    with pytest.raises(SandboxAccessDeniedError):
        mgr.resolve_sandbox_path("bot1", "alice", "s1", "../../etc/passwd")

    with pytest.raises(SandboxAccessDeniedError):
        mgr.resolve_sandbox_path("bot1", "alice", "s1", "/workspace/../../../outside.txt")

    # 2. 拦截跨用户访问宿主机绝对路径
    with pytest.raises(SandboxAccessDeniedError):
        mgr.resolve_sandbox_path("bot1", "bob", "s2", str(alice_real_path))

    # 3. 拦截向公共只读 skills 目录写入，但允许只读访问
    skill_md = mgr.skills_root / "demo-skill" / "SKILL.md"
    skill_md.parent.mkdir(parents=True, exist_ok=True)
    skill_md.write_text("# Demo Skill", encoding="utf-8")

    with pytest.raises(SandboxAccessDeniedError):
        await mgr.write_text_file("bot1", "alice", "s1", "/skills/demo-skill/SKILL.md", "hacked")

    read_back = await mgr.read_text_file("bot1", "alice", "s1", "/skills/demo-skill/SKILL.md")
    assert read_back == "# Demo Skill"


async def test_pack_skill_zip(tmp_path: Path) -> None:
    mgr = _make_sandbox(tmp_path)
    await mgr.write_text_file("bot1", "alice", "s1", "my-skill/SKILL.md", "# Custom Skill")
    await mgr.write_text_file("bot1", "alice", "s1", "my-skill/skill.json", '{"enabled": true}')

    zip_info = await mgr.pack_skill_zip("bot1", "alice", "s1", "my-skill", "my-skill.zip")
    assert zip_info.sandbox_view_path == "/workspace/my-skill.zip"
    assert zip_info.size_bytes > 50
