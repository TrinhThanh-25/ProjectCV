class CollectorPaused(RuntimeError):
    """Preserve queue state; do not count a pause as source exhaustion."""


class StorageLimit(CollectorPaused):
    pass


class SourceLimited(CollectorPaused):
    pass


class ReviewResponseError(CollectorPaused):
    """Fixed retry reason with non-personal response metadata only."""
    def __init__(self, reason, diagnostic):
        super().__init__(reason)
        self.diagnostic = diagnostic


class ParseFailure(RuntimeError):
    pass
