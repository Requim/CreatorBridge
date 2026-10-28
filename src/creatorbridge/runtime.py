"""Prevent multiple instances from recovering the same local queue."""

import os
from pathlib import Path

from .errors import DomainError


class RuntimeLease:
    def __init__(self, database: Path):
        self.path = Path(str(database) + ".lock")
        self._file = None

    def acquire(self):
        handle = self.path.open("a+b")
        if handle.tell() == 0:
            handle.write(b"0")
            handle.flush()
        handle.seek(0)
        try:
            if os.name == "nt":
                import msvcrt

                msvcrt.locking(handle.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                import fcntl

                fcntl.flock(handle.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError:
            handle.close()
            raise DomainError(
                "runtime_busy", "数据库已被另一 MCP 实例使用；请连接已有 HTTP 服务或使用独立数据库"
            ) from None
        self._file = handle

    def release(self):
        if self._file is not None:
            handle, self._file = self._file, None
            handle.seek(0)
            if os.name == "nt":
                import msvcrt

                msvcrt.locking(handle.fileno(), msvcrt.LK_UNLCK, 1)
            else:
                import fcntl

                fcntl.flock(handle.fileno(), fcntl.LOCK_UN)
            handle.close()
