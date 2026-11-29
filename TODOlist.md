# TODO Backend

- [x] Rà soát lại toàn bộ method và endpoint: business logic, luồng xử lý, điều kiện thực thi và response.
- [x] Rà soát các constraint cơ bản của entity và DTO.
- [x] Apply Builder pattern cho các entity và DTO, đồng bộ với Lombok.
- [x] add fetch type cho entity, đồng bộ với DTO và kiểm tra trên database trống, pagination.
- [x] Rà soát và hoàn thiện authentication và authorization: đăng ký, đăng nhập, OAuth2, JWT, logout, đổi mật khẩu, role/permission và ownership.
- [x] Kiểm tra và hoàn thiện constraint của DTO và entity, đồng bộ với database constraint.
- [x] Hoàn thiện delete method(cascade,...).
- [x] Xây dựng và hoàn thiện migration từ đầu, đồng bộ với entity và kiểm tra trên database trống. Hiện xem như chưa làm migration.
- [x] Hoàn thiện cấu hình environment variable theo từng môi trường cho database, JWT, OAuth2.
- [x] Hoàn thiện GlobalExceptionHandler với @RestControllerAdvice và thống nhất cấu trúc error response.
- [x] configure testing environment: database, JWT, OAuth2 and dynamically switch between environments.
- [x] Transaction management and locking: transaction boundary, rollback, xử lý concurrent requests và chống xử lý trùng lặp.
- [x] write dockerfile for backend service.
- [x] docker-compose for backend service
- [x] pagination and sorting for all list endpoints.
- [x] initialize server on AWS EC2: install dependencies, configure environment variables, setup database, setup reverse proxy and SSL certificate.
- [x] write CI/CD pipeline for backend service: build, test, docker image, push to registry, deploy to server and rollback.
- [x] Rate limiting: giới hạn số lượng request theo IP, user, endpoint và các thông số khác.
- [x] Refresh token and jwt token: cookie HttpOnly, SHA-256 hash trong PostgreSQL, rotation, thu hồi refresh session khi logout/reuse; hạn token 7 ngày mỗi lần cấp và hạn session tuyệt đối 30 ngày.
- [x] Thu hồi access JWT trước expiry: deferred. Theo xác nhận ngày 2026-10-26, logout/reuse chỉ thu hồi refresh session; đổi mật khẩu giữ các refresh session hiện tại.
- [x] Complete P7 release verification for the implemented six-operation Idempotency Key scope. Implementation was explicitly authorized and performed; focused feature gates pass, while existing full-suite blockers remain. See [implementation report](docs/idempotency-implementation-report.md). This is the existing implementation task, not a new duplicate.
- [x] research more about pageable, sorting and filtering for list endpoints, apply it to all list endpoints more effectively. Phạm vi đã được duyệt ngày 2026-11-23 theo danh sách loại trừ trong trao đổi; các mục SEARCH-FUTURE bên dưới được hoãn riêng, không thuộc phạm vi sort/filter hiện tại.
- [x] session management: session cookie, session store, session timeout, session invalidation and handle concurrent sessions.
- [ ] research more about image storage, file upload, file download, file delete, file ownership and apply it to all endpoints and apply strategy pattern.
- [ ] apply email and SMS service: send email, send SMS, verify email, verify phone number, handle success/failure and retry.
- [ ] apply retry, timeout.
- [ ] DB pooling: connection pool, max size, min idle, timeout, validation query và các thông số khác.
- [ ] Optimize performance: query, cache, lazy loading, batch processing và các luồng xử lý nặng, solve N+1 problem, redundant data. Performance test và profiling để tìm ra bottleneck. Using analyze explain postgre,...
- [ ] apply redis cache for frequently accessed data.
- [ ] healthcheck
- [ ] research about oauth2, openid connect.
- [ ] Tích hợp payment gateway: tạo yêu cầu thanh toán, xác minh callback/webhook và xử lý thành công, thất bại, thanh toán lại.
- [ ] GlobalExceptionHandler more specific for framework exception: Spring Security, Hibernate, JPA, Jackson, Validation, OAuth2, JWT, Flyway và các exception khác.
- [ ] apply strategy pattern for business logic and service layer, storage, payment.
- [ ] research about design patterns in java backend (builder, strategy,...)
- [ ] apply springdoc openapi for backend service: generate openapi spec, swagger ui, redoc, api versioning, security scheme and api documentation.

- [ ] apply nginx reverse proxy and SSL certificate for backend service.
- [ ] apply searching techniques: full-text search, fuzzy search, autocomplete, highlight, filter and sort.
- [ ] apply security best practices: OWASP top 10, CSRF, XSS, SQL injection, input validation, output encoding, security headers, CORS, HTTPS, HSTS, CSP, rate limiting, authentication and authorization, httponly cookie, samesite, ...
- [ ] apply logging and monitoring, pg_stat_statements, execution plan to find bottleneck, slow query, deadlock, lock contention, long running transaction and optimize performance and refine rate limit, transaction management, locking, isolation level, optimistic locking, pessimistic locking, deadlock and apply it to all endpoints.
- [ ] apply cors configuration for backend service: allow origin, allow method, allow header, expose header, max age and handle preflight request.
- [ ] Type-safe Configuration, refactor env variable, properties.
- [ ] research about error when using ssh key to connect to AWS EC2 because "permission too open" and fix it.
- [ ] research about testing strategy, TestContainer, MockMvc, WebTestClient, JUnit5, Mockito, PowerMock, TestNG and apply it to all tests, apply concurrency, performance testing and improve existing server.
- [ ] research more about AWS, EC2, EBS, S3, IAM,... and refine server setup, security, performance and cost optimization on AWS.
- [ ] research more about docker, docker-compose, dockerfile syntax, terminal commands when setting up remote server and apply it to all endpoints.
- [ ] Solve the problem of resetting rate limit when bucket is recreated, problem of nginx send ip to backend.
- [ ] research more about transaction management, locking, isolation level, optimistic locking, pessimistic locking, deadlock and apply it to all endpoints.
- [ ] research more about performance optimization, query optimization, cache optimization, lazy loading, batch processing, N+1 problem, redundant data and apply it to all endpoints.
- [ ] research more about load balancing, horizontal scaling, vertical scaling, auto scaling, failover and apply it to all endpoints.
- [ ] research about microservices architecture, monolithic architecture, service-oriented architecture, event-driven architecture and apply it to all endpoints.
- [ ] research about worker thread, message queue, event bus, pub/sub, kafka, rabbitmq and apply it to all endpoints.

**Search — All Features Deferred (updated 2026-11-24)**

Các mục dưới đây là **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION**. Chưa triển khai; không mở rộng phạm vi bằng mục nghiên cứu searching tổng quát khác trong tài liệu này.

Theo yêu cầu ngày 2026-11-24, **toàn bộ tính năng searching được hoãn**, bao gồm cả basic search trước đây đã duyệt. Các quyết định search trước đây chỉ là tham khảo lịch sử, không cho phép triển khai trong scope hiện tại. Không thêm unaccent, search columns, search indexes hoặc search-specific tests trong đợt pagination/sorting/filtering này.

- [ ] **SEARCH-FUTURE-03 — Basic search across approved lists · DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
  - **Phạm vi:** tìm tên sản phẩm trong global/shop product lists và wishlist; tìm shop name trong followed shops; tìm order number và product-name snapshot trong order history.
  - **Quyết định lịch sử:** SEM-05, SEARCH-01, SEARCH-02 và các search parameters của API-05 được hoãn; SEARCH-03 chưa chọn phương án. Chuẩn hóa tiếng Việt, unaccent và search limits phải được xác nhận lại khi mở scope.
  - **Giới hạn:** current scope không nhận keyword, orderNumber hoặc productName như search query parameters. Existing sort aliases productName/orderNumber vẫn giữ nguyên.
  - **Phụ thuộc:** phê duyệt lại scope, matching contracts, normalization, indexes và testing trước triển khai. Review-content/voucher-code search trước đây bị loại trừ vẫn không tự động được duyệt.

