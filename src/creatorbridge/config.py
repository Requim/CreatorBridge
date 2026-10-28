from pathlib import Path

from cryptography.fernet import Fernet
from pydantic import Field, SecretStr, field_validator
from pydantic_settings import BaseSettings, DotEnvSettingsSource, EnvSettingsSource, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="CREATORBRIDGE_", env_file=".env", extra="ignore")
    # Preserve the original default database path rather than silently abandoning saved accounts.
    database: Path = Path(".local/fuxiaoyi.sqlite3")
    secret_key: SecretStr
    http_token: SecretStr = SecretStr("")
    stdio_user_id: str = ""
    trusted_proxy_ips: str = ""
    host: str = "127.0.0.1"
    port: int = Field(default=8080, ge=1, le=65535)
    allowed_hosts: list[str] = ["127.0.0.1:*", "localhost:*", "[::1]:*"]
    allowed_origins: list[str] = ["http://127.0.0.1:*", "http://localhost:*"]
    douyin_url: str = "http://127.0.0.1:8009"
    xhs_url: str = "http://127.0.0.1:8010"
    douyin_password: SecretStr = SecretStr("")
    xhs_password: SecretStr = SecretStr("")
    platform_password_field: str = "pwd"
    request_timeout: float = Field(default=120, gt=0, le=600)
    worker_interval: float = Field(default=0.25, gt=0, le=60)
    worker_concurrency: int = Field(default=2, ge=1, le=16)
    login_ttl_seconds: int = Field(default=600, ge=30, le=3600)

    @classmethod
    def settings_customise_sources(
        cls, settings_cls, init_settings, env_settings, dotenv_settings, file_secret_settings
    ):
        return (
            init_settings,
            env_settings,
            EnvSettingsSource(settings_cls, env_prefix="FUX_"),
            dotenv_settings,
            DotEnvSettingsSource(settings_cls, env_file=dotenv_settings.env_file, env_prefix="FUX_"),
            file_secret_settings,
        )

    @field_validator("secret_key")
    @classmethod
    def validate_key(cls, value):
        try:
            Fernet(value.get_secret_value().encode())
        except (ValueError, TypeError):
            raise ValueError(
                "CREATORBRIDGE_SECRET_KEY 必须是有效 Fernet 密钥，请运行 creatorbridge keygen"
            ) from None
        return value

    @field_validator("douyin_url", "xhs_url")
    @classmethod
    def platform_address(cls, value):
        from urllib.parse import urlsplit

        parsed = urlsplit(value)
        if (
            parsed.scheme not in ("http", "https")
            or not parsed.hostname
            or parsed.username
            or parsed.password
        ):
            raise ValueError("平台地址必须是无内嵌凭证的 HTTP/HTTPS 地址")
        return value.rstrip("/")
