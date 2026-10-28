class DomainError(Exception):
    """A safe, public error. Never include credentials or raw upstream responses."""

    def __init__(self, code: str, message: str, *, uncertain: bool = False):
        self.code = code
        self.message = message
        self.uncertain = uncertain
        super().__init__(message)


class PlatformError(DomainError):
    pass