- [ ] **SEARCH-FUTURE-01 — Product relevance sorting · DEFERRED.**
  - **Mô tả:** sắp xếp sản phẩm theo độ liên quan với từ khóa; chỉ áp dụng khi request có từ khóa tìm kiếm.
  - **Động lực:** ưu tiên kết quả khớp ý định tìm kiếm thay vì chỉ dùng tên, giá hoặc ID.
  - **Giới hạn hiện tại:** chưa có relevance ranking; basic keyword search cũng đã được hoãn theo SEARCH-FUTURE-03.
  - **Hành vi tương lai:** ranking xác định được, có tie-breaker ổn định; tính ranking trước pagination và giữ các điều kiện visibility/filter đang áp dụng.
  - **Phụ thuộc:** hoàn thiện keyword search, thống nhất chuẩn hóa tiếng Việt, trọng số các trường, bộ dữ liệu đánh giá và chiến lược index/query. Không mặc định bổ sung search engine bên ngoài.
  - **Ưu tiên đề xuất:** P2 sau product search/filter cơ bản; cần phê duyệt contract ranking trước triển khai.

- [ ] **SEARCH-FUTURE-02 — Autocomplete, typo correction and search suggestions · DEFERRED.**
  - **Mô tả:** gợi ý khi gõ, gợi ý từ khóa/tìm kiếm và hỗ trợ lỗi chính tả.
  - **Động lực:** giúp người dùng tìm sản phẩm nhanh hơn và giảm trường hợp không có kết quả do gõ sai.
  - **Giới hạn hiện tại:** chưa có contract/API và cơ chế suggestion hoặc typo correction trong phạm vi sort/filter hiện tại.
  - **Hành vi tương lai:** trả gợi ý có giới hạn, phù hợp quyền xem và sản phẩm hợp lệ; gợi ý sửa từ khóa rõ ràng, không âm thầm thay đổi ý định tìm kiếm; hỗ trợ chuẩn hóa tiếng Việt và kiểm soát request khi gõ.
  - **Phụ thuộc:** basic keyword search, nguồn dữ liệu gợi ý, quy tắc fuzzy matching, giới hạn độ dài/tần suất, index và đánh giá chất lượng/độ trễ. Cá nhân hóa hoặc lưu lịch sử cần quyết định dữ liệu riêng.
  - **Ưu tiên đề xuất:** P3 sau search cơ bản; thiết kế và phê duyệt API/UX trước triển khai.

- [x] **FILTER-IMPLEMENTATION — Approved backend pagination/sorting/filtering scope implemented (2026-11-24).** Products, reviews/statistics, orders/tabs/counts, wishlist availability and cart-aware vouchers; see [implementation report](docs/pagination-filtering-implementation-report.md). Searching and category filtering remain deferred.
- [ ] **FILTER-VERIFY-01 — Full-suite release gate blocked.** Existing user-role/voucher-detail missing-method test references block primary Maven test compilation; broader product-detail/variant regression failures also remain. Do not treat the focused feature gate as a full-suite pass. Track resolution through the existing testing-maintenance task and [report](docs/pagination-filtering-implementation-report.md).

**Filtering — Deferred Features (2026-11-24)**

Architecture interview decisions and implementation phases are documented in [the ADR](docs/pagination-filtering-adr.md) and [implementation plan](docs/pagination-filtering-implementation-plan.md). All architecture decisions and the final recommendation batch are approved; the user subsequently explicitly authorized implementation. Backend features are implemented, with full-suite verification blockers documented in the report. All searching and category filtering remain deferred.

- [ ] **FILTER-FUTURE-01 — Product and wishlist category filtering · DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
  - **Phạm vi:** lọc theo category cho danh sách sản phẩm toàn sàn, sản phẩm của shop và wishlist; được hoãn theo yêu cầu ngày 2026-11-24.
  - **Quyết định còn mở:** exact category, category kèm descendants hoặc danh sách category IDs chưa được phê duyệt; CAT-01 đóng mà không chọn phương án.
  - **Điều kiện triển khai:** cần phê duyệt lại phạm vi và contract trước khi triển khai; giữ ownership, visibility, count và pagination chính xác.

## Authentication idempotency - finalized planning decisions (2026-11-23)

Implementation authorized on 2026-11-23 for the six approved operations only. Login/register/refresh stay deferred. Generic Idempotency Key support for `PUT /api/auth/password` remains approved and is tracked by the main idempotency item and FLOW-10, not a duplicate implementation TODO. Apply keyed sensitive-request fingerprints and minimal non-sensitive replay results; never store plaintext passwords or recoverable credentials. See [the consolidated architecture report](docs/idempotency-plan.md) for requirements and approval-readiness checks. All other previously approved idempotency decisions remain unchanged.

- [ ] **IDEM-AUTH-LOGIN - Deferred / future work:** design idempotency for `POST /api/auth/login`; preserve existing login behavior and refresh-session creation in the current phase. Address duplicate attempts and secure credential replay/lost-response recovery without unnecessarily storing recoverable access or refresh tokens; do not introduce recoverable credentials solely for replay. Requires future design review before implementation.
- [ ] **IDEM-AUTH-REGISTER - Deferred / future work:** design idempotency for `POST /api/auth/register`; preserve current registration behavior. Consider duplicate/concurrent requests, existing username uniqueness constraints and secure recovery from lost responses; do not store recoverable authentication credentials solely for replay or allow cross-account credential recovery. Requires future design review before implementation.
- [ ] **IDEM-AUTH-REFRESH - Deferred / future work:** design safe concurrent-refresh/lost-response handling for `POST /api/auth/refresh`; preserve current rotation, locking, single-use tokens, reuse detection and session revocation. Define legitimate retry versus token theft/reuse, original token/session/attempt binding, successor lifecycle, revocation, credential minimization and client coordination; no generic replay bypass or retry window is approved. Requires future design review before implementation.

## Idempotency Key — Deferred Features and Future Improvements

**Every item below is DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.** The six-operation implementation is authorized; none of these deferred features is authorized or implemented. See [architecture report](docs/idempotency-plan.md), [risk review](docs/idempotency-risk-review.md), [timelines](docs/idempotency-timelines.md) and [testing plan](docs/idempotency-testing-plan.md). Existing IDEM-AUTH-LOGIN/REGISTER/REFRESH entries above remain the single owners of deferred authentication features.

### IDEM-FUTURE-01 — Business Operation Identifier / Checkout Session ID

- [ ] **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
- **Description:** design a durable business-operation/checkout-session identity across different Idempotency Keys, with explicit identity, lifecycle and database uniqueness guarantees.
- **Motivation:** different keys can represent the same purchase intention even though the approved engine treats them independently.
- **Current limitation:** only same-principal/operation/key commands deduplicate; ordinary cart/inventory/voucher constraints still apply.
- **Expected future behavior:** recognize an existing business operation across keys and return/reject/link according to an approved business contract; define cancellation, expiration and session replacement.
- **Dependencies/prerequisites:** business lifecycle decisions (FLOW-01), client session propagation, ownership, uniqueness and API response approval; preserve existing invariants.
- **Priority recommendation:** High before production checkout clients require cross-key duplicate-intent protection.

### IDEM-FUTURE-02 — External Side-Effect Idempotency

- [ ] **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
- **Description:** design idempotency for payment gateways, S3/object storage, external API calls and message brokers; evaluate provider keys, transactional outbox, reconciliation and recovery. Includes later email/SMS delivery once those integrations are approved.
- **Motivation:** an external effect can succeed while PostgreSQL rolls back or its outcome becomes unknown.
- **Current limitation:** only PostgreSQL claim/business/snapshot atomicity is planned; S3 copy/delete cannot roll back and current payment is a simulation. No distributed exactly-once guarantee.
- **Expected future behavior:** stable provider/event identities, safe deduplicated delivery and explicit reconciliation of unknown/orphaned effects, with documented provider-specific guarantees.
- **Dependencies/prerequisites:** approved actual provider integrations and business semantics (FLOW-05/09), callback authenticity, amounts/references, ownership, retry policy, observability and reconciliation contract. Coordinates with OPS-08 and IDEM-FUTURE-06 without duplicating them.
- **Priority recommendation:** Critical before real payment charges; High for production external-storage/message recovery requirements.

### IDEM-FUTURE-03 — Configurable Waiting Timeout

