from cryptography.fernet import Fernet

from creatorbridge.config import Settings


def test_new_environment_takes_precedence_and_legacy_still_works(monkeypatch, tmp_path):
    old_key, new_key = Fernet.generate_key().decode(), Fernet.generate_key().decode()
    monkeypatch.setenv("FUX_SECRET_KEY", old_key)
    monkeypatch.setenv("FUX_DATABASE", str(tmp_path / "old.sqlite3"))
    first = Settings(_env_file=None)
    assert first.secret_key.get_secret_value() == old_key
    assert first.database.name == "old.sqlite3"
    monkeypatch.setenv("CREATORBRIDGE_SECRET_KEY", new_key)
    monkeypatch.setenv("CREATORBRIDGE_DATABASE", str(tmp_path / "new.sqlite3"))
    second = Settings(_env_file=None)
    assert second.secret_key.get_secret_value() == new_key
    assert second.database.name == "new.sqlite3"


def test_legacy_dotenv_and_explicit_settings_are_preserved(tmp_path):
    key = Fernet.generate_key().decode()
    env = tmp_path / ".env"
    env.write_text(f"FUX_SECRET_KEY={key}\nFUX_PORT=8099\n", encoding="utf-8")
    assert Settings(_env_file=env).port == 8099
    assert Settings(_env_file=env, port=8081).port == 8081
