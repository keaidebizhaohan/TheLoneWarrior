"""沙箱工作区文件、路径映射与代码执行结果实体定义。"""

from pydantic import BaseModel, Field


class SandboxFileInfo(BaseModel):
    """沙箱内单个文件的元数据信息。"""

    file_name: str = Field(min_length=1)
    relative_path: str = Field(min_length=1, description="相对于当前用户沙箱根目录的安全相对路径")
    sandbox_view_path: str = Field(min_length=1, description="AI 在沙箱容器内看到的路径，如 /workspace/report.csv")
    size_bytes: int = Field(ge=0)


class SandboxExecResult(BaseModel):
    """沙箱执行 Python 或 Shell 命令的结果。"""

    exit_code: int
    stdout: str = Field(default="")
    stderr: str = Field(default="")
    timed_out: bool = Field(default=False)
    created_files: list[SandboxFileInfo] = Field(default_factory=list)


class SandboxDownloadRequest(BaseModel):
    """沙箱产物安全下载请求体（经过严格白名单门禁校验）。"""

    agent_code: str = Field(min_length=1)
    user_id: str = Field(min_length=1)
    session_id: str = Field(min_length=1)
    file_path: str = Field(min_length=1, description="支持传入相对文件名 report.csv 或沙箱内路径 /workspace/report.csv")


class SandboxFilePreview(BaseModel):
    """沙箱文件安全在线预览响应体。"""

    file_name: str
    relative_path: str
    size_bytes: int = Field(ge=0)
    preview_kind: str = Field(description="markdown / csv / json / code / text / binary")
    language: str = Field(default="plaintext")
    content: str = Field(default="")
    truncated: bool = Field(default=False)