- [ ] **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
- **Description:** define a configurable maximum wait, timeout errors and client behavior, transaction cancellation and cleanup semantics.
- **Motivation:** long-lived duplicate waiters consume database connections and HTTP workers, potentially blocking unrelated requests.
- **Current limitation:** no application idempotency waiting timeout; contenders wait for transaction outcome but existing infrastructure can interrupt them. End-to-end indefinite waiting is not guaranteed.
- **Expected future behavior:** bounded waiting with approved error/status, predictable client actions, cancellation that releases waiter resources without corrupting/cancelling the owner, and safe cleanup of failed waiter transactions.
- **Dependencies/prerequisites:** capacity measurements, effective PostgreSQL/JDBC/Spring/pool/proxy/client timeout inventory, cancellation/unknown-outcome analysis and explicit API approval. Do not introduce IN_PROGRESS rejection as an unapproved substitute.
- **Priority recommendation:** High when load measurements show waiter saturation; never silently add a timeout in this phase.

### IDEM-FUTURE-04 — Idempotency Record Cleanup and Retention

- [ ] **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
- **Description:** define retention duration, cleanup scheduling, expiry/key reuse, cleanup concurrency and storage/index maintenance.
- **Motivation:** permanent snapshots and indexes grow, retain PII and require historical fingerprint/snapshot verification support.
- **Current limitation:** successful records persist without automatic expiration/deletion or expiration-based reuse. Existing refresh-session cleanup is a separate feature and must not delete idempotency records.
- **Expected future behavior:** approved retention/replay window, safe concurrent cleanup, explicit expired-key/reuse contract and bounded storage/index maintenance; no silent loss of guarantees at cleanup boundaries.
- **Dependencies/prerequisites:** business replay duration, privacy/access policy, security key-version lifecycle, operational measurements and cleanup-versus-wait/commit race design. Preserve current no-cleanup decision until separately approved.
- **Priority recommendation:** High before storage/privacy budgets require bounded retention.

### IDEM-FUTURE-05 — Failure-Specific Replay Policies

- [ ] **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
- **Description:** evaluate terminal business-rejection replay and selected 4xx/5xx policies, separating retryable/permanent failures and unknown transaction outcomes.
- **Motivation:** repeated permanent rejections may be expensive or confusing, but indiscriminate failure caching can block recovery or misstate transaction outcome.
- **Current limitation:** F1 success-only replay; protected non-2xx business results roll back claim/business effects and persist no failure snapshot. HTTP 500 is not proof of rollback.
- **Expected future behavior:** individually approved failure taxonomy, replayability/retention, immutable terminal rejection semantics and precise client contracts; unknown commits never become speculative cached failures.
- **Dependencies/prerequisites:** stable business error taxonomy, transaction-outcome classification, security/data review, failure-state persistence architecture and explicit changes to F1/API contracts.
- **Priority recommendation:** Medium after success-only behavior is proven; High only for a demonstrated business requirement.

### IDEM-FUTURE-06 — Automatic Retry and Recovery

- [ ] **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
- **Description:** define safe retry policies for deadlocks/serialization failures and recovery for ambiguous outcomes, with no duplicate committed effects.
- **Motivation:** transient failures and interrupted commits require deliberate handling; blind retry can duplicate financial/storage effects.
- **Current limitation:** no automatic business/transaction/external retry, backoff or recovery worker. A subsequent incoming same-key request resolves against durable PostgreSQL state; that is not an automatic retry.
- **Expected future behavior:** approved bounded retry/backoff/cancellation and outcome reconciliation using stable identities; distinguish confirmed abort from unknown commit; retain same-key and provider guarantees.
- **Dependencies/prerequisites:** IDEM-FUTURE-02 for external effects, deterministic failure tests, outcome observability, operation-specific retryability and explicit business/API approval. OPS-08 remains the broader operational reference.
- **Priority recommendation:** High before production unattended recovery is required; after transaction/idempotency correctness is validated.

### IDEM-FUTURE-07 — Media-Specific Idempotency

- [ ] **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION — explicitly approved.**
- **Description:** design media-specific idempotency for upload initiation/completion and any associated response/URL recovery; do not register media routes in the current generic engine.
- **Motivation:** original presigned upload/download URLs expire and are bearer capabilities; indefinitely replaying them can return unusable links and retain sensitive data. S3 operations do not share PostgreSQL rollback.
- **Current limitation:** POST /api/image-uploads, POST /api/image-uploads/{imageId}/complete and GET /api/images/{imageId}/download preserve their current contracts without a generic key requirement. Completion retains resource locking/COMPLETED replay and intentionally commits EXPIRED on ImageUploadExpiredException, conflicting with F1 if blindly wrapped; S3 copy/delete can survive DB rollback or fail after commit.
- **Expected future behavior:** explicitly approved media response and URL-lifetime/recovery contract, safe capability retention, reconciled completion expiration/error semantics, and provider-level deduplication/reconciliation where needed. No fresh-URL reconstruction, error-state rollback change or external exactly-once claim is introduced now.
- **Dependencies/prerequisites:** separate media business/API/security review, Q5A/F1 compatibility decisions, ownership, presign lifecycle and IDEM-FUTURE-02 for S3 side-effect recovery. This owns media endpoint support; IDEM-FUTURE-02 owns cross-system mechanisms, so no duplicate implementation task is created.
- **Priority recommendation:** High before enabling media-specific replay or relying on upload recovery in production; not a blocker for the six approved PostgreSQL-only protected operations.

# Feature need fix or improve

## Phạm vi và cách đọc — cập nhật 2026-11-21

Danh sách chính tại **phần 1 chỉ gồm lỗi, khoảng trống nghiệp vụ và điểm cần cải thiện thuộc source main backend** (`src/main/java`, `src/main/resources`, migration và binding cấu hình ứng dụng). Lỗi test/thiếu kiểm chứng nằm ở phần 2; frontend ở phần 3; CI/CD, triển khai và tài liệu ở phần 4. Các phần đã có và chính sách đã chốt nằm ở phần 5, không tính là lỗi main đang mở.

Giữ nguyên ID để đối chiếu với các lần rà soát trước. **Cao/Vừa/Thấp** là mức ưu tiên; các mục ghi “cần quyết định”, “demo”, “tùy nhu cầu” hoặc “cần đo” là cải tiến/contract chưa chốt, không phải lỗi runtime đã tái hiện. `[x]` chỉ xác nhận đúng phần được mô tả đã có; không mặc nhiên xác nhận deploy, coverage hoặc concurrency.

Baseline rà soát: branch `main`, HEAD `91148d2`, working tree có thay đổi từ trước; inventory tại thời điểm rà soát là 341 file Java main và 225 file Java test/support. Không tuyên bố đã audit lại từng field/assertion. Nguồn đối chiếu còn sử dụng: source hiện tại, tài liệu nghiệp vụ trong `docs/` và các quyết định trong cuộc trao đổi; ghi chú lịch sử cần đối chiếu lại trước khi dùng làm requirement.

Lượt phân loại này chỉ cập nhật tài liệu. Không sửa main/test/config/migration, không truy cập database local/dev/prod hoặc deploy. Checklist `TODO Backend` phía trên giữ nguyên theo phạm vi yêu cầu.

## 1. Source main backend — lỗi và điểm cần cải thiện


### Authentication, profile và dữ liệu người dùng

- [ ] **FIX-03 — Cao · thiếu guard Google verified email · tĩnh:** [GoogleOAuth2UserInfo](src/main/java/com/example/demo/auth/oauth2/user/GoogleOAuth2UserInfo.java) và [CustomOidcUserServiceImpl](src/main/java/com/example/demo/auth/oauth2/service/impl/CustomOidcUserServiceImpl.java) chưa kiểm tra `email_verified` trước local login/create/update theo chính sách yêu cầu email đã xác minh. Hoàn tất khi có policy cho false/missing/claim sai kiểu và kiểm tra cả liên kết có sẵn/tài khoản mới; giữ nguyên không auto-link theo email. Không coi OIDC signature validation là guard nghiệp vụ này.
- [ ] **FIX-04 — Cao · cần reconcile chính sách profile:** source [UserRequest](src/main/java/com/example/demo/user/dto/request/UserRequest.java) từ chối null username/email; omitted avatar giữ nguyên, explicit null avatar xóa reference trong [UserServiceImpl](src/main/java/com/example/demo/user/service/impl/UserServiceImpl.java). Ghi chú lịch sử có hai chính sách mâu thuẫn: explicit null xóa avatar/từ chối identity null, hoặc explicit null giữ nguyên. Cần xác nhận một chính sách cuối cùng. Chưa đổi code hoặc gọi đây là đã đáp ứng contract. Hoàn tất khi ghi rõ quyết định cuối cùng và đồng bộ tài liệu nghiệp vụ/DTO/service/tests; giữ ownership ảnh COMPLETED.


