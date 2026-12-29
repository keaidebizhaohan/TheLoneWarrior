"""HTTP 客户端辅助函数：对本地环回、私有内网 IP 与容器内网主机名自动绕过宿主机系统代理。"""

import ipaddress
from urllib.parse import urlparse

import httpx


def should_bypass_system_proxy(url: str) -> bool:
    """判断目标 URL 是否属于本地环回、内网网段或无点号的容器服务名。"""
    host = (urlparse(url).hostname or "").strip().lower()
    if not host:
        return False
    if host in {"localhost", "127.0.0.1", "::1", "0.0.0.0"} or host.endswith(".local"):
        return True
    try:
        ip_obj = ipaddress.ip_address(host)
        return ip_obj.is_loopback or ip_obj.is_private or ip_obj.is_link_local
    except ValueError:
        # 容器编排网络中的服务名（如 nginx-gateway、agent-engine-1、lw-ollama）通常不含公网域名点号
        return "." not in host


def create_async_http_client(
    target_url: str,
    timeout: float | httpx.Timeout = 30.0,
) -> httpx.AsyncClient:
    """创建异步 HTTP 客户端：内网/本地地址设置 trust_env=False 直连，避免被 macOS/宿主机系统代理劫持超时。"""
    bypass = should_bypass_system_proxy(target_url)
    return httpx.AsyncClient(timeout=timeout, trust_env=not bypass)
