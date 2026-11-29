from types import SimpleNamespace
from unittest.mock import AsyncMock

from collector.sources.tiki.pagination import invalid_response_error
from collector.util.errors import ReviewResponseError, SourceLimited


async def test_non_json_diagnostic_contains_metadata_not_body_or_personal_fields():
    response = SimpleNamespace(status=200, headers={'content-type': 'text/html'},
                               body=AsyncMock(return_value=b'<html>PRIVATE_NAME_ADDRESS</html>'))
    error = await invalid_response_error(response)
    assert isinstance(error, ReviewResponseError)
    assert str(error) == 'REVIEW_UI_INVALID_JSON'
    assert error.diagnostic['htmlResponse']
    assert 'PRIVATE' not in str(error.diagnostic)
    assert set(error.diagnostic) == {'httpStatus', 'contentType', 'bodyUnavailable', 'bodyBytes', 'htmlResponse', 'productHtml'}


async def test_html_verification_response_is_an_access_limit_not_retryable_error():
    response = SimpleNamespace(status=200, headers={'content-type': 'text/html'},
                               body=AsyncMock(return_value=b'<html>Verify you are human CAPTCHA</html>'))
    assert isinstance(await invalid_response_error(response), SourceLimited)


async def test_product_html_is_classified_without_retaining_it():
    response = SimpleNamespace(status=200, headers={'content-type': 'text/html'},
                               body=AsyncMock(return_value=b'<html><script id="__NEXT_DATA__">PRIVATE</script></html>'))
    error = await invalid_response_error(response)
    assert error.diagnostic['productHtml']
    assert 'PRIVATE' not in str(error.diagnostic)