### Cart, checkout, payment và fulfillment

- [ ] **FLOW-01 — Cao nếu dùng checkout thật · lifecycle thiếu:** checkout reserve stock/consume voucher khi đặt nhưng chưa có cancel/expiry/release. Chốt thời hạn giữ hàng, state transitions, hoàn quota/allocation và recovery khi chưa trả tiền; không suy ra enum đã có nghĩa là lifecycle đã implement.
- [ ] **FLOW-02 — Vừa · cần quyết định:** [ProductVariantServiceImpl](src/main/java/com/example/demo/catalog/service/impl/ProductVariantServiceImpl.java) reduceStock/lockStock vẫn qua getter chỉ nhận product/shop ACTIVE. Chốt xử lý reservation cũ khi ngừng bán: reject hay honor snapshot. Hiện không có admin writer; đây là policy/future integration gap, không phải lỗi từ admin đang hoạt động.
- [ ] **FLOW-03 — Vừa · contract apply voucher:** [CartServiceImpl](src/main/java/com/example/demo/cart/service/impl/CartServiceImpl.java) giữ cart cũ khi eligibility false. Chốt no-op 200 có reason hay business error; nêu rõ minimum spend/quota/time và selected voucher invalid có tự bỏ không. Không thay đổi chỉ vì muốn HTTP đồng nhất.
- [ ] **FLOW-04 — Vừa · update semantics:** tách hai quyết định: merge variant giữ selection của target hay source, có cho cross-product/shop không; review PUT là replacement hay selective update. [ReviewServiceImpl](src/main/java/com/example/demo/engagement/service/impl/ReviewServiceImpl.java) hiện null/omitted imageIds thành empty rồi clear links, comment null bị ghi đè. Cần matrix omitted/null/empty/valid riêng cho từng endpoint; lỗi quantity hard-code được theo dõi FIX-08.
- [ ] **FLOW-05 — Cao nếu coi là thanh toán thật · simulation:** [PaymentServiceImpl](src/main/java/com/example/demo/payment/service/impl/PaymentServiceImpl.java) dùng `if (true)` để SUCCESS; [PaymentProvider](src/main/java/com/example/demo/payment/provider/PaymentProvider.java)/[MomoProvider](src/main/java/com/example/demo/payment/provider/MomoProvider.java) chưa implement. Cần ghi rõ demo; trước gateway thật phải đặc tả create/verify webhook, amount/currency/provider reference, idempotency, failure/retry, COD semantics. Payment SUCCESS không đồng nghĩa delivered.
- [ ] **FLOW-06 — Admin chưa triển khai:** bốn Admin controller trước đây đã bị xóa khỏi source hiện tại; không tiếp tục ghi “mọi endpoint trả 501”. Nếu admin vào scope, xác định actor/permission/ownership/DTO và business writers mới, đặc biệt product/voucher/status mutation; chưa có route là không có feature.
- [ ] **FLOW-07 — Vừa · tiền và precision:** price có thể hợp lệ ở field nhưng nhân quantity/cộng totals vượt NUMERIC(38,2) hoặc @Digits của kết quả. Chốt maximum amount và business error trước persist; kiểm tra multiplication, rounding, cap và overflow. Bằng chứng: [ProductVariant](src/main/java/com/example/demo/catalog/entity/ProductVariant.java), [OrderItemServiceImpl](src/main/java/com/example/demo/order/service/impl/OrderItemServiceImpl.java), [OrderItem](src/main/java/com/example/demo/order/entity/OrderItem.java). Chưa có bằng chứng dữ liệu sai đã commit.
- [ ] **FLOW-08 — Vừa · shipping/allocation demo:** [CheckoutServiceImpl](src/main/java/com/example/demo/order/service/impl/CheckoutServiceImpl.java) hard-code phí 10.000 mỗi shop và phân phối rounding remainder theo thứ tự hiện tại. Chốt tariff, đơn vị weight, thứ tự nhận remainder và exact-sum invariant; không tự đổi tổng tiền/historical snapshots.
- [ ] **FLOW-09 — Cao trước real gateway · payment invariant:** normal flow tạo payment từ payable rồi reconcile platform discount; nhưng processPayment chỉ validate pending, chưa kiểm tra amount khớp order tại boundary. Chốt trusted internal precondition hay explicit checked invariant trước thu tiền; validate failure phải không đánh SUCCESS; stock chỉ consume khi người mua xác nhận nhận hàng theo quyết định 2026-11-22.
- [ ] **FLOW-10 — API idempotency / implemented; P7 release gate pending (2026-11-23):** cross-reference the existing main implementation task and [implementation report](docs/idempotency-implementation-report.md), not a second implementation backlog. Six protected commands, mandatory keys and quantity/variant split are implemented. Quantity is PUT /api/me/cart/items/{itemId}/quantity without keys; variant is POST /api/me/cart/items/{itemId}/change-variant with resulting identity and approved validated same-target no-op. No legacy mixed PUT alias. Client cutover and HMAC-secret provisioning are required before rollout. Baseline FIX-09 test compilation and the previously documented catalog product-detail 500 prevent a full-suite/release-ready claim. Login/register/refresh/media and IDEM-FUTURE-01–07 remain deferred.


### Media và storage

- [ ] **MEDIA-02 — Vừa · lifecycle chưa đầy đủ:** [ImageUploadServiceImpl](src/main/java/com/example/demo/media/service/impl/ImageUploadServiceImpl.java) chỉ expire khi complete; abandoned upload chưa có scheduled cleanup. Presigned PUT còn hạn có thể tạo lại staging sau delete. Cần policy lifecycle S3/retention và kiểm thử cleanup, không coi TTL trong DB đã dọn object.
- [ ] **MEDIA-03 — Vừa · consistency ngoài DB:** copy final trước DB commit; rollback DB không rollback S3, delete staging after-commit chỉ best effort. Cần chốt reconciliation/orphan recovery và failure/retry semantics có giới hạn; không hứa transaction SQL bao trùm S3.
- [ ] **MEDIA-04 — Vừa · tài nguyên/timeout:** complete giữ lock/transaction trong HEAD/GET/decode/copy; decode toàn ảnh có thể giữ heap/temp disk/connection lâu. Cần đo và đặt timeout/concurrency phù hợp; không tự thêm size limit/resize trái scope đã chốt.
- [ ] **MEDIA-05 — Cao nếu ảnh cần private · cần quyết định:** [ImageReferenceServiceImpl.getImageDownload](src/main/java/com/example/demo/media/service/impl/ImageReferenceServiceImpl.java) cho mọi user authenticated lấy URL ảnh COMPLETED, kể cả chưa attach. Chốt read-all hay owner/published-resource visibility và contract 403/404 trước sửa. Chưa kết luận IDOR nếu chưa có policy private.
- [ ] **MEDIA-06 — Vừa · logging:** cleanup catch gọi `log.warn(..., key, exception)` trong ImageUploadServiceImpl, đưa object identity và stack trace vào log. [RateLimitService](src/main/java/com/example/demo/ratelimit/service/RateLimitService.java) cũng log throwable khi store lỗi. Cần chốt quy định về dữ liệu/stack trace trong log, dùng thông tin chẩn đoán được phép và kiểm tra không lộ token/credentials; không đánh đồng log nội bộ với response leak đã tái hiện.


### Rate limiting trong ứng dụng

- [ ] **RATE-05 — Vừa · giới hạn vận hành:** [CaffeineRateLimitStore](src/main/java/com/example/demo/ratelimit/store/CaffeineRateLimitStore.java) dùng maximumWeight, không phải maximumSize/Bucket4j/ProxyManager. State process-local: restart/eviction có thể tạo lại quota, nhiều instance có quota riêng. Hoàn tất khi chốt capacity/eviction/topology, theo dõi và kiểm chứng; Redis/shared store chỉ là lựa chọn khi cần guarantee dùng chung.
- [ ] **RATE-06 — Vừa · scope Google khác mô tả cũ:** [rate-limits.yml](src/main/resources/rate-limits.yml) chỉ include `/api/**`, không có rule Google; `/oauth2/authorization/google` và `/login/oauth2/code/google` không nằm trong rate-limit application scope hiện tại. Cần chốt quota cho start/callback hoặc lớp bảo vệ ở proxy, tránh callback hợp lệ bị chặn tùy tiện; không khẳng định limiter đã bao phủ Google như audit cũ.
- [ ] **RATE-07 — Thấp · policy endpoint mới:** hai API session mới hưởng general API/IP/user limits, chưa có endpoint policy riêng. Logout-others khóa mọi session của user; cân nhắc quota riêng dựa trên chi phí/số phiên, không mặc định coi thiếu policy riêng là lỗ hổng.


