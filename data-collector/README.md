# ProjectCV Data Collector — Phase 1

Collector độc lập dùng Python 3.12+, Google Chrome và public rendered DOM/JSON-LD.
Chỉ xuất file dataset. Không kết nối PostgreSQL, không insert dữ liệu, không sửa
Java source/Entity/Flyway. Ưu tiên **ảnh thật → product thật → shop thật**.

## Phạm vi đã implement

- Chrome persistent context (`channel: chrome`), cấu hình thư mục và tên profile.
- Liệt kê metadata tên profile, phát hiện profile lock, đăng nhập/xác minh thủ công.
- Adapter riêng `ShopeeSource`, `LazadaSource`, `TikiSource` cho product/shop.
- Discovery theo public anchor links, category, shop, keyword seed và next-page link.
- Selector YAML, public JSON-LD parser; không đọc private/hidden API.
- Raw public projection + normalized JSONL, shard theo số record hoặc dung lượng.
- Queue SQLite và ledger JSONL; dedup source/ID, phục hồi khi crash, khóa một writer.
- Tải binary ảnh, kiểm tra MIME/Pillow, SHA-256 dedup toàn dataset, source URL index.
- Rate limiting, exponential backoff, pause/checkpoint, disk budget.
- CLI `stats`, `coverage`, `validate`, `profiles`, `inspect-backend`, `synthetic-plan`.
- Test offline với local HTML fixtures và mocked image HTTP; test pipeline 100 records.

**Chưa implement Phase 2–7:** chọn variant qua UI, pagination review, voucher parser,
category record parser đầy đủ, chiến lược discovery hàng trăm nghìn sản phẩm,
nguồn bổ sung ngoài ba marketplace, synthetic generation và transactional validation.
Hai method `fetch_variants`/`fetch_reviews` báo `NotImplementedError` rõ phase.
Không tự tạo variant mặc định, shop giả, stock, status, review hoặc ảnh giả.

Selectors được kiểm tra bằng fixture, **chưa được bảo đảm đúng cho mọi live page**.
Các website có thể thay đổi HTML, không có JSON-LD hoặc từ chối automated access.
Một lượt test dừng không chứng minh nguồn real đã hết. Không cam kết đạt target
hàng triệu record trước khi đã kiểm tra khả năng truy cập và storage thực tế.

## Cài đặt trên Windows / PowerShell

Từ thư mục `data-collector`, dùng CPython Windows 3.12+:

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -e ".[dev]"
.\.venv\Scripts\python.exe -m pytest -q
```

Chrome phải được cài sẵn. Không cần `playwright install chromium` vì collector dùng
Chrome thật. Không chạy `playwright install chrome` trên máy đã có Chrome đang dùng.
CLI dưới đây chạy trực tiếp bằng Python của virtual environment, không cần activate.
`requirements.lock.txt` ghi lại phiên bản dependency đã kiểm thử; có thể cài bằng
`pip install -r requirements.lock.txt` rồi `pip install -e . --no-deps` để dùng cùng bộ
phiên bản. Parser robots dùng [Protego](https://github.com/scrapy/protego), hỗ trợ
wildcard, Allow precedence, crawl-delay và request-rate.

## Chrome profile

```powershell
.\.venv\Scripts\python.exe crawler.py profiles
```

Lệnh chỉ đọc `Local State` lấy directory/name và liệt kê `Default`, `Profile 1`, ...;
không đọc Cookies, Login Data, credential database hoặc password manager. Nếu OS
không cho đọc metadata, danh sách có thể trống; tự xem profile directory trong Chrome.

Chrome >=136 hạn chế remote automation của thư mục user data mặc định. Cấu hình
mặc định dùng **`.chrome-crawler-profile` riêng**, tên `Default` của profile mới này
không có nghĩa profile thường ngày của bạn là `Default`. Đăng nhập marketplace thủ
công lần đầu; lần sau Chrome dùng session của chính profile crawler còn hiệu lực.

Tài liệu chính thức:
- [Chrome remote debugging changes](https://developer.chrome.com/blog/remote-debugging-port)
- [Playwright persistent context](https://playwright.dev/python/docs/api/class-browsertype#browser-type-launch-persistent-context)

Có thể tạo `config/settings.local.yaml` bằng cách copy `config/settings.yaml`, rồi sửa:

```yaml
browser:
  channel: chrome
  user_data_dir: .chrome-crawler-profile
  profile_directory: Default
  headless: false
  navigation_timeout_ms: 45000
  manual_action_timeout_seconds: 600
  poll_seconds: 3
