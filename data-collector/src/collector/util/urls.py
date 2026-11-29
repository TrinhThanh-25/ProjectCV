import ipaddress
import re
from urllib.parse import parse_qsl, urlencode, urljoin, urlsplit, urlunsplit


SECRET_QUERY = re.compile(r"token|password|session|authorization|secret|signature|credential|auth|otp|code", re.I)


def public_url(value: str, base: str = "", hosts: list[str] | None = None, *, image: bool = False) -> str | None:
    try:
        url = urlsplit(urljoin(base, value))
        if url.scheme != "https" or not url.hostname or url.username or url.password or url.port not in (None, 443):
            return None
        host = url.hostname.lower()
        try:
            ipaddress.ip_address(host)
            return None
        except ValueError:
            pass
        if hosts is None or not any(host == domain or host.endswith("." + domain) for domain in hosts):
            return None
        pairs = parse_qsl(url.query, keep_blank_values=True)
        if any(SECRET_QUERY.search(key) for key, _ in pairs):
            return None
        # Tracking parameters are neither needed nor kept in dataset provenance.
        pairs = [(key, value) for key, value in pairs if not key.lower().startswith(("utm_", "spm", "fbclid", "gclid"))]
        if not image:
            pairs = [(key, value) for key, value in pairs if key in {"keyword", "q", "page", "pageIndex", "sort", "category", "seller"}]
        return urlunsplit((url.scheme, host, url.path or "/", urlencode(sorted(pairs)), ""))
    except (ValueError, TypeError):
        return None