### Persistence, layering và cấu hình ứng dụng

- [ ] **DESIGN-01 — Vừa · business phụ thuộc DTO:** [CartVoucherValidator](src/main/java/com/example/demo/cart/validator/CartVoucherValidator.java) vẫn đọc converter response.available để quyết định eligibility; cart quote totals còn được dùng trong validation. Đưa rule về một implementation domain dùng chung khi sửa, giữ VoucherDiscountCalculator và phân biệt quote với checkout snapshot.
- [ ] **DESIGN-02 — Thấp · validation ownership:** Logic membership đã chuyển ensure present/absent ngày 2026-11-22; các duplicate guard cũ đã bỏ khỏi [WishlistServiceImpl](src/main/java/com/example/demo/engagement/service/impl/WishlistServiceImpl.java), [UserShopFollowServiceImpl](src/main/java/com/example/demo/engagement/service/impl/UserShopFollowServiceImpl.java); social link guards nằm trong SocialAccountServiceImpl. Chuyển business rules về validator trong phạm vi cần sửa, không chuyển mọi technical guard/framework failure thành business exception.
- [ ] **DESIGN-03 — Đã có 409 chung, còn phân loại:** [GlobalExceptionHandler](src/main/java/com/example/demo/common/exception/GlobalExceptionHandler.java) đã map DataIntegrityViolationException/OptimisticLockingFailureException thành 409 `Data conflict`; nhận định cũ “chỉ xử lý custom” không còn đúng. Cần xem broad mapping có che lỗi NOT NULL/CHECK infrastructure không, chọn translate constraint cụ thể nếu cần; không map mọi lỗi SQL thành conflict nghiệp vụ chi tiết hoặc lộ constraint/SQL.
- [ ] **DESIGN-04 — Đã có V7, còn validate dữ liệu cũ:** [V7](src/main/resources/db/migration/V7__complete_integrity_constraints.sql) thêm CHECK lineTotal, order totals, SUCCESS/paidAt và upload state/keys bằng `NOT VALID`. Insert/update mới được check; chưa chứng minh toàn bộ rows cũ hợp lệ. Chỉ đóng việc sau khi audit legacy data và VALIDATE CONSTRAINT bằng rollout được cho phép; không sửa migration cũ hoặc tự chạy DB thật.
- [ ] **DESIGN-05 — Vừa · performance cần đo:** batch statistics đã có; vẫn cần SQL count/EXPLAIN cho page hydration, inverse OneToOne LAZY và load toàn bộ images/variants khi card chỉ dùng một phần. V6 đã có indexes refresh nên không ghi “không có index nào ngoài PK/UNIQUE”. Thêm fetch/projection/index theo measured query, không khẳng định N+1 chỉ từ annotation.
- [ ] **DESIGN-07 — Thấp · abstraction tùy nhu cầu:** S3StorageService vẫn trả SDK types, media dùng S3Properties/S3Exception. Khi thêm provider mới mới cần storage contract/error trung lập; LocalStack và AWS S3 dùng chung implementation là hợp lý.
- [ ] **DESIGN-08 — Thấp · thời gian nhất quán:** [VoucherUtils](src/main/java/com/example/demo/promotion/util/VoucherUtils.java) đọc Instant.now nhiều lần khi availability/remainingSeconds; ShopConverter tự tính joinedDays. Cân nhắc now/Clock tại boundary và expiry tests, không bắt buộc abstraction toàn project. DateOfBirth LocalDateTime vẫn là contract cần chốt nếu đổi sang date-only.
- [ ] **DESIGN-09 — Vừa · converter mutate entity:** [UserConverter](src/main/java/com/example/demo/user/converter/UserConverter.java), [AddressConverter](src/main/java/com/example/demo/user/converter/AddressConverter.java), [CartItemConverter](src/main/java/com/example/demo/cart/converter/CartItemConverter.java), [ReviewConverter](src/main/java/com/example/demo/engagement/converter/ReviewConverter.java) còn tạo/mutate entity. Cần thống nhất quy ước converter xây response, rồi tách mutation/default/business sang layer phù hợp trong phạm vi được duyệt; giữ contract và không tạo delegation không cần thiết.
- [ ] **DESIGN-10 — Vừa · giới hạn chống stale update ở API:** [V8](src/main/resources/db/migration/V8__optimistic_versions_for_users_and_reviews.sql), User/Review @Version và ReviewRepository OPTIMISTIC đã bảo vệ overlapping transaction; 409 handler đã có. API chưa có ETag/version nên chưa chặn stale form qua các request độc lập. Cần chốt có yêu cầu bảo vệ kiểu này hay không trước khi đổi contract; phần kiểm chứng SQL/versioning được tách ở TEST-01. [Chi tiết](docs/optimistic-locking.md).
- [ ] **DESIGN-11 — Thấp · convention và isolation rationale:** login vẫn dùng REPEATABLE_READ chưa có giải thích invariant; một số application failures vẫn tạo base BusinessConflict/BusinessValidation; code mới có `var` và FQCN trong ordinary declarations khác convention. Ưu tiên logic/build trước, không tự đổi isolation/locking hoặc đẻ exception chỉ để đổi tên.
- [ ] **DESIGN-12 — Vừa · field/API decisions còn mở:** identity normalization/case sensitivity; null variant option uniqueness/weight unit; unavailable price=0; wishlist inactive/follow active/count filtering; unknown JSON/coercion/duplicate scalar query; status 200/201 và semantics PUT. Ghi lại quyết định nghiệp vụ cho từng trường hợp trước khi sửa. Không đồng nhất mọi endpoint bằng một policy null/pagination/visibility suy đoán.
- [ ] **OPS-01 — Vừa · pool env chưa bind:** [compose.prod.yml](compose.prod.yml) truyền DB_POOL_MAX_SIZE/DB_POOL_MIN_IDLE nhưng chưa có Hikari binding tương ứng trong properties/config. Bind hoặc bỏ biến không dùng; Hikari pool đã có qua Spring Boot, không cần tự viết pool. Định nghĩa timeout/capacity dựa trên connection budget và số instance.
- [ ] **OPS-02 — Vừa · fail-fast config:** [S3Properties](src/main/java/com/example/demo/storage/config/S3Properties.java) chưa validate bucket/region/presign duration/key pair. JWT secret có minimum byte và RefreshTokenProperties có duration guards nhưng access TTL chưa có positive guard; prod CORS có thể nhận wildcard từ environment. Chốt validation theo môi trường, giữ IAM default chain prod và LocalStack dev; không ghi secret vào log/source.
- [ ] **OPS-08 — Vừa · external retries/recovery:** **Deferred — không thuộc scope idempotency key hiện tại:** retry/outbox/Saga chưa có workflow hoàn chỉnh cho storage/payment/email/SMS. Chỉ áp dụng sau khi có side effect/idempotency/ownership cụ thể; không retry mù quanh transaction hoặc lỗi business. Verify email/phone, forgot password và notification cần scope riêng, chưa được coi đã có từ DTO/page placeholder. Idempotency-specific owners: IDEM-FUTURE-02 (external effects) and IDEM-FUTURE-06 (retry/recovery); this item is a broader operational cross-reference, not duplicate implementation scope.


### Ưu tiên xử lý source main

1. **FLOW-04:** phần quantity đổi variant đã chốt/reset về 1 ở FIX-08; chỉ còn chốt cross-product/selection và review update semantics.
2. **FIX-03, FIX-04, MEDIA-05:** verified email, thống nhất profile null semantics và visibility ảnh; chốt policy trước thay đổi phụ thuộc.
3. **RATE-06, MEDIA-02/03/06:** phạm vi rate limit Google, lifecycle/recovery và logging storage. API tra cứu phiên đã hoàn tất ở AUTH-03.
4. **FLOW-01/05/07/09/10:** lifecycle reservation, payment simulation, amount bounds và idempotency trước khi dùng thanh toán thật.
5. **DESIGN và cấu hình ứng dụng:** xử lý theo invariant/counterexample hoặc số liệu đo được; không thêm pattern/cache/lock đại trà.