```

Đây là một đoạn minh họa; file local phải giữ các section còn lại. Path tương đối
được tính từ thư mục `data-collector`. Không đặt browser profile bên trong dataset.
Không copy cookie hoặc auth state từ profile thường ngày để lách hạn chế Chrome.

Nếu profile đang bị lock, collector hiển thị `CHROME_PROFILE_IN_USE`; đóng Chrome
dùng profile đó rồi bấm Enter để thử lại. Không tự kill Chrome hoặc xóa lock file.
Nếu Chrome báo lỗi khởi động chung, kiểm tra cài đặt/policy và profile đang mở.

## Test crawl trước: tối đa 100 sản phẩm mới

```powershell
.\.venv\Scripts\python.exe crawler.py crawl shopee --limit-products 100
```

Hoặc giới hạn cả số trang:

```powershell
.\.venv\Scripts\python.exe crawler.py crawl shopee --dry-run --max-pages 20
```

`--dry-run` vẫn lưu tối đa 100 sản phẩm thật và ảnh đã tải, không phải preview không
ghi file. Test limit là **PAUSED**, không phải exhausted; `crawl all` cũng dừng khi
source hiện tại chạm test limit. Tắt limit bằng cách bỏ option, không dùng số âm/0.

Seed một public product/category/shop URL có quyền truy cập bình thường:

```powershell
.\.venv\Scripts\python.exe crawler.py crawl shopee --seed-url "https://shopee.vn/product/SHOP_ID/PRODUCT_ID" --limit-products 100
```

Thay ID bằng ID thật trong URL public. Có thể dùng nhiều `--seed-url`. Source có
`seed_urls`, `search_keywords`, `search_template` trong YAML. Seed không hard-code
account/password. Link category/shop/related product giúp mở rộng frontier.

## Manual login / verification

Khi UI chuyển tới login hoặc form password, console báo `LOGIN_REQUIRED: <source>`
dưới dạng structured event. Chrome giữ mở để bạn login thủ công. Collector chỉ
tiếp tục sau khi form/challenge biến mất và UI account selector báo đã đăng nhập.
Không nhập password vào terminal. Không đọc cookie để kiểm tra login.

CAPTCHA/challenge: `MANUAL_ACTION_REQUIRED`, chờ bạn xử lý trong Chrome. Hết thời
gian chờ: giữ queue PENDING, dừng với exit code 2. Có thể chỉnh login/challenge/account
selectors theo UI hiện tại trong `config/selectors/*.yaml`.

HTTP 429: backoff rồi pause source; không tiếp tục tăng request/concurrency.
HTTP 403 không có UI challenge xử lý được: đánh dấu tạm giới hạn, không bypass.
Không dùng proxy rotation, fingerprint spoofing, stealth, CAPTCHA solver hoặc
hidden/private endpoint. Crawler kiểm tra robots trước khi truy cập URL.
Robots không lấy được/hợp lệ: pause, không giả định được phép và không synthetic.
Robots disallow một đường dẫn: SKIPPED, không tự sửa policy để đi vòng.

## Các nguồn và fallback

```powershell
.\.venv\Scripts\python.exe crawler.py crawl shopee
.\.venv\Scripts\python.exe crawler.py crawl lazada
.\.venv\Scripts\python.exe crawler.py crawl tiki
.\.venv\Scripts\python.exe crawler.py crawl all --real-first
```

`--real-first` là mặc định. `all` chạy theo thứ tự cấu hình Shopee → Lazada → Tiki.
Khi frontier của source hiện tại đã được xử lý hết hoặc source bị giới hạn public
access, có thể thử nguồn real kế tiếp. Login timeout, lỗi mạng, parser liên tục fail,
manual stop hoặc storage limit dừng để xử lý; không xem là source đã hết.

Phase 1 dùng `DISCOVERY_DRAINED` cho frontier seed đã cạn. Trạng thái này **không**
chứng minh toàn bộ marketplace đã exhausted: Phase 2 cần thêm category traversal,
shop traversal, pagination UI, keyword diversity và bằng chứng duplicate saturation.
Không dừng crawl chỉ vì số product đã đạt target; ảnh real tiếp tục được thu thập.

## Checkpoint, JSONL và resume

Chạy lại cùng lệnh để resume. URL PROCESSING sau crash được trả về PENDING. Record
dedup bằng `(source, kind, source_id)`, nên tên giống nhau giữa hai platform không
bị merge. URL alias của cùng product source ID được bỏ qua.

JSONL raw/normalized được fsync trước SQLite ledger commit. Startup truncate phần
tail JSONL chưa commit để không tạo record trùng. Chỉ một process được giữ dataset
lock. **Không tự xóa ảnh đã crawl.** Có thể backup cả dataset khi collector đã dừng.

Parser thất bại: queue FAILED; sau khi cập nhật selector, chạy:

```powershell
.\.venv\Scripts\python.exe crawler.py crawl shopee --retry-failed
```

Debug HTML chỉ là projection an toàn của lỗi parser, không lưu toàn bộ page/script,
login HTML, HAR, storage state hoặc screenshot có account/private data.

## Dataset và backend mapping

```text
data-collector/
  config/settings.yaml
  config/selectors/{shopee,lazada,tiki}.yaml
  src/collector/{browser,sources,storage,util}/
  tests/fixtures/
  docs/backend-schema.json
  docs/schema-mapping.md
  dataset/
    real/<source>/raw/{products,shops}/<kind>_000001.jsonl
    real/<source>/normalized/{products,shops}/<kind>_000001.jsonl
    synthetic/                    # reserved; no generator in Phase 1
    images/{products,shops}/<hash-prefix>/<sha256>.<extension>
    indexes/{crawl_state,image_index}.sqlite
    metadata/{crawl_sessions,errors}.jsonl
    metadata/{sources,stats}.json
    debug/html/
```

Ảnh variant/review/category/brand sẽ dùng các folder riêng khi Phase 2 hỗ trợ nguồn.
Raw chỉ giữ field public có trong DOM/JSON-LD; không ghi nguyên app-state chứa token.
Normalized chuẩn hóa format, không invent missing field. Giá là chuỗi decimal để
tránh float rounding. Source không cho currency thì `currency=null`, không tự gán VND.
`ProductStatus`, owner user, inventory và enum import sẽ được ETL quyết định riêng.

Snapshot schema hiện tại (30 entity + enum + đường dẫn ERD) được tạo read-only:

```powershell
.\.venv\Scripts\python.exe crawler.py inspect-backend
```

## Images

Tải binary thật bằng public URL nhìn thấy trên page, không chỉ lưu URL. Chỉ tải từ
allowlist host, không gửi cookie/auth header. Redirect được kiểm tra lại host.
Ưu tiên srcset lớn nhất được page công khai; không đoán protected CDN URL.

Metadata: `source`, `sourceUrl`, `localPath`, `sha256`, `contentType`, `width`,
`height`, `fileSize`, `collectedAt`, `imageOrigin`, `imagePosition`, `isPrimary`.
Dedup **binary SHA-256**, không theo tên file/URL. URL khác có cùng hash reference
cùng file. URL đã tải được cache để không download lại. Ảnh hỏng, HTML, zero-byte,
MIME sai, file vượt giới hạn hoặc Pillow không hỗ trợ: log warning, không lưu fake.
Image URL chưa tải được vẫn tồn tại trong record để báo thiếu; coverage chỉ tính
ảnh đã có binary/local path. `validate` sẽ báo `IMAGE_NOT_DOWNLOADED` cho phần thiếu.

Image concurrency mặc định 6, page concurrency 1, delay 1–3s; request-rate/crawl-delay
robots được tôn trọng nếu dài hơn. Storage limit mặc định 200GB + ít nhất 2GB trống;
pause khi chạm ngưỡng. Chỉ tăng budget hoặc free disk thủ công, không xóa ảnh tự động.

## Báo cáo và validation

```powershell
.\.venv\Scripts\python.exe crawler.py stats
.\.venv\Scripts\python.exe crawler.py coverage
.\.venv\Scripts\python.exe crawler.py validate
.\.venv\Scripts\python.exe crawler.py validate --skip-hashes
.\.venv\Scripts\python.exe crawler.py synthetic-plan
```

Stats phân loại REAL/SYNTHETIC/source, image unique/duplicate/download count và disk.
Coverage hiển thị target/current/missing, số product có >=1/>=3 ảnh và shop có avatar/
banner. Variant/review image coverage sẽ bổ sung khi có Phase 2 records.

Validation kiểm tra provenance, product→shop, variant/review→product (nếu đã có file),
image tồn tại, hash và Pillow. Lượt crawl có limit có thể chưa thu thập shop liên quan,
nên validation báo reference thiếu đúng thực tế, không tự tạo shop giả để làm pass.
Exit code: 0 thành công, 1 validation fail, 2 cần manual action/pause, 130 manual stop.

## Synthetic policy và các phase tiếp theo

Phase 1 **không generate synthetic**. `synthetic-plan` chỉ báo phần thiếu và lý do
catalog generation đang bị khóa; nó không tự thực hiện generation.

- Phase 2: public variant/options, reviews, categories, UI pagination, richer discovery.
- Phase 3: scale Shopee, đo chất lượng và duplicate saturation từng strategy.
- Phase 4–5: hoàn thiện live parsers/discovery Lazada, Tiki khi nguồn trước hết viable data.
- Phase 6: thử nguồn catalog public hợp lý khác; chỉ bù phần catalog còn thiếu sau khi
  các real sources/strategies đã hết hoặc được xác nhận không thể tiếp tục hợp lệ.
- Phase 7: synthetic users/private transactions (orders, payments, carts, wishlists,
  follows, shipping), FK integrity, order snapshot, long-tail distributions và seed 42.

Không dùng một lỗi request, test limit, login timeout, CAPTCHA, thiếu seed hoặc parser
broken làm bằng chứng đã exhaust toàn bộ real sources. Không crawl user thật để đạt
100k users. Không thu email/phone/address/order history/cart/payment của user khác.
Own-account profile cũng tắt mặc định trong Phase 1. Không giữ secrets trong dataset/Git.
Dataset và browser profile đã bị ignore; source/config/test/README vẫn có thể commit.

## Tiki catalog extension

The completed Tiki adapter and its stricter catalog-only privacy policy are
documented in [docs/tiki-catalog.md](docs/tiki-catalog.md). Use
`python crawler.py --config config/tiki.yaml crawl tiki` for its separate
dataset. Tiki collects products, observed variants, category breadcrumbs and
business seller blocks. The current Tiki config also backfills public reviews,
their attached photos and synthetic users based on public display labels,
without re-downloading saved product galleries. Private profiles and author
avatars remain excluded. Crawl stops at 50,000 products; other catalog counts
are recommendations. The earlier phase descriptions describe the original generic
multi-source scaffold; other adapters have not gained Tiki-specific features.

## Performance fixtures

[docs/performance-dataset.md](docs/performance-dataset.md) describes the private
generator, cardinality targets, `performance-run --follow-catalog`, validation,
resume and the boundary between private completion and real catalog completion.

