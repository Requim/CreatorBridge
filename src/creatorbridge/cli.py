import argparse
import getpass
import sys

from cryptography.fernet import Fernet
from pydantic import ValidationError

from .config import Settings
from .errors import DomainError


def main():
    parser = argparse.ArgumentParser(description="CreatorBridge MCP and management service")
    parser.add_argument(
        "transport", choices=["stdio", "http", "keygen", "bootstrap"], nargs="?", default="stdio"
    )
    parser.add_argument("--username", default="admin", help="Initial administrator name for bootstrap")
    parser.add_argument("--password-stdin", action="store_true", help="Read bootstrap password from stdin")
    args = parser.parse_args()
    if args.transport == "keygen":
        print(Fernet.generate_key().decode())
        return
    try:
        settings = Settings()
        if args.transport == "bootstrap":
            from .identity import IdentityService
            from .runtime import RuntimeLease
            from .storage import Store

            settings.database.parent.mkdir(parents=True, exist_ok=True)
            lease = RuntimeLease(settings.database)
            lease.acquire()
            store = None
            try:
                password = (
                    sys.stdin.readline().rstrip("\r\n")
                    if args.password_stdin
                    else getpass.getpass("管理员密码（至少 12 字符）：")
                )
                if not args.password_stdin and password != getpass.getpass("再次输入密码："):
                    raise DomainError("invalid_password", "两次密码不一致")
                store = Store(settings.database, settings.secret_key.get_secret_value())
                IdentityService(store).bootstrap(args.username, password)
                print("CreatorBridge 初始管理员已创建；现有数据保留在该管理员账号下。")
            finally:
                if store is not None:
                    store.close()
                lease.release()
            return
        from .server import create_http_app, create_server

        server = create_server(settings)
        if args.transport == "stdio":
            server.run(transport="stdio")
        else:
            import uvicorn

            uvicorn.run(
                create_http_app(server, settings),
                host=settings.host,
                port=settings.port,
                access_log=False,
                proxy_headers=bool(settings.trusted_proxy_ips),
                forwarded_allow_ips=settings.trusted_proxy_ips,
            )
    except ValidationError:
        # Never print environment values or Pydantic's input_value diagnostics.
        print("配置无效：请检查 CREATORBRIDGE_SECRET_KEY、地址与数值范围。", file=sys.stderr)
        raise SystemExit(2) from None
    except DomainError as error:
        print(error.message, file=sys.stderr)
        raise SystemExit(2) from None


if __name__ == "__main__":
    main()