## 2. Test backend và phần kiểm chứng còn thiếu

Các mục dưới đây thuộc test source, test infrastructure hoặc coverage; không liệt kê như lỗi source main. Test thất bại cần đối chiếu policy mới trước khi kết luận lỗi main; FIX-08 đã được cập nhật theo quyết định reset quantity về 1. Việc sửa test không thay thế sửa logic còn sai.

- [ ] **FIX-09 — Cao · build/test regression · clean xác nhận:** nhóm `getUserRoles` gồm [MeControllerTest](src/test/java/com/example/demo/user/controller/MeControllerTest.java), [RoleServiceIT](src/test/java/com/example/demo/user/service/RoleServiceIT.java), [UserServiceIT](src/test/java/com/example/demo/user/service/UserServiceIT.java), [UserServiceImplTest](src/test/java/com/example/demo/user/service/UserServiceImplTest.java); nhóm `getPlatformVoucher` gồm [UserPlatformVoucherControllerTest](src/test/java/com/example/demo/promotion/controller/UserPlatformVoucherControllerTest.java), [UserPlatformVoucherServiceIT](src/test/java/com/example/demo/promotion/service/UserPlatformVoucherServiceIT.java), [UserPlatformVoucherServiceImplTest](src/test/java/com/example/demo/promotion/service/UserPlatformVoucherServiceImplTest.java). Clean build dừng vì 15 tham chiếu method đã bị bỏ. [ProductControllerTest](src/test/java/com/example/demo/catalog/controller/ProductControllerTest.java) còn kỳ vọng route variants riêng, trong khi source trả variants trong detail. Lần verify trước clean còn báo lỗi ProductServiceImplTest và RateLimitHttpTest; cần tái xác nhận sau khi compile sạch được. Hoàn tất khi reconcile API/test theo requirement rồi verify toàn suite; không xóa test có ý nghĩa chỉ để xanh build.
- [ ] **AUTH-04 — Vừa · hoàn thiện verification theo scope:** existing tests đã kiểm tra ownership, CSRF, thiếu/foreign/consumed refresh và idempotency. Bổ sung khi được mở scope: expired/revoked token/session của logout-others, rotated successor, rollback và race refresh/logout/cleanup. Lock theo UUID đã có; không tuyên bố đã chứng minh concurrency. Session tạo sau snapshot query có thể nằm ngoài lần logout-others đó.
- [ ] **RATE-03 — Đã có test, còn verification gap:** không còn đúng nhận định “chưa implement test limiter”. Hiện có [RateLimitStoreTest](src/test/java/com/example/demo/ratelimit/RateLimitStoreTest.java), [RateLimitResolverTest](src/test/java/com/example/demo/ratelimit/RateLimitResolverTest.java), [RateLimitHttpTest](src/test/java/com/example/demo/ratelimit/RateLimitHttpTest.java), [InitialRateLimitConfigTest](src/test/java/com/example/demo/ratelimit/InitialRateLimitConfigTest.java). Lần verify báo error ở kiểm tra filter order; cần sửa theo clean evidence và chạy lại trước khi đánh dấu hoàn tất. Không thêm concurrency test trong lượt này.
- [ ] **MEDIA-01 — Cao · thiếu kiểm thử trực tiếp:** chưa có package test media/storage. Mock ImageReferenceService trong test profile/review không kiểm chứng pipeline. Cần ca owner, metadata/content/ETag, PENDING–COMPLETED–EXPIRED, completion lặp, storage/DB failure và cleanup, dùng storage giả lập/disposable.
- [ ] **OPS-04 — Vừa · version alignment:** [PostgresTestConfiguration](src/test/java/com/example/demo/config/PostgresTestConfiguration.java)/dev dùng PostgreSQL 18, prod Compose dùng 17. Chốt matrix đại diện production; pass trên 18 không chứng minh 17. Không đổi version hoặc migrate DB trong lượt này.
- [ ] **TEST-01 — Kiểm chứng optimistic locking:** sau khi test-compile thông, chạy PostgreSQL disposable để xác nhận stale snapshots và image-only collection version; không coi sequential test là concurrency proof. Phần giới hạn contract main nằm ở DESIGN-10.

### Kết quả kiểm chứng đã ghi nhận ngày 2026-11-21

| Kiểm tra | Kết quả và giới hạn |
|---|---|
| Đối chiếu source | Rà lại toàn bộ nhóm ID cũ; cập nhật đường dẫn sau refactor; kiểm tra auth/session, rate limit, media/storage, cart/checkout/payment, profile/address, migrations V1–V8, exception handling, cấu hình và workflow. Không tuyên bố đã hoàn thành lại full audit từng field/assertion. |
| `mvnw.cmd -q verify` | 1.138 lượt unit/slice: 1.098 qua, 5 failures, 35 errors, 0 skipped. Dừng ở Surefire, chưa chạy IT trong lệnh này. Có dấu hiệu class cũ trong `target`/test tham chiếu method đã xóa; không coi mọi error là một lỗi nghiệp vụ độc lập. Kết quả clean build bên dưới là bằng chứng quyết định cho source hiện tại. |
| `mvnw.cmd -q clean verify` | **FAIL ở test-compile**: 15 tham chiếu method không tồn tại trong 7 file test, thuộc `getUserRoles` và `getPlatformVoucher` đã bị bỏ. Main compile qua; chưa chạy test/IT của clean build. Xác nhận FIX-09 là lệch source/test thật, không chỉ do cache. Log: [todo-review-clean-verify.log](todo-review-clean-verify.log). Log `target/todo-review-verify.log` của lần chạy trước đã bị clean xóa; số liệu lần trước chỉ là bằng chứng chẩn đoán đã quan sát, không thay kết quả clean. |
| Auth/session vừa triển khai trước lượt này | 31 unit/controller + 16 PostgreSQL API IT qua trong lệnh focused verify; đây là kết quả của lượt thêm session logout, không phải kết quả toàn bộ suite hiện tại. Log cũ trong `target` có thể bị clean xóa. |
| Giới hạn | Không thêm/sửa test, không chạy load/performance hoặc concurrency DB/session. Lệnh verify có chạy test concurrency Caffeine có sẵn trong RateLimitStoreTest; không suy ra nó chứng minh concurrency SQL/refresh. Không gọi S3/gateway/Google thật hoặc AWS/SSH. Clean lifecycle dừng trước IT nên không xác nhận migration/SQL/lock từ lần chạy đó. |


## 3. Frontend và tích hợp client

- [ ] **AUTH-05 — Vừa · client integration:** login/register JS ở Frontend hiện còn placeholder; chưa có CSRF bootstrap, refresh-and-retry có phối hợp giữa requests/tabs hay UI quản lý phiên. Cần xử lý mất response/retry để không tái dùng token đã consume; logout targeted hiện không clear browser cookies, logout thường mới clear. Đây là dependency FE, không sửa FE trong lượt backend audit.


## 4. CI/CD, triển khai, vận hành và tài liệu

Đây là việc ngoài source main hoặc phụ thuộc topology/môi trường triển khai; không gộp vào danh sách lỗi main. OPS-01/02 và phần retry workflow của OPS-08 nằm ở phần 1 vì cần thay đổi binding/logic ứng dụng.

- [ ] **AUTH-06 — Thấp · scope tùy nhu cầu:** OAuth2 HTTP session chỉ tạm thời, bị invalidate khi success/failure; không có shared servlet-session store. Khi scale nhiều instance cần chốt OAuth state routing/shared store và dùng cùng key/config; không tự chuyển refresh sessions khỏi PostgreSQL. Explicit link/unlink local–Google chưa có, cần đặc tả riêng nếu muốn triển khai.
- [ ] **OPS-03 — Vừa · deployment provenance:** [docker.yml](.github/workflows/docker.yml) build source head_sha nhưng chỉ push latest; [deploy.yml](.github/workflows/deploy.yml) checkout Compose không pin SHA, pull latest. Deploy đã serialized nhưng build có thể ghi đè tag. Cần image SHA/digest + Compose cùng revision, readiness và rollback được kiểm chứng; không coi compose up thành công là app ready.
- [ ] **OPS-05 — Đã cập nhật mục này, còn hygiene toàn dự án:** sửa trạng thái/link/nhận định cũ trong section hiện tại; checklist tổng phía trên, docs optimistic-locking và số liệu test cũ vẫn cần reconcile riêng. TODO/docs đang gitignored; chốt cách lưu/chia sẻ authority nếu contributor/CI cần dùng, không tự force-add hoặc đổi gitignore.
- [ ] **OPS-06 — Vừa · migration rollout:** dev Compose chủ ý tắt Flyway, Hibernate validate; V6–V9 có trong source không đồng nghĩa DB crawler/dev/prod đã có schema tương ứng. Cần kiểm tra version/checksum/schema, backup và kế hoạch rollout được phép trước chạy source mới. `NOT VALID` ở V7/V9 không miễn việc audit/validate dữ liệu cũ; V9 áp dụng cả phone địa chỉ và snapshot order, không tự sửa dữ liệu lịch sử.
- [ ] **OPS-07 — Vừa · health/observability:** Compose có pg_isready cho PostgreSQL và health LocalStack dev; backend chưa có healthcheck/readiness riêng trong Compose, chưa thấy actuator dependency. Cần readiness/liveness thích hợp, metrics latency/error/pool/locks/slow query và cảnh báo; không expose secret/DB detail. Phần logging trong source main được theo dõi riêng ở MEDIA-06. Chưa kiểm chứng runtime AWS/Nginx từ file local.
- [ ] **OPS-09 — Vừa · CORS/proxy/security deployment:** đã có CorsConfig, secure prod cookies, CSRF và Nginx/SSL config; không tiếp tục ghi toàn bộ “chưa cấu hình”. Cần kiểm chứng allowed origins/preflight, cookie topology, trusted forwarded IP, HTTPS/security headers và cert renewal trên môi trường triển khai. Không dùng wildcard prod hoặc tắt CSRF để chữa integration; Redis không phải điều kiện để các cơ chế này hoạt động.


## 5. Chính sách đã chốt và phần đã có — không tính là lỗi main đang mở

- [ ] **FIX-02 — Access JWT revocation: hoãn theo quyết định đã chốt:** logout/reuse/targeted logout chỉ revoke refresh session; access JWT còn hiệu lực tới expiry, với live account/authority checks. Đổi mật khẩu giữ refresh sessions. Không đánh dấu thiếu blacklist/Redis là lỗi trái requirement hiện tại; nếu muốn đổi chính sách cần yêu cầu riêng. Bằng chứng: [RefreshTokenServiceImpl](src/main/java/com/example/demo/auth/service/impl/RefreshTokenServiceImpl.java), [CustomJwtAuthenticationConverter](src/main/java/com/example/demo/auth/security/CustomJwtAuthenticationConverter.java), [auth docs](docs/refresh-tokens.md).

Quyết định auth mới giữ access JWT tới expiry và giữ refresh sessions sau đổi mật khẩu thay thế yêu cầu invalidation cũ. Không biến thiếu blacklist/Redis thành bug trái requirement hiện tại. Riêng profile còn xung đột provenance, được theo dõi FIX-04.

### Phần đã triển khai hoặc nhận định cũ đã được thay thế

- [x] **FIX-06-DB — Đã thêm migration V9 ngày 2026-11-21:** [V9__recipient_phone_format_constraints.sql](src/main/resources/db/migration/V9__recipient_phone_format_constraints.sql) thêm CHECK đúng 10 ASCII digits bắt đầu bằng 0 cho `addresses.recipient_phone` và `orders.recipient_phone_snapshot`, bao gồm từ chối newline. Dùng `NOT VALID` để giữ nguyên dữ liệu cũ nhưng kiểm tra insert/update mới; không sửa V1/V7, không tự sửa/migrate DB dev/prod. Phần audit dữ liệu lịch sử và VALIDATE CONSTRAINT vẫn ở OPS-06; câu SQL review/rollout trong [validation-constraints.md](docs/validation-constraints.md).
- [x] **AUTH-03 — Đã thêm API liệt kê session ngày 2026-11-21:** `GET /api/auth/sessions` yêu cầu access JWT và refresh cookie chưa dùng còn hạn cùng user; trả PageResponse gồm `id`, `createdAt`, `expiresAt`, `current`. Chỉ liệt kê phiên chưa revoke/chưa hết hạn; mặc định size 20, tối đa 100, sort createdAt DESC + ID tie-breaker, whitelist id/createdAt/expiresAt. Không trả raw token/hash, không lưu device/IP/user-agent, response no-store; dùng UUID nhận được cho targeted logout. Credential không hợp lệ trả 401. Xem [AuthenticationController](src/main/java/com/example/demo/auth/controller/AuthenticationController.java), [RefreshTokenServiceImpl](src/main/java/com/example/demo/auth/service/impl/RefreshTokenServiceImpl.java), [auth docs](docs/refresh-tokens.md).
- [x] **FIX-08 — Đã đồng bộ chính sách đổi variant ngày 2026-11-21:** người dùng xác nhận đổi variant phải reset quantity về `1`, không cộng quantity đích với request. [CartItemServiceImpl.updateCartItem](src/main/java/com/example/demo/cart/service/impl/CartItemServiceImpl.java) dùng getter chỉ nhận product/shop ACTIVE và validate stock cho 1 đơn vị trước mọi mutation. Áp dụng cả target chưa có và đã có trong cart; nhánh đã có giữ selection target và xóa source sau validation. Variant không đổi tiếp tục dùng request quantity. Bị từ chối thì giữ item/quantity cũ. Các test kỳ vọng merge tổng 6 đã được thay bằng policy reset; nhận định cũ “reset 1 là regression” được rút lại. Cross-product/selection và review semantics ngoài quyết định này vẫn ở FLOW-04.

- [x] **FIX-01 — Đã thay thế cách wiring test cũ:** [SecurityConfig](src/main/java/com/example/demo/auth/config/SecurityConfig.java) nhận `ObjectProvider<RateLimitConfig.Filters>` nên MVC slice không còn cần bean `RateLimiter` kiểu cũ. Không tiếp tục báo lỗi thiếu bean lịch sử. Lỗi filter-chain test hiện tại được theo dõi ở FIX-09.
- [x] **FIX-05 — Đã có logic default address:** [AddressServiceImpl](src/main/java/com/example/demo/user/service/impl/AddressServiceImpl.java) đặt địa chỉ đầu tiên làm default, không cho unset trực tiếp, xóa default chọn ID lớn nhất còn lại; address book rỗng được phép. Khóa User vẫn giữ. Không suy ra dữ liệu lịch sử đã được sửa hoặc concurrency đã được test.
- [x] **FIX-06 — DTO/entity recipientPhone đã có:** [AddressRequest](src/main/java/com/example/demo/user/dto/request/AddressRequest.java), [Address](src/main/java/com/example/demo/user/entity/Address.java) dùng `0[0-9]{9}`. Phần DB còn ở FIX-06-DB.
- [x] **FIX-07 — Quantity response đã dùng Long:** [CartResponse](src/main/java/com/example/demo/cart/dto/response/CartResponse.java), [CartConverter](src/main/java/com/example/demo/cart/converter/CartConverter.java) dùng `Long`/`mapToLong`; không còn cộng tổng bằng Integer.
- [x] **AUTH-01 — Đã có token lifecycle PostgreSQL:** refresh random 32 byte, SHA-256 hash, rotation, usedAt/reuse detection, revoke family, TTL 7 ngày bị chặn bởi session 30 ngày, cleanup retention; [V6](src/main/resources/db/migration/V6__refresh_sessions_and_tokens.sql), [RefreshTokenServiceImpl](src/main/java/com/example/demo/auth/service/impl/RefreshTokenServiceImpl.java). Cookie HttpOnly, Secure prod, SameSite và CSRF đã cấu hình. Không dùng Redis cho refresh/session.
- [x] **AUTH-02 — Đã thêm hai API revoke session:** [AuthenticationController](src/main/java/com/example/demo/auth/controller/AuthenticationController.java), [AuthServiceImpl](src/main/java/com/example/demo/auth/service/impl/AuthServiceImpl.java): `POST /api/auth/logout-others` giữ session từ refresh cookie hợp lệ; `DELETE /api/auth/sessions/{sessionId}` chỉ revoke session của user hiện tại. JWT+CSRF bắt buộc, success 204, target thiếu/khác owner 404; xử lý lặp target đã revoke được phép. Có 7 API integration test mới trong [RefreshTokenControllerIT](src/test/java/com/example/demo/auth/controller/RefreshTokenControllerIT.java); focused run 16 IT qua.
- [x] **RATE-01 — Đã có pre/post-auth filters:** [SecurityConfig](src/main/java/com/example/demo/auth/config/SecurityConfig.java) đặt pre-auth sau CORS/trước CSRF, post-auth sau bearer authentication. [RateLimitPolicyResolver](src/main/java/com/example/demo/ratelimit/resolver/RateLimitPolicyResolver.java) dùng `PathPattern` và path trong application; không còn mô tả UrlPathHelper cũ. Giới hạn route OAuth ở RATE-06.
- [x] **RATE-02 — Đã có error writer:** [RateLimitResponseWriter](src/main/java/com/example/demo/ratelimit/filter/RateLimitResponseWriter.java) trả ApiError 429 + Retry-After làm tròn lên/no-store; store lỗi trả 503. [CorsConfig](src/main/java/com/example/demo/auth/config/CorsConfig.java) expose Retry-After.
- [x] **RATE-04 — Business tests tách quota bằng config:** [application-test.properties](src/test/resources/application-test.properties) đặt `app.rate-limit.enabled=false`; MVC slice không nạp limiter filters nếu thiếu provider. Không còn `@MockitoBean RateLimiter` kiểu cũ; không ghi sai business tests đang kiểm tra limiter thật. Security/CSRF vẫn được giữ; rate-limit HTTP suite có wiring riêng.
- [x] **DESIGN-06 — Method statistics thừa đã dọn:** không còn getProductRating/getProductReviewCount/getShopReviewCount như audit cũ. Không mở lại chỉ vì docs lịch sử còn tên; giữ method có caller thực tế.


### Giới hạn của bản cập nhật

- Hoàn thành cập nhật TODO không đồng nghĩa các lỗi đã sửa hoặc backend đã sẵn sàng production.
- Full-suite pass lịch sử không đại diện working tree hiện tại; kết quả test và giới hạn đã tách ở phần 2.
- Refresh sessions ở PostgreSQL, rate-limit state ở Caffeine và OAuth servlet session tạm thời là ba cơ chế riêng; Redis không phải requirement mặc định.


## Kết quả triển khai FIX-06-DB, AUTH-03 và FIX-08 — 2026-11-21

- Ba mục đã chuyển sang phần đã triển khai; backlog source main không còn mô tả reset quantity 1 là lỗi.
- Kiểm thử tập trung **BUILD SUCCESS: 67 unit + 64 PostgreSQL integration/API, 0 failures/errors/skipped**. Unit: CartItemServiceImplTest (16), ProductVariantServiceImplTest (17), InventoryValidatorTest (21), RefreshTokenServiceImplTest (13). IT: RefreshTokenControllerIT (18), CartControllerIT (25), IntegrityConstraintRepositoryIT (21). Xác minh session ownership/current/pagination/visibility, reset quantity/stock/eligibility và CHECK phone bằng SQL trực tiếp. Log: [feature-implementation-verify.log](feature-implementation-verify.log).
- Build toàn suite vẫn có blocker FIX-09 ở các test cũ. Lệnh focused: `mvnw.cmd -q -f .feature-verification-pom.xml -Dtest=CartItemServiceImplTest,ProductVariantServiceImplTest,InventoryValidatorTest,RefreshTokenServiceImplTest -Dit.test=RefreshTokenControllerIT,CartControllerIT,IntegrityConstraintRepositoryIT verify`. POM tạm sao từ pom.xml, chỉ loại 7 test lỗi compile đã biết và dùng output `target/feature-verification`; đã xóa POM tạm sau khi chạy. Không sửa pom.xml chính hoặc xóa test; không coi focused verification là full-suite pass.
- Migration mới chỉ được thử trên PostgreSQL Testcontainers disposable; chưa áp dụng lên DB local/dev/prod. Audit/validate dữ liệu lịch sử tiếp tục là công việc rollout riêng OPS-06.


## Cập nhật semantics idempotent — 2026-11-22

- [x] Add cart item giữ route POST nhưng `quantity` là **tổng số lượng mong muốn**, không cộng thêm. Upsert theo user/variant dưới Cart lock; giữ selection và addedAt của item hiện có, validate stock trước mutation. Retry cùng request không tăng quantity. Client phải gửi tổng quantity mới nếu muốn tăng số lượng.
- [x] Add wishlist/follow trở thành ensure present: trả resource hiện có, không đổi addedAt/followedAt. Remove/unfollow trở thành ensure absent: membership đã mất vẫn thành công 204, không xóa membership của user khác. User không tồn tại vẫn bị từ chối.
- [x] Serialize các mutation wishlist/follow bằng User pessimistic lock trước lookup/create/delete; giữ unique constraints. Không coi test tuần tự là chứng minh concurrency.
- [x] Apply platform discount tính payable từ merchandiseTotal - shopDiscountTotal + shippingFee - platformDiscount thay vì trừ tiếp trên payable hiện tại; đồng bộ pending payment. Lặp cùng discount không giảm tiền thêm.
- Selection đã đặt boolean nên giữ nguyên. Revoke giữ nguyên theo yêu cầu. Không thay đổi reserve/reduce stock, voucher consumption, auth hoặc thêm idempotency key trong lượt này.
- Kiểm thử tập trung: **46 unit/controller + 71 PostgreSQL integration/API qua, 0 failures/errors/skipped**. Log: [idempotent-update-verify.log](idempotent-update-verify.log), [idempotent-update-unit-final.log](idempotent-update-unit-final.log). Build toàn suite còn blocker test cũ; POM verification tạm chỉ loại 7 file compile lỗi đã biết và đã được xóa sau khi chạy, không thay pom.xml chính. Không chạy concurrency test hoặc truy cập DB dev/prod.


## Payment, nhận hàng và phạm vi idempotency — 2026-11-22

- [x] Checkout tiếp tục reserve inventory. Payment SUCCESS không giảm on-hand, không giảm reserved và không reserve thêm lần nữa; chỉ cập nhật payment, giữ nguyên order status.
- [x] Người mua xác nhận qua `POST /api/me/orders/{orderId}/confirm-receipt`, yêu cầu đăng nhập, ORDER_MANAGE, CSRF và ownership. Chấp nhận order SHIPPED/DELIVERED có payment SUCCESS; chuyển COMPLETED và giảm cả on-hand/reserved đúng quantity snapshot trong một transaction.
- [x] Khóa Order trước kiểm tra trạng thái; khóa inventory theo thứ tự variant ID. Request xác nhận lặp khi đã COMPLETED trả 204, không giảm kho thêm. Không đủ reservation thì rollback, giữ nguyên order status. Reservation cũ vẫn được fulfill nếu product/shop ngừng bán; không dùng active-only getter cho stock reduction.
- [ ] Luồng admin/carrier chuyển order từ PENDING sang SHIPPED/DELIVERED chưa implement; API confirm-receipt không tự đánh dấu shipped hoặc bỏ qua điều kiện giao hàng. Các thay đổi lịch sử đã từng giảm stock khi payment không được tự động sửa/migrate.
- Idempotency key đã triển khai cho sáu operation được duyệt để xử lý **request lặp**; chưa implement automatic retry, backoff, worker retry hoặc retry external service. Retry là scope tương lai và phải được quyết định riêng. Xử lý no-op trên receipt đã COMPLETED không phải cơ chế tự động retry.
- Kiểm thử cuối **60 unit/controller + 27 PostgreSQL integration/API/E2E qua, 0 failures/errors/skipped**, gồm 9 ca receipt: SHIPPED/DELIVERED, xác nhận lặp, chưa shipped, chưa paid, ownership/permission/auth/CSRF, thiếu reservation rollback và product inactive. Log: [receipt-verification-final.log](receipt-verification-final.log). Một E2E multi-shop bị chặn trước checkout bởi API product 500, không nằm trong 27 ca pass; ghi nhận tại [receipt-verification.log](receipt-verification.log), chưa sửa lỗi catalog ngoài scope. Dùng PostgreSQL disposable và POM tạm loại 7 test compile lỗi đã biết; đã xóa POM tạm, không sửa pom.xml chính/DB dev/prod. Không chạy concurrency test.
