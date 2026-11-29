# Báo cáo diff triển khai Idempotency Key

Đối chiếu bản lưu **ngay trước triển khai P0–P7** với nội dung file hiện tại: **82 file**, gồm **36 file mới**, **46 file sửa**, **+2783 / −291 dòng**. Không có file nguồn bị xóa.

Baseline: `target/idempotency-verification/pre-implementation.zip`. Không dùng HEAD làm baseline vì workspace đã có thay đổi từ trước. Báo cáo này bao gồm toàn bộ 82 file thuộc đợt triển khai, không gán các thay đổi cũ cho tính năng mới. File review sinh ra trong yêu cầu này không nằm trong 82 file.

- [Bản HTML có tìm kiếm, lọc nhóm, mở/đóng diff](idempotency-diff/review.html)
- [Unified patch đầy đủ](idempotency-diff/implementation.patch)
- [Manifest từng file và SHA-256](idempotency-diff/manifest.json)
- [Báo cáo triển khai/kiểm thử](idempotency-implementation-report.md)
- [Hướng dẫn API và chuyển client](idempotency.md)

`+` là dòng thêm, `-` là dòng bỏ, dòng không dấu là ngữ cảnh. File mới được trình bày toàn bộ như phần thêm từ `/dev/null`. Diff chuẩn hóa CRLF/LF để tập trung vào nội dung; manifest vẫn băm byte gốc của từng file. Đây là tài liệu review, không phải hướng dẫn tự áp patch lên workspace hiện tại.

## Luồng triển khai nên đọc trước

1. **IdempotencyExecutor → repository → V10:** claim bằng unique constraint; loser chờ transaction winner, rồi đọc bằng SELECT riêng. Claim, business writes và snapshot cùng transaction READ COMMITTED.
2. **CanonicalRequestEncoder → FingerprintService → Properties:** input ổn định có version, HMAC/key lịch sử, không lưu request password thô.
3. **SnapshotSerializer → HttpResponseSnapshot:** serialize trước commit, chỉ lưu 2xx; replay đúng status/bytes/header sau commit.
4. **CartItemServiceImpl → CartServiceImpl → CartController:** quantity PUT không key; variant POST có key, reset/merge/no-op và resultingItemId đúng.
5. **Các application adapter và controller:** chỉ sáu operation được bảo vệ; kiểm tra quyền hiện tại trước execution/replay, không chạy lại domain service khi replay.
6. **Tests/config/client/docs:** bằng chứng và các phần cần đổi khi rollout.

## Các thay đổi API cần chú ý

| Trước | Sau |
| --- | --- |
| PUT /api/me/cart/items/{itemId} nhận quantity/variant chung | Bỏ route hỗn hợp, không có alias |
| Quantity qua route hỗn hợp | PUT /api/me/cart/items/{itemId}/quantity, chỉ quantity, không cần key |
| Variant qua route hỗn hợp | POST /api/me/cart/items/{itemId}/change-variant, targetProductVariantId, bắt buộc key |
| Response cart khi đổi variant | Wrapper sourceItemId/resultingItemId/merged/cart |
| Sáu command chưa có generic replay | Key bắt buộc; cùng fingerprint đã commit replay, khác fingerprint 409; key sai/thiếu/trùng 400 |

Sáu route có key: checkout, pay simulation, create address, create review, change password, change variant. Login/register/refresh/media vẫn hoãn. Không thêm TTL/cleanup, timeout chờ, failure cache, retry tự động hoặc external-side-effect engine.

## Trạng thái kiểm chứng

- PostgreSQL 17 và 18: mỗi bản **15 unit + 53 integration/API/flow pass**, không failure/error/skip.
- Broad regression: **129 unit pass; 138/139 integration pass**; một lỗi catalog product-detail 500 có từ trước.
- Full Maven verify còn **15 lỗi compile test baseline**; P7 chưa hoàn tất và chưa sẵn sàng release.
- `pom.xml` và V1–V9 không đổi so với baseline. Không deploy, không chạy migration lên DB thật.
- Một số docs/Postman/Compose dev/TODO nằm trong ignore rules có sẵn: file đã được chỉnh trên đĩa, không force-add hoặc đổi .gitignore.

## Mục lục từng file

| # | Nhóm | File | Loại | + / − | Nội dung |
| --- | --- | --- | --- | --- | --- |
| 01 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/application/CurrentAuthorization.java](#file-01) | Mới | +32 / −0 | Đọc trực tiếp account status và role/permission từ DB trong transaction sau khi claim chờ xong; tránh chỉ dùng authority snapshot trước lúc chờ. |
| 02 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/application/IdempotencyExecutor.java](#file-02) | Mới | +73 / −0 | TransactionTemplate READ_COMMITTED sở hữu transaction ngoài cùng. Claim → authorize → callback/serialize/complete/flush → commit; conflict đọc winner riêng và so HMAC constant-time; không retry. |
| 03 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/application/IdempotencyKeyValidator.java](#file-03) | Mới | +16 / −0 | Bắt buộc đúng một giá trị key với alphabet/độ dài đã duyệt; không trim, không chấp nhận duplicate/comma-combined; dùng lỗi validation 400 hiện có. |
| 04 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/application/OperationInputs.java](#file-04) | Mới | +19 / −0 | Helper tạo input map theo tên rõ ràng, hỗ trợ giá trị null mà Map.of không nhận; không persist raw request. |
| 05 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/application/ProtectedOperation.java](#file-05) | Mới | +21 / −0 | Allowlist sáu stable operation ID và permission tương ứng; không suy diễn mọi POST/PUT đều cần key. |
| 06 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/config/IdempotencyConfig.java](#file-06) | Mới | +8 / −0 | Đăng ký configuration properties cho verifier keyring qua cơ chế Spring hiện có. |
| 07 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/config/IdempotencyProperties.java](#file-07) | Mới | +29 / −0 | Validate active key/keyring và Base64 tối thiểu 32 byte; không fallback JWT secret; toString và lỗi không đưa secret vào thông báo. |
| 08 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/fingerprint/CanonicalRequestEncoder.java](#file-08) | Mới | +40 / −0 | Encoder version 1 sắp thứ tự map keys, giữ thứ tự list và chuỗi chính xác, có principal/operation trong payload; từ chối version/type chưa hỗ trợ. |
| 09 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/fingerprint/FingerprintService.java](#file-09) | Mới | +43 / −0 | HMAC-SHA-256 với key ID đang active hoặc key lịch sử của record; xóa buffer byte tạm, fail closed nếu mất verifier cũ. |
| 10 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/persistence/IdempotencyRecordRepository.java](#file-10) | Mới | +80 / −0 | JDBC chỉ trong transaction: INSERT ON CONFLICT DO NOTHING RETURNING, SELECT winner ở statement riêng, UPDATE completion đúng một lần; đọc snapshot có version. |
| 11 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/response/HttpResponseSnapshot.java](#file-11) | Mới | +30 / −0 | Giữ status/body/header bất biến bằng defensive copies; chỉ nhận 2xx hoàn chỉnh và trả ResponseEntity<byte[]> không serialize JSON lần hai. |
| 12 | 1. Engine dùng chung | [src/main/java/com/example/demo/idempotency/response/SnapshotSerializer.java](#file-12) | Mới | +30 / −0 | Serialize body trước commit; allowlist Content-Type/Location/Cache-Control/Content-Language, loại credentials/dynamic headers; giữ empty body 200/204. |
| 13 | 2. Database migration | [src/main/resources/db/migration/V10__idempotency_records.sql](#file-13) | Mới | +43 / −0 | Migration cộng thêm bảng record, immediate unique scope, CHECK digest/key/response shape và deferred completion trigger ngăn claim chưa hoàn tất commit. Không sửa V1–V9. |
| 14 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/application/CartCommandApplicationService.java](#file-14) | Mới | +45 / −0 | Adapter cho checkout và variant: ánh xạ input fingerprint, kiểm tra quyền hiện tại, callback domain + serialize snapshot trong transaction. Replay variant không đòi source còn tồn tại. |
| 15 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/controller/CartController.java](#file-15) | Sửa | +47 / −11 | Bỏ mixed PUT; thêm quantity PUT không key và variant POST có key; checkout dùng adapter. Khai báo header/schema OpenAPI và trả byte snapshot cho các command có key. |
| 16 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/dto/request/CartItemRequest.java](#file-16) | Sửa | +1 / −1 | Làm rõ DTO này dành cho POST add/upsert; không thay nó thành quantity-only DTO. |
| 17 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/dto/request/ChangeCartItemVariantRequest.java](#file-17) | Mới | +20 / −0 | DTO mới chỉ nhận targetProductVariantId dương, bắt buộc; từ chối field dư để không nhận quantity/selection ngầm. |
| 18 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/dto/request/UpdateCartItemQuantityRequest.java](#file-18) | Mới | +20 / −0 | DTO mới chỉ nhận quantity dương, bắt buộc; từ chối field dư, đặc biệt không cho đổi variant qua quantity route. |
| 19 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/dto/response/ChangeCartItemVariantResponse.java](#file-19) | Mới | +4 / −0 | Response mới mang sourceItemId, resultingItemId, merged và cart để client theo đúng ID sống sót sau merge. |
| 20 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/repository/CartRepository.java](#file-20) | Sửa | +2 / −0 | Thêm existsByUserId cho guard replay kiểm tra cart thuộc principal mà không tải/kiểm tra source đã có thể bị xóa. |
| 21 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/service/CartItemService.java](#file-21) | Sửa | +3 / −1 | Thay method cập nhật hỗn hợp bằng updateQuantity và changeVariant; variant trả CartItem sống sót để xác định kết quả merge. |
| 22 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/service/CartService.java](#file-22) | Sửa | +6 / −1 | Tách contract quantity và variant ở service cấp cart; trả response riêng cho variant. |
| 23 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/service/impl/CartItemServiceImpl.java](#file-23) | Sửa | +24 / −26 | Quantity gán số lượng tuyệt đối sau validate. Variant khác reset 1, merge giữ target và xóa source; cùng variant validate stock theo quantity hiện tại rồi no-op. |
| 24 | 3. Cart API và business logic | [src/main/java/com/example/demo/cart/service/impl/CartServiceImpl.java](#file-24) | Sửa | +18 / −5 | Cả quantity và variant dùng Cart lock hiện có; variant dựng source/result/merged/cart. Giữ các business service và transaction domain hiện có. |
| 25 | 4. Adapter và controller còn lại | [src/main/java/com/example/demo/auth/application/PasswordCommandApplicationService.java](#file-25) | Mới | +32 / −0 | Adapter password đưa current/new password vào HMAC tạm thời, gọi service trong transaction do executor sở hữu và chụp response 204 rỗng; replay bỏ kiểm tra old password đã lỗi thời. |
| 26 | 4. Adapter và controller còn lại | [src/main/java/com/example/demo/auth/controller/AuthenticationController.java](#file-26) | Sửa | +22 / −7 | Chỉ route PUT password đi qua adapter trả snapshot bytes và khai báo header OpenAPI. Login/register/refresh tiếp tục đường xử lý cũ. |
| 27 | 4. Adapter và controller còn lại | [src/main/java/com/example/demo/engagement/application/ReviewCommandApplicationService.java](#file-27) | Mới | +38 / −0 | Fingerprint cả order/item ID, rating/comment và imageIds chuẩn hóa nhưng giữ thứ tự. Guard ownership riêng; replay không chạy lại điều kiện chưa-review/reviewable. |
| 28 | 4. Adapter và controller còn lại | [src/main/java/com/example/demo/engagement/controller/OrderItemReviewController.java](#file-28) | Sửa | +23 / −14 | POST tạo review đi qua adapter/snapshot và bắt buộc key. Route sửa review giữ ngoài generic engine. |
| 29 | 4. Adapter và controller còn lại | [src/main/java/com/example/demo/order/application/OrderCommandApplicationService.java](#file-29) | Mới | +32 / −0 | Adapter pay fingerprint orderId, guard quyền/ownership hiện tại rồi gọi payment simulation; replay response 200 rỗng không chạy lại pending-state validation. |
| 30 | 4. Adapter và controller còn lại | [src/main/java/com/example/demo/order/controller/OrderController.java](#file-30) | Sửa | +21 / −7 | Pay chuyển sang adapter keyed và snapshot bytes; các operation order khác giữ contract hiện có. |
| 31 | 4. Adapter và controller còn lại | [src/main/java/com/example/demo/user/application/AddressCommandApplicationService.java](#file-31) | Mới | +36 / −0 | Adapter create chuẩn hóa isDefault null/omitted thành false; lưu response 201 cùng Location gốc trong cùng transaction. |
| 32 | 4. Adapter và controller còn lại | [src/main/java/com/example/demo/user/controller/AddressController.java](#file-32) | Sửa | +23 / −7 | POST address bắt buộc key và trả snapshot từ adapter; giữ các API đọc/sửa/xóa ngoài scope. |
| 33 | 5. Cấu hình, client và verification script | [compose.dev.yml](#file-33) | Sửa | +3 / −0 | Yêu cầu cấp HMAC key qua môi trường; ánh xạ active key ID và keyring vào Spring. Không thêm giá trị secret thật. |
| 34 | 5. Cấu hình, client và verification script | [compose.prod.yml](#file-34) | Sửa | +3 / −0 | Thêm cùng hợp đồng cấp HMAC key cho production Compose; không triển khai hoặc chạy migration trên DB thật. |
| 35 | 5. Cấu hình, client và verification script | [postman/ProjectCV.import.postman_collection.json](#file-35) | Sửa | +94 / −5 | Đổi mixed cart PUT thành quantity PUT; thêm variant POST và header key trên đúng sáu operation. Thêm biến idempotencyKey, không tự đổi key khi resend. |
| 36 | 5. Cấu hình, client và verification script | [postman/ProjectCV.postman_collection.json](#file-36) | Sửa | +92 / −5 | Đồng bộ collection còn lại với quantity/variant split và sáu header key bắt buộc; giữ key cho cùng ý định gửi lại. |
| 37 | 5. Cấu hình, client và verification script | [scripts/verify-idempotency.ps1](#file-37) | Mới | +62 / −0 | Script verification tạo POM/output riêng cho mỗi lần chạy, chọn Feature hoặc Regression và PostgreSQL 17/18; không sửa POM chính hoặc bỏ test baseline để tuyên bố full pass. |
| 38 | 5. Cấu hình, client và verification script | [src/main/java/com/example/demo/auth/config/CorsConfig.java](#file-38) | Sửa | +1 / −1 | Expose thêm Location để trình duyệt đọc được kết quả tạo address; giữ Retry-After và chính sách credentials hiện có. |
| 39 | 5. Cấu hình, client và verification script | [src/main/resources/rate-limits.yml](#file-39) | Sửa | +6 / −1 | Chuyển mapping cart mixed PUT sang quantity PUT, thêm variant POST chung endpoint-id/budget cũ; không tăng quota hoặc miễn rate-limit cho replay. |
| 40 | 6. Tests và test support | [src/test/java/com/example/demo/auth/controller/AuthenticationControllerIT.java](#file-40) | Sửa | +8 / −8 | Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật. |
| 41 | 6. Tests và test support | [src/test/java/com/example/demo/auth/controller/AuthenticationControllerTest.java](#file-41) | Sửa | +15 / −11 | MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB. |
| 42 | 6. Tests và test support | [src/test/java/com/example/demo/cart/controller/CartControllerIT.java](#file-42) | Sửa | +36 / −36 | Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật. |
| 43 | 6. Tests và test support | [src/test/java/com/example/demo/cart/controller/CartControllerTest.java](#file-43) | Sửa | +30 / −26 | MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB. |
| 44 | 6. Tests và test support | [src/test/java/com/example/demo/cart/service/CartItemServiceIT.java](#file-44) | Sửa | +8 / −2 | Cập nhật test/caller service từ method hỗn hợp sang quantity hoặc variant command, giữ assertion business về reset/merge/stock và quantity tuyệt đối. |
| 45 | 6. Tests và test support | [src/test/java/com/example/demo/cart/service/CartItemServiceImplTest.java](#file-45) | Sửa | +9 / −9 | Cập nhật test/caller service từ method hỗn hợp sang quantity hoặc variant command, giữ assertion business về reset/merge/stock và quantity tuyệt đối. |
| 46 | 6. Tests và test support | [src/test/java/com/example/demo/cart/service/CartServiceIT.java](#file-46) | Sửa | +7 / −1 | Cập nhật test/caller service từ method hỗn hợp sang quantity hoặc variant command, giữ assertion business về reset/merge/stock và quantity tuyệt đối. |
| 47 | 6. Tests và test support | [src/test/java/com/example/demo/cart/service/CartServiceImplTest.java](#file-47) | Sửa | +5 / −4 | Cập nhật test/caller service từ method hỗn hợp sang quantity hoặc variant command, giữ assertion business về reset/merge/stock và quantity tuyệt đối. |
| 48 | 6. Tests và test support | [src/test/java/com/example/demo/config/EndToEndIntegrationSupport.java](#file-48) | Sửa | +1 / −1 | Helper tạo address gửi key tường minh vì route này nay bắt buộc key; không tạo bypass server. |
| 49 | 6. Tests và test support | [src/test/java/com/example/demo/config/FlowHttpClient.java](#file-49) | Sửa | +19 / −0 | Thêm overload post/put/send nhận key do caller truyền; đường gọi cũ không tự sinh key hay tự retry. |
| 50 | 6. Tests và test support | [src/test/java/com/example/demo/config/IdempotencyControllerTestSupport.java](#file-50) | Mới | +31 / −0 | Support cho MVC slice dùng executor mock nhưng validate key/chạy guard/callback; ranh giới mock được ghi rõ, DB atomicity nằm ở IT thật. |
| 51 | 6. Tests và test support | [src/test/java/com/example/demo/config/PostgresTestConfiguration.java](#file-51) | Sửa | +1 / −1 | Cho phép chọn image PostgreSQL bằng test.postgres.image, mặc định 18; chỉ phục vụ Testcontainers. |
| 52 | 6. Tests và test support | [src/test/java/com/example/demo/config/ServiceIntegrationSupport.java](#file-52) | Sửa | +1 / −0 | Cleanup test thêm idempotency_records trước bảng domain, vẫn xác minh chỉ xóa trong DB Testcontainers. |
| 53 | 6. Tests và test support | [src/test/java/com/example/demo/e2e/CheckoutPaymentFlowIT.java](#file-53) | Sửa | +12 / −12 | Caller checkout/pay gửi key tường minh theo từng intention; payment mới dùng key mới để tiếp tục kiểm tra business rejection. Giữ ca catalog baseline đang lỗi. |
| 54 | 6. Tests và test support | [src/test/java/com/example/demo/e2e/UserFlowIT.java](#file-54) | Sửa | +1 / −1 | Caller đổi password truyền key tường minh; không đổi login/refresh flow. |
| 55 | 6. Tests và test support | [src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerIT.java](#file-55) | Sửa | +7 / −7 | Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật. |
| 56 | 6. Tests và test support | [src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerTest.java](#file-56) | Sửa | +11 / −7 | MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB. |
| 57 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/CartCommandControllerIT.java](#file-57) | Mới | +109 / −0 | API/DB thật kiểm tra split route, strict DTO, key validation, identity/reset/merge/no-op, replay sau source deletion, mismatch, rollback và security. |
| 58 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/CartIdempotencyConcurrencyServiceIT.java](#file-58) | Mới | +91 / −0 | Latches và quan sát PostgreSQL lock chứng minh quantity-vs-variant và variant khác key vẫn serialize qua Cart lock hiện có. |
| 59 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/IdempotencyCapacityServiceIT.java](#file-59) | Mới | +75 / −0 | Hai pool thật phối hợp qua một DB; pool disposable size 2 chứng minh owner/waiter giữ connection và acquisition thứ ba có thể thất bại. |
| 60 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/IdempotencyConcurrencyServiceIT.java](#file-60) | Mới | +128 / −0 | Commit/rollback với waiter cùng/khác fingerprint, nhiều waiter, quyền sau wait, cancel statement và deadlock thật; không dựa Thread.sleep. |
| 61 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/IdempotencyContractsTest.java](#file-61) | Mới | +86 / −0 | Unit test alphabet/header, canonical golden vector, HMAC golden vector/key lịch sử, environment binding, defensive snapshot và header/body contract. |
| 62 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/IdempotencyExecutorServiceIT.java](#file-62) | Mới | +122 / −0 | Kiểm tra JPA/JDBC cùng transaction, rollback checked/serialization failure, mismatch/guard/ambient transaction, confirmed abort/lost commit ack và rotation key. |
| 63 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/IdempotencyFlowIT.java](#file-63) | Mới | +56 / −0 | HTTP thật qua cookie/CSRF kiểm tra address Location, replay merged source, quantity unkeyed và checkout/payment đa shop không lặp side effect DB. |
| 64 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/IdempotencyIntegrationConfigTest.java](#file-64) | Mới | +30 / −0 | Kiểm tra mapping rate-limit split giữ cùng budget và CORS cho key/Location không expose credential headers. |
| 65 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/IdempotencyOpenApiControllerIT.java](#file-65) | Mới | +30 / −0 | Đọc OpenAPI thật để kiểm tra sáu header bắt buộc, response schema và mixed PUT không còn. |
| 66 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/IdempotencyRecordRepositoryIT.java](#file-66) | Mới | +122 / −0 | PostgreSQL thật cho scope/commit/rollback/wait/visibility, invariant response có NULL và upgrade schema V9 lên V10. |
| 67 | 6. Tests và test support | [src/test/java/com/example/demo/idempotency/ProtectedOperationsControllerIT.java](#file-67) | Mới | +160 / −0 | API/DB thật cho năm route còn lại: replay byte/Location/empty-body, fingerprint/defaults, domain/persistence rollback, secret exclusion, quyền/CSRF và scope. |
| 68 | 6. Tests và test support | [src/test/java/com/example/demo/order/controller/OrderControllerIT.java](#file-68) | Sửa | +6 / −6 | Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật. |
| 69 | 6. Tests và test support | [src/test/java/com/example/demo/order/controller/OrderControllerTest.java](#file-69) | Sửa | +9 / −5 | MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB. |
| 70 | 6. Tests và test support | [src/test/java/com/example/demo/ratelimit/InitialRateLimitConfigTest.java](#file-70) | Sửa | +3 / −1 | Cập nhật số rule và assertion quantity/variant dùng chung cart-item budget sau khi tách route. |
| 71 | 6. Tests và test support | [src/test/java/com/example/demo/user/controller/AddressControllerIT.java](#file-71) | Sửa | +4 / −4 | Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật. |
| 72 | 6. Tests và test support | [src/test/java/com/example/demo/user/controller/AddressControllerTest.java](#file-72) | Sửa | +12 / −8 | MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB. |
| 73 | 6. Tests và test support | [src/test/resources/application-test.properties](#file-73) | Sửa | +4 / −0 | Thêm verifier key test cố định, biệt lập với môi trường production; không phải secret production. |
| 74 | 7. Tài liệu và TODO | [TODOlist.md](#file-74) | Sửa | +7 / −6 | Ghi nhận phần triển khai sáu operation; giữ P7 chưa hoàn tất do lỗi baseline. Giữ các mục auth/media và IDEM-FUTURE đã hoãn, không tạo thêm backlog trùng. |
| 75 | 7. Tài liệu và TODO | [docs/cart-item-command-plan.md](#file-75) | Sửa | +2 / −2 | Chuyển trạng thái tài liệu từ đề xuất sang API đã triển khai; dẫn đến hướng dẫn client và kết quả kiểm thử. |
| 76 | 7. Tài liệu và TODO | [docs/idempotency-implementation-plan.md](#file-76) | Sửa | +38 / −32 | Đánh dấu acceptance checklist theo bằng chứng, cập nhật lệnh verification, ghi P0–P6 hoàn tất và P7 còn blocker. |
| 77 | 7. Tài liệu và TODO | [docs/idempotency-implementation-report.md](#file-77) | Mới | +254 / −0 | Báo cáo mới về kiến trúc, TDD, kết quả test, lỗi baseline, phạm vi A–J, giới hạn vận hành và danh sách file thực sự thay đổi. |
| 78 | 7. Tài liệu và TODO | [docs/idempotency-plan.md](#file-78) | Sửa | +5 / −5 | Giữ quyết định kiến trúc/phạm vi đã duyệt; cập nhật quyền triển khai và dẫn đến bằng chứng thực thi, không coi là quyền deploy. |
| 79 | 7. Tài liệu và TODO | [docs/idempotency-risk-review.md](#file-79) | Sửa | +1 / −1 | Liên kết đánh giá rủi ro ban đầu với verification và các blocker sau triển khai. |
| 80 | 7. Tài liệu và TODO | [docs/idempotency-testing-plan.md](#file-80) | Sửa | +2 / −2 | Cập nhật trạng thái đã có test; phân biệt ma trận thiết kế với các ca thực sự được chạy trong report. |
| 81 | 7. Tài liệu và TODO | [docs/idempotency-timelines.md](#file-81) | Sửa | +1 / −1 | Ghi nhận timeline đã được hiện thực và kiểm chứng bằng PostgreSQL disposable. |
| 82 | 7. Tài liệu và TODO | [docs/idempotency.md](#file-82) | Mới | +82 / −0 | Hướng dẫn mới cho sáu API, key/replay/error contract, chuyển client cart, cấu hình/rotation verifier và giới hạn vận hành/rollback. |

## Diff đầy đủ theo từng file

<a id="file-01"></a>

### 01. src/main/java/com/example/demo/idempotency/application/CurrentAuthorization.java

Đọc trực tiếp account status và role/permission từ DB trong transaction sau khi claim chờ xong; tránh chỉ dùng authority snapshot trước lúc chờ.

**Tạo mới · +32 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/application/CurrentAuthorization.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/application/CurrentAuthorization.java
@@ -0,0 +1,32 @@
+package com.example.demo.idempotency.application;
+
+import java.util.List;
+import org.springframework.jdbc.core.JdbcTemplate;
+import org.springframework.security.access.AccessDeniedException;
+import org.springframework.security.authentication.BadCredentialsException;
+import org.springframework.stereotype.Component;
+
+/** Read current security state without stale JPA entities or domain write locks. */
+@Component
+public class CurrentAuthorization {
+    private final JdbcTemplate jdbc;
+
+    public CurrentAuthorization(JdbcTemplate jdbc) { this.jdbc = jdbc; }
+
+    public void check(Long principal, ProtectedOperation operation) {
+        List<String> statuses = jdbc.queryForList("SELECT account_status FROM users WHERE id = ?", String.class, principal);
+        if (statuses.size() != 1 || !"ACTIVE".equals(statuses.getFirst())) {
+            throw new BadCredentialsException("Current account is not available");
+        }
+        List<String> permissions = jdbc.queryForList("""
+            SELECT DISTINCT p.permission_name FROM user_roles ur
+            JOIN role_permissions rp ON rp.role_id = ur.role_id
+            JOIN permissions p ON p.id = rp.permission_id WHERE ur.user_id = ?
+            """, String.class, principal);
+        for (String permission : operation.permissions()) {
+            if (!permissions.contains(permission)) {
+                throw new AccessDeniedException("Current permission is required");
+            }
+        }
+    }
+}
```

<a id="file-02"></a>

### 02. src/main/java/com/example/demo/idempotency/application/IdempotencyExecutor.java

TransactionTemplate READ_COMMITTED sở hữu transaction ngoài cùng. Claim → authorize → callback/serialize/complete/flush → commit; conflict đọc winner riêng và so HMAC constant-time; không retry.

**Tạo mới · +73 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/application/IdempotencyExecutor.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/application/IdempotencyExecutor.java
@@ -0,0 +1,73 @@
+package com.example.demo.idempotency.application;
+
+import com.example.demo.common.exception.BusinessConflictException;
+import com.example.demo.common.exception.DataConsistencyException;
+import com.example.demo.idempotency.fingerprint.FingerprintService;
+import com.example.demo.idempotency.persistence.IdempotencyRecordRepository;
+import com.example.demo.idempotency.response.HttpResponseSnapshot;
+import jakarta.persistence.EntityManager;
+import java.security.MessageDigest;
+import java.util.List;
+import java.util.Map;
+import java.util.OptionalLong;
+import java.util.concurrent.Callable;
+import org.springframework.stereotype.Service;
+import org.springframework.transaction.PlatformTransactionManager;
+import org.springframework.transaction.TransactionDefinition;
+import org.springframework.transaction.support.TransactionSynchronizationManager;
+import org.springframework.transaction.support.TransactionTemplate;
+
+@Service
+public class IdempotencyExecutor {
+    private final TransactionTemplate transaction;
+    private final IdempotencyRecordRepository records;
+    private final FingerprintService fingerprints;
+    private final EntityManager entityManager;
+
+    public IdempotencyExecutor(PlatformTransactionManager manager, IdempotencyRecordRepository records,
+        FingerprintService fingerprints, EntityManager entityManager) {
+        this.transaction = new TransactionTemplate(manager);
+        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
+        this.records = records;
+        this.fingerprints = fingerprints;
+        this.entityManager = entityManager;
+    }
+
+    public HttpResponseSnapshot execute(Long principal, ProtectedOperation operation, List<String> keys,
+        Map<String, ?> inputs, Runnable authorize, Callable<HttpResponseSnapshot> callback) {
+        String key = IdempotencyKeyValidator.validate(keys);
+        if (TransactionSynchronizationManager.isActualTransactionActive()) {
+            throw new IllegalStateException("Idempotency executor must own the outer transaction");
+        }
+        String keyId = fingerprints.activeKeyId();
+        byte[] fingerprint = fingerprints.fingerprint(principal, operation.id(), inputs, 1, keyId);
+        // No retry, timeout, lease or independently committed reservation. execute returns after COMMIT.
+        return transaction.execute(status -> {
+            OptionalLong claim = records.claim(principal, operation.id(), key, 1, keyId, fingerprint);
+            authorize.run(); // Fresh account/permission/ownership check after any unique-index wait.
+            if (claim.isEmpty()) {
+                IdempotencyRecordRepository.StoredRecord winner = records.find(principal, operation.id(), key);
+                byte[] incoming = fingerprints.fingerprint(principal, operation.id(), inputs,
+                    winner.fingerprintVersion(), winner.keyId());
+                if (!MessageDigest.isEqual(winner.fingerprint(), incoming)) {
+                    throw new BusinessConflictException("Idempotency-Key request fingerprint mismatch");
+                }
+                return winner.snapshot();
+            }
+            HttpResponseSnapshot snapshot;
+            try {
+                snapshot = callback.call(); // Includes complete response serialization before commit.
+            } catch (RuntimeException exception) {
+                throw exception;
+            } catch (Exception exception) {
+                throw new DataConsistencyException("Protected operation failed before commit");
+            }
+            if (snapshot == null) {
+                throw new IllegalStateException("Protected operation did not finalize its response");
+            }
+            records.complete(claim.getAsLong(), snapshot);
+            entityManager.flush();
+            return snapshot;
+        });
+    }
+}
```

<a id="file-03"></a>

### 03. src/main/java/com/example/demo/idempotency/application/IdempotencyKeyValidator.java

Bắt buộc đúng một giá trị key với alphabet/độ dài đã duyệt; không trim, không chấp nhận duplicate/comma-combined; dùng lỗi validation 400 hiện có.

**Tạo mới · +16 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/application/IdempotencyKeyValidator.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/application/IdempotencyKeyValidator.java
@@ -0,0 +1,16 @@
+package com.example.demo.idempotency.application;
+
+import com.example.demo.common.exception.BusinessValidationException;
+import java.util.List;
+
+public final class IdempotencyKeyValidator {
+    private IdempotencyKeyValidator() {}
+
+    public static String validate(List<String> values) {
+        if (values == null || values.size() != 1 || values.getFirst() == null
+            || !values.getFirst().matches("[A-Za-z0-9._:-]{1,128}")) {
+            throw new BusinessValidationException("Exactly one valid Idempotency-Key header is required");
+        }
+        return values.getFirst();
+    }
+}
```

<a id="file-04"></a>

### 04. src/main/java/com/example/demo/idempotency/application/OperationInputs.java

Helper tạo input map theo tên rõ ràng, hỗ trợ giá trị null mà Map.of không nhận; không persist raw request.

**Tạo mới · +19 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/application/OperationInputs.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/application/OperationInputs.java
@@ -0,0 +1,19 @@
+package com.example.demo.idempotency.application;
+
+import java.util.Collections;
+import java.util.LinkedHashMap;
+import java.util.Map;
+
+/** Explicit typed business inputs; nulls are intentional, not mutable database state. */
+public final class OperationInputs {
+    private OperationInputs() {}
+
+    public static Map<String, Object> of(Object... pairs) {
+        if (pairs.length % 2 != 0) throw new IllegalArgumentException("Expected named input pairs");
+        Map<String, Object> values = new LinkedHashMap<>();
+        for (int index = 0; index < pairs.length; index += 2) {
+            values.put((String) pairs[index], pairs[index + 1]);
+        }
+        return Collections.unmodifiableMap(values);
+    }
+}
```

<a id="file-05"></a>

### 05. src/main/java/com/example/demo/idempotency/application/ProtectedOperation.java

Allowlist sáu stable operation ID và permission tương ứng; không suy diễn mọi POST/PUT đều cần key.

**Tạo mới · +21 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/application/ProtectedOperation.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/application/ProtectedOperation.java
@@ -0,0 +1,21 @@
+package com.example.demo.idempotency.application;
+
+public enum ProtectedOperation {
+    CHECKOUT("cart.checkout.v1", "CART_MANAGE"),
+    PAY("orders.pay.v1", "ORDER_MANAGE", "PAYMENT_MANAGE"),
+    CREATE_ADDRESS("addresses.create.v1", "ADDRESS_MANAGE"),
+    CREATE_REVIEW("reviews.create.v1", "REVIEW_MANAGE"),
+    CHANGE_PASSWORD("auth.change-password.v1"),
+    CHANGE_VARIANT("cart.item.change-variant.v1", "CART_MANAGE");
+
+    private final String id;
+    private final String[] permissions;
+
+    ProtectedOperation(String id, String... permissions) {
+        this.id = id;
+        this.permissions = permissions;
+    }
+
+    public String id() { return id; }
+    public String[] permissions() { return permissions.clone(); }
+}
```

<a id="file-06"></a>

### 06. src/main/java/com/example/demo/idempotency/config/IdempotencyConfig.java

Đăng ký configuration properties cho verifier keyring qua cơ chế Spring hiện có.

**Tạo mới · +8 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/config/IdempotencyConfig.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/config/IdempotencyConfig.java
@@ -0,0 +1,8 @@
+package com.example.demo.idempotency.config;
+
+import org.springframework.boot.context.properties.EnableConfigurationProperties;
+import org.springframework.context.annotation.Configuration;
+
+@Configuration(proxyBeanMethods = false)
+@EnableConfigurationProperties(IdempotencyProperties.class)
+public class IdempotencyConfig {}
```

<a id="file-07"></a>

### 07. src/main/java/com/example/demo/idempotency/config/IdempotencyProperties.java

Validate active key/keyring và Base64 tối thiểu 32 byte; không fallback JWT secret; toString và lỗi không đưa secret vào thông báo.

**Tạo mới · +29 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/config/IdempotencyProperties.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/config/IdempotencyProperties.java
@@ -0,0 +1,29 @@
+package com.example.demo.idempotency.config;
+
+import java.util.Base64;
+import java.util.Map;
+import org.springframework.boot.context.properties.ConfigurationProperties;
+
+@ConfigurationProperties("app.idempotency.fingerprint")
+public record IdempotencyProperties(String activeKeyId, Map<String, String> keys) {
+    public IdempotencyProperties {
+        if (activeKeyId == null || keys == null || !keys.containsKey(activeKeyId)) {
+            throw new IllegalArgumentException("Idempotency fingerprint verification keyring is required");
+        }
+        keys = Map.copyOf(keys);
+        try {
+            for (Map.Entry<String, String> entry : keys.entrySet()) {
+                if (!entry.getKey().matches("[A-Za-z0-9._-]{1,64}")
+                    || Base64.getDecoder().decode(entry.getValue()).length < 32) {
+                    throw new IllegalArgumentException();
+                }
+            }
+        } catch (IllegalArgumentException exception) {
+            // Never expose a bound key or decoder exception containing key material.
+            throw new IllegalArgumentException("Invalid idempotency fingerprint verification keyring");
+        }
+    }
+
+    @Override
+    public String toString() { return "IdempotencyProperties[redacted]"; }
+}
```

<a id="file-08"></a>

### 08. src/main/java/com/example/demo/idempotency/fingerprint/CanonicalRequestEncoder.java

Encoder version 1 sắp thứ tự map keys, giữ thứ tự list và chuỗi chính xác, có principal/operation trong payload; từ chối version/type chưa hỗ trợ.

**Tạo mới · +40 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/fingerprint/CanonicalRequestEncoder.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/fingerprint/CanonicalRequestEncoder.java
@@ -0,0 +1,40 @@
+package com.example.demo.idempotency.fingerprint;
+
+import java.util.ArrayList;
+import java.util.List;
+import java.util.Map;
+import java.util.TreeMap;
+import org.springframework.stereotype.Component;
+import tools.jackson.databind.ObjectMapper;
+
+@Component
+public class CanonicalRequestEncoder {
+    private final ObjectMapper mapper;
+
+    public CanonicalRequestEncoder(ObjectMapper mapper) { this.mapper = mapper; }
+
+    public byte[] encode(Long principal, String operation, Map<String, ?> inputs, int version) {
+        if (version != 1) {
+            throw new IllegalStateException("Unsupported idempotency fingerprint version");
+        }
+        return mapper.writeValueAsBytes(List.of(version, principal, operation, canonical(inputs)));
+    }
+
+    private Object canonical(Object value) {
+        if (value instanceof Map<?, ?> map) {
+            Map<String, Object> ordered = new TreeMap<>();
+            map.forEach((key, item) -> ordered.put((String) key, canonical(item)));
+            return ordered;
+        }
+        if (value instanceof List<?> list) {
+            List<Object> ordered = new ArrayList<>();
+            list.forEach(item -> ordered.add(canonical(item)));
+            return ordered;
+        }
+        if (value == null || value instanceof String || value instanceof Boolean
+            || value instanceof Long || value instanceof Integer) {
+            return value;
+        }
+        throw new IllegalArgumentException("Unsupported canonical idempotency input type");
+    }
+}
```

<a id="file-09"></a>

### 09. src/main/java/com/example/demo/idempotency/fingerprint/FingerprintService.java

HMAC-SHA-256 với key ID đang active hoặc key lịch sử của record; xóa buffer byte tạm, fail closed nếu mất verifier cũ.

**Tạo mới · +43 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/fingerprint/FingerprintService.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/fingerprint/FingerprintService.java
@@ -0,0 +1,43 @@
+package com.example.demo.idempotency.fingerprint;
+
+import com.example.demo.idempotency.config.IdempotencyProperties;
+import java.security.GeneralSecurityException;
+import java.util.Arrays;
+import java.util.Base64;
+import java.util.Map;
+import javax.crypto.Mac;
+import javax.crypto.spec.SecretKeySpec;
+import org.springframework.stereotype.Service;
+
+@Service
+public class FingerprintService {
+    private final CanonicalRequestEncoder encoder;
+    private final IdempotencyProperties properties;
+
+    public FingerprintService(CanonicalRequestEncoder encoder, IdempotencyProperties properties) {
+        this.encoder = encoder;
+        this.properties = properties;
+    }
+
+    public String activeKeyId() { return properties.activeKeyId(); }
+
+    public byte[] fingerprint(Long principal, String operation, Map<String, ?> inputs,
+        int version, String keyId) {
+        String secret = properties.keys().get(keyId);
+        if (secret == null) {
+            throw new IllegalStateException("Historical idempotency verifier is unavailable");
+        }
+        byte[] encoded = encoder.encode(principal, operation, inputs, version);
+        byte[] decoded = Base64.getDecoder().decode(secret);
+        try {
+            Mac mac = Mac.getInstance("HmacSHA256");
+            mac.init(new SecretKeySpec(decoded, "HmacSHA256"));
+            return mac.doFinal(encoded);
+        } catch (GeneralSecurityException exception) {
+            throw new IllegalStateException("Idempotency fingerprint calculation failed");
+        } finally {
+            Arrays.fill(encoded, (byte) 0);
+            Arrays.fill(decoded, (byte) 0);
+        }
+    }
+}
```

<a id="file-10"></a>

### 10. src/main/java/com/example/demo/idempotency/persistence/IdempotencyRecordRepository.java

JDBC chỉ trong transaction: INSERT ON CONFLICT DO NOTHING RETURNING, SELECT winner ở statement riêng, UPDATE completion đúng một lần; đọc snapshot có version.

**Tạo mới · +80 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/persistence/IdempotencyRecordRepository.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/persistence/IdempotencyRecordRepository.java
@@ -0,0 +1,80 @@
+package com.example.demo.idempotency.persistence;
+
+import com.example.demo.idempotency.response.HttpResponseSnapshot;
+import java.util.List;
+import java.util.Map;
+import java.util.OptionalLong;
+import org.springframework.jdbc.core.JdbcTemplate;
+import org.springframework.stereotype.Repository;
+import org.springframework.transaction.support.TransactionSynchronizationManager;
+import tools.jackson.core.type.TypeReference;
+import tools.jackson.databind.ObjectMapper;
+
+@Repository
+public class IdempotencyRecordRepository {
+    private final JdbcTemplate jdbc;
+    private final ObjectMapper mapper;
+
+    public IdempotencyRecordRepository(JdbcTemplate jdbc, ObjectMapper mapper) {
+        this.jdbc = jdbc;
+        this.mapper = mapper;
+    }
+
+    public OptionalLong claim(Long principal, String operation, String key, int version,
+        String keyId, byte[] fingerprint) {
+        requireTransaction();
+        List<Long> ids = jdbc.queryForList("""
+            INSERT INTO idempotency_records
+                (principal_id, operation_id, idempotency_key, fingerprint_version,
+                 fingerprint_key_id, request_fingerprint)
+            VALUES (?, ?, ?, ?, ?, ?)
+            ON CONFLICT (principal_id, operation_id, idempotency_key) DO NOTHING RETURNING id
+            """, Long.class, principal, operation, key, version, keyId, fingerprint);
+        return ids.isEmpty() ? OptionalLong.empty() : OptionalLong.of(ids.getFirst());
+    }
+
+    public StoredRecord find(Long principal, String operation, String key) {
+        requireTransaction();
+        // A separate statement is essential: the INSERT snapshot can precede the winning commit.
+        List<StoredRecord> rows = jdbc.query("""
+            SELECT id, fingerprint_version, fingerprint_key_id, request_fingerprint,
+                   response_status, response_body, response_headers::text, snapshot_version, completed_at
+            FROM idempotency_records WHERE principal_id = ? AND operation_id = ? AND idempotency_key = ?
+            """, (result, index) -> {
+                if (result.getTimestamp("completed_at") == null || result.getInt("snapshot_version") != 1) {
+                    throw new IllegalStateException("Invalid committed idempotency snapshot");
+                }
+                Map<String, List<String>> headers = mapper.readValue(result.getString(7), new TypeReference<>() {});
+                return new StoredRecord(result.getLong(1), result.getInt(2), result.getString(3),
+                    result.getBytes(4), new HttpResponseSnapshot(result.getInt(5), result.getBytes(6), headers));
+            }, principal, operation, key);
+        if (rows.size() != 1) {
+            throw new IllegalStateException("Committed idempotency result is unavailable");
+        }
+        return rows.getFirst();
+    }
+
+    public void complete(long id, HttpResponseSnapshot snapshot) {
+        requireTransaction();
+        int updated = jdbc.update("""
+            UPDATE idempotency_records SET response_status = ?, response_body = ?,
+                response_headers = CAST(? AS jsonb), snapshot_version = 1, completed_at = clock_timestamp()
+            WHERE id = ? AND completed_at IS NULL
+            """, snapshot.status(), snapshot.body(), mapper.writeValueAsString(snapshot.headers()), id);
+        if (updated != 1) {
+            throw new IllegalStateException("Idempotency completion invariant failed");
+        }
+    }
+
+    private void requireTransaction() {
+        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
+            throw new IllegalStateException("Idempotency persistence requires the owning transaction");
+        }
+    }
+
+    public record StoredRecord(long id, int fingerprintVersion, String keyId,
+        byte[] fingerprint, HttpResponseSnapshot snapshot) {
+        public StoredRecord { fingerprint = fingerprint.clone(); }
+        @Override public byte[] fingerprint() { return fingerprint.clone(); }
+    }
+}
```

<a id="file-11"></a>

### 11. src/main/java/com/example/demo/idempotency/response/HttpResponseSnapshot.java

Giữ status/body/header bất biến bằng defensive copies; chỉ nhận 2xx hoàn chỉnh và trả ResponseEntity<byte[]> không serialize JSON lần hai.

**Tạo mới · +30 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/response/HttpResponseSnapshot.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/response/HttpResponseSnapshot.java
@@ -0,0 +1,30 @@
+package com.example.demo.idempotency.response;
+
+import java.util.List;
+import java.util.Map;
+import java.util.stream.Collectors;
+import org.springframework.http.HttpHeaders;
+import org.springframework.http.ResponseEntity;
+
+public record HttpResponseSnapshot(int status, byte[] body, Map<String, List<String>> headers) {
+    public HttpResponseSnapshot {
+        if (status < 200 || status > 299 || body == null || headers == null) {
+            throw new IllegalArgumentException("Only complete successful snapshots are supported");
+        }
+        body = body.clone();
+        headers = headers.entrySet().stream().collect(Collectors.toUnmodifiableMap(
+            Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
+    }
+
+    @Override
+    public byte[] body() { return body.clone(); }
+
+    public ResponseEntity<byte[]> toResponse() {
+        HttpHeaders responseHeaders = new HttpHeaders();
+        headers.forEach(responseHeaders::put);
+        return ResponseEntity.status(status).headers(responseHeaders).body(body());
+    }
+
+    @Override
+    public String toString() { return "HttpResponseSnapshot[status=" + status + ", bytes=" + body.length + "]"; }
+}
```

<a id="file-12"></a>

### 12. src/main/java/com/example/demo/idempotency/response/SnapshotSerializer.java

Serialize body trước commit; allowlist Content-Type/Location/Cache-Control/Content-Language, loại credentials/dynamic headers; giữ empty body 200/204.

**Tạo mới · +30 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/idempotency/response/SnapshotSerializer.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/idempotency/response/SnapshotSerializer.java
@@ -0,0 +1,30 @@
+package com.example.demo.idempotency.response;
+
+import java.util.LinkedHashMap;
+import java.util.List;
+import java.util.Map;
+import org.springframework.http.HttpHeaders;
+import org.springframework.stereotype.Component;
+import tools.jackson.databind.ObjectMapper;
+
+@Component
+public class SnapshotSerializer {
+    private static final List<String> ALLOWED = List.of(HttpHeaders.CONTENT_TYPE,
+        HttpHeaders.LOCATION, HttpHeaders.CACHE_CONTROL, HttpHeaders.CONTENT_LANGUAGE);
+    private final ObjectMapper mapper;
+
+    public SnapshotSerializer(ObjectMapper mapper) { this.mapper = mapper; }
+
+    public HttpResponseSnapshot snapshot(int status, Object body, Map<String, List<String>> headers) {
+        Map<String, List<String>> safe = new LinkedHashMap<>();
+        headers.forEach((name, values) -> ALLOWED.stream().filter(name::equalsIgnoreCase)
+            .findFirst().ifPresent(allowed -> safe.put(allowed, List.copyOf(values))));
+        if (body != null) {
+            safe.putIfAbsent(HttpHeaders.CONTENT_TYPE, List.of("application/json"));
+        }
+        if (status == 204 && body != null) {
+            throw new IllegalArgumentException("A 204 response cannot have a representation");
+        }
+        return new HttpResponseSnapshot(status, body == null ? new byte[0] : mapper.writeValueAsBytes(body), safe);
+    }
+}
```

<a id="file-13"></a>

### 13. src/main/resources/db/migration/V10__idempotency_records.sql

Migration cộng thêm bảng record, immediate unique scope, CHECK digest/key/response shape và deferred completion trigger ngăn claim chưa hoàn tất commit. Không sửa V1–V9.

**Tạo mới · +43 / −0 dòng** · [Mở file hiện tại](../src/main/resources/db/migration/V10__idempotency_records.sql)

```diff
--- /dev/null
+++ b/src/main/resources/db/migration/V10__idempotency_records.sql
@@ -0,0 +1,43 @@
+-- A claim is provisional only inside the owning business transaction.
+CREATE TABLE idempotency_records (
+    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
+    principal_id BIGINT NOT NULL CHECK (principal_id > 0),
+    operation_id VARCHAR(128) COLLATE "C" NOT NULL,
+    idempotency_key VARCHAR(128) COLLATE "C" NOT NULL,
+    fingerprint_version INTEGER NOT NULL CHECK (fingerprint_version > 0),
+    fingerprint_key_id VARCHAR(64) NOT NULL,
+    request_fingerprint BYTEA NOT NULL CHECK (octet_length(request_fingerprint) = 32),
+    response_status SMALLINT,
+    response_body BYTEA,
+    response_headers JSONB,
+    snapshot_version INTEGER,
+    created_at TIMESTAMPTZ NOT NULL DEFAULT transaction_timestamp(),
+    completed_at TIMESTAMPTZ,
+    CONSTRAINT uq_idempotency_scope UNIQUE (principal_id, operation_id, idempotency_key),
+    CONSTRAINT ck_idempotency_key CHECK (
+        length(idempotency_key) BETWEEN 1 AND 128
+        AND idempotency_key !~ '[^A-Za-z0-9._:-]'
+    ),
+    CONSTRAINT ck_idempotency_completion CHECK (
+        (response_status IS NULL AND response_body IS NULL AND response_headers IS NULL
+            AND snapshot_version IS NULL AND completed_at IS NULL)
+        OR (response_status IS NOT NULL AND response_status BETWEEN 200 AND 299 AND response_body IS NOT NULL
+            AND response_headers IS NOT NULL AND jsonb_typeof(response_headers) = 'object'
+            AND snapshot_version IS NOT NULL AND snapshot_version > 0 AND completed_at IS NOT NULL
+            AND (response_status <> 204 OR octet_length(response_body) = 0))
+    )
+);
+
+-- Enforce the executor's completion invariant even if a future caller forgets to finalize.
+-- Read the final row, not the provisional NEW image queued by the insert event.
+CREATE FUNCTION ensure_idempotency_completed() RETURNS TRIGGER LANGUAGE plpgsql AS $$
+BEGIN
+    IF EXISTS (SELECT 1 FROM idempotency_records WHERE id = NEW.id AND completed_at IS NULL) THEN
+        RAISE EXCEPTION 'An incomplete idempotency record cannot commit' USING ERRCODE = '23514';
+    END IF;
+    RETURN NULL;
+END;
+$$;
+CREATE CONSTRAINT TRIGGER idempotency_completion_at_commit
+AFTER INSERT OR UPDATE ON idempotency_records
+DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION ensure_idempotency_completed();
```

<a id="file-14"></a>

### 14. src/main/java/com/example/demo/cart/application/CartCommandApplicationService.java

Adapter cho checkout và variant: ánh xạ input fingerprint, kiểm tra quyền hiện tại, callback domain + serialize snapshot trong transaction. Replay variant không đòi source còn tồn tại.

**Tạo mới · +45 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/application/CartCommandApplicationService.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/cart/application/CartCommandApplicationService.java
@@ -0,0 +1,45 @@
+package com.example.demo.cart.application;
+
+import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
+import com.example.demo.cart.dto.request.CheckoutRequest;
+import com.example.demo.cart.repository.CartRepository;
+import com.example.demo.cart.service.CartService;
+import com.example.demo.common.exception.ResourceNotFoundException;
+import com.example.demo.idempotency.application.CurrentAuthorization;
+import com.example.demo.idempotency.application.IdempotencyExecutor;
+import com.example.demo.idempotency.application.ProtectedOperation;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import java.util.Map;
+import lombok.RequiredArgsConstructor;
+import org.springframework.http.HttpHeaders;
+import org.springframework.http.ResponseEntity;
+import org.springframework.stereotype.Service;
+
+@Service
+@RequiredArgsConstructor
+public class CartCommandApplicationService {
+    private final IdempotencyExecutor executor;
+    private final CurrentAuthorization authorization;
+    private final SnapshotSerializer snapshots;
+    private final CartService carts;
+    private final CartRepository cartRepository;
+
+    public ResponseEntity<byte[]> changeVariant(Long principal, Long itemId,
+        ChangeCartItemVariantRequest request, HttpHeaders headers) {
+        return executor.execute(principal, ProtectedOperation.CHANGE_VARIANT, headers.get("Idempotency-Key"),
+            Map.of("itemId", itemId, "targetProductVariantId", request.getTargetProductVariantId()), () -> {
+                authorization.check(principal, ProtectedOperation.CHANGE_VARIANT);
+                if (!cartRepository.existsByUserId(principal)) {
+                    throw new ResourceNotFoundException("Cart not found");
+                }
+            }, () -> snapshots.snapshot(200, carts.changeCartItemVariant(principal, itemId, request), Map.of()))
+            .toResponse();
+    }
+    public ResponseEntity<byte[]> checkout(Long principal, CheckoutRequest request, HttpHeaders headers) {
+        return executor.execute(principal, ProtectedOperation.CHECKOUT, headers.get("Idempotency-Key"),
+            Map.of("addressId", request.getAddressId(), "paymentMethod", request.getPaymentMethod().name()),
+            () -> authorization.check(principal, ProtectedOperation.CHECKOUT),
+            () -> snapshots.snapshot(200, carts.checkout(principal, request), Map.of())).toResponse();
+    }
+
+}
```

<a id="file-15"></a>

### 15. src/main/java/com/example/demo/cart/controller/CartController.java

Bỏ mixed PUT; thêm quantity PUT không key và variant POST có key; checkout dùng adapter. Khai báo header/schema OpenAPI và trả byte snapshot cho các command có key.

**Chỉnh sửa · +47 / −11 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/controller/CartController.java)

```diff
--- a/src/main/java/com/example/demo/cart/controller/CartController.java
+++ b/src/main/java/com/example/demo/cart/controller/CartController.java
@@ -1,15 +1,29 @@
 package com.example.demo.cart.controller;
 
+import com.example.demo.cart.dto.response.ChangeCartItemVariantResponse;
+import io.swagger.v3.oas.annotations.Operation;
+import io.swagger.v3.oas.annotations.Parameter;
+import io.swagger.v3.oas.annotations.enums.ParameterIn;
+import io.swagger.v3.oas.annotations.media.Content;
+import io.swagger.v3.oas.annotations.media.Schema;
+import io.swagger.v3.oas.annotations.responses.ApiResponse;
+
 import com.example.demo.auth.util.JwtUtils;
+import com.example.demo.cart.application.CartCommandApplicationService;
+import com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest;
+import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
+import org.springframework.http.HttpHeaders;
+import org.springframework.web.bind.annotation.RequestHeader;
 import com.example.demo.cart.dto.request.CartItemRequest;
 import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
 import com.example.demo.cart.dto.request.CartShopVoucherRequest;
 import com.example.demo.cart.dto.request.CheckoutRequest;
 import com.example.demo.cart.dto.request.SelectionRequest;
 import com.example.demo.cart.dto.response.CartResponse;
 import com.example.demo.cart.service.CartService;
 import jakarta.validation.Valid;
+import jakarta.validation.constraints.Positive;
 import org.springframework.http.ResponseEntity;
 import org.springframework.security.access.prepost.PreAuthorize;
 import org.springframework.security.core.annotation.AuthenticationPrincipal;
 import org.springframework.security.oauth2.jwt.Jwt;
@@ -28,10 +42,13 @@
 public class CartController {
 
     private final CartService cartService;
 
-    public CartController(CartService cartService) {
+    private final CartCommandApplicationService cartCommands;
+
+    public CartController(CartService cartService, CartCommandApplicationService cartCommands) {
         this.cartService = cartService;
+        this.cartCommands = cartCommands;
     }
 
     @GetMapping
     public ResponseEntity<CartResponse> getCart(@AuthenticationPrincipal Jwt jwt) {
@@ -45,17 +62,30 @@
     ) {
         return ResponseEntity.ok(cartService.addCartItem(JwtUtils.getUserId(jwt), request));
     }
 
-    @PutMapping("/items/{itemId}")
-    public ResponseEntity<CartResponse> updateCartItem(
+    @PutMapping("/items/{itemId}/quantity")
+    public ResponseEntity<CartResponse> updateQuantity(
         @AuthenticationPrincipal Jwt jwt,
-        @PathVariable Long itemId,
-        @Valid @RequestBody CartItemRequest request
+        @PathVariable @Positive Long itemId,
+        @Valid @RequestBody UpdateCartItemQuantityRequest request
     ) {
-        return ResponseEntity.ok(
-            cartService.updateCartItem(JwtUtils.getUserId(jwt), itemId, request)
-        );
+        return ResponseEntity.ok(cartService.updateCartItemQuantity(JwtUtils.getUserId(jwt), itemId, request));
+    }
+
+    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
+        required = true, description = "Reuse the same key for the same logical command; success-only replay",
+        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
+    @ApiResponse(responseCode = "200", description = "Original committed success",
+        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ChangeCartItemVariantResponse.class)))
+    @PostMapping("/items/{itemId}/change-variant")
+    public ResponseEntity<byte[]> changeVariant(
+        @AuthenticationPrincipal Jwt jwt,
+        @PathVariable @Positive Long itemId,
+        @Valid @RequestBody ChangeCartItemVariantRequest request,
+        @RequestHeader HttpHeaders headers
+    ) {
+        return cartCommands.changeVariant(JwtUtils.getUserId(jwt), itemId, request, headers);
     }
 
     @DeleteMapping("/items/{itemId}")
     public ResponseEntity<Void> deleteCartItem(
@@ -118,12 +148,18 @@
     ) {
         return ResponseEntity.ok(cartService.removeShopVoucher(JwtUtils.getUserId(jwt), shopId));
     }
 
+    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
+        required = true, description = "Reuse the same key for the same logical command; success-only replay",
+        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
+    @ApiResponse(responseCode = "200", description = "Original committed success",
+        content = @Content(mediaType = "application/json", schema = @Schema(implementation = CartResponse.class)))
     @PostMapping("/checkout")
-    public ResponseEntity<CartResponse> checkout(
+    public ResponseEntity<byte[]> checkout(
         @AuthenticationPrincipal Jwt jwt,
-        @Valid @RequestBody CheckoutRequest request
+        @Valid @RequestBody CheckoutRequest request,
+        @RequestHeader HttpHeaders headers
     ) {
-        return ResponseEntity.ok(cartService.checkout(JwtUtils.getUserId(jwt), request));
+        return cartCommands.checkout(JwtUtils.getUserId(jwt), request, headers);
     }
 }
```

<a id="file-16"></a>

### 16. src/main/java/com/example/demo/cart/dto/request/CartItemRequest.java

Làm rõ DTO này dành cho POST add/upsert; không thay nó thành quantity-only DTO.

**Chỉnh sửa · +1 / −1 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/dto/request/CartItemRequest.java)

```diff
--- a/src/main/java/com/example/demo/cart/dto/request/CartItemRequest.java
+++ b/src/main/java/com/example/demo/cart/dto/request/CartItemRequest.java
@@ -8,9 +8,9 @@
 @Getter
 @Setter
 public class CartItemRequest {
 
-    /** Desired total quantity, not an increment. Changing variant resets quantity to one. */
+    /** Desired total quantity for add/upsert, not an increment. Variant commands use a separate DTO. */
     @NotNull
     @Positive
     private Integer quantity;
 
```

<a id="file-17"></a>

### 17. src/main/java/com/example/demo/cart/dto/request/ChangeCartItemVariantRequest.java

DTO mới chỉ nhận targetProductVariantId dương, bắt buộc; từ chối field dư để không nhận quantity/selection ngầm.

**Tạo mới · +20 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/dto/request/ChangeCartItemVariantRequest.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/cart/dto/request/ChangeCartItemVariantRequest.java
@@ -0,0 +1,20 @@
+package com.example.demo.cart.dto.request;
+
+import com.example.demo.common.exception.BusinessValidationException;
+import com.fasterxml.jackson.annotation.JsonAnySetter;
+import jakarta.validation.constraints.NotNull;
+import jakarta.validation.constraints.Positive;
+import lombok.Getter;
+import lombok.Setter;
+
+@Getter
+@Setter
+public class ChangeCartItemVariantRequest {
+    @NotNull @Positive
+    private Long targetProductVariantId;
+
+    @JsonAnySetter
+    public void rejectOtherField(String name, Object value) {
+        throw new BusinessValidationException("Unexpected field for this cart operation");
+    }
+}
```

<a id="file-18"></a>

### 18. src/main/java/com/example/demo/cart/dto/request/UpdateCartItemQuantityRequest.java

DTO mới chỉ nhận quantity dương, bắt buộc; từ chối field dư, đặc biệt không cho đổi variant qua quantity route.

**Tạo mới · +20 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/dto/request/UpdateCartItemQuantityRequest.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/cart/dto/request/UpdateCartItemQuantityRequest.java
@@ -0,0 +1,20 @@
+package com.example.demo.cart.dto.request;
+
+import com.example.demo.common.exception.BusinessValidationException;
+import com.fasterxml.jackson.annotation.JsonAnySetter;
+import jakarta.validation.constraints.NotNull;
+import jakarta.validation.constraints.Positive;
+import lombok.Getter;
+import lombok.Setter;
+
+@Getter
+@Setter
+public class UpdateCartItemQuantityRequest {
+    @NotNull @Positive
+    private Integer quantity;
+
+    @JsonAnySetter
+    public void rejectOtherField(String name, Object value) {
+        throw new BusinessValidationException("Unexpected field for this cart operation");
+    }
+}
```

<a id="file-19"></a>

### 19. src/main/java/com/example/demo/cart/dto/response/ChangeCartItemVariantResponse.java

Response mới mang sourceItemId, resultingItemId, merged và cart để client theo đúng ID sống sót sau merge.

**Tạo mới · +4 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/dto/response/ChangeCartItemVariantResponse.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/cart/dto/response/ChangeCartItemVariantResponse.java
@@ -0,0 +1,4 @@
+package com.example.demo.cart.dto.response;
+
+public record ChangeCartItemVariantResponse(Long sourceItemId, Long resultingItemId,
+    boolean merged, CartResponse cart) {}
```

<a id="file-20"></a>

### 20. src/main/java/com/example/demo/cart/repository/CartRepository.java

Thêm existsByUserId cho guard replay kiểm tra cart thuộc principal mà không tải/kiểm tra source đã có thể bị xóa.

**Chỉnh sửa · +2 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/repository/CartRepository.java)

```diff
--- a/src/main/java/com/example/demo/cart/repository/CartRepository.java
+++ b/src/main/java/com/example/demo/cart/repository/CartRepository.java
@@ -7,8 +7,10 @@
 import org.springframework.data.jpa.repository.JpaRepository;
 import org.springframework.data.jpa.repository.Lock;
 
 public interface CartRepository extends JpaRepository<Cart, Long> {
+    boolean existsByUserId(Long userId);
+
     @Lock(LockModeType.PESSIMISTIC_WRITE)
     Optional<Cart> findForUpdateByUserId(Long userId);
 
     @EntityGraph(
```

<a id="file-21"></a>

### 21. src/main/java/com/example/demo/cart/service/CartItemService.java

Thay method cập nhật hỗn hợp bằng updateQuantity và changeVariant; variant trả CartItem sống sót để xác định kết quả merge.

**Chỉnh sửa · +3 / −1 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/service/CartItemService.java)

```diff
--- a/src/main/java/com/example/demo/cart/service/CartItemService.java
+++ b/src/main/java/com/example/demo/cart/service/CartItemService.java
@@ -12,8 +12,10 @@
     void addCartItem(Cart cart, ProductVariant variant, CartItemRequest request);
 
     void deleteCartItem(CartItem cartItem);
 
-    void updateCartItem(CartItem cartItem, CartItemRequest request);
+    void updateQuantity(CartItem cartItem, Integer quantity);
+
+    CartItem changeVariant(CartItem cartItem, Long targetProductVariantId);
 
     List<CartItem> getSelectedCartItemEntitiesForShop(Long userId, Long shopId);
 }
```

<a id="file-22"></a>

### 22. src/main/java/com/example/demo/cart/service/CartService.java

Tách contract quantity và variant ở service cấp cart; trả response riêng cho variant.

**Chỉnh sửa · +6 / −1 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/service/CartService.java)

```diff
--- a/src/main/java/com/example/demo/cart/service/CartService.java
+++ b/src/main/java/com/example/demo/cart/service/CartService.java
@@ -1,7 +1,10 @@
 package com.example.demo.cart.service;
 
 import com.example.demo.cart.dto.request.CartItemRequest;
+import com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest;
+import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
+import com.example.demo.cart.dto.response.ChangeCartItemVariantResponse;
 import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
 import com.example.demo.cart.dto.request.CartShopVoucherRequest;
 import com.example.demo.cart.dto.request.CheckoutRequest;
 import com.example.demo.cart.dto.request.SelectionRequest;
@@ -14,9 +17,11 @@
     CartResponse getCart(Long userId);
 
     CartResponse addCartItem(Long userId, @NotNull @Valid CartItemRequest cartItemRequest);
 
-    CartResponse updateCartItem(Long userId, Long itemId, CartItemRequest cartItemRequest);
+    CartResponse updateCartItemQuantity(Long userId, Long itemId, UpdateCartItemQuantityRequest request);
+
+    ChangeCartItemVariantResponse changeCartItemVariant(Long userId, Long itemId, ChangeCartItemVariantRequest request);
 
     void deleteCartItem(Long userId, Long itemId);
 
     CartResponse updateItemSelection(Long userId, Long itemId, SelectionRequest selectionRequest);
```

<a id="file-23"></a>

### 23. src/main/java/com/example/demo/cart/service/impl/CartItemServiceImpl.java

Quantity gán số lượng tuyệt đối sau validate. Variant khác reset 1, merge giữ target và xóa source; cùng variant validate stock theo quantity hiện tại rồi no-op.

**Chỉnh sửa · +24 / −26 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/service/impl/CartItemServiceImpl.java)

```diff
--- a/src/main/java/com/example/demo/cart/service/impl/CartItemServiceImpl.java
+++ b/src/main/java/com/example/demo/cart/service/impl/CartItemServiceImpl.java
@@ -71,37 +71,35 @@
     }
 
     @Override
     @Transactional
-    public void updateCartItem(CartItem cartItem, CartItemRequest request) {
-        Long targetVariantId = request.getProductVariantId() == null
-            ? cartItem.getProductVariant().getId()
-            : request.getProductVariantId();
-        ProductVariant targetVariant = productVariantService.getProductVariantEntity(targetVariantId);
+    public void updateQuantity(CartItem item, Integer quantity) {
+        ProductVariant variant = productVariantService.getProductVariantEntity(item.getProductVariant().getId());
+        productVariantService.validateQuantity(variant, quantity);
+        item.setQuantity(quantity);
+    }
 
-        if (cartItem.getProductVariant().getId().equals(targetVariantId)) {
-            productVariantService.validateQuantity(targetVariant, request.getQuantity());
-            cartItem.setQuantity(request.getQuantity());
-            return;
+    @Override
+    @Transactional
+    public CartItem changeVariant(CartItem item, Long targetProductVariantId) {
+        ProductVariant target = productVariantService.getProductVariantEntity(targetProductVariantId);
+        if (item.getProductVariant().getId().equals(targetProductVariantId)) {
+            // A fresh same-target command is a validated no-op, not a quantity reset.
+            productVariantService.validateQuantity(target, item.getQuantity());
+            return item;
         }
-
-        // Eligibility is checked by the getter above; validate stock before any mutation.
-        productVariantService.validateQuantity(targetVariant, VARIANT_CHANGE_QUANTITY);
-        CartItem existingItem = repository
-            .findByCartUserIdAndProductVariantId(
-                cartItem.getCart().getUser().getId(),
-                targetVariantId
-            )
-            .orElse(null);
-        if (existingItem != null) {
-            existingItem.setQuantity(VARIANT_CHANGE_QUANTITY);
-            repository.save(existingItem);
-            deleteCartItem(cartItem);
-            return;
+        productVariantService.validateQuantity(target, VARIANT_CHANGE_QUANTITY);
+        CartItem existing = repository.findByCartUserIdAndProductVariantId(
+            item.getCart().getUser().getId(), targetProductVariantId).orElse(null);
+        if (existing != null) {
+            existing.setQuantity(VARIANT_CHANGE_QUANTITY);
+            repository.save(existing);
+            deleteCartItem(item);
+            return existing;
         }
-
-        cartItem.setProductVariant(targetVariant);
-        cartItem.setQuantity(VARIANT_CHANGE_QUANTITY);
+        item.setProductVariant(target);
+        item.setQuantity(VARIANT_CHANGE_QUANTITY);
+        return item;
     }
 
     @Override
     @Transactional(readOnly = true)
```

<a id="file-24"></a>

### 24. src/main/java/com/example/demo/cart/service/impl/CartServiceImpl.java

Cả quantity và variant dùng Cart lock hiện có; variant dựng source/result/merged/cart. Giữ các business service và transaction domain hiện có.

**Chỉnh sửa · +18 / −5 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/cart/service/impl/CartServiceImpl.java)

```diff
--- a/src/main/java/com/example/demo/cart/service/impl/CartServiceImpl.java
+++ b/src/main/java/com/example/demo/cart/service/impl/CartServiceImpl.java
@@ -1,8 +1,11 @@
 package com.example.demo.cart.service.impl;
 
 import com.example.demo.cart.converter.CartConverter;
 import com.example.demo.cart.dto.request.CartItemRequest;
+import com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest;
+import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
+import com.example.demo.cart.dto.response.ChangeCartItemVariantResponse;
 import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
 import com.example.demo.cart.dto.request.CartShopVoucherRequest;
 import com.example.demo.cart.dto.request.CheckoutRequest;
 import com.example.demo.cart.dto.request.SelectionRequest;
@@ -85,13 +88,23 @@
     }
 
     @Override
     @Transactional
-    public CartResponse updateCartItem(Long userId, Long itemId, CartItemRequest request) {
-        Cart cart = getCartEntityForUpdate(userId);
-        CartItem cartItem = cartItemService.getCartItemEntity(userId, itemId);
-        cartItemService.updateCartItem(cartItem, request);
-        return buildCartResponse(cart);
+    public CartResponse updateCartItemQuantity(Long userId, Long itemId, UpdateCartItemQuantityRequest request) {
+        Cart cart = getCartEntityForUpdate(userId);
+        cartItemService.updateQuantity(cartItemService.getCartItemEntity(userId, itemId), request.getQuantity());
+        return buildCartResponse(cart);
+    }
+
+    @Override
+    @Transactional
+    public ChangeCartItemVariantResponse changeCartItemVariant(Long userId, Long itemId,
+        ChangeCartItemVariantRequest request) {
+        Cart cart = getCartEntityForUpdate(userId);
+        CartItem result = cartItemService.changeVariant(cartItemService.getCartItemEntity(userId, itemId),
+            request.getTargetProductVariantId());
+        return new ChangeCartItemVariantResponse(itemId, result.getId(), !itemId.equals(result.getId()),
+            buildCartResponse(cart));
     }
 
     @Override
     @Transactional
```

<a id="file-25"></a>

### 25. src/main/java/com/example/demo/auth/application/PasswordCommandApplicationService.java

Adapter password đưa current/new password vào HMAC tạm thời, gọi service trong transaction do executor sở hữu và chụp response 204 rỗng; replay bỏ kiểm tra old password đã lỗi thời.

**Tạo mới · +32 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/auth/application/PasswordCommandApplicationService.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/auth/application/PasswordCommandApplicationService.java
@@ -0,0 +1,32 @@
+package com.example.demo.auth.application;
+
+import com.example.demo.auth.dto.request.ChangePasswordRequest;
+import com.example.demo.auth.service.AuthService;
+import com.example.demo.idempotency.application.CurrentAuthorization;
+import com.example.demo.idempotency.application.IdempotencyExecutor;
+import com.example.demo.idempotency.application.ProtectedOperation;
+import com.example.demo.idempotency.application.OperationInputs;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import java.util.Map;
+import lombok.RequiredArgsConstructor;
+import org.springframework.http.HttpHeaders;
+import org.springframework.http.ResponseEntity;
+import org.springframework.stereotype.Service;
+
+@Service
+@RequiredArgsConstructor
+public class PasswordCommandApplicationService {
+    private final IdempotencyExecutor executor;
+    private final CurrentAuthorization authorization;
+    private final SnapshotSerializer snapshots;
+    private final AuthService authentication;
+
+    public ResponseEntity<byte[]> change(Long principal, ChangePasswordRequest request, HttpHeaders headers) {
+        return executor.execute(principal, ProtectedOperation.CHANGE_PASSWORD, headers.get("Idempotency-Key"),
+            OperationInputs.of("currentPassword", request.getCurrentPassword(), "newPassword", request.getNewPassword()),
+            () -> authorization.check(principal, ProtectedOperation.CHANGE_PASSWORD), () -> {
+                authentication.changePassword(principal, request);
+                return snapshots.snapshot(204, null, Map.of());
+            }).toResponse();
+    }
+}
```

<a id="file-26"></a>

### 26. src/main/java/com/example/demo/auth/controller/AuthenticationController.java

Chỉ route PUT password đi qua adapter trả snapshot bytes và khai báo header OpenAPI. Login/register/refresh tiếp tục đường xử lý cũ.

**Chỉnh sửa · +22 / −7 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/auth/controller/AuthenticationController.java)

```diff
--- a/src/main/java/com/example/demo/auth/controller/AuthenticationController.java
+++ b/src/main/java/com/example/demo/auth/controller/AuthenticationController.java
@@ -1,6 +1,16 @@
 package com.example.demo.auth.controller;
 
+import io.swagger.v3.oas.annotations.Operation;
+import io.swagger.v3.oas.annotations.Parameter;
+import io.swagger.v3.oas.annotations.enums.ParameterIn;
+import io.swagger.v3.oas.annotations.media.Content;
+import io.swagger.v3.oas.annotations.media.Schema;
+import io.swagger.v3.oas.annotations.responses.ApiResponse;
+
+import com.example.demo.auth.application.PasswordCommandApplicationService;
+import org.springframework.http.HttpHeaders;
+import org.springframework.web.bind.annotation.RequestHeader;
 import com.example.demo.auth.dto.request.ChangePasswordRequest;
 import com.example.demo.auth.dto.request.LoginRequest;
 import com.example.demo.auth.dto.request.RegisterRequest;
 import com.example.demo.auth.dto.response.SessionResponse;
@@ -44,9 +54,12 @@
 
     private final AuthService authService;
     private final JwtCookieService jwtCookieService;
 
-    public AuthenticationController(AuthService authService, JwtCookieService jwtCookieService) {
+    private final PasswordCommandApplicationService passwordCommands;
+
+    public AuthenticationController(AuthService authService, JwtCookieService jwtCookieService, PasswordCommandApplicationService passwordCommands) {
+        this.passwordCommands = passwordCommands;
         this.authService = authService;
         this.jwtCookieService = jwtCookieService;
     }
 
@@ -107,16 +120,18 @@
         authService.logoutSession(JwtUtils.getUserId(jwt), sessionId);
         return ResponseEntity.noContent().build();
     }
 
+    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
+        required = true, description = "Reuse the same key for the same logical command; success-only replay",
+        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
+    @ApiResponse(responseCode = "204", description = "Original committed empty success", content = @Content)
     @PutMapping("/password")
-    public ResponseEntity<Void> changePassword(
-        @AuthenticationPrincipal Jwt jwt,
-        @Valid @RequestBody ChangePasswordRequest changePasswordRequest
+    public ResponseEntity<byte[]> changePassword(
+        @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest changePasswordRequest,
+        @RequestHeader HttpHeaders headers
     ) {
-        Long userId = JwtUtils.getUserId(jwt);
-        authService.changePassword(userId, changePasswordRequest);
-        return ResponseEntity.noContent().build();
+        return passwordCommands.change(JwtUtils.getUserId(jwt), changePasswordRequest, headers);
     }
 
     @PostMapping("/refresh")
     public ResponseEntity<Void> refreshAccessToken(HttpServletRequest request, HttpServletResponse servletResponse) {
```

<a id="file-27"></a>

### 27. src/main/java/com/example/demo/engagement/application/ReviewCommandApplicationService.java

Fingerprint cả order/item ID, rating/comment và imageIds chuẩn hóa nhưng giữ thứ tự. Guard ownership riêng; replay không chạy lại điều kiện chưa-review/reviewable.

**Tạo mới · +38 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/engagement/application/ReviewCommandApplicationService.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/engagement/application/ReviewCommandApplicationService.java
@@ -0,0 +1,38 @@
+package com.example.demo.engagement.application;
+
+import com.example.demo.engagement.dto.request.ReviewRequest;
+import com.example.demo.engagement.service.ReviewService;
+import com.example.demo.idempotency.application.CurrentAuthorization;
+import com.example.demo.idempotency.application.IdempotencyExecutor;
+import com.example.demo.idempotency.application.ProtectedOperation;
+import com.example.demo.idempotency.application.OperationInputs;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import com.example.demo.order.service.OrderItemService;
+import java.util.List;
+import java.util.Map;
+import lombok.RequiredArgsConstructor;
+import org.springframework.http.HttpHeaders;
+import org.springframework.http.ResponseEntity;
+import org.springframework.stereotype.Service;
+
+@Service
+@RequiredArgsConstructor
+public class ReviewCommandApplicationService {
+    private final IdempotencyExecutor executor;
+    private final CurrentAuthorization authorization;
+    private final SnapshotSerializer snapshots;
+    private final ReviewService reviews;
+    private final OrderItemService orderItems;
+
+    public ResponseEntity<byte[]> create(Long principal, Long orderId, Long itemId,
+        ReviewRequest request, HttpHeaders headers) {
+        return executor.execute(principal, ProtectedOperation.CREATE_REVIEW, headers.get("Idempotency-Key"),
+            OperationInputs.of("orderId", orderId, "orderItemId", itemId, "rating", request.getRating(),
+                "comment", request.getComment(), "imageIds", request.getImageIds() == null ? List.of() : request.getImageIds()),
+            () -> {
+                authorization.check(principal, ProtectedOperation.CREATE_REVIEW);
+                orderItems.getOrderItemEntity(principal, orderId, itemId); // No duplicate/reviewable-state validation.
+            }, () -> snapshots.snapshot(200, reviews.createReview(principal, orderId, itemId, request), Map.of()))
+            .toResponse();
+    }
+}
```

<a id="file-28"></a>

### 28. src/main/java/com/example/demo/engagement/controller/OrderItemReviewController.java

POST tạo review đi qua adapter/snapshot và bắt buộc key. Route sửa review giữ ngoài generic engine.

**Chỉnh sửa · +23 / −14 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/engagement/controller/OrderItemReviewController.java)

```diff
--- a/src/main/java/com/example/demo/engagement/controller/OrderItemReviewController.java
+++ b/src/main/java/com/example/demo/engagement/controller/OrderItemReviewController.java
@@ -1,6 +1,16 @@
 package com.example.demo.engagement.controller;
 
+import io.swagger.v3.oas.annotations.Operation;
+import io.swagger.v3.oas.annotations.Parameter;
+import io.swagger.v3.oas.annotations.enums.ParameterIn;
+import io.swagger.v3.oas.annotations.media.Content;
+import io.swagger.v3.oas.annotations.media.Schema;
+import io.swagger.v3.oas.annotations.responses.ApiResponse;
+
+import com.example.demo.engagement.application.ReviewCommandApplicationService;
+import org.springframework.http.HttpHeaders;
+import org.springframework.web.bind.annotation.RequestHeader;
 import com.example.demo.auth.util.JwtUtils;
 import com.example.demo.engagement.dto.request.ReviewRequest;
 import com.example.demo.engagement.dto.response.ReviewResponse;
 import com.example.demo.engagement.service.ReviewService;
@@ -22,27 +32,26 @@
 public class OrderItemReviewController {
 
     private final ReviewService reviewService;
 
-    public OrderItemReviewController(ReviewService reviewService) {
+    private final ReviewCommandApplicationService reviewCommands;
+
+    public OrderItemReviewController(ReviewService reviewService, ReviewCommandApplicationService reviewCommands) {
+        this.reviewCommands = reviewCommands;
         this.reviewService = reviewService;
     }
 
+    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
+        required = true, description = "Reuse the same key for the same logical command; success-only replay",
+        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
+    @ApiResponse(responseCode = "200", description = "Original committed success",
+        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReviewResponse.class)))
     @PostMapping
-    public ResponseEntity<ReviewResponse> createReview(
-        @AuthenticationPrincipal Jwt jwt,
-        @PathVariable Long orderId,
-        @PathVariable Long orderItemId,
-        @Valid @RequestBody ReviewRequest reviewRequest
+    public ResponseEntity<byte[]> createReview(
+        @AuthenticationPrincipal Jwt jwt, @PathVariable Long orderId, @PathVariable Long orderItemId,
+        @Valid @RequestBody ReviewRequest reviewRequest, @RequestHeader HttpHeaders headers
     ) {
-        Long userId = JwtUtils.getUserId(jwt);
-        ReviewResponse response = reviewService.createReview(
-            userId,
-            orderId,
-            orderItemId,
-            reviewRequest
-        );
-        return ResponseEntity.ok(response);
+        return reviewCommands.create(JwtUtils.getUserId(jwt), orderId, orderItemId, reviewRequest, headers);
     }
 
     @PutMapping
     public ResponseEntity<ReviewResponse> updateReview(
```

<a id="file-29"></a>

### 29. src/main/java/com/example/demo/order/application/OrderCommandApplicationService.java

Adapter pay fingerprint orderId, guard quyền/ownership hiện tại rồi gọi payment simulation; replay response 200 rỗng không chạy lại pending-state validation.

**Tạo mới · +32 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/order/application/OrderCommandApplicationService.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/order/application/OrderCommandApplicationService.java
@@ -0,0 +1,32 @@
+package com.example.demo.order.application;
+
+import com.example.demo.idempotency.application.CurrentAuthorization;
+import com.example.demo.idempotency.application.IdempotencyExecutor;
+import com.example.demo.idempotency.application.ProtectedOperation;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import com.example.demo.order.service.OrderService;
+import java.util.Map;
+import lombok.RequiredArgsConstructor;
+import org.springframework.http.HttpHeaders;
+import org.springframework.http.ResponseEntity;
+import org.springframework.stereotype.Service;
+
+@Service
+@RequiredArgsConstructor
+public class OrderCommandApplicationService {
+    private final IdempotencyExecutor executor;
+    private final CurrentAuthorization authorization;
+    private final SnapshotSerializer snapshots;
+    private final OrderService orders;
+
+    public ResponseEntity<byte[]> pay(Long principal, Long orderId, HttpHeaders headers) {
+        return executor.execute(principal, ProtectedOperation.PAY, headers.get("Idempotency-Key"),
+            Map.of("orderId", orderId), () -> {
+                authorization.check(principal, ProtectedOperation.PAY);
+                orders.getOrderEntity(principal, orderId); // Ownership only, not payable-state validation.
+            }, () -> {
+                orders.payForOrder(principal, orderId);
+                return snapshots.snapshot(200, null, Map.of());
+            }).toResponse();
+    }
+}
```

<a id="file-30"></a>

### 30. src/main/java/com/example/demo/order/controller/OrderController.java

Pay chuyển sang adapter keyed và snapshot bytes; các operation order khác giữ contract hiện có.

**Chỉnh sửa · +21 / −7 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/order/controller/OrderController.java)

```diff
--- a/src/main/java/com/example/demo/order/controller/OrderController.java
+++ b/src/main/java/com/example/demo/order/controller/OrderController.java
@@ -1,6 +1,16 @@
 package com.example.demo.order.controller;
 
+import io.swagger.v3.oas.annotations.Operation;
+import io.swagger.v3.oas.annotations.Parameter;
+import io.swagger.v3.oas.annotations.enums.ParameterIn;
+import io.swagger.v3.oas.annotations.media.Content;
+import io.swagger.v3.oas.annotations.media.Schema;
+import io.swagger.v3.oas.annotations.responses.ApiResponse;
+
+import com.example.demo.order.application.OrderCommandApplicationService;
+import org.springframework.http.HttpHeaders;
+import org.springframework.web.bind.annotation.RequestHeader;
 import com.example.demo.auth.util.JwtUtils;
 import com.example.demo.common.pagination.PaginationSupport;
 import com.example.demo.common.response.PageResponse;
 import com.example.demo.order.dto.response.OrderResponse;
@@ -32,9 +42,12 @@
     );
 
     private final OrderService orderService;
 
-    public OrderController(OrderService orderService) {
+    private final OrderCommandApplicationService orderCommands;
+
+    public OrderController(OrderService orderService, OrderCommandApplicationService orderCommands) {
+        this.orderCommands = orderCommands;
         this.orderService = orderService;
     }
 
     @GetMapping
@@ -65,15 +78,16 @@
         orderService.confirmReceipt(JwtUtils.getUserId(jwt), orderId);
         return ResponseEntity.noContent().build();
     }
 
+    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
+        required = true, description = "Reuse the same key for the same logical command; success-only replay",
+        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
+    @ApiResponse(responseCode = "200", description = "Original committed empty success", content = @Content)
     @PostMapping("/{orderId}/pay")
     @PreAuthorize("hasAuthority('ORDER_MANAGE') and hasAuthority('PAYMENT_MANAGE')")
-    public ResponseEntity<Void> payForOrder(
-        @AuthenticationPrincipal Jwt jwt,
-        @PathVariable Long orderId
+    public ResponseEntity<byte[]> payForOrder(
+        @AuthenticationPrincipal Jwt jwt, @PathVariable Long orderId, @RequestHeader HttpHeaders headers
     ) {
-        Long userId = JwtUtils.getUserId(jwt);
-        orderService.payForOrder(userId, orderId);
-        return ResponseEntity.ok().build();
+        return orderCommands.pay(JwtUtils.getUserId(jwt), orderId, headers);
     }
 }
```

<a id="file-31"></a>

### 31. src/main/java/com/example/demo/user/application/AddressCommandApplicationService.java

Adapter create chuẩn hóa isDefault null/omitted thành false; lưu response 201 cùng Location gốc trong cùng transaction.

**Tạo mới · +36 / −0 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/user/application/AddressCommandApplicationService.java)

```diff
--- /dev/null
+++ b/src/main/java/com/example/demo/user/application/AddressCommandApplicationService.java
@@ -0,0 +1,36 @@
+package com.example.demo.user.application;
+
+import com.example.demo.idempotency.application.CurrentAuthorization;
+import com.example.demo.idempotency.application.IdempotencyExecutor;
+import com.example.demo.idempotency.application.ProtectedOperation;
+import com.example.demo.idempotency.application.OperationInputs;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import com.example.demo.user.dto.request.AddressRequest;
+import com.example.demo.user.dto.response.AddressResponse;
+import com.example.demo.user.service.AddressService;
+import java.util.List;
+import java.util.Map;
+import lombok.RequiredArgsConstructor;
+import org.springframework.http.HttpHeaders;
+import org.springframework.http.ResponseEntity;
+import org.springframework.stereotype.Service;
+
+@Service
+@RequiredArgsConstructor
+public class AddressCommandApplicationService {
+    private final IdempotencyExecutor executor;
+    private final CurrentAuthorization authorization;
+    private final SnapshotSerializer snapshots;
+    private final AddressService addresses;
+
+    public ResponseEntity<byte[]> create(Long principal, AddressRequest request, HttpHeaders headers) {
+        return executor.execute(principal, ProtectedOperation.CREATE_ADDRESS, headers.get("Idempotency-Key"),
+            OperationInputs.of("recipientName", request.getRecipientName(), "recipientPhone", request.getRecipientPhone(),
+                "addressText", request.getAddressText(), "isDefault", Boolean.TRUE.equals(request.getIsDefault())),
+            () -> authorization.check(principal, ProtectedOperation.CREATE_ADDRESS), () -> {
+                AddressResponse response = addresses.createAddress(principal, request);
+                return snapshots.snapshot(201, response,
+                    Map.of(HttpHeaders.LOCATION, List.of("/api/me/addresses/" + response.getId())));
+            }).toResponse();
+    }
+}
```

<a id="file-32"></a>

### 32. src/main/java/com/example/demo/user/controller/AddressController.java

POST address bắt buộc key và trả snapshot từ adapter; giữ các API đọc/sửa/xóa ngoài scope.

**Chỉnh sửa · +23 / −7 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/user/controller/AddressController.java)

```diff
--- a/src/main/java/com/example/demo/user/controller/AddressController.java
+++ b/src/main/java/com/example/demo/user/controller/AddressController.java
@@ -1,6 +1,16 @@
 package com.example.demo.user.controller;
 
+import io.swagger.v3.oas.annotations.Operation;
+import io.swagger.v3.oas.annotations.Parameter;
+import io.swagger.v3.oas.annotations.enums.ParameterIn;
+import io.swagger.v3.oas.annotations.media.Content;
+import io.swagger.v3.oas.annotations.media.Schema;
+import io.swagger.v3.oas.annotations.responses.ApiResponse;
+
+import com.example.demo.user.application.AddressCommandApplicationService;
+import org.springframework.http.HttpHeaders;
+import org.springframework.web.bind.annotation.RequestHeader;
 import com.example.demo.auth.util.JwtUtils;
 import com.example.demo.user.dto.request.AddressRequest;
 import com.example.demo.user.dto.response.AddressResponse;
 import com.example.demo.user.service.AddressService;
@@ -26,20 +36,26 @@
 public class AddressController {
 
     private final AddressService addressService;
 
-    public AddressController(AddressService addressService) {
+    private final AddressCommandApplicationService addressCommands;
+
+    public AddressController(AddressService addressService, AddressCommandApplicationService addressCommands) {
+        this.addressCommands = addressCommands;
         this.addressService = addressService;
     }
 
+    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
+        required = true, description = "Reuse the same key for the same logical command; success-only replay",
+        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
+    @ApiResponse(responseCode = "201", description = "Original committed success",
+        content = @Content(mediaType = "application/json", schema = @Schema(implementation = AddressResponse.class)))
     @PostMapping
-    public ResponseEntity<AddressResponse> createAddress(
-        @AuthenticationPrincipal Jwt jwt,
-        @Valid @RequestBody AddressRequest addressRequest
+    public ResponseEntity<byte[]> createAddress(
+        @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddressRequest addressRequest,
+        @RequestHeader HttpHeaders headers
     ) {
-        Long userId = JwtUtils.getUserId(jwt);
-        AddressResponse response = addressService.createAddress(userId, addressRequest);
-        return ResponseEntity.created(URI.create("/api/me/addresses/" + response.getId())).body(response);
+        return addressCommands.create(JwtUtils.getUserId(jwt), addressRequest, headers);
     }
 
     @GetMapping
     public ResponseEntity<List<AddressResponse>> getAddresses(@AuthenticationPrincipal Jwt jwt) {
```

<a id="file-33"></a>

### 33. compose.dev.yml

Yêu cầu cấp HMAC key qua môi trường; ánh xạ active key ID và keyring vào Spring. Không thêm giá trị secret thật.

**Chỉnh sửa · +3 / −0 dòng** · [Mở file hiện tại](../compose.dev.yml)

```diff
--- a/compose.dev.yml
+++ b/compose.dev.yml
@@ -59,8 +59,11 @@
       # Backend owns schema migrations; the host import script waits for startup.
       SPRING_FLYWAY_ENABLED: "true"
       SPRING_JPA_HIBERNATE_DDL_AUTO: validate
       JWT_SECRET: ${JWT_SECRET:-local-development-only-jwt-secret-change-before-any-deployment}
+      # Shared verifier across instances; provision out of band, never derive from JWT_SECRET.
+      APP_IDEMPOTENCY_FINGERPRINT_ACTIVE_KEY_ID: v1
+      APP_IDEMPOTENCY_FINGERPRINT_KEYS_V1: ${IDEMPOTENCY_FINGERPRINT_KEY_V1:?A base64 HMAC key of at least 32 bytes is required}
       JWT_ISSUER: projectcv-dev
       JWT_ACCESS_TOKEN_EXPIRATION_SECONDS: ${JWT_ACCESS_TOKEN_EXPIRATION_SECONDS:-900}
       JWT_REFRESH_TOKEN_TTL: ${JWT_REFRESH_TOKEN_TTL:-7d}
       JWT_REFRESH_SESSION_TTL: ${JWT_REFRESH_SESSION_TTL:-30d}
```

<a id="file-34"></a>

### 34. compose.prod.yml

Thêm cùng hợp đồng cấp HMAC key cho production Compose; không triển khai hoặc chạy migration trên DB thật.

**Chỉnh sửa · +3 / −0 dòng** · [Mở file hiện tại](../compose.prod.yml)

```diff
--- a/compose.prod.yml
+++ b/compose.prod.yml
@@ -38,8 +38,11 @@
       SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/${POSTGRES_DB}
       SPRING_DATASOURCE_USERNAME: ${POSTGRES_USER}
       SPRING_DATASOURCE_PASSWORD: ${POSTGRES_PASSWORD}
       JWT_SECRET: ${JWT_SECRET:?JWT_SECRET is required}
+      # Shared verifier across instances; provision out of band, never derive from JWT_SECRET.
+      APP_IDEMPOTENCY_FINGERPRINT_ACTIVE_KEY_ID: v1
+      APP_IDEMPOTENCY_FINGERPRINT_KEYS_V1: ${IDEMPOTENCY_FINGERPRINT_KEY_V1:?A base64 HMAC key of at least 32 bytes is required}
       JWT_ISSUER: ${JWT_ISSUER:-projectcv}
       JWT_ACCESS_TOKEN_EXPIRATION_SECONDS: ${JWT_ACCESS_TOKEN_EXPIRATION_SECONDS:-900}
       JWT_REFRESH_TOKEN_TTL: ${JWT_REFRESH_TOKEN_TTL:-7d}
       JWT_REFRESH_SESSION_TTL: ${JWT_REFRESH_SESSION_TTL:-30d}
```

<a id="file-35"></a>

### 35. postman/ProjectCV.import.postman_collection.json

Đổi mixed cart PUT thành quantity PUT; thêm variant POST và header key trên đúng sáu operation. Thêm biến idempotencyKey, không tự đổi key khi resend.

**Chỉnh sửa · +94 / −5 dòng** · [Mở file hiện tại](../postman/ProjectCV.import.postman_collection.json)

```diff
--- a/postman/ProjectCV.import.postman_collection.json
+++ b/postman/ProjectCV.import.postman_collection.json
@@ -46,8 +46,14 @@
                   },
                   {
                     "key": "Content-Type",
                     "value": "application/json"
+                  },
+                  {
+                    "key": "Idempotency-Key",
+                    "value": "{{idempotencyKey}}",
+                    "type": "text",
+                    "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
                   }
                 ],
                 "url": {
                   "raw": "{{baseUrl}}/api/me/addresses",
@@ -683,8 +689,14 @@
                   },
                   {
                     "key": "X-XSRF-TOKEN",
                     "value": "{{csrfToken}}"
+                  },
+                  {
+                    "key": "Idempotency-Key",
+                    "value": "{{idempotencyKey}}",
+                    "type": "text",
+                    "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
                   }
                 ],
                 "url": {
                   "raw": "{{baseUrl}}/api/me/orders/{{orderId}}/pay",
@@ -934,8 +946,14 @@
                   },
                   {
                     "key": "Content-Type",
                     "value": "application/json"
+                  },
+                  {
+                    "key": "Idempotency-Key",
+                    "value": "{{idempotencyKey}}",
+                    "type": "text",
+                    "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
                   }
                 ],
                 "url": {
                   "raw": "{{baseUrl}}/api/me/orders/{{orderId}}/items/{{orderItemId}}/review",
@@ -1329,9 +1347,9 @@
               },
               "response": []
             },
             {
-              "name": "PUT updateCartItem",
+              "name": "PUT updateCartItemQuantity",
               "request": {
                 "method": "PUT",
                 "header": [
                   {
@@ -1347,24 +1365,76 @@
                     "value": "application/json"
                   }
                 ],
                 "url": {
-                  "raw": "{{baseUrl}}/api/me/cart/items/{{itemId}}",
+                  "raw": "{{baseUrl}}/api/me/cart/items/{{itemId}}/quantity",
                   "host": [
                     "{{baseUrl}}"
                   ],
                   "path": [
                     "api",
                     "me",
                     "cart",
                     "items",
-                    "{{itemId}}"
+                    "{{itemId}}",
+                    "quantity"
                   ]
                 },
                 "description": "Source: com\\example\\demo\\cart\\controller\\CartController.java\nAuthenticate using POST /api/auth/login; access_token cookie is stored by Postman.",
                 "body": {
                   "mode": "raw",
-                  "raw": "{\n  \"quantity\": 1,\n  \"productVariantId\": {{productVariantId}}\n}",
+                  "raw": "{\n  \"quantity\": 1\n}",
+                  "options": {
+                    "raw": {
+                      "language": "json"
+                    }
+                  }
+                }
+              },
+              "response": []
+            },
+            {
+              "name": "POST changeCartItemVariant",
+              "request": {
+                "method": "POST",
+                "header": [
+                  {
+                    "key": "Accept",
+                    "value": "application/json"
+                  },
+                  {
+                    "key": "X-XSRF-TOKEN",
+                    "value": "{{csrfToken}}"
+                  },
+                  {
+                    "key": "Content-Type",
+                    "value": "application/json"
+                  },
+                  {
+                    "key": "Idempotency-Key",
+                    "value": "{{idempotencyKey}}",
+                    "type": "text",
+                    "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
+                  }
+                ],
+                "url": {
+                  "raw": "{{baseUrl}}/api/me/cart/items/{{itemId}}/change-variant",
+                  "host": [
+                    "{{baseUrl}}"
+                  ],
+                  "path": [
+                    "api",
+                    "me",
+                    "cart",
+                    "items",
+                    "{{itemId}}",
+                    "change-variant"
+                  ]
+                },
+                "description": "Source: com\\example\\demo\\cart\\controller\\CartController.java\nAuthenticate using POST /api/auth/login; access_token cookie is stored by Postman.",
+                "body": {
+                  "mode": "raw",
+                  "raw": "{\n  \"targetProductVariantId\": {{productVariantId}}\n}",
                   "options": {
                     "raw": {
                       "language": "json"
                     }
@@ -1657,8 +1727,14 @@
                   },
                   {
                     "key": "Content-Type",
                     "value": "application/json"
+                  },
+                  {
+                    "key": "Idempotency-Key",
+                    "value": "{{idempotencyKey}}",
+                    "type": "text",
+                    "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
                   }
                 ],
                 "url": {
                   "raw": "{{baseUrl}}/api/me/cart/checkout",
@@ -1818,8 +1894,14 @@
                   },
                   {
                     "key": "Content-Type",
                     "value": "application/json"
+                  },
+                  {
+                    "key": "Idempotency-Key",
+                    "value": "{{idempotencyKey}}",
+                    "type": "text",
+                    "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
                   }
                 ],
                 "url": {
                   "raw": "{{baseUrl}}/api/auth/password",
@@ -2414,6 +2496,13 @@
           ]
         }
       ]
     }
+  ],
+  "variable": [
+    {
+      "key": "idempotencyKey",
+      "value": "example-command-001",
+      "type": "string"
+    }
   ]
-}
\ No newline at end of file
+}
```

<a id="file-36"></a>

### 36. postman/ProjectCV.postman_collection.json

Đồng bộ collection còn lại với quantity/variant split và sáu header key bắt buộc; giữ key cho cùng ý định gửi lại.

**Chỉnh sửa · +92 / −5 dòng** · [Mở file hiện tại](../postman/ProjectCV.postman_collection.json)

```diff
--- a/postman/ProjectCV.postman_collection.json
+++ b/postman/ProjectCV.postman_collection.json
@@ -93,8 +93,13 @@
     },
     {
       "key": "itemId",
       "value": "1",
+      "type": "string"
+    },
+    {
+      "key": "idempotencyKey",
+      "value": "example-command-001",
       "type": "string"
     }
   ],
   "event": [
@@ -134,8 +139,14 @@
               },
               {
                 "key": "Content-Type",
                 "value": "application/json"
+              },
+              {
+                "key": "Idempotency-Key",
+                "value": "{{idempotencyKey}}",
+                "type": "text",
+                "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
               }
             ],
             "url": {
               "raw": "{{baseUrl}}/api/me/addresses",
@@ -771,8 +782,14 @@
               },
               {
                 "key": "X-XSRF-TOKEN",
                 "value": "{{csrfToken}}"
+              },
+              {
+                "key": "Idempotency-Key",
+                "value": "{{idempotencyKey}}",
+                "type": "text",
+                "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
               }
             ],
             "url": {
               "raw": "{{baseUrl}}/api/me/orders/{{orderId}}/pay",
@@ -1022,8 +1039,14 @@
               },
               {
                 "key": "Content-Type",
                 "value": "application/json"
+              },
+              {
+                "key": "Idempotency-Key",
+                "value": "{{idempotencyKey}}",
+                "type": "text",
+                "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
               }
             ],
             "url": {
               "raw": "{{baseUrl}}/api/me/orders/{{orderId}}/items/{{orderItemId}}/review",
@@ -1417,9 +1440,9 @@
           },
           "response": []
         },
         {
-          "name": "PUT updateCartItem",
+          "name": "PUT updateCartItemQuantity",
           "request": {
             "method": "PUT",
             "header": [
               {
@@ -1435,24 +1458,76 @@
                 "value": "application/json"
               }
             ],
             "url": {
-              "raw": "{{baseUrl}}/api/me/cart/items/{{itemId}}",
+              "raw": "{{baseUrl}}/api/me/cart/items/{{itemId}}/quantity",
               "host": [
                 "{{baseUrl}}"
               ],
               "path": [
                 "api",
                 "me",
                 "cart",
                 "items",
-                "{{itemId}}"
+                "{{itemId}}",
+                "quantity"
               ]
             },
             "description": "Source: com\\example\\demo\\cart\\controller\\CartController.java\nAuthenticate using POST /api/auth/login; access_token cookie is stored by Postman.",
             "body": {
               "mode": "raw",
-              "raw": "{\n  \"quantity\": 1,\n  \"productVariantId\": {{productVariantId}}\n}",
+              "raw": "{\n  \"quantity\": 1\n}",
+              "options": {
+                "raw": {
+                  "language": "json"
+                }
+              }
+            }
+          },
+          "response": []
+        },
+        {
+          "name": "POST changeCartItemVariant",
+          "request": {
+            "method": "POST",
+            "header": [
+              {
+                "key": "Accept",
+                "value": "application/json"
+              },
+              {
+                "key": "X-XSRF-TOKEN",
+                "value": "{{csrfToken}}"
+              },
+              {
+                "key": "Content-Type",
+                "value": "application/json"
+              },
+              {
+                "key": "Idempotency-Key",
+                "value": "{{idempotencyKey}}",
+                "type": "text",
+                "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
+              }
+            ],
+            "url": {
+              "raw": "{{baseUrl}}/api/me/cart/items/{{itemId}}/change-variant",
+              "host": [
+                "{{baseUrl}}"
+              ],
+              "path": [
+                "api",
+                "me",
+                "cart",
+                "items",
+                "{{itemId}}",
+                "change-variant"
+              ]
+            },
+            "description": "Source: com\\example\\demo\\cart\\controller\\CartController.java\nAuthenticate using POST /api/auth/login; access_token cookie is stored by Postman.",
+            "body": {
+              "mode": "raw",
+              "raw": "{\n  \"targetProductVariantId\": {{productVariantId}}\n}",
               "options": {
                 "raw": {
                   "language": "json"
                 }
@@ -1745,8 +1820,14 @@
               },
               {
                 "key": "Content-Type",
                 "value": "application/json"
+              },
+              {
+                "key": "Idempotency-Key",
+                "value": "{{idempotencyKey}}",
+                "type": "text",
+                "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
               }
             ],
             "url": {
               "raw": "{{baseUrl}}/api/me/cart/checkout",
@@ -1906,8 +1987,14 @@
               },
               {
                 "key": "Content-Type",
                 "value": "application/json"
+              },
+              {
+                "key": "Idempotency-Key",
+                "value": "{{idempotencyKey}}",
+                "type": "text",
+                "description": "Reuse for the same logical command. Set a new client key for a new intention; do not regenerate on resend."
               }
             ],
             "url": {
               "raw": "{{baseUrl}}/api/auth/password",
@@ -2501,5 +2588,5 @@
         }
       ]
     }
   ]
-}
\ No newline at end of file
+}
```

<a id="file-37"></a>

### 37. scripts/verify-idempotency.ps1

Script verification tạo POM/output riêng cho mỗi lần chạy, chọn Feature hoặc Regression và PostgreSQL 17/18; không sửa POM chính hoặc bỏ test baseline để tuyên bố full pass.

**Tạo mới · +62 / −0 dòng** · [Mở file hiện tại](../scripts/verify-idempotency.ps1)

```diff
--- /dev/null
+++ b/scripts/verify-idempotency.ps1
@@ -0,0 +1,62 @@
+param(
+    [ValidateSet('postgres:17-alpine', 'postgres:18-alpine')]
+    [string]$PostgresImage = 'postgres:18-alpine',
+    [ValidateSet('Feature', 'Regression')]
+    [string]$Scope = 'Feature'
+)
+$ErrorActionPreference = 'Stop'
+$repositoryRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
+$verificationDirectory = Join-Path $repositoryRoot 'target/idempotency-verification'
+New-Item -ItemType Directory -Path $verificationDirectory -Force | Out-Null
+
+# This is a scoped test project. It does not change pom.xml, exclude/delete existing tests,
+# or establish a full-suite pass. Run the primary Maven verify separately; see the report.
+[xml]$verificationPom = Get-Content -LiteralPath (Join-Path $repositoryRoot 'pom.xml') -Raw
+$namespaceUri = 'http://maven.apache.org/POM/4.0.0'
+$namespaces = [System.Xml.XmlNamespaceManager]::new($verificationPom.NameTable)
+$namespaces.AddNamespace('m', $namespaceUri)
+$build = $verificationPom.SelectSingleNode('/m:project/m:build', $namespaces)
+function Add-ValueElement($parent, [string]$name, [string]$value) {
+    $element = $verificationPom.CreateElement($name, $namespaceUri)
+    $element.InnerText = $value
+    [void]$parent.AppendChild($element)
+}
+Add-ValueElement $build 'sourceDirectory' (Join-Path $repositoryRoot 'src/main/java')
+Add-ValueElement $build 'testSourceDirectory' (Join-Path $repositoryRoot 'src/test/java')
+# A fresh output directory prevents old JUnit XML/classes from a broader selection
+# being mistaken for results from this run. Preserve earlier evidence without deletion.
+$runDirectory = Join-Path $verificationDirectory ('run-' + [DateTime]::UtcNow.ToString('yyyyMMddHHmmssfff'))
+Add-ValueElement $build 'directory' $runDirectory
+foreach ($resource in @(@('resources', 'resource', 'src/main/resources'), @('testResources', 'testResource', 'src/test/resources'))) {
+    $group = $verificationPom.CreateElement($resource[0], $namespaceUri)
+    $entry = $verificationPom.CreateElement($resource[1], $namespaceUri)
+    Add-ValueElement $entry 'directory' (Join-Path $repositoryRoot $resource[2])
+    [void]$group.AppendChild($entry)
+    [void]$build.AppendChild($group)
+}
+$config = $verificationPom.SelectSingleNode("//m:execution[m:id='default-testCompile']/m:configuration", $namespaces)
+if ($null -eq $config) { throw 'Expected compiler test execution was not found; inspect the primary POM.' }
+$includes = $verificationPom.CreateElement('testIncludes', $namespaceUri)
+foreach ($pattern in @('**/idempotency/**/*.java', '**/config/*.java', '**/fixture/**/*.java', '**/testdata/**/*.java',
+    '**/cart/**/*.java', '**/order/**/*.java', '**/payment/**/*.java', '**/engagement/**/*.java',
+    '**/user/controller/AddressController*.java', '**/user/service/AddressService*.java',
+    '**/auth/controller/AuthenticationController*.java', '**/e2e/*.java', '**/ratelimit/InitialRateLimitConfigTest.java')) {
+    Add-ValueElement $includes 'testInclude' $pattern
+}
+[void]$config.AppendChild($includes)
+$pomPath = Join-Path $verificationDirectory 'pom.xml'
+$verificationPom.Save($pomPath)
+$unitTests = 'Idempotency*Test'
+$integrationTests = '*Idempotency*IT,CartCommandControllerIT,ProtectedOperationsControllerIT'
+if ($Scope -eq 'Regression') {
+    $unitTests += ',CartItemServiceImplTest,CartServiceImplTest,CartControllerTest,OrderControllerTest,AddressControllerTest,OrderItemReviewControllerTest,AuthenticationControllerTest,InitialRateLimitConfigTest'
+    $integrationTests += ',CartControllerIT,CartItemServiceIT,CartServiceIT,OrderControllerIT,AddressControllerIT,OrderItemReviewControllerIT,AuthenticationControllerIT,CheckoutPaymentFlowIT'
+}
+Push-Location -LiteralPath $repositoryRoot
+try {
+    & (Join-Path $repositoryRoot 'mvnw.cmd') -B -f $pomPath "-Dtest=$unitTests" "-Dit.test=$integrationTests" "-Dtest.postgres.image=$PostgresImage" verify
+    $verificationExitCode = $LASTEXITCODE
+} finally {
+    Pop-Location
+}
+exit $verificationExitCode
```

<a id="file-38"></a>

### 38. src/main/java/com/example/demo/auth/config/CorsConfig.java

Expose thêm Location để trình duyệt đọc được kết quả tạo address; giữ Retry-After và chính sách credentials hiện có.

**Chỉnh sửa · +1 / −1 dòng** · [Mở file hiện tại](../src/main/java/com/example/demo/auth/config/CorsConfig.java)

```diff
--- a/src/main/java/com/example/demo/auth/config/CorsConfig.java
+++ b/src/main/java/com/example/demo/auth/config/CorsConfig.java
@@ -21,9 +21,9 @@
         configuration.setAllowedMethods(
             List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD")
         );
         configuration.setAllowedHeaders(List.of("*"));
-        configuration.setExposedHeaders(List.of(HttpHeaders.RETRY_AFTER));
+        configuration.setExposedHeaders(List.of(HttpHeaders.RETRY_AFTER, HttpHeaders.LOCATION));
         configuration.setAllowCredentials(true);
         configuration.setMaxAge(3600L);
 
         UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
```

<a id="file-39"></a>

### 39. src/main/resources/rate-limits.yml

Chuyển mapping cart mixed PUT sang quantity PUT, thêm variant POST chung endpoint-id/budget cũ; không tăng quota hoặc miễn rate-limit cho replay.

**Chỉnh sửa · +6 / −1 dòng** · [Mở file hiện tại](../src/main/resources/rate-limits.yml)

```diff
--- a/src/main/resources/rate-limits.yml
+++ b/src/main/resources/rate-limits.yml
@@ -188,9 +188,14 @@
         endpoint-id: cart-item
         stage: POST_AUTH
         policies: [cart-item-user]
       - method: PUT
-        pattern: '/api/me/cart/items/{itemId}'
+        pattern: '/api/me/cart/items/{itemId}/quantity'
+        endpoint-id: cart-item
+        stage: POST_AUTH
+        policies: [cart-item-user]
+      - method: POST
+        pattern: '/api/me/cart/items/{itemId}/change-variant'
         endpoint-id: cart-item
         stage: POST_AUTH
         policies: [cart-item-user]
       - method: DELETE
```

<a id="file-40"></a>

### 40. src/test/java/com/example/demo/auth/controller/AuthenticationControllerIT.java

Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật.

**Chỉnh sửa · +8 / −8 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/auth/controller/AuthenticationControllerIT.java)

```diff
--- a/src/test/java/com/example/demo/auth/controller/AuthenticationControllerIT.java
+++ b/src/test/java/com/example/demo/auth/controller/AuthenticationControllerIT.java
@@ -41,9 +41,9 @@
         RegisterRequest request = registration();
 
         MockHttpServletResponse response = mvc
             .perform(
-                withCsrf(post("/api/auth/register"))
+                withCsrf(post("/api/auth/register")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                     .contentType(MediaType.APPLICATION_JSON)
                     .content(objectMapper.writeValueAsString(request))
             )
             .andExpect(status().isCreated())
@@ -82,9 +82,9 @@
             jdbc.queryForObject("SELECT username FROM users WHERE id=?", String.class, id)
         );
 
         mvc.perform(
-            withCsrf(post("/api/auth/register"))
+            withCsrf(post("/api/auth/register")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isConflict());
 
@@ -99,9 +99,9 @@
         RegisterRequest request = registration();
         request.setPassword(password);
 
         mvc.perform(
-            withCsrf(post("/api/auth/register"))
+            withCsrf(post("/api/auth/register")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isBadRequest());
 
@@ -112,9 +112,9 @@
     void login_shouldAuthenticatePersistedCredentialsDespiteStaleCookie() throws Exception {
         LoginRequest request = credentials();
 
         mvc.perform(
-            withCsrf(post("/api/auth/login"))
+            withCsrf(post("/api/auth/login")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(new Cookie("access_token", "expired-token"))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
@@ -128,9 +128,9 @@
         LoginRequest request = credentials();
         request.setPassword("WrongPassword123!");
 
         mvc.perform(
-            withCsrf(post("/api/auth/login"))
+            withCsrf(post("/api/auth/login")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
             .andExpect(status().isUnauthorized())
@@ -148,9 +148,9 @@
 
     @Test
     void logout_shouldExpireCookieEvenWhenOldTokenIsInvalid() throws Exception {
         mvc.perform(
-            withCsrf(post("/api/auth/logout")).cookie(new Cookie("access_token", "invalid"))
+            withCsrf(post("/api/auth/logout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString()).cookie(new Cookie("access_token", "invalid"))
         )
             .andExpect(status().isNoContent())
             .andExpect(cookie().maxAge("access_token", 0))
             .andExpect(cookie().httpOnly("access_token", true));
@@ -168,9 +168,9 @@
         request.setCurrentPassword(login.getPassword());
         request.setNewPassword("NewPassword123!");
 
         mvc.perform(
-            withCsrf(put("/api/auth/password"))
+            withCsrf(put("/api/auth/password")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(user))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isNoContent());
@@ -201,9 +201,9 @@
         request.setCurrentPassword("IncorrectPassword!");
         request.setNewPassword("NewPassword123!");
 
         mvc.perform(
-            withCsrf(put("/api/auth/password"))
+            withCsrf(put("/api/auth/password")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(user))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isBadRequest());
```

<a id="file-41"></a>

### 41. src/test/java/com/example/demo/auth/controller/AuthenticationControllerTest.java

MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB.

**Chỉnh sửa · +15 / −11 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/auth/controller/AuthenticationControllerTest.java)

```diff
--- a/src/test/java/com/example/demo/auth/controller/AuthenticationControllerTest.java
+++ b/src/test/java/com/example/demo/auth/controller/AuthenticationControllerTest.java
@@ -25,9 +25,12 @@
 import com.example.demo.auth.dto.request.RegisterRequest;
 import com.example.demo.auth.exception.InvalidRefreshTokenException;
 import com.example.demo.auth.service.AuthService;
 import com.example.demo.auth.service.JwtCookieService;
-import com.example.demo.config.ControllerTestSupport;
+import com.example.demo.config.IdempotencyControllerTestSupport;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import org.springframework.context.annotation.Import;
+import com.example.demo.auth.application.PasswordCommandApplicationService;
 import org.junit.jupiter.api.Test;
 import org.junit.jupiter.params.ParameterizedTest;
 import org.junit.jupiter.params.provider.NullAndEmptySource;
 import org.junit.jupiter.params.provider.ValueSource;
@@ -36,10 +39,11 @@
 import org.springframework.http.MediaType;
 import org.springframework.security.test.context.TestSecurityContextHolder;
 import org.springframework.test.context.bean.override.mockito.MockitoBean;
 
+@Import({PasswordCommandApplicationService.class, SnapshotSerializer.class})
 @WebMvcTest(AuthenticationController.class)
-class AuthenticationControllerTest extends ControllerTestSupport {
+class AuthenticationControllerTest extends IdempotencyControllerTestSupport {
 
     @MockitoBean
     AuthService authService;
 
@@ -53,9 +57,9 @@
         TestSecurityContextHolder.clearContext();
 
         mvc.perform(
             post("/api/auth/register")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
             .andExpect(status().isCreated())
@@ -76,9 +80,9 @@
         RegisterRequest request = registerRequest();
         request.setPassword("short");
         mvc.perform(
             post("/api/auth/register")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isBadRequest());
 
@@ -92,9 +96,9 @@
         TestSecurityContextHolder.clearContext();
 
         mvc.perform(
             post("/api/auth/login")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
             .andExpect(status().isNoContent())
@@ -117,9 +121,9 @@
         LoginRequest request = loginRequest();
         request.setUsername(username);
         mvc.perform(
             post("/api/auth/login")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isBadRequest());
 
@@ -140,9 +144,9 @@
     }
 
     @Test
     void logout_shouldClearAuthenticationAndCookie() throws Exception {
-        mvc.perform(post("/api/auth/logout").with(csrf())).andExpect(status().isNoContent());
+        mvc.perform(post("/api/auth/logout").with(csrf()).header("Idempotency-Key", "mvc-unit-command")).andExpect(status().isNoContent());
 
         verify(authService).logout(null);
         verify(jwtCookieService).clearTokens(any());
     }
@@ -152,9 +156,9 @@
         when(jwtCookieService.getRefreshToken(any())).thenReturn("refresh-credential");
         when(authService.refresh("refresh-credential")).thenReturn(tokens());
         TestSecurityContextHolder.clearContext();
 
-        mvc.perform(post("/api/auth/refresh").with(csrf()))
+        mvc.perform(post("/api/auth/refresh").with(csrf()).header("Idempotency-Key", "mvc-unit-command"))
             .andExpect(status().isNoContent())
             .andExpect(content().string(""));
 
         verify(authService).refresh("refresh-credential");
@@ -165,9 +169,9 @@
     void refreshAccessToken_shouldReturnUnauthorizedAndClearCookies_whenCredentialIsRejected() throws Exception {
         when(authService.refresh(null)).thenThrow(new InvalidRefreshTokenException());
         TestSecurityContextHolder.clearContext();
 
-        mvc.perform(post("/api/auth/refresh").with(csrf()))
+        mvc.perform(post("/api/auth/refresh").with(csrf()).header("Idempotency-Key", "mvc-unit-command"))
             .andExpect(status().isUnauthorized())
             .andExpect(jsonPath("$.message").value("Refresh token is invalid or expired"));
 
         verify(jwtCookieService).clearTokens(any());
@@ -184,9 +188,9 @@
     void changePassword_shouldBindPasswordsAndUseAuthenticatedUserId() throws Exception {
         ChangePasswordRequest request = changePasswordRequest();
         mvc.perform(
             put("/api/auth/password")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isNoContent());
 
@@ -204,9 +208,9 @@
     void changePassword_shouldRejectAnonymousRequest() throws Exception {
         TestSecurityContextHolder.clearContext();
         mvc.perform(
             put("/api/auth/password")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(changePasswordRequest()))
         ).andExpect(status().isUnauthorized());
 
```

<a id="file-42"></a>

### 42. src/test/java/com/example/demo/cart/controller/CartControllerIT.java

Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật.

**Chỉnh sửa · +36 / −36 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/cart/controller/CartControllerIT.java)

```diff
--- a/src/test/java/com/example/demo/cart/controller/CartControllerIT.java
+++ b/src/test/java/com/example/demo/cart/controller/CartControllerIT.java
@@ -55,9 +55,9 @@
 
     @Test
     void addCartItem_shouldSetQuantityWithoutDuplicateRows() throws Exception {
         mvc.perform(
-            withCsrf(post("/api/me/cart/items"))
+            withCsrf(post("/api/me/cart/items")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(itemRequest(1)))
         )
@@ -79,9 +79,9 @@
     @Test
     void addCartItem_shouldReturnConflictAndPreserveCart_whenMergedQuantityExceedsStock()
         throws Exception {
         mvc.perform(
-            withCsrf(post("/api/me/cart/items"))
+            withCsrf(post("/api/me/cart/items")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(itemRequest(Integer.MAX_VALUE)))
         ).andExpect(status().isConflict());
@@ -95,9 +95,9 @@
     @NullSource
     @ValueSource(ints = { 0, -1 })
     void addCartItem_shouldRejectInvalidQuantityBeforeWriting(Integer quantity) throws Exception {
         mvc.perform(
-            withCsrf(post("/api/me/cart/items"))
+            withCsrf(post("/api/me/cart/items")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(itemRequest(quantity)))
         ).andExpect(status().isBadRequest());
@@ -109,12 +109,12 @@
 
     @Test
     void updateCartItem_shouldCommitReplacementQuantity() throws Exception {
         mvc.perform(
-            withCsrf(put("/api/me/cart/items/{id}", item))
-                .cookie(accessToken(buyer))
-                .contentType(MediaType.APPLICATION_JSON)
-                .content(objectMapper.writeValueAsString(itemRequest(3)))
+            withCsrf(put("/api/me/cart/items/{id}/quantity", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
+                .cookie(accessToken(buyer))
+                .contentType(MediaType.APPLICATION_JSON)
+                .content(objectMapper.writeValueAsString(java.util.Map.of("quantity", 3)))
         )
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.totalQuantity").value(3));
 
@@ -128,12 +128,12 @@
         throws Exception {
         Long other = identities.user(PermissionName.CART_MANAGE);
 
         mvc.perform(
-            withCsrf(put("/api/me/cart/items/{id}", item))
+            withCsrf(put("/api/me/cart/items/{id}/quantity", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(other))
                 .contentType(MediaType.APPLICATION_JSON)
-                .content(objectMapper.writeValueAsString(itemRequest(3)))
+                .content(objectMapper.writeValueAsString(java.util.Map.of("quantity", 3)))
         ).andExpect(status().isNotFound());
 
         assertThat(
             jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
@@ -155,9 +155,9 @@
         SelectionRequest request = new SelectionRequest();
         request.setSelected(false);
 
         mvc.perform(
-            withCsrf(put("/api/me/cart/items/{id}/selection", item))
+            withCsrf(put("/api/me/cart/items/{id}/selection", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
@@ -179,9 +179,9 @@
         SelectionRequest request = new SelectionRequest();
         request.setSelected(selected);
 
         mvc.perform(
-            withCsrf(put("/api/me/cart/selection"))
+            withCsrf(put("/api/me/cart/selection")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isOk());
@@ -202,9 +202,9 @@
         CartPlatformVoucherRequest request = new CartPlatformVoucherRequest();
         request.setPlatformVoucherId(voucher);
 
         mvc.perform(
-            withCsrf(put("/api/me/cart/platform-voucher"))
+            withCsrf(put("/api/me/cart/platform-voucher")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
@@ -246,9 +246,9 @@
         CartShopVoucherRequest request = new CartShopVoucherRequest();
         request.setShopVoucherId(voucher);
 
         mvc.perform(
-            withCsrf(put("/api/me/cart/shops/{shop}/voucher", catalog.shopId()))
+            withCsrf(put("/api/me/cart/shops/{shop}/voucher", catalog.shopId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString()))
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
@@ -297,9 +297,9 @@
         carts.shopVoucher(cart, shop);
         jdbc.update("UPDATE carts SET platform_voucher_id=? WHERE id=?", platform, cart);
 
         mvc.perform(
-            withCsrf(post("/api/me/cart/checkout"))
+            withCsrf(post("/api/me/cart/checkout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(checkoutRequest()))
         )
@@ -355,9 +355,9 @@
         vouchers.allocation(buyer, voucher, 1);
         jdbc.update("UPDATE carts SET platform_voucher_id=? WHERE id=?", voucher, cart);
 
         mvc.perform(
-            withCsrf(post("/api/me/cart/checkout"))
+            withCsrf(post("/api/me/cart/checkout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(checkoutRequest()))
         ).andExpect(status().isConflict());
@@ -391,9 +391,9 @@
         CheckoutRequest request = checkoutRequest();
         request.setAddressId(users.address(other, true));
 
         mvc.perform(
-            withCsrf(post("/api/me/cart/checkout"))
+            withCsrf(post("/api/me/cart/checkout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isNotFound());
@@ -408,9 +408,9 @@
     void checkout_shouldReturnBadRequest_whenNoItemsAreSelected() throws Exception {
         jdbc.update("UPDATE cart_items SET is_selected=false WHERE id=?", item);
 
         mvc.perform(
-            withCsrf(post("/api/me/cart/checkout"))
+            withCsrf(post("/api/me/cart/checkout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(checkoutRequest()))
         ).andExpect(status().isBadRequest());
@@ -420,9 +420,9 @@
 
     @Test
     void addCartItem_shouldRejectMalformedJsonWithoutChangingCart() throws Exception {
         mvc.perform(
-            withCsrf(post("/api/me/cart/items"))
+            withCsrf(post("/api/me/cart/items")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(buyer))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content("{\"quantity\":")
         ).andExpect(status().isBadRequest());
@@ -449,15 +449,15 @@
         CartItemRequest request = itemRequest(4);
         request.setProductVariantId(destination.variantId());
 
         mvc.perform(
-            withCsrf(put("/api/me/cart/items/{id}", item))
-                .cookie(accessToken(buyer))
-                .contentType(MediaType.APPLICATION_JSON)
-                .content(objectMapper.writeValueAsString(request))
-        )
-            .andExpect(status().isOk())
-            .andExpect(jsonPath("$.totalQuantity").value(1));
+            withCsrf(post("/api/me/cart/items/{id}/change-variant", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
+                .cookie(accessToken(buyer))
+                .contentType(MediaType.APPLICATION_JSON)
+                .content(objectMapper.writeValueAsString(java.util.Map.of("targetProductVariantId", request.getProductVariantId())))
+        )
+            .andExpect(status().isOk())
+            .andExpect(jsonPath("$.cart.totalQuantity").value(1));
 
         assertThat(
             jdbc.queryForList("SELECT id FROM cart_items WHERE cart_id=?", Long.class, cart)
         ).containsExactly(target);
@@ -479,15 +479,15 @@
         CartItemRequest request = itemRequest(4);
         request.setProductVariantId(destination.variantId());
 
         mvc.perform(
-            withCsrf(put("/api/me/cart/items/{id}", item))
-                .cookie(accessToken(buyer))
-                .contentType(MediaType.APPLICATION_JSON)
-                .content(objectMapper.writeValueAsString(request))
-        )
-            .andExpect(status().isOk())
-            .andExpect(jsonPath("$.totalQuantity").value(1));
+            withCsrf(post("/api/me/cart/items/{id}/change-variant", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
+                .cookie(accessToken(buyer))
+                .contentType(MediaType.APPLICATION_JSON)
+                .content(objectMapper.writeValueAsString(java.util.Map.of("targetProductVariantId", request.getProductVariantId())))
+        )
+            .andExpect(status().isOk())
+            .andExpect(jsonPath("$.cart.totalQuantity").value(1));
 
         assertThat(
             jdbc.queryForObject(
                 "SELECT product_variant_id FROM cart_items WHERE id=?",
@@ -507,12 +507,12 @@
         CartItemRequest request = itemRequest(6);
         request.setProductVariantId(destination.variantId());
 
         mvc.perform(
-            withCsrf(put("/api/me/cart/items/{id}", item))
-                .cookie(accessToken(buyer))
-                .contentType(MediaType.APPLICATION_JSON)
-                .content(objectMapper.writeValueAsString(request))
+            withCsrf(post("/api/me/cart/items/{id}/change-variant", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
+                .cookie(accessToken(buyer))
+                .contentType(MediaType.APPLICATION_JSON)
+                .content(objectMapper.writeValueAsString(java.util.Map.of("targetProductVariantId", request.getProductVariantId())))
         ).andExpect(status().isConflict());
 
         assertThat(
             jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
```

<a id="file-43"></a>

### 43. src/test/java/com/example/demo/cart/controller/CartControllerTest.java

MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB.

**Chỉnh sửa · +30 / −26 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/cart/controller/CartControllerTest.java)

```diff
--- a/src/test/java/com/example/demo/cart/controller/CartControllerTest.java
+++ b/src/test/java/com/example/demo/cart/controller/CartControllerTest.java
@@ -30,9 +30,12 @@
 import com.example.demo.cart.dto.request.SelectionRequest;
 import com.example.demo.cart.dto.response.CartResponse;
 import com.example.demo.cart.exception.NoSelectedCartItemsException;
 import com.example.demo.cart.service.CartService;
-import com.example.demo.config.ControllerTestSupport;
+import com.example.demo.config.IdempotencyControllerTestSupport;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import org.springframework.context.annotation.Import;
+import com.example.demo.cart.application.CartCommandApplicationService;
 import java.math.BigDecimal;
 import org.junit.jupiter.api.Test;
 import org.junit.jupiter.params.ParameterizedTest;
 import org.junit.jupiter.params.provider.NullSource;
@@ -44,10 +47,11 @@
 import org.springframework.security.test.context.TestSecurityContextHolder;
 import org.springframework.test.context.bean.override.mockito.MockitoBean;
 import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
 
+@Import({CartCommandApplicationService.class, SnapshotSerializer.class})
 @WebMvcTest(CartController.class)
-class CartControllerTest extends ControllerTestSupport {
+class CartControllerTest extends IdempotencyControllerTestSupport {
 
     @MockitoBean
     CartService cartService;
 
@@ -82,9 +86,9 @@
     @Test
     void addCartItem_shouldBindVariantAndQuantity() throws Exception {
         when(cartService.addCartItem(eq(1L), any())).thenReturn(cartResponse());
         mvc.perform(
-            jsonRequest(HttpMethod.POST, "/api/me/cart/items", cartItemRequest()).with(csrf())
+            jsonRequest(HttpMethod.POST, "/api/me/cart/items", cartItemRequest()).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         )
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.id").value(11));
         ArgumentCaptor<CartItemRequest> captor = ArgumentCaptor.forClass(CartItemRequest.class);
@@ -102,9 +106,9 @@
         throws Exception {
         CartItemRequest request = cartItemRequest();
         request.setQuantity(quantity);
         mvc.perform(
-            jsonRequest(HttpMethod.POST, "/api/me/cart/items", request).with(csrf())
+            jsonRequest(HttpMethod.POST, "/api/me/cart/items", request).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         ).andExpect(status().isBadRequest());
 
         verifyNoInteractions(cartService);
     }
@@ -112,9 +116,9 @@
     @Test
     void addCartItem_shouldRejectMalformedJsonBeforeCallingService() throws Exception {
         mvc.perform(
             post("/api/me/cart/items")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content("{\"quantity\":")
         ).andExpect(status().isBadRequest());
 
@@ -131,25 +135,25 @@
     }
 
     @Test
     void updateCartItem_shouldUseItemIdAndRequest() throws Exception {
-        when(cartService.updateCartItem(eq(1L), eq(13L), any())).thenReturn(cartResponse());
-        mvc.perform(
-            jsonRequest(HttpMethod.PUT, "/api/me/cart/items/13", cartItemRequest()).with(csrf())
-        )
-            .andExpect(status().isOk())
-            .andExpect(jsonPath("$.id").value(11));
-
-        verify(cartService).updateCartItem(
+        when(cartService.updateCartItemQuantity(eq(1L), eq(13L), any())).thenReturn(cartResponse());
+        mvc.perform(
+            jsonRequest(HttpMethod.PUT, "/api/me/cart/items/13/quantity", java.util.Map.of("quantity", 2)).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
+        )
+            .andExpect(status().isOk())
+            .andExpect(jsonPath("$.id").value(11));
+
+        verify(cartService).updateCartItemQuantity(
             eq(1L),
             eq(13L),
-            argThat(r -> r.getProductVariantId().equals(4L) && r.getQuantity() == 2)
+            argThat(r -> r.getQuantity() == 2)
         );
     }
 
     @Test
     void deleteCartItem_shouldUseAuthenticatedOwnerAndItemId() throws Exception {
-        mvc.perform(delete("/api/me/cart/items/13").with(csrf()))
+        mvc.perform(delete("/api/me/cart/items/13").with(csrf()).header("Idempotency-Key", "mvc-unit-command"))
             .andExpect(status().isNoContent())
             .andExpect(content().string(""));
 
         verify(cartService).deleteCartItem(1L, 13L);
@@ -159,9 +163,9 @@
     void updateItemSelection_shouldBindSelection() throws Exception {
         SelectionRequest request = selectionRequest(false);
         when(cartService.updateItemSelection(eq(1L), eq(13L), any())).thenReturn(cartResponse());
         mvc.perform(
-            jsonRequest(HttpMethod.PUT, "/api/me/cart/items/13/selection", request).with(csrf())
+            jsonRequest(HttpMethod.PUT, "/api/me/cart/items/13/selection", request).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         )
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.id").value(11));
 
@@ -176,9 +180,9 @@
     void updateAllSelections_shouldBindSelection() throws Exception {
         SelectionRequest request = selectionRequest(true);
         when(cartService.updateAllSelections(eq(1L), any())).thenReturn(cartResponse());
         mvc.perform(
-            jsonRequest(HttpMethod.PUT, "/api/me/cart/selection", request).with(csrf())
+            jsonRequest(HttpMethod.PUT, "/api/me/cart/selection", request).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         )
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.id").value(11));
 
@@ -192,9 +196,9 @@
     void applyPlatformVoucher_shouldBindVoucherId() throws Exception {
         CartPlatformVoucherRequest request = platformVoucherRequest();
         when(cartService.applyPlatformVoucher(eq(1L), any())).thenReturn(cartResponse());
         mvc.perform(
-            jsonRequest(HttpMethod.PUT, "/api/me/cart/platform-voucher", request).with(csrf())
+            jsonRequest(HttpMethod.PUT, "/api/me/cart/platform-voucher", request).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         )
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.id").value(11));
 
@@ -206,9 +210,9 @@
 
     @Test
     void removePlatformVoucher_shouldUseAuthenticatedOwner() throws Exception {
         when(cartService.removePlatformVoucher(1L)).thenReturn(cartResponse());
-        mvc.perform(delete("/api/me/cart/platform-voucher").with(csrf()))
+        mvc.perform(delete("/api/me/cart/platform-voucher").with(csrf()).header("Idempotency-Key", "mvc-unit-command"))
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.id").value(11));
 
         verify(cartService).removePlatformVoucher(1L);
@@ -218,9 +222,9 @@
     void applyShopVoucher_shouldBindShopAndVoucherId() throws Exception {
         CartShopVoucherRequest request = shopVoucherRequest();
         when(cartService.applyShopVoucher(eq(1L), eq(2L), any())).thenReturn(cartResponse());
         mvc.perform(
-            jsonRequest(HttpMethod.PUT, "/api/me/cart/shops/2/voucher", request).with(csrf())
+            jsonRequest(HttpMethod.PUT, "/api/me/cart/shops/2/voucher", request).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         )
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.id").value(11));
 
@@ -233,9 +237,9 @@
 
     @Test
     void removeShopVoucher_shouldUseAuthenticatedOwnerAndShopId() throws Exception {
         when(cartService.removeShopVoucher(1L, 2L)).thenReturn(cartResponse());
-        mvc.perform(delete("/api/me/cart/shops/2/voucher").with(csrf()))
+        mvc.perform(delete("/api/me/cart/shops/2/voucher").with(csrf()).header("Idempotency-Key", "mvc-unit-command"))
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.id").value(11));
 
         verify(cartService).removeShopVoucher(1L, 2L);
@@ -245,9 +249,9 @@
     void checkout_shouldBindAddressAndPaymentMethod() throws Exception {
         CheckoutRequest request = checkoutRequest();
         when(cartService.checkout(eq(1L), any())).thenReturn(cartResponse());
         mvc.perform(
-            jsonRequest(HttpMethod.POST, "/api/me/cart/checkout", request).with(csrf())
+            jsonRequest(HttpMethod.POST, "/api/me/cart/checkout", request).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         )
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.id").value(11));
 
@@ -268,9 +272,9 @@
             new NoSelectedCartItemsException("Select at least one item")
         );
 
         mvc.perform(
-            jsonRequest(HttpMethod.POST, "/api/me/cart/checkout", request).with(csrf())
+            jsonRequest(HttpMethod.POST, "/api/me/cart/checkout", request).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         )
             .andExpect(status().isBadRequest())
             .andExpect(jsonPath("$.status").value(400))
             .andExpect(jsonPath("$.message").value("Select at least one item"))
@@ -282,9 +286,9 @@
     void checkout_shouldRejectMissingPaymentMethodBeforeCallingService() throws Exception {
         CheckoutRequest request = checkoutRequest();
         request.setPaymentMethod(null);
         mvc.perform(
-            jsonRequest(HttpMethod.POST, "/api/me/cart/checkout", request).with(csrf())
+            jsonRequest(HttpMethod.POST, "/api/me/cart/checkout", request).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         ).andExpect(status().isBadRequest());
 
         verifyNoInteractions(cartService);
     }
@@ -297,9 +301,9 @@
         CheckoutRequest request = checkoutRequest();
         request.setAddressId(addressId);
 
         mvc.perform(
-            jsonRequest(HttpMethod.POST, "/api/me/cart/checkout", request).with(csrf())
+            jsonRequest(HttpMethod.POST, "/api/me/cart/checkout", request).with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         ).andExpect(status().isBadRequest());
 
         verifyNoInteractions(cartService);
     }
@@ -307,9 +311,9 @@
     @Test
     void checkout_shouldRejectUnknownPaymentMethodBeforeCallingService() throws Exception {
         mvc.perform(
             post("/api/me/cart/checkout")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content("{\"addressId\":2,\"paymentMethod\":\"UNKNOWN\"}")
         ).andExpect(status().isBadRequest());
 
```

<a id="file-44"></a>

### 44. src/test/java/com/example/demo/cart/service/CartItemServiceIT.java

Cập nhật test/caller service từ method hỗn hợp sang quantity hoặc variant command, giữ assertion business về reset/merge/stock và quantity tuyệt đối.

**Chỉnh sửa · +8 / −2 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/cart/service/CartItemServiceIT.java)

```diff
--- a/src/test/java/com/example/demo/cart/service/CartItemServiceIT.java
+++ b/src/test/java/com/example/demo/cart/service/CartItemServiceIT.java
@@ -69,9 +69,9 @@
         CartItemRequest request = cartItemRequest();
         request.setProductVariantId(catalog.variantId());
         request.setQuantity(3);
         // Exercise the real aggregate entry point: CartItemService mutates its managed item.
-        cartService.updateCartItem(catalog.ownerId(), itemId, request);
+        cartService.updateCartItemQuantity(catalog.ownerId(), itemId, quantityRequest(request.getQuantity()));
 
         assertThat(
             jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
         ).isEqualTo(3);
@@ -90,11 +90,17 @@
         request.setProductVariantId(catalog.variantId());
         request.setQuantity(9);
         CartItem item = service.getCartItemEntity(catalog.ownerId(), itemId);
 
-        assertThrows(InsufficientStockException.class, () -> service.updateCartItem(item, request));
+        assertThrows(InsufficientStockException.class, () -> service.updateQuantity(item, request.getQuantity()));
 
         assertThat(
             jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
         ).isEqualTo(2);
     }
+
+    private com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest quantityRequest(int quantity) {
+        var request = new com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest();
+        request.setQuantity(quantity);
+        return request;
+    }
 }
```

<a id="file-45"></a>

### 45. src/test/java/com/example/demo/cart/service/CartItemServiceImplTest.java

Cập nhật test/caller service từ method hỗn hợp sang quantity hoặc variant command, giữ assertion business về reset/merge/stock và quantity tuyệt đối.

**Chỉnh sửa · +9 / −9 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/cart/service/CartItemServiceImplTest.java)

```diff
--- a/src/test/java/com/example/demo/cart/service/CartItemServiceImplTest.java
+++ b/src/test/java/com/example/demo/cart/service/CartItemServiceImplTest.java
@@ -138,9 +138,9 @@
         CartItem item = selectedCartItem();
         CartItemRequest request = cartItemRequest();
         request.setQuantity(4);
         when(productVariantService.getProductVariantEntity(4L)).thenReturn(item.getProductVariant());
-        service.updateCartItem(item, request);
+        service.updateQuantity(item, request.getQuantity());
 
         assertThat(item.getQuantity()).isEqualTo(4);
 
         verify(productVariantService).validateQuantity(
@@ -156,9 +156,9 @@
         request.setProductVariantId(5L);
         ProductVariant target = inStockVariant();
         target.setId(5L);
         when(productVariantService.getProductVariantEntity(5L)).thenReturn(target);
-        service.updateCartItem(item, request);
+        service.changeVariant(item, request.getProductVariantId());
 
         assertThat(item.getProductVariant()).isSameAs(target);
         assertThat(item.getQuantity()).isEqualTo(1);
 
@@ -175,9 +175,9 @@
         doThrow(new InsufficientStockException("Stock"))
             .when(productVariantService)
             .validateQuantity(originalVariant, Integer.valueOf(9));
 
-        assertThrows(InsufficientStockException.class, () -> service.updateCartItem(item, request));
+        assertThrows(InsufficientStockException.class, () -> service.updateQuantity(item, request.getQuantity()));
 
         assertThat(item.getProductVariant()).isSameAs(originalVariant);
         assertThat(item.getQuantity()).isEqualTo(2);
         assertThat(item.getCart().getCartItems()).containsExactly(item);
@@ -198,9 +198,9 @@
         doThrow(new InsufficientStockException("Stock"))
             .when(productVariantService)
             .validateQuantity(target, 1L);
 
-        assertThrows(InsufficientStockException.class, () -> service.updateCartItem(item, request));
+        assertThrows(InsufficientStockException.class, () -> service.changeVariant(item, request.getProductVariantId()));
 
         assertThat(item.getProductVariant()).isSameAs(originalVariant);
         assertThat(item.getQuantity()).isEqualTo(2);
         assertThat(item.getCart().getCartItems()).containsExactly(item);
@@ -216,9 +216,9 @@
         CartItem target = cart.getCartItems().getLast();
         CartItemRequest request = cartItemRequest(5L, 4);
         givenMergeTarget(target);
 
-        service.updateCartItem(original, request);
+        service.changeVariant(original, request.getProductVariantId());
 
         assertThat(target.getQuantity()).isEqualTo(1);
         assertThat(target.getProductVariant().getId()).isEqualTo(5L);
         assertThat(cart.getCartItems()).containsExactly(target);
@@ -239,9 +239,9 @@
             .when(productVariantService)
             .validateQuantity(target.getProductVariant(), 1L);
 
         assertThrows(InsufficientStockException.class, () ->
-            service.updateCartItem(original, request)
+            service.changeVariant(original, request.getProductVariantId())
         );
 
         assertThat(original.getQuantity()).isEqualTo(2);
         assertThat(target.getQuantity()).isEqualTo(2);
@@ -251,16 +251,16 @@
         verify(cartItemRepository, never()).delete(any());
     }
 
     @Test
-    void updateCartItem_shouldResetLargeExistingQuantityWithoutAddingRequestedQuantity() {
+    void changeVariant_shouldResetLargeExistingQuantityWithoutAddingQuantities() {
         Cart cart = cartWithMixedSelection();
         CartItem original = cart.getCartItems().getFirst();
         CartItem target = cart.getCartItems().getLast();
         target.setQuantity(Integer.MAX_VALUE);
         givenMergeTarget(target);
 
-        service.updateCartItem(original, cartItemRequest(target.getProductVariant().getId(), Integer.MAX_VALUE));
+        service.changeVariant(original, target.getProductVariant().getId());
 
         assertThat(target.getQuantity()).isEqualTo(1);
         assertThat(cart.getCartItems()).containsExactly(target);
         verify(productVariantService).validateQuantity(target.getProductVariant(), 1L);
@@ -278,9 +278,9 @@
         request.setQuantity(4);
         when(productVariantService.getProductVariantEntity(targetVariantId))
             .thenThrow(new ResourceNotFoundException("Product variant not found"));
 
-        assertThrows(ResourceNotFoundException.class, () -> service.updateCartItem(original, request));
+        assertThrows(ResourceNotFoundException.class, () -> service.changeVariant(original, request.getProductVariantId()));
 
         assertThat(original.getProductVariant()).isSameAs(originalVariant);
         assertThat(original.getQuantity()).isEqualTo(2);
         assertThat(existingTarget.getQuantity()).isEqualTo(2);
```

<a id="file-46"></a>

### 46. src/test/java/com/example/demo/cart/service/CartServiceIT.java

Cập nhật test/caller service từ method hỗn hợp sang quantity hoặc variant command, giữ assertion business về reset/merge/stock và quantity tuyệt đối.

**Chỉnh sửa · +7 / −1 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/cart/service/CartServiceIT.java)

```diff
--- a/src/test/java/com/example/demo/cart/service/CartServiceIT.java
+++ b/src/test/java/com/example/demo/cart/service/CartServiceIT.java
@@ -96,9 +96,9 @@
     }
 
     @Test
     void updateCartItem_shouldCommitReplacementQuantity() {
-        service.updateCartItem(buyerId, itemId, itemRequest(3));
+        service.updateCartItemQuantity(buyerId, itemId, quantityRequest(3));
 
         assertThat(
             jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
         ).isEqualTo(3);
@@ -411,5 +411,11 @@
 
     private CheckoutRequest checkoutRequest() {
         return CartTestData.checkoutRequest(addressId);
     }
+
+    private com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest quantityRequest(int quantity) {
+        var request = new com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest();
+        request.setQuantity(quantity);
+        return request;
+    }
 }
```

<a id="file-47"></a>

### 47. src/test/java/com/example/demo/cart/service/CartServiceImplTest.java

Cập nhật test/caller service từ method hỗn hợp sang quantity hoặc variant command, giữ assertion business về reset/merge/stock và quantity tuyệt đối.

**Chỉnh sửa · +5 / −4 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/cart/service/CartServiceImplTest.java)

```diff
--- a/src/test/java/com/example/demo/cart/service/CartServiceImplTest.java
+++ b/src/test/java/com/example/demo/cart/service/CartServiceImplTest.java
@@ -189,12 +189,13 @@
     void updateCartItem_shouldUpdateOnlyOwnedItem() {
         Cart cart = givenLockedCart(cartWithSelectedItems());
         CartItem item = cart.getCartItems().getFirst();
         when(cartItemService.getCartItemEntity(1L, 13L)).thenReturn(item);
-        CartItemRequest request = cartItemRequest();
-        service.updateCartItem(1L, 13L, request);
-
-        verify(cartItemService).updateCartItem(item, request);
+        var request = new com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest();
+        request.setQuantity(2);
+        service.updateCartItemQuantity(1L, 13L, request);
+
+        verify(cartItemService).updateQuantity(item, request.getQuantity());
     }
 
     @Test
     void deleteCartItem_shouldDeleteOwnedItem() {
```

<a id="file-48"></a>

### 48. src/test/java/com/example/demo/config/EndToEndIntegrationSupport.java

Helper tạo address gửi key tường minh vì route này nay bắt buộc key; không tạo bypass server.

**Chỉnh sửa · +1 / −1 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/config/EndToEndIntegrationSupport.java)

```diff
--- a/src/test/java/com/example/demo/config/EndToEndIntegrationSupport.java
+++ b/src/test/java/com/example/demo/config/EndToEndIntegrationSupport.java
@@ -95,9 +95,9 @@
         return request;
     }
 
     protected Long createAddress(FlowHttpClient browser, String text) throws Exception {
-        return json(browser.post("/api/me/addresses", addressRequest(text, true)), 201)
+        return json(browser.post("/api/me/addresses", addressRequest(text, true), java.util.UUID.randomUUID().toString()), 201)
             .get("id")
             .asLong();
     }
 
```

<a id="file-49"></a>

### 49. src/test/java/com/example/demo/config/FlowHttpClient.java

Thêm overload post/put/send nhận key do caller truyền; đường gọi cũ không tự sinh key hay tự retry.

**Chỉnh sửa · +19 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/config/FlowHttpClient.java)

```diff
--- a/src/test/java/com/example/demo/config/FlowHttpClient.java
+++ b/src/test/java/com/example/demo/config/FlowHttpClient.java
@@ -41,17 +41,36 @@
         throws IOException, InterruptedException {
         return send("PUT", path, body, true);
     }
 
+    /** Explicit client command identity; no automatic key generation or retry. */
+    public HttpResponse<String> post(String path, Object body, String idempotencyKey)
+        throws IOException, InterruptedException {
+        return send("POST", path, body, true, idempotencyKey);
+    }
+
+    public HttpResponse<String> put(String path, Object body, String idempotencyKey)
+        throws IOException, InterruptedException {
+        return send("PUT", path, body, true, idempotencyKey);
+    }
+
     public HttpResponse<String> delete(String path) throws IOException, InterruptedException {
         return send("DELETE", path, null, true);
     }
 
     public HttpResponse<String> send(String method, String path, Object body, boolean includeCsrf)
         throws IOException, InterruptedException {
+        return send(method, path, body, includeCsrf, null);
+    }
+
+    public HttpResponse<String> send(String method, String path, Object body, boolean includeCsrf,
+        String idempotencyKey) throws IOException, InterruptedException {
         HttpRequest.Builder request = HttpRequest.newBuilder(baseUri.resolve(path))
             .timeout(Duration.ofSeconds(20))
             .header("Accept", "application/json");
+        if (idempotencyKey != null) {
+            request.header("Idempotency-Key", idempotencyKey);
+        }
         if (includeCsrf) {
             HttpResponse<String> csrf = get("/api/csrf");
             if (csrf.statusCode() != 200) {
                 throw new IllegalStateException(
```

<a id="file-50"></a>

### 50. src/test/java/com/example/demo/config/IdempotencyControllerTestSupport.java

Support cho MVC slice dùng executor mock nhưng validate key/chạy guard/callback; ranh giới mock được ghi rõ, DB atomicity nằm ở IT thật.

**Tạo mới · +31 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/config/IdempotencyControllerTestSupport.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/config/IdempotencyControllerTestSupport.java
@@ -0,0 +1,31 @@
+package com.example.demo.config;
+
+import static org.mockito.ArgumentMatchers.any;
+import static org.mockito.Mockito.doAnswer;
+import com.example.demo.cart.repository.CartRepository;
+import com.example.demo.idempotency.application.CurrentAuthorization;
+import com.example.demo.idempotency.application.IdempotencyExecutor;
+import com.example.demo.idempotency.application.IdempotencyKeyValidator;
+import com.example.demo.idempotency.response.HttpResponseSnapshot;
+import com.example.demo.order.service.OrderItemService;
+import java.util.concurrent.Callable;
+import org.junit.jupiter.api.BeforeEach;
+import org.springframework.test.context.bean.override.mockito.MockitoBean;
+
+/** MVC slices mock the transaction engine; real replay/atomicity is verified by PostgreSQL ITs. */
+public abstract class IdempotencyControllerTestSupport extends ControllerTestSupport {
+    @MockitoBean protected IdempotencyExecutor executor;
+    @MockitoBean protected CurrentAuthorization currentAuthorization;
+    @MockitoBean protected CartRepository cartRepository;
+    @MockitoBean protected OrderItemService orderItems;
+
+    @BeforeEach
+    @SuppressWarnings("unchecked")
+    void domainCallbackAtTheMockedApplicationBoundary() {
+        doAnswer(invocation -> {
+            IdempotencyKeyValidator.validate(invocation.getArgument(2));
+            ((Runnable) invocation.getArgument(4)).run();
+            return ((Callable<HttpResponseSnapshot>) invocation.getArgument(5)).call();
+        }).when(executor).execute(any(), any(), any(), any(), any(), any());
+    }
+}
```

<a id="file-51"></a>

### 51. src/test/java/com/example/demo/config/PostgresTestConfiguration.java

Cho phép chọn image PostgreSQL bằng test.postgres.image, mặc định 18; chỉ phục vụ Testcontainers.

**Chỉnh sửa · +1 / −1 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/config/PostgresTestConfiguration.java)

```diff
--- a/src/test/java/com/example/demo/config/PostgresTestConfiguration.java
+++ b/src/test/java/com/example/demo/config/PostgresTestConfiguration.java
@@ -10,7 +10,7 @@
 
     @Bean
     @ServiceConnection
     PostgreSQLContainer postgres() {
-        return new PostgreSQLContainer("postgres:18-alpine");
+        return new PostgreSQLContainer(System.getProperty("test.postgres.image", "postgres:18-alpine"));
     }
 }
```

<a id="file-52"></a>

### 52. src/test/java/com/example/demo/config/ServiceIntegrationSupport.java

Cleanup test thêm idempotency_records trước bảng domain, vẫn xác minh chỉ xóa trong DB Testcontainers.

**Chỉnh sửa · +1 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/config/ServiceIntegrationSupport.java)

```diff
--- a/src/test/java/com/example/demo/config/ServiceIntegrationSupport.java
+++ b/src/test/java/com/example/demo/config/ServiceIntegrationSupport.java
@@ -54,8 +54,9 @@
         // Both integration bases hold the same JUnit resource lock. No other test can use
         // this disposable database during cleanup, including when JUnit parallelism is enabled.
         // Delete children before parents, retain Flyway history and never reset sequences.
         List<String> tables = List.of(
+            "idempotency_records",
             "refresh_tokens",
             "refresh_sessions",
             "shipment_tracking_events",
             "shipment_items",
```

<a id="file-53"></a>

### 53. src/test/java/com/example/demo/e2e/CheckoutPaymentFlowIT.java

Caller checkout/pay gửi key tường minh theo từng intention; payment mới dùng key mới để tiếp tục kiểm tra business rejection. Giữ ca catalog baseline đang lỗi.

**Chỉnh sửa · +12 / −12 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/e2e/CheckoutPaymentFlowIT.java)

```diff
--- a/src/test/java/com/example/demo/e2e/CheckoutPaymentFlowIT.java
+++ b/src/test/java/com/example/demo/e2e/CheckoutPaymentFlowIT.java
@@ -62,9 +62,9 @@
         );
 
         // Checkout and keep only the unselected item in the cart.
         JsonNode remainingCart = json(
-            browser.post("/api/me/cart/checkout", checkoutRequest(address)),
+            browser.post("/api/me/cart/checkout", checkoutRequest(address), java.util.UUID.randomUUID().toString()),
             200
         );
         assertThat(remainingCart.get("totalQuantity").asInt()).isEqualTo(1);
         assertThat(remainingCart.get("selectedCount").asInt()).isZero();
@@ -169,9 +169,9 @@
             ).isEqualByComparingTo(new BigDecimal(pending.get("payableTotal").asText()));
 
             // Pay and verify payment success while delivery stays pending.
             assertThat(
-                browser.post("/api/me/orders/" + orderId + "/pay", null).statusCode()
+                browser.post("/api/me/orders/" + orderId + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
             ).isEqualTo(200);
             JsonNode paid = json(browser.get("/api/me/orders/" + orderId), 200);
             assertThat(paid.get("payment").get("paymentStatus").asText()).isEqualTo("SUCCESS");
             assertThat(paid.get("payment").get("paidAt").isNull()).isFalse();
@@ -179,9 +179,9 @@
         }
 
         // Reject repeated payment without consuming stock twice.
         assertThat(
-            browser.post("/api/me/orders/" + firstOrder + "/pay", null).statusCode()
+            browser.post("/api/me/orders/" + firstOrder + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
         ).isEqualTo(409);
         // Verify final inventory quantities and payment count.
         assertThat(
             jdbc.queryForObject(
@@ -244,12 +244,12 @@
         applyPlatformVoucher(firstBrowser, voucher);
         applyPlatformVoucher(secondBrowser, voucher);
 
         // The first buyer checks out and consumes the last redemption.
-        json(firstBrowser.post("/api/me/cart/checkout", checkoutRequest(firstAddress)), 200);
+        json(firstBrowser.post("/api/me/cart/checkout", checkoutRequest(firstAddress), java.util.UUID.randomUUID().toString()), 200);
         // Reject the second checkout after the global quota is exhausted.
         JsonNode rejected = json(
-            secondBrowser.post("/api/me/cart/checkout", checkoutRequest(secondAddress)),
+            secondBrowser.post("/api/me/cart/checkout", checkoutRequest(secondAddress), java.util.UUID.randomUUID().toString()),
             409
         );
         assertThat(rejected.get("path").asText()).isEqualTo("/api/me/cart/checkout");
         // Verify rollback preserves the second buyer's cart and allocation.
@@ -290,17 +290,17 @@
         ).isEqualTo(1);
 
         // Remove the exhausted voucher and retry checkout.
         json(secondBrowser.delete("/api/me/cart/platform-voucher"), 200);
-        json(secondBrowser.post("/api/me/cart/checkout", checkoutRequest(secondAddress)), 200);
+        json(secondBrowser.post("/api/me/cart/checkout", checkoutRequest(secondAddress), java.util.UUID.randomUUID().toString()), 200);
         // Load and pay both buyers' orders.
         Long firstOrder = json(firstBrowser.get("/api/me/orders"), 200).get("content").get(0).get("id").asLong();
         Long secondOrder = json(secondBrowser.get("/api/me/orders"), 200).get("content").get(0).get("id").asLong();
         assertThat(
-            firstBrowser.post("/api/me/orders/" + firstOrder + "/pay", null).statusCode()
+            firstBrowser.post("/api/me/orders/" + firstOrder + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
         ).isEqualTo(200);
         assertThat(
-            secondBrowser.post("/api/me/orders/" + secondOrder + "/pay", null).statusCode()
+            secondBrowser.post("/api/me/orders/" + secondOrder + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
         ).isEqualTo(200);
 
         // Verify the retry did not consume an extra voucher redemption.
         assertThat(
@@ -354,22 +354,22 @@
         addItem(otherBrowser, catalog, 1);
 
         // Reject checkout using another user's address.
         assertThat(
-            ownerBrowser.post("/api/me/cart/checkout", checkoutRequest(foreignAddress)).statusCode()
+            ownerBrowser.post("/api/me/cart/checkout", checkoutRequest(foreignAddress), java.util.UUID.randomUUID().toString()).statusCode()
         ).isEqualTo(404);
         assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM checkouts", Integer.class)).isZero();
         assertThat(
             json(ownerBrowser.get("/api/me/cart"), 200).get("totalQuantity").asInt()
         ).isEqualTo(2);
         // Checkout using the owner's address.
-        json(ownerBrowser.post("/api/me/cart/checkout", checkoutRequest(ownAddress)), 200);
+        json(ownerBrowser.post("/api/me/cart/checkout", checkoutRequest(ownAddress), java.util.UUID.randomUUID().toString()), 200);
         Long order = json(ownerBrowser.get("/api/me/orders"), 200).get("content").get(0).get("id").asLong();
 
         // Reject reading or paying another user's order.
         assertThat(otherBrowser.get("/api/me/orders/" + order).statusCode()).isEqualTo(404);
         assertThat(
-            otherBrowser.post("/api/me/orders/" + order + "/pay", null).statusCode()
+            otherBrowser.post("/api/me/orders/" + order + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
         ).isEqualTo(404);
         // Verify the rejected payment did not consume stock.
         assertThat(
             jdbc.queryForObject(
@@ -386,9 +386,9 @@
             )
         ).isEqualTo(10);
         // Pay as the order owner.
         assertThat(
-            ownerBrowser.post("/api/me/orders/" + order + "/pay", null).statusCode()
+            ownerBrowser.post("/api/me/orders/" + order + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
         ).isEqualTo(200);
 
         // Verify order/cart isolation and final stock after payment.
         assertThat(json(otherBrowser.get("/api/me/orders"), 200).get("content").isEmpty()).isTrue();
```

<a id="file-54"></a>

### 54. src/test/java/com/example/demo/e2e/UserFlowIT.java

Caller đổi password truyền key tường minh; không đổi login/refresh flow.

**Chỉnh sửa · +1 / −1 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/e2e/UserFlowIT.java)

```diff
--- a/src/test/java/com/example/demo/e2e/UserFlowIT.java
+++ b/src/test/java/com/example/demo/e2e/UserFlowIT.java
@@ -62,9 +62,9 @@
         // Change password.
         ChangePasswordRequest password = new ChangePasswordRequest();
         password.setCurrentPassword(PASSWORD);
         password.setNewPassword("NewPassword123!");
-        assertThat(browser.put("/api/auth/password", password).statusCode()).isEqualTo(204);
+        assertThat(browser.put("/api/auth/password", password, "change-password").statusCode()).isEqualTo(204);
         // Logout and check that the browser is no longer authenticated.
         HttpResponse<String> logout = browser.post("/api/auth/logout", null);
         assertThat(logout.statusCode()).isEqualTo(204);
         assertThat(String.join(";", logout.headers().allValues("Set-Cookie"))).contains(
```

<a id="file-55"></a>

### 55. src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerIT.java

Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật.

**Chỉnh sửa · +7 / −7 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerIT.java)

```diff
--- a/src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerIT.java
+++ b/src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerIT.java
@@ -29,9 +29,9 @@
         OrderFixtures.Purchase purchase = persistPurchase(OrderStatus.COMPLETED);
         ReviewRequest request = persistReviewRequest(5, purchase.userId());
 
         mvc.perform(
-            withCsrf(post(path(purchase)))
+            withCsrf(post(path(purchase)).header("Idempotency-Key", java.util.UUID.randomUUID().toString()))
                 .cookie(accessToken(purchase.userId()))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
@@ -56,9 +56,9 @@
         OrderFixtures.Purchase purchase = persistPurchase(OrderStatus.COMPLETED);
         ReviewRequest request = persistReviewRequest(5, purchase.userId());
         request.setImageIds(List.of(Long.MAX_VALUE));
 
-        mvc.perform(withCsrf(post(path(purchase)))
+        mvc.perform(withCsrf(post(path(purchase)).header("Idempotency-Key", java.util.UUID.randomUUID().toString()))
                 .cookie(accessToken(purchase.userId()))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request)))
             .andExpect(status().isNotFound());
@@ -73,9 +73,9 @@
         reviews.review(purchase, 3);
         ReviewRequest request = persistReviewRequest(5, purchase.userId());
 
         mvc.perform(
-            withCsrf(post(path(purchase)))
+            withCsrf(post(path(purchase)).header("Idempotency-Key", java.util.UUID.randomUUID().toString()))
                 .cookie(accessToken(purchase.userId()))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isConflict());
@@ -88,9 +88,9 @@
         OrderFixtures.Purchase purchase = persistPurchase(OrderStatus.PENDING);
         ReviewRequest request = persistReviewRequest(5, purchase.userId());
 
         mvc.perform(
-            withCsrf(post(path(purchase)))
+            withCsrf(post(path(purchase)).header("Idempotency-Key", java.util.UUID.randomUUID().toString()))
                 .cookie(accessToken(purchase.userId()))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isConflict());
@@ -104,9 +104,9 @@
         OrderFixtures.Purchase purchase = persistPurchase(OrderStatus.COMPLETED);
         ReviewRequest request = persistReviewRequest(rating, purchase.userId());
 
         mvc.perform(
-            withCsrf(post(path(purchase)))
+            withCsrf(post(path(purchase)).header("Idempotency-Key", java.util.UUID.randomUUID().toString()))
                 .cookie(accessToken(purchase.userId()))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isBadRequest());
@@ -120,9 +120,9 @@
         Long review = reviews.review(purchase, 3);
         ReviewRequest request = persistReviewRequest(5, purchase.userId());
 
         mvc.perform(
-            withCsrf(put(path(purchase)))
+            withCsrf(put(path(purchase)).header("Idempotency-Key", java.util.UUID.randomUUID().toString()))
                 .cookie(accessToken(purchase.userId()))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
@@ -143,9 +143,9 @@
         Long other = identities.user(PermissionName.REVIEW_MANAGE);
         ReviewRequest request = persistReviewRequest(5, purchase.userId());
 
         mvc.perform(
-            withCsrf(put(path(purchase)))
+            withCsrf(put(path(purchase)).header("Idempotency-Key", java.util.UUID.randomUUID().toString()))
                 .cookie(accessToken(other))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isNotFound());
```

<a id="file-56"></a>

### 56. src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerTest.java

MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB.

**Chỉnh sửa · +11 / −7 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerTest.java)

```diff
--- a/src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerTest.java
+++ b/src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerTest.java
@@ -16,9 +16,12 @@
 import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
 import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
 
 import com.example.demo.common.exception.BusinessConflictException;
-import com.example.demo.config.ControllerTestSupport;
+import com.example.demo.config.IdempotencyControllerTestSupport;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import org.springframework.context.annotation.Import;
+import com.example.demo.engagement.application.ReviewCommandApplicationService;
 import com.example.demo.engagement.dto.request.ReviewRequest;
 import com.example.demo.engagement.dto.response.ReviewResponse;
 import com.example.demo.engagement.service.ReviewService;
 import java.util.Arrays;
@@ -32,10 +35,11 @@
 import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 import org.springframework.http.MediaType;
 import org.springframework.test.context.bean.override.mockito.MockitoBean;
 
+@Import({ReviewCommandApplicationService.class, SnapshotSerializer.class})
 @WebMvcTest(OrderItemReviewController.class)
-class OrderItemReviewControllerTest extends ControllerTestSupport {
+class OrderItemReviewControllerTest extends IdempotencyControllerTestSupport {
 
     @MockitoBean
     ReviewService reviewService;
 
@@ -50,9 +54,9 @@
             reviewService.createReview(eq(1L), eq(6L), eq(9L), any(ReviewRequest.class))
         ).thenReturn(response);
         mvc.perform(
             post("/api/me/orders/6/items/9/review")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
             .andExpect(status().isOk())
@@ -76,9 +80,9 @@
         throws Exception {
         ReviewRequest request = reviewRequest(5, null, imageIds);
 
         mvc.perform(post("/api/me/orders/6/items/9/review")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request)))
             .andExpect(status().isBadRequest());
 
@@ -97,9 +101,9 @@
         throws Exception {
         ReviewRequest request = reviewRequest(rating, null, null);
         mvc.perform(
             post("/api/me/orders/6/items/9/review")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isBadRequest());
 
@@ -113,9 +117,9 @@
             new BusinessConflictException("Reviewed")
         );
         mvc.perform(
             post("/api/me/orders/6/items/9/review")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
             .andExpect(status().isConflict())
@@ -131,9 +135,9 @@
             reviewService.updateReviewForOrderItem(eq(1L), eq(6L), eq(9L), any(ReviewRequest.class))
         ).thenReturn(response);
         mvc.perform(
             put("/api/me/orders/6/items/9/review")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
             .andExpect(status().isOk())
```

<a id="file-57"></a>

### 57. src/test/java/com/example/demo/idempotency/CartCommandControllerIT.java

API/DB thật kiểm tra split route, strict DTO, key validation, identity/reset/merge/no-op, replay sau source deletion, mismatch, rollback và security.

**Tạo mới · +109 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/CartCommandControllerIT.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/CartCommandControllerIT.java
@@ -0,0 +1,109 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
+import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
+import com.example.demo.config.ApiIntegrationSupport;
+import com.example.demo.fixture.catalog.ProductFixtures;
+import com.example.demo.user.enums.PermissionName;
+import java.util.Map;
+import org.junit.jupiter.api.BeforeEach;
+import org.junit.jupiter.api.Test;
+import org.springframework.http.MediaType;
+import org.springframework.mock.web.MockHttpServletResponse;
+import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
+
+class CartCommandControllerIT extends ApiIntegrationSupport {
+    ProductFixtures.Catalog sourceCatalog,targetCatalog;
+    Long buyer,cart,source;
+    @BeforeEach void cartFixture(){
+        sourceCatalog=products.catalog();targetCatalog=products.catalog();
+        buyer=identities.user(PermissionName.CART_MANAGE);cart=carts.cart(buyer);
+        source=carts.item(cart,sourceCatalog.variantId(),2,true);
+    }
+    @Test void quantityIsAnAbsoluteUnkeyedOperation() throws Exception {
+        mvc.perform(quantity(source,3)).andExpect(status().isOk()).andExpect(jsonPath("$.totalQuantity").value(3));
+        mvc.perform(quantity(source,3).header("Idempotency-Key","ignored-for-quantity")).andExpect(status().isOk());
+        assertThat(quantityInDb(source)).isEqualTo(3);assertThat(records()).isZero();
+    }
+    @Test void removedMixedRouteCannotMutateTheCart() throws Exception {
+        mvc.perform(json(withCsrf(put("/api/me/cart/items/{id}",source)),Map.of("quantity",7,"productVariantId",targetCatalog.variantId())))
+            .andExpect(status().isMethodNotAllowed());
+        assertThat(quantityInDb(source)).isEqualTo(2);
+    }
+    @Test void crossOperationRequestFieldsAreRejected() throws Exception {
+        mvc.perform(json(withCsrf(put("/api/me/cart/items/{id}/quantity",source)),Map.of("quantity",3,"productVariantId",targetCatalog.variantId())))
+            .andExpect(status().isBadRequest());
+        mvc.perform(json(withCsrf(post("/api/me/cart/items/{id}/change-variant",source)),Map.of("targetProductVariantId",targetCatalog.variantId(),"quantity",4)).header("Idempotency-Key","mixed"))
+            .andExpect(status().isBadRequest());
+        assertThat(quantityInDb(source)).isEqualTo(2);assertThat(records()).isZero();
+    }
+    @Test void variantRequiresOneValidKey() throws Exception {
+        mvc.perform(variant(source,targetCatalog.variantId(),null)).andExpect(status().isBadRequest());
+        mvc.perform(variant(source,targetCatalog.variantId(),"one").header("Idempotency-Key","two")).andExpect(status().isBadRequest());
+        mvc.perform(variant(source,targetCatalog.variantId(),"invalid,key")).andExpect(status().isBadRequest());
+        assertThat(records()).isZero();
+    }
+    @Test void newVariantKeepsSourceIdentityAndResetsOnlyQuantity() throws Exception {
+        Object added=jdbc.queryForObject("select added_at from cart_items where id=?",Object.class,source);
+        mvc.perform(variant(source,targetCatalog.variantId(),"switch"))
+            .andExpect(status().isOk()).andExpect(jsonPath("$.sourceItemId").value(source))
+            .andExpect(jsonPath("$.resultingItemId").value(source)).andExpect(jsonPath("$.merged").value(false));
+        assertThat(quantityInDb(source)).isEqualTo(1);
+        assertThat(jdbc.queryForObject("select is_selected from cart_items where id=?",Boolean.class,source)).isTrue();
+        assertThat(jdbc.queryForObject("select added_at from cart_items where id=?",Object.class,source)).isEqualTo(added);
+    }
+    @Test void mergeReturnsSurvivingTargetAndReplayWorksAfterSourceDeletion() throws Exception {
+        Long target=carts.item(cart,targetCatalog.variantId(),5,false);
+        Object added=jdbc.queryForObject("select added_at from cart_items where id=?",Object.class,target);
+        MockHttpServletResponse first=mvc.perform(variant(source,targetCatalog.variantId(),"merge"))
+            .andExpect(status().isOk()).andExpect(jsonPath("$.sourceItemId").value(source))
+            .andExpect(jsonPath("$.resultingItemId").value(target)).andExpect(jsonPath("$.merged").value(true)).andReturn().getResponse();
+        assertThat(jdbc.queryForObject("select count(*) from cart_items where id=?",Long.class,source)).isZero();
+        assertThat(quantityInDb(target)).isEqualTo(1);
+        assertThat(jdbc.queryForObject("select is_selected from cart_items where id=?",Boolean.class,target)).isFalse();
+        assertThat(jdbc.queryForObject("select added_at from cart_items where id=?",Object.class,target)).isEqualTo(added);
+        mvc.perform(quantity(target,4)).andExpect(status().isOk());
+        MockHttpServletResponse replay=mvc.perform(variant(source,targetCatalog.variantId(),"merge")).andExpect(status().isOk()).andReturn().getResponse();
+        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());assertThat(quantityInDb(target)).isEqualTo(4);
+        mvc.perform(variant(source,targetCatalog.variantId(),"different-command")).andExpect(status().isNotFound());
+        assertThat(records()).isEqualTo(1);
+    }
+    @Test void sameTargetNoOpValidatesExistingQuantityAndCommittedReplaySkipsStockCheck() throws Exception {
+        MockHttpServletResponse first=mvc.perform(variant(source,sourceCatalog.variantId(),"noop")).andExpect(status().isOk())
+            .andExpect(jsonPath("$.resultingItemId").value(source)).andExpect(jsonPath("$.merged").value(false)).andReturn().getResponse();
+        assertThat(quantityInDb(source)).isEqualTo(2);
+        jdbc.update("update inventories set on_hand_quantity=reserved_quantity where product_variant_id=?",sourceCatalog.variantId());
+        mvc.perform(variant(source,sourceCatalog.variantId(),"fresh-noop")).andExpect(status().isConflict());
+        MockHttpServletResponse replay=mvc.perform(variant(source,sourceCatalog.variantId(),"noop")).andExpect(status().isOk()).andReturn().getResponse();
+        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());assertThat(records()).isEqualTo(1);
+    }
+    @Test void failedTargetStockRollsBackClaimAndLeavesCartUnchanged() throws Exception {
+        jdbc.update("update inventories set on_hand_quantity=reserved_quantity where product_variant_id=?",targetCatalog.variantId());
+        mvc.perform(variant(source,targetCatalog.variantId(),"stock")).andExpect(status().isConflict());
+        assertThat(quantityInDb(source)).isEqualTo(2);assertThat(records()).isZero();
+        jdbc.update("update inventories set on_hand_quantity=reserved_quantity+10 where product_variant_id=?",targetCatalog.variantId());
+        mvc.perform(variant(source,targetCatalog.variantId(),"stock")).andExpect(status().isOk());
+    }
+    @Test void committedDifferentTargetIsConflictWithoutMutation() throws Exception {
+        mvc.perform(variant(source,targetCatalog.variantId(),"mismatch")).andExpect(status().isOk());
+        mvc.perform(variant(source,sourceCatalog.variantId(),"mismatch")).andExpect(status().isConflict());
+        assertThat(quantityInDb(source)).isEqualTo(1);assertThat(records()).isEqualTo(1);
+    }
+    @Test void variantPreservesCsrfAndOwnership() throws Exception {
+        mvc.perform(json(post("/api/me/cart/items/{id}/change-variant",source),Map.of("targetProductVariantId",targetCatalog.variantId())).header("Idempotency-Key","csrf"))
+            .andExpect(status().isForbidden());
+        Long other=identities.user(PermissionName.CART_MANAGE);carts.cart(other);
+        mvc.perform(withCsrf(post("/api/me/cart/items/{id}/change-variant",source))
+            .cookie(accessToken(other)).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("targetProductVariantId",targetCatalog.variantId()))).header("Idempotency-Key","foreign")).andExpect(status().isNotFound());
+        assertThat(records()).isZero();
+    }
+    private MockHttpServletRequestBuilder quantity(Long id,int q)throws Exception{return json(withCsrf(put("/api/me/cart/items/{id}/quantity",id)),Map.of("quantity",q));}
+    private MockHttpServletRequestBuilder variant(Long id,Long target,String key)throws Exception {
+        var req=json(withCsrf(post("/api/me/cart/items/{id}/change-variant",id)),Map.of("targetProductVariantId",target));
+        return key==null?req:req.header("Idempotency-Key",key);
+    }
+    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req,Object body)throws Exception{return req.cookie(accessToken(buyer)).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));}
+    private int quantityInDb(Long id){return jdbc.queryForObject("select quantity from cart_items where id=?",Integer.class,id);}
+    private long records(){return jdbc.queryForObject("select count(*) from idempotency_records",Long.class);}
+}
```

<a id="file-58"></a>

### 58. src/test/java/com/example/demo/idempotency/CartIdempotencyConcurrencyServiceIT.java

Latches và quan sát PostgreSQL lock chứng minh quantity-vs-variant và variant khác key vẫn serialize qua Cart lock hiện có.

**Tạo mới · +91 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/CartIdempotencyConcurrencyServiceIT.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/CartIdempotencyConcurrencyServiceIT.java
@@ -0,0 +1,91 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+
+import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
+import com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest;
+import com.example.demo.cart.service.CartService;
+import com.example.demo.config.ServiceIntegrationSupport;
+import com.example.demo.fixture.cart.CartFixtures;
+import com.example.demo.fixture.catalog.ProductFixtures;
+import com.example.demo.fixture.user.UserFixtures;
+import com.example.demo.idempotency.application.IdempotencyExecutor;
+import com.example.demo.idempotency.application.ProtectedOperation;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import java.util.List;
+import java.util.Map;
+import java.util.concurrent.*;
+import org.junit.jupiter.api.BeforeEach;
+import org.junit.jupiter.api.Test;
+import org.springframework.beans.factory.annotation.Autowired;
+
+class CartIdempotencyConcurrencyServiceIT extends ServiceIntegrationSupport {
+    @Autowired IdempotencyExecutor engine;
+    @Autowired SnapshotSerializer snapshots;
+    @Autowired CartService service;
+    Long buyer, source, target;
+
+    @BeforeEach void fixtures() {
+        buyer = new UserFixtures(entityManager, transactionManager).user();
+        var products = new ProductFixtures(entityManager, transactionManager);
+        var carts = new CartFixtures(entityManager, transactionManager);
+        Long cart = carts.cart(buyer);
+        source = carts.item(cart, products.catalog().variantId(), 2, true);
+        target = products.catalog().variantId();
+    }
+
+    @Test void quantityWaitsForVariantCommitThenUsesTheSurvivingSource() throws Exception {
+        contend(false);
+        assertThat(jdbc.queryForObject("select quantity from cart_items where id=?", Integer.class, source)).isEqualTo(4);
+        assertThat(jdbc.queryForObject("select count(*) from idempotency_records", Long.class)).isEqualTo(1);
+    }
+
+    @Test void differentKeyVariantCommandsSerializeThroughTheExistingCartLock() throws Exception {
+        contend(true);
+        assertThat(jdbc.queryForObject("select quantity from cart_items where id=?", Integer.class, source)).isEqualTo(1);
+        assertThat(jdbc.queryForObject("select count(*) from idempotency_records", Long.class)).isEqualTo(2);
+    }
+
+    private void contend(boolean secondVariant) throws Exception {
+        var mutated = new CountDownLatch(1);
+        var release = new CountDownLatch(1);
+        try (var pool = Executors.newFixedThreadPool(2)) {
+            Future<?> owner = pool.submit(() -> engine.execute(buyer, ProtectedOperation.CHANGE_VARIANT,
+                List.of("variant-owner"), Map.of("itemId", source, "targetProductVariantId", target), () -> {}, () -> {
+                    var response = service.changeCartItemVariant(buyer, source, variant());
+                    mutated.countDown();
+                    if (!release.await(20, TimeUnit.SECONDS)) throw new AssertionError("Owner gate expired");
+                    return snapshots.snapshot(200, response, Map.of());
+                }));
+            assertThat(mutated.await(15, TimeUnit.SECONDS)).isTrue();
+            Future<?> contender = pool.submit(() -> {
+                if (secondVariant) {
+                    return engine.execute(buyer, ProtectedOperation.CHANGE_VARIANT, List.of("variant-other"),
+                        Map.of("itemId", source, "targetProductVariantId", target), () -> {},
+                        () -> snapshots.snapshot(200, service.changeCartItemVariant(buyer, source, variant()), Map.of()));
+                }
+                var request = new UpdateCartItemQuantityRequest(); request.setQuantity(4);
+                return service.updateCartItemQuantity(buyer, source, request);
+            });
+            try {
+                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
+                boolean waiting = false;
+                while (System.nanoTime() < deadline) {
+                    if (jdbc.queryForObject("select count(*) from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query ilike '%carts%'", Long.class) > 0) {
+                        waiting = true; break;
+                    }
+                    Thread.onSpinWait();
+                }
+                assertThat(waiting).as("Contender reaches the existing Cart database lock").isTrue();
+                assertThat(contender.isDone()).isFalse();
+            } finally { release.countDown(); }
+            owner.get(15, TimeUnit.SECONDS);
+            contender.get(15, TimeUnit.SECONDS);
+        }
+        assertThat(jdbc.queryForObject("select product_variant_id from cart_items where id=?", Long.class, source)).isEqualTo(target);
+    }
+
+    private ChangeCartItemVariantRequest variant() {
+        var request = new ChangeCartItemVariantRequest(); request.setTargetProductVariantId(target); return request;
+    }
+}
```

<a id="file-59"></a>

### 59. src/test/java/com/example/demo/idempotency/IdempotencyCapacityServiceIT.java

Hai pool thật phối hợp qua một DB; pool disposable size 2 chứng minh owner/waiter giữ connection và acquisition thứ ba có thể thất bại.

**Tạo mới · +75 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/IdempotencyCapacityServiceIT.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/IdempotencyCapacityServiceIT.java
@@ -0,0 +1,75 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+import static org.mockito.Mockito.mock;
+import com.example.demo.config.ServiceIntegrationSupport;
+import com.example.demo.idempotency.application.*;
+import com.example.demo.idempotency.fingerprint.FingerprintService;
+import com.example.demo.idempotency.persistence.IdempotencyRecordRepository;
+import com.example.demo.idempotency.response.*;
+import com.zaxxer.hikari.HikariConfig;
+import com.zaxxer.hikari.HikariDataSource;
+import jakarta.persistence.EntityManager;
+import java.util.*;
+import java.util.concurrent.*;
+import org.junit.jupiter.api.Test;
+import org.springframework.beans.factory.annotation.Autowired;
+import org.springframework.jdbc.core.JdbcTemplate;
+import org.springframework.jdbc.datasource.DataSourceTransactionManager;
+import tools.jackson.databind.ObjectMapper;
+
+class IdempotencyCapacityServiceIT extends ServiceIntegrationSupport {
+    @Autowired org.testcontainers.postgresql.PostgreSQLContainer postgres;
+    @Autowired IdempotencyExecutor engine;
+    @Autowired FingerprintService fingerprints;
+    @Autowired SnapshotSerializer snapshots;
+    @Autowired ObjectMapper mapper;
+
+    @Test void separateInstancePoolCoordinatesAgainstTheSameDatabase() throws Exception {
+        try(var dataSource=pool(2);var threads=Executors.newFixedThreadPool(2)) {
+            var otherJdbc=new JdbcTemplate(dataSource);
+            var other=new IdempotencyExecutor(new DataSourceTransactionManager(dataSource),
+                new IdempotencyRecordRepository(otherJdbc,mapper),fingerprints,mock(EntityManager.class));
+            var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);
+            Future<HttpResponseSnapshot> owner=threads.submit(()->engine.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of("instance"),Map.of(),()->{},()->{
+                claimed.countDown();await(release);return snapshots.snapshot(200,Map.of("original",true),Map.of());
+            }));
+            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
+            Future<HttpResponseSnapshot> remote=threads.submit(()->other.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of("instance"),Map.of(),()->{},()->{throw new AssertionError("duplicate remote execution");}));
+            try {awaitWait();assertThat(remote.isDone()).isFalse();}finally{release.countDown();}
+            assertThat(remote.get(15,TimeUnit.SECONDS).body()).isEqualTo(owner.get(15,TimeUnit.SECONDS).body());
+        }
+    }
+
+    @Test void ownerAndWaiterConsumePoolConnectionsAndUnrelatedAcquisitionCanFail() throws Exception {
+        // This bounded pool acquisition timeout exists only in the disposable test pool.
+        try(var dataSource=pool(2);var threads=Executors.newFixedThreadPool(2)) {
+            var isolatedJdbc=new JdbcTemplate(dataSource);
+            var isolated=new IdempotencyExecutor(new DataSourceTransactionManager(dataSource),
+                new IdempotencyRecordRepository(isolatedJdbc,mapper),fingerprints,mock(EntityManager.class));
+            var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);
+            Future<?> owner=threads.submit(()->isolated.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of("capacity"),Map.of(),()->{},()->{
+                claimed.countDown();await(release);return snapshots.snapshot(204,null,Map.of());
+            }));
+            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
+            Future<?> waiter=threads.submit(()->isolated.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of("capacity"),Map.of(),()->{},()->{throw new AssertionError();}));
+            try {
+                awaitWait();assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isEqualTo(2);
+                assertThatThrownBy(()->{try(var ignored=dataSource.getConnection()) {}})
+                    .isInstanceOf(java.sql.SQLTransientConnectionException.class);
+            }finally{release.countDown();}
+            owner.get(15,TimeUnit.SECONDS);waiter.get(15,TimeUnit.SECONDS);
+        }
+    }
+    private HikariDataSource pool(int size){
+        var config=new HikariConfig();config.setJdbcUrl(postgres.getJdbcUrl());config.setUsername(postgres.getUsername());
+        config.setPassword(postgres.getPassword());config.setMaximumPoolSize(size);config.setMinimumIdle(0);
+        config.setConnectionTimeout(1000);return new HikariDataSource(config);
+    }
+    private void awaitWait(){
+        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);
+        while(System.nanoTime()<end){if(jdbc.queryForObject("select count(*) from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like '%idempotency_records%'",Long.class)>0)return;Thread.onSpinWait();}
+        fail("Expected unique-index wait");
+    }
+    private static void await(CountDownLatch latch){try{if(!latch.await(20,TimeUnit.SECONDS))throw new AssertionError("gate");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}}
+}
```

<a id="file-60"></a>

### 60. src/test/java/com/example/demo/idempotency/IdempotencyConcurrencyServiceIT.java

Commit/rollback với waiter cùng/khác fingerprint, nhiều waiter, quyền sau wait, cancel statement và deadlock thật; không dựa Thread.sleep.

**Tạo mới · +128 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/IdempotencyConcurrencyServiceIT.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/IdempotencyConcurrencyServiceIT.java
@@ -0,0 +1,128 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+import com.example.demo.config.ServiceIntegrationSupport;
+import com.example.demo.idempotency.application.*;
+import com.example.demo.idempotency.response.*;
+import java.util.*;
+import java.util.concurrent.*;
+import java.util.concurrent.atomic.*;
+import org.junit.jupiter.api.Test;
+import org.junit.jupiter.params.ParameterizedTest;
+import org.junit.jupiter.params.provider.CsvSource;
+import org.springframework.beans.factory.annotation.Autowired;
+import org.springframework.security.access.AccessDeniedException;
+
+class IdempotencyConcurrencyServiceIT extends ServiceIntegrationSupport {
+    @Autowired IdempotencyExecutor engine;
+    @Autowired SnapshotSerializer snapshots;
+
+    @ParameterizedTest
+    @CsvSource({"false,false","false,true","true,false","true,true"})
+    void waitersFollowCommittedFingerprintOrClaimAfterRollback(boolean rollback,boolean mismatch) throws Exception {
+        var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);var calls=new AtomicInteger();
+        try(var pool=Executors.newFixedThreadPool(2)) {
+            Future<HttpResponseSnapshot> owner=pool.submit(()->run("timeline",1L,()->{},()->{
+                calls.incrementAndGet();claimed.countDown();await(release);
+                if(rollback)throw new IllegalStateException("rollback owner");
+                return snapshots.snapshot(200,Map.of("winner",1),Map.of());
+            }));
+            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
+            Future<HttpResponseSnapshot> contender=pool.submit(()->run("timeline",mismatch?2L:1L,()->{},()->{
+                calls.incrementAndGet();return snapshots.snapshot(200,Map.of("winner",2),Map.of());
+            }));
+            try {awaitWaiters(1);assertThat(contender.isDone()).isFalse();}finally{release.countDown();}
+            if(rollback)assertThatThrownBy(()->owner.get(15,TimeUnit.SECONDS)).hasCauseInstanceOf(IllegalStateException.class);
+            else owner.get(15,TimeUnit.SECONDS);
+            if(!rollback && mismatch)assertThatThrownBy(()->contender.get(15,TimeUnit.SECONDS))
+                .hasCauseInstanceOf(com.example.demo.common.exception.BusinessConflictException.class);
+            else assertThat(contender.get(15,TimeUnit.SECONDS).status()).isEqualTo(200);
+            assertThat(calls).hasValue(rollback?2:1);
+            assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(1);
+        }
+    }
+
+    @Test void severalWaitersReplayOneExecutionWithoutFifoAssumption() throws Exception {
+        var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);var calls=new AtomicInteger();
+        try(var pool=Executors.newFixedThreadPool(4)) {
+            Future<?> owner=pool.submit(()->run("many",1L,()->{},()->{calls.incrementAndGet();claimed.countDown();await(release);return snapshots.snapshot(204,null,Map.of());}));
+            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
+            List<Future<HttpResponseSnapshot>> waiters=new ArrayList<>();
+            for(int i=0;i<3;i++)waiters.add(pool.submit(()->run("many",1L,()->{},()->{throw new AssertionError("duplicate business execution");})));
+            try {awaitWaiters(3);}finally{release.countDown();}
+            owner.get(15,TimeUnit.SECONDS);
+            for(var waiter:waiters)assertThat(waiter.get(15,TimeUnit.SECONDS).status()).isEqualTo(204);
+            assertThat(calls).hasValue(1);
+        }
+    }
+
+    @Test void authorizationIsReevaluatedAfterTheDatabaseWait() throws Exception {
+        var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);var allowed=new AtomicBoolean(true);
+        try(var pool=Executors.newFixedThreadPool(2)) {
+            Future<?> owner=pool.submit(()->run("authwait",1L,()->{},()->{claimed.countDown();await(release);return snapshots.snapshot(204,null,Map.of());}));
+            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
+            Future<?> waiter=pool.submit(()->run("authwait",1L,()->{if(!allowed.get())throw new AccessDeniedException("revoked while waiting");},()->{throw new AssertionError();}));
+            try {awaitWaiters(1);allowed.set(false);}finally{release.countDown();}
+            owner.get(15,TimeUnit.SECONDS);
+            assertThatThrownBy(()->waiter.get(15,TimeUnit.SECONDS)).hasCauseInstanceOf(AccessDeniedException.class);
+        }
+    }
+
+    @Test void cancellingWaitingStatementDoesNotCancelOwnerOrCreateFailureRecord() throws Exception {
+        var release=new CountDownLatch(1);var claimed=new CountDownLatch(1);
+        try(var pool=Executors.newFixedThreadPool(2)) {
+            Future<?> owner=pool.submit(()->run("cancel",1L,()->{},()->{claimed.countDown();await(release);return snapshots.snapshot(204,null,Map.of());}));
+            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
+            Future<?> waiter=pool.submit(()->run("cancel",1L,()->{},()->{throw new AssertionError();}));
+            try {
+                awaitWaiters(1);
+                Integer pid=jdbc.queryForObject("select pid from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like '%idempotency_records%' limit 1",Integer.class);
+                assertThat(jdbc.queryForObject("select pg_cancel_backend(?)",Boolean.class,pid)).isTrue();
+                assertThatThrownBy(()->waiter.get(15,TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class);
+            }finally{release.countDown();}
+            owner.get(15,TimeUnit.SECONDS);
+            assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(1);
+        }
+    }
+
+    @Test void aRealDeadlockVictimRollsBackItsClaimWithoutAutomaticRetry() throws Exception {
+        var users=new com.example.demo.fixture.user.UserFixtures(entityManager,transactionManager);
+        Long first=users.user(),second=users.user();
+        var barrier=new CyclicBarrier(2);var calls=new AtomicInteger();
+        try(var pool=Executors.newFixedThreadPool(2)) {
+            List<Future<?>> results=new ArrayList<>();
+            for(int index=0;index<2;index++) {
+                final int actor=index;
+                results.add(pool.submit(()->run("deadlock-"+actor,1L,()->{},()->{
+                    calls.incrementAndGet();
+                    jdbc.update("update users set display_name=? where id=?","actor-"+actor,actor==0?first:second);
+                    barrier.await(15,TimeUnit.SECONDS);
+                    jdbc.update("update users set display_name=? where id=?","actor-"+actor,actor==0?second:first);
+                    return snapshots.snapshot(204,null,Map.of());
+                })));
+            }
+            int success=0,failed=0;
+            for(var result:results){try{result.get(20,TimeUnit.SECONDS);success++;}catch(ExecutionException expected){failed++;assertThat(expected.getCause()).isInstanceOf(org.springframework.dao.DataAccessException.class);}}
+            assertThat(success).isEqualTo(1);assertThat(failed).isEqualTo(1);assertThat(calls).hasValue(2);
+            assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(1);
+            assertThat(jdbc.queryForList("select display_name from users where id in (?,?)",String.class,first,second)).allMatch(name->name.equals("actor-0")||name.equals("actor-1")).hasSize(2);
+        }
+    }
+
+    private HttpResponseSnapshot run(String key,Long input,Runnable guard,Callable<HttpResponseSnapshot> action){
+        return engine.execute(1L,ProtectedOperation.CHANGE_PASSWORD,List.of(key),Map.of("target",input),guard,action);
+    }
+    private void awaitWaiters(int expected) {
+        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);
+        while(System.nanoTime()<deadline) {
+            Long n=jdbc.queryForObject("select count(*) from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like '%idempotency_records%'",Long.class);
+            if(n!=null && n>=expected)return;
+            Thread.onSpinWait();
+        }
+        fail("Expected contenders did not reach PostgreSQL wait state");
+    }
+    private static void await(CountDownLatch latch){
+        try{if(!latch.await(20,TimeUnit.SECONDS))throw new AssertionError("Test gate expired");}
+        catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
+    }
+}
```

<a id="file-61"></a>

### 61. src/test/java/com/example/demo/idempotency/IdempotencyContractsTest.java

Unit test alphabet/header, canonical golden vector, HMAC golden vector/key lịch sử, environment binding, defensive snapshot và header/body contract.

**Tạo mới · +86 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/IdempotencyContractsTest.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/IdempotencyContractsTest.java
@@ -0,0 +1,86 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+
+import com.example.demo.idempotency.config.IdempotencyProperties;
+import com.example.demo.idempotency.fingerprint.CanonicalRequestEncoder;
+import com.example.demo.idempotency.fingerprint.FingerprintService;
+import com.example.demo.idempotency.application.IdempotencyKeyValidator;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import java.util.*;
+import org.junit.jupiter.api.Test;
+import org.junit.jupiter.params.ParameterizedTest;
+import org.junit.jupiter.params.provider.ValueSource;
+import tools.jackson.databind.json.JsonMapper;
+
+class IdempotencyContractsTest {
+    private final JsonMapper mapper = JsonMapper.builder().build();
+    private final String secret = Base64.getEncoder().encodeToString(new byte[32]);
+
+    @Test
+    void requiresExactlyOneOpaqueCaseSensitiveKey() {
+        assertThat(IdempotencyKeyValidator.validate(List.of("Abc-._:09"))).isEqualTo("Abc-._:09");
+        assertThatThrownBy(() -> IdempotencyKeyValidator.validate(List.of())).isInstanceOf(RuntimeException.class);
+        assertThatThrownBy(() -> IdempotencyKeyValidator.validate(List.of("one", "one"))).isInstanceOf(RuntimeException.class);
+        assertThatThrownBy(() -> IdempotencyKeyValidator.validate(List.of("a".repeat(129)))).isInstanceOf(RuntimeException.class);
+        assertThat(IdempotencyKeyValidator.validate(List.of("a".repeat(128)))).hasSize(128);
+    }
+
+    @ParameterizedTest
+    @ValueSource(strings = {"", " ", " a", "a ", "a,b", "á", "a\nb", "a/b"})
+    void rejectsInvalidKeysWithoutTrimming(String key) {
+        assertThatThrownBy(() -> IdempotencyKeyValidator.validate(List.of(key))).isInstanceOf(RuntimeException.class);
+    }
+
+    @Test
+    void canonicalizesPropertyOrderButPreservesArrayOrderExactStringsAndScope() {
+        var encoder = new CanonicalRequestEncoder(mapper);
+        Map<String,Object> one = new LinkedHashMap<>(); one.put("b", List.of(1L, 2L)); one.put("a", " secret ");
+        Map<String,Object> two = new LinkedHashMap<>(); two.put("a", " secret "); two.put("b", List.of(1L, 2L));
+        assertThat(encoder.encode(1L,"op",one,1)).isEqualTo(encoder.encode(1L,"op",two,1));
+        assertThat(new String(encoder.encode(1L,"op",one,1),java.nio.charset.StandardCharsets.UTF_8))
+            .isEqualTo("[1,1,\"op\",{\"a\":\" secret \",\"b\":[1,2]}]");
+        assertThat(encoder.encode(1L,"op",one,1)).isNotEqualTo(encoder.encode(2L,"op",one,1));
+        assertThat(encoder.encode(1L,"op",one,1)).isNotEqualTo(encoder.encode(1L,"other",one,1));
+        two.put("b",List.of(2L,1L));
+        assertThat(encoder.encode(1L,"op",one,1)).isNotEqualTo(encoder.encode(1L,"op",two,1));
+        assertThatThrownBy(() -> encoder.encode(1L,"op",one,2)).isInstanceOf(RuntimeException.class);
+    }
+
+    @Test
+    void fingerprintsAreKeyedHistoricalAndDoNotRetainCredentials() {
+        var properties = new IdempotencyProperties("new", Map.of("old",secret,"new",Base64.getEncoder().encodeToString("different-secret-32-bytes-xxxxxxxx".getBytes())));
+        var fingerprints = new FingerprintService(new CanonicalRequestEncoder(mapper), properties);
+        var input=Map.<String,Object>of("currentPassword","password-that-must-not-be-stored");
+        byte[] old=fingerprints.fingerprint(1L,"auth",input,1,"old");
+        assertThat(HexFormat.of().formatHex(old)).isEqualTo("b0d391968eda6f640e40704413a7bb0f311e8417541ad0cf9238c4a11010ab51");
+        assertThat(old).hasSize(32).isEqualTo(fingerprints.fingerprint(1L,"auth",input,1,"old"));
+        assertThat(old).isNotEqualTo(fingerprints.fingerprint(1L,"auth",input,1,"new"));
+        assertThat(properties.toString()).doesNotContain(secret);
+        assertThatThrownBy(() -> fingerprints.fingerprint(1L,"auth",input,1,"lost")).isInstanceOf(RuntimeException.class);
+        assertThatThrownBy(() -> new IdempotencyProperties("missing",Map.of())).isInstanceOf(RuntimeException.class);
+    }
+
+    @Test
+    void bindsDeploymentEnvironmentKeyringWithoutUsingJwtSecret() {
+        var environment=new org.springframework.core.env.StandardEnvironment();
+        environment.getPropertySources().replace("systemEnvironment",new org.springframework.core.env.SystemEnvironmentPropertySource("systemEnvironment",Map.of(
+            "APP_IDEMPOTENCY_FINGERPRINT_ACTIVE_KEY_ID","v1", "APP_IDEMPOTENCY_FINGERPRINT_KEYS_V1",secret)));
+        var bound=org.springframework.boot.context.properties.bind.Binder.get(environment)
+            .bind("app.idempotency.fingerprint",IdempotencyProperties.class).get();
+        assertThat(bound.activeKeyId()).isEqualTo("v1");assertThat(bound.keys()).containsKey("v1");
+    }
+
+    @Test
+    void snapshotsPreserveBytesEmptyResponsesLocationAndExcludeSensitiveHeaders() {
+        var codec=new SnapshotSerializer(mapper);
+        var snapshot=codec.snapshot(201,Map.of("id",9),Map.of("Location",List.of("/api/me/addresses/9"),"Set-Cookie",List.of("secret"),"X-Request-ID",List.of("dynamic")));
+        assertThat(snapshot.status()).isEqualTo(201);
+        assertThat(snapshot.headers()).containsEntry("Location",List.of("/api/me/addresses/9")).doesNotContainKeys("Set-Cookie","X-Request-ID");
+        byte[] original=snapshot.body(); original[0]=0;
+        assertThat(snapshot.body()[0]).isEqualTo((byte)'{');
+        assertThat(codec.snapshot(204,null,Map.of()).body()).isEmpty();
+        assertThat(codec.snapshot(200,null,Map.of()).body()).isEmpty();
+        assertThatThrownBy(() -> codec.snapshot(409,Map.of(),Map.of())).isInstanceOf(RuntimeException.class);
+    }
+}
```

<a id="file-62"></a>

### 62. src/test/java/com/example/demo/idempotency/IdempotencyExecutorServiceIT.java

Kiểm tra JPA/JDBC cùng transaction, rollback checked/serialization failure, mismatch/guard/ambient transaction, confirmed abort/lost commit ack và rotation key.

**Tạo mới · +122 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/IdempotencyExecutorServiceIT.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/IdempotencyExecutorServiceIT.java
@@ -0,0 +1,122 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+
+import com.example.demo.config.ServiceIntegrationSupport;
+import com.example.demo.fixture.user.UserFixtures;
+import com.example.demo.idempotency.application.IdempotencyExecutor;
+import com.example.demo.idempotency.application.ProtectedOperation;
+import com.example.demo.idempotency.fingerprint.FingerprintService;
+import com.example.demo.idempotency.persistence.IdempotencyRecordRepository;
+import com.example.demo.idempotency.response.*;
+import com.example.demo.user.entity.User;
+import jakarta.persistence.EntityManager;
+import java.io.IOException;
+import java.util.*;
+import java.util.concurrent.atomic.AtomicInteger;
+import org.junit.jupiter.api.BeforeEach;
+import org.junit.jupiter.api.Test;
+import org.springframework.beans.factory.annotation.Autowired;
+import org.springframework.security.access.AccessDeniedException;
+import org.springframework.transaction.*;
+
+class IdempotencyExecutorServiceIT extends ServiceIntegrationSupport {
+    @Autowired IdempotencyExecutor executor;
+    @Autowired SnapshotSerializer snapshots;
+    @Autowired FingerprintService fingerprints;
+    @Autowired IdempotencyRecordRepository records;
+    Long user;
+    @BeforeEach void createUser(){user=new UserFixtures(entityManager,transactionManager).user();}
+
+    @Test void commitAndExactReplayNeverExecuteBusinessAgain() {
+        var executions=new AtomicInteger();
+        HttpResponseSnapshot first=run("same",Map.of("field",1L),()->{},()->{
+            executions.incrementAndGet();entityManager.find(User.class,user).setDisplayName("original");
+            return snapshots.snapshot(201,Map.of("name","original"),Map.of("Location",List.of("/original")));
+        });
+        inTransaction(()->{entityManager.find(User.class,user).setDisplayName("later");return null;});
+        var replay=run("same",Map.of("field",1L),()->{},()->{throw new AssertionError("re-executed");});
+        assertThat(replay.body()).isEqualTo(first.body());assertThat(replay.headers()).isEqualTo(first.headers());
+        assertThat(executions).hasValue(1);assertThat(name()).isEqualTo("later");
+    }
+
+    @Test void callbackAndCheckedSerializationFailureRollBackJpaAndClaim() {
+        assertThatThrownBy(()->run("failure",Map.of(),()->{},()->{
+            entityManager.find(User.class,user).setDisplayName("must rollback");throw new IOException("failed serialization");
+        })).isInstanceOf(RuntimeException.class);
+        assertThat(name()).isNull();assertThat(count()).isZero();
+        run("failure",Map.of("changedAfterRollback",true),()->{},()->snapshots.snapshot(204,null,Map.of()));
+        assertThat(count()).isEqualTo(1);
+    }
+
+    @Test void actualSnapshotSerializationFailureRollsBack() {
+        assertThatThrownBy(()->run("json-failure",Map.of(),()->{},()->{
+            entityManager.find(User.class,user).setDisplayName("must rollback");
+            return snapshots.snapshot(200,new BrokenResponse(),Map.of());
+        })).isInstanceOf(RuntimeException.class);
+        assertThat(name()).isNull();assertThat(count()).isZero();
+    }
+    public static class BrokenResponse {public String getValue(){throw new IllegalStateException("cannot serialize");}}
+
+    @Test void mismatchRejectsWithoutCallbackOrFailureCache() {
+        run("mismatch",Map.of("orderId",1L),()->{},()->snapshots.snapshot(200,null,Map.of()));
+        assertThatThrownBy(()->run("mismatch",Map.of("orderId",2L),()->{},()->{throw new AssertionError();}))
+            .isInstanceOf(com.example.demo.common.exception.BusinessConflictException.class);
+        assertThat(count()).isEqualTo(1);
+    }
+
+    @Test void currentAuthorizationIsRequiredForReplay() {
+        run("denied",Map.of(),()->{},()->snapshots.snapshot(204,null,Map.of()));
+        assertThatThrownBy(()->run("denied",Map.of(),()->{throw new AccessDeniedException("revoked");},()->{throw new AssertionError();}))
+            .isInstanceOf(AccessDeniedException.class);
+        assertThat(count()).isEqualTo(1);
+    }
+
+    @Test void rejectsAmbientTransactionsInsteadOfReturningBeforeOwningCommit() {
+        assertThatThrownBy(()->inTransaction(()->run("ambient",Map.of(),()->{},()->snapshots.snapshot(204,null,Map.of()))))
+            .isInstanceOf(IllegalStateException.class);
+        assertThat(count()).isZero();
+    }
+
+    @Test void unknownAcknowledgmentAfterRealCommitDoesNotAutomaticallyExecuteAgain() {
+        var ambiguous=new IdempotencyExecutor(new FaultManager(transactionManager,true),records,fingerprints,entityManager);
+        assertThatThrownBy(()->ambiguous.execute(user,ProtectedOperation.CHANGE_PASSWORD,List.of("unknown"),Map.of(),()->{},()->{
+            entityManager.find(User.class,user).setDisplayName("committed");return snapshots.snapshot(204,null,Map.of());
+        })).isInstanceOf(TransactionSystemException.class);
+        assertThat(name()).isEqualTo("committed");assertThat(count()).isEqualTo(1);
+        assertThat(run("unknown",Map.of(),()->{},()->{throw new AssertionError("automatic re-execution");}).status()).isEqualTo(204);
+    }
+
+    @Test void confirmedCommitAbortCannotReturnSuccessOrLeaveClaim() {
+        var aborted=new IdempotencyExecutor(new FaultManager(transactionManager,false),records,fingerprints,entityManager);
+        assertThatThrownBy(()->aborted.execute(user,ProtectedOperation.CHANGE_PASSWORD,List.of("abort"),Map.of(),()->{},()->{
+            entityManager.find(User.class,user).setDisplayName("aborted");return snapshots.snapshot(204,null,Map.of());
+        })).isInstanceOf(TransactionSystemException.class);
+        assertThat(name()).isNull();assertThat(count()).isZero();
+    }
+
+    @Test void historicalCommittedFingerprintRemainsReplayableAfterActiveKeyChanges() {
+        run("historical",Map.of("field",1L),()->{},()->snapshots.snapshot(204,null,Map.of()));
+        String oldSecret="AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
+        String newSecret=java.util.Base64.getEncoder().encodeToString("new-verifier-material-32-bytes-xxxxx".getBytes());
+        var changed=new FingerprintService(new com.example.demo.idempotency.fingerprint.CanonicalRequestEncoder(
+            tools.jackson.databind.json.JsonMapper.builder().build()),
+            new com.example.demo.idempotency.config.IdempotencyProperties("next",Map.of("test-v1",oldSecret,"next",newSecret)));
+        var updatedInstance=new IdempotencyExecutor(transactionManager,records,changed,entityManager);
+        assertThat(updatedInstance.execute(user,ProtectedOperation.CHANGE_PASSWORD,List.of("historical"),Map.of("field",1L),()->{},()->{throw new AssertionError();}).status()).isEqualTo(204);
+    }
+
+    private HttpResponseSnapshot run(String key,Map<String,?> inputs,Runnable guard,java.util.concurrent.Callable<HttpResponseSnapshot> action){
+        return executor.execute(user,ProtectedOperation.CHANGE_PASSWORD,List.of(key),inputs,guard,action);
+    }
+    private String name(){return jdbc.queryForObject("select display_name from users where id=?",String.class,user);}
+    private long count(){return jdbc.queryForObject("select count(*) from idempotency_records",Long.class);}
+    private record FaultManager(PlatformTransactionManager delegate,boolean committed) implements PlatformTransactionManager {
+        public TransactionStatus getTransaction(TransactionDefinition definition){return delegate.getTransaction(definition);}
+        public void rollback(TransactionStatus status){delegate.rollback(status);}
+        public void commit(TransactionStatus status){
+            if(committed)delegate.commit(status);else delegate.rollback(status);
+            throw new TransactionSystemException(committed?"Commit acknowledgment unavailable":"Confirmed abort");
+        }
+    }
+}
```

<a id="file-63"></a>

### 63. src/test/java/com/example/demo/idempotency/IdempotencyFlowIT.java

HTTP thật qua cookie/CSRF kiểm tra address Location, replay merged source, quantity unkeyed và checkout/payment đa shop không lặp side effect DB.

**Tạo mới · +56 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/IdempotencyFlowIT.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/IdempotencyFlowIT.java
@@ -0,0 +1,56 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+import com.example.demo.config.EndToEndIntegrationSupport;
+import java.util.Map;
+import org.junit.jupiter.api.Test;
+
+class IdempotencyFlowIT extends EndToEndIntegrationSupport {
+    @Test void realHttpReplaysCreationAndMergedSourceAfterResponseLoss() throws Exception {
+        var first=products.catalog();var target=products.catalog();var browser=browser();
+        Long actor=register(browser,"idempotency-browser");
+        var address=Map.of("recipientName","Flow recipient","recipientPhone","0901234567","addressText","original","isDefault",true);
+        var created=browser.post("/api/me/addresses",address,"address-command");
+        assertThat(created.statusCode()).isEqualTo(201);
+        var replay=browser.post("/api/me/addresses",address,"address-command");
+        assertThat(replay.body()).isEqualTo(created.body());
+        assertThat(replay.headers().firstValue("Location")).isEqualTo(created.headers().firstValue("Location"));
+        json(browser.post("/api/me/cart/items",Map.of("productVariantId",first.variantId(),"quantity",2)),200);
+        json(browser.post("/api/me/cart/items",Map.of("productVariantId",target.variantId(),"quantity",3)),200);
+        Long sourceId=jdbc.queryForObject("select ci.id from cart_items ci join carts c on c.id=ci.cart_id where c.user_id=? and ci.product_variant_id=?",Long.class,actor,first.variantId());
+        Long targetId=jdbc.queryForObject("select ci.id from cart_items ci join carts c on c.id=ci.cart_id where c.user_id=? and ci.product_variant_id=?",Long.class,actor,target.variantId());
+        String path="/api/me/cart/items/"+sourceId+"/change-variant";
+        var changed=browser.post(path,Map.of("targetProductVariantId",target.variantId()),"variant-command");
+        var result=json(changed,200);assertThat(result.get("resultingItemId").asLong()).isEqualTo(targetId);
+        assertThat(result.get("merged").asBoolean()).isTrue();
+        var repeat=browser.post(path,Map.of("targetProductVariantId",target.variantId()),"variant-command");
+        assertThat(repeat.statusCode()).isEqualTo(200);assertThat(repeat.body()).isEqualTo(changed.body());
+        json(browser.put("/api/me/cart/items/"+targetId+"/quantity",Map.of("quantity",4)),200);
+        assertThat(jdbc.queryForObject("select quantity from cart_items where id=?",Integer.class,targetId)).isEqualTo(4);
+        assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(2);
+    }
+    @Test void realHttpCheckoutAndPaymentReplayAcrossMultipleShops() throws Exception {
+        var first=products.catalog();var second=products.catalog();var browser=browser();
+        Long actor=register(browser,"idempotency-checkout");
+        Long address=createAddress(browser,"delivery snapshot");
+        json(browser.post("/api/me/cart/items",Map.of("productVariantId",first.variantId(),"quantity",2)),200);
+        json(browser.post("/api/me/cart/items",Map.of("productVariantId",second.variantId(),"quantity",1)),200);
+        var command=Map.of("addressId",address,"paymentMethod","COD");
+        var checkout=browser.post("/api/me/cart/checkout",command,"checkout-command");
+        assertThat(checkout.statusCode()).isEqualTo(200);
+        var replay=browser.post("/api/me/cart/checkout",command,"checkout-command");
+        assertThat(replay.statusCode()).isEqualTo(200);assertThat(replay.body()).isEqualTo(checkout.body());
+        var orders=jdbc.queryForList("select o.id from orders o join checkouts c on c.id=o.checkout_id where c.user_id=?",Long.class,actor);
+        assertThat(orders).hasSize(2);
+        assertThat(jdbc.queryForObject("select reserved_quantity from inventories where product_variant_id=?",Integer.class,first.variantId())).isEqualTo(4);
+        assertThat(jdbc.queryForObject("select reserved_quantity from inventories where product_variant_id=?",Integer.class,second.variantId())).isEqualTo(3);
+        for(Long order:orders){
+            String path="/api/me/orders/"+order+"/pay",key="pay-"+order;
+            var paid=browser.post(path,null,key);assertThat(paid.statusCode()).isEqualTo(200);assertThat(paid.body()).isEmpty();
+            var again=browser.post(path,null,key);assertThat(again.statusCode()).isEqualTo(200);assertThat(again.body()).isEmpty();
+        }
+        assertThat(jdbc.queryForObject("select count(*) from payments where payment_status='SUCCESS'",Long.class)).isEqualTo(2);
+        assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isEqualTo(4);
+    }
+
+}
```

<a id="file-64"></a>

### 64. src/test/java/com/example/demo/idempotency/IdempotencyIntegrationConfigTest.java

Kiểm tra mapping rate-limit split giữ cùng budget và CORS cho key/Location không expose credential headers.

**Tạo mới · +30 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/IdempotencyIntegrationConfigTest.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/IdempotencyIntegrationConfigTest.java
@@ -0,0 +1,30 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+import com.example.demo.auth.config.CorsConfig;
+import com.example.demo.ratelimit.config.RateLimitProperties;
+import com.example.demo.ratelimit.model.RateLimitStage;
+import com.example.demo.ratelimit.resolver.*;
+import java.util.List;
+import org.junit.jupiter.api.Test;
+import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
+import org.springframework.boot.context.properties.bind.Binder;
+import org.springframework.mock.env.MockEnvironment;
+import org.springframework.mock.web.MockHttpServletRequest;
+
+class IdempotencyIntegrationConfigTest {
+    @Test void splitRoutesPreserveTheSameCartRateLimitBudgetAndRemoveMixedPutMapping() {
+        var env=new MockEnvironment();ConfigDataEnvironmentPostProcessor.applyTo(env);
+        var props=Binder.get(env).bind("app.rate-limit",RateLimitProperties.class).get();
+        var policies=new RateLimitPolicyResolver(new RateLimitKeyResolver(),props);
+        assertThat(policies.matchEndpoint(new MockHttpServletRequest("PUT","/api/me/cart/items/7/quantity"),RateLimitStage.POST_AUTH)).contains("cart-item");
+        assertThat(policies.matchEndpoint(new MockHttpServletRequest("POST","/api/me/cart/items/7/change-variant"),RateLimitStage.POST_AUTH)).contains("cart-item");
+        assertThat(policies.matchEndpoint(new MockHttpServletRequest("PUT","/api/me/cart/items/7"),RateLimitStage.POST_AUTH)).isEmpty();
+    }
+    @Test void browserClientsCanSendTheKeyAndReadCreationLocationWithoutCredentialExposure() {
+        var request=new MockHttpServletRequest("OPTIONS","/api/me/addresses");
+        var config=new CorsConfig().corsConfigurationSource(List.of("https://frontend.example.test")).getCorsConfiguration(request);
+        assertThat(config.checkHeaders(List.of("Idempotency-Key","X-XSRF-TOKEN"))).contains("Idempotency-Key");
+        assertThat(config.getExposedHeaders()).contains("Location","Retry-After").doesNotContain("Set-Cookie","Authorization");
+    }
+}
```

<a id="file-65"></a>

### 65. src/test/java/com/example/demo/idempotency/IdempotencyOpenApiControllerIT.java

Đọc OpenAPI thật để kiểm tra sáu header bắt buộc, response schema và mixed PUT không còn.

**Tạo mới · +30 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/IdempotencyOpenApiControllerIT.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/IdempotencyOpenApiControllerIT.java
@@ -0,0 +1,30 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
+import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
+import com.example.demo.config.ApiIntegrationSupport;
+import org.junit.jupiter.api.Test;
+
+class IdempotencyOpenApiControllerIT extends ApiIntegrationSupport {
+    @Test void protectedOperationsDocumentMandatoryKeysAndOriginalResponseSchemas() throws Exception {
+        Long actor=identities.user();
+        var response=mvc.perform(get("/v3/api-docs").cookie(accessToken(actor))).andExpect(status().isOk()).andReturn().getResponse();
+        var paths=objectMapper.readTree(response.getContentAsString()).get("paths");
+        String[][] operations={{"/api/me/cart/checkout","post"},{"/api/me/orders/{orderId}/pay","post"},
+            {"/api/me/addresses","post"},{"/api/me/orders/{orderId}/items/{orderItemId}/review","post"},
+            {"/api/auth/password","put"},{"/api/me/cart/items/{itemId}/change-variant","post"}};
+        for(var entry:operations){
+            var parameters=paths.get(entry[0]).get(entry[1]).get("parameters");
+            boolean found=false;
+            if(parameters!=null)for(var parameter:parameters){if("Idempotency-Key".equals(parameter.path("name").asText())){
+                found=true;assertThat(parameter.path("required").asBoolean()).isTrue();
+                assertThat(parameter.path("schema").path("maxLength").asInt()).isEqualTo(128);
+            }}
+            assertThat(found).as("mandatory header for %s",entry[0]).isTrue();
+        }
+        assertThat(paths.get("/api/me/cart/items/{itemId}/change-variant").get("post").path("responses").path("200").path("content").path("application/json").path("schema").path("$ref").asText())
+            .endsWith("ChangeCartItemVariantResponse");
+        assertThat(paths.get("/api/me/cart/items/{itemId}").get("put")).isNull();
+    }
+}
```

<a id="file-66"></a>

### 66. src/test/java/com/example/demo/idempotency/IdempotencyRecordRepositoryIT.java

PostgreSQL thật cho scope/commit/rollback/wait/visibility, invariant response có NULL và upgrade schema V9 lên V10.

**Tạo mới · +122 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/IdempotencyRecordRepositoryIT.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/IdempotencyRecordRepositoryIT.java
@@ -0,0 +1,122 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+
+import com.example.demo.config.ServiceIntegrationSupport;
+import com.example.demo.idempotency.persistence.IdempotencyRecordRepository;
+import com.example.demo.idempotency.response.HttpResponseSnapshot;
+import java.util.*;
+import java.util.concurrent.*;
+import org.junit.jupiter.api.Test;
+import org.springframework.beans.factory.annotation.Autowired;
+import org.springframework.transaction.support.TransactionTemplate;
+
+class IdempotencyRecordRepositoryIT extends ServiceIntegrationSupport {
+    @Autowired org.testcontainers.postgresql.PostgreSQLContainer postgres;
+    @Autowired IdempotencyRecordRepository repository;
+    private final byte[] digest = new byte[32];
+
+    @Test
+    void commitsOnlyCompleteSnapshotsAndPreservesOriginalBytes() {
+        long id=inTransaction(() -> {
+            long claimed=repository.claim(1L,"op","Key",1,"test-v1",digest).orElseThrow();
+            repository.complete(claimed,new HttpResponseSnapshot(201,new byte[]{1,2,3},Map.of("Location",List.of("/original/9"))));
+            return claimed;
+        });
+        inTransaction(() -> {
+            assertThat(repository.claim(1L,"op","Key",1,"test-v1",digest)).isEmpty();
+            var saved=repository.find(1L,"op","Key");
+            assertThat(saved.id()).isEqualTo(id);
+            assertThat(saved.snapshot().body()).containsExactly(1,2,3);
+            assertThat(saved.snapshot().headers()).containsEntry("Location",List.of("/original/9"));
+            return null;
+        });
+    }
+
+    @Test
+    void incompleteClaimsCannotCommitEvenIfCallerForgetsFinalization() {
+        assertThatThrownBy(() -> inTransaction(() -> repository.claim(1L,"op","incomplete",1,"test-v1",digest)))
+            .isInstanceOf(RuntimeException.class);
+        assertThat(jdbc.queryForObject("select count(*) from idempotency_records where idempotency_key='incomplete'",Long.class)).isZero();
+    }
+
+    @Test
+    void partiallyFinalizedRowCannotExploitSqlNullCheckSemantics() {
+        assertThatThrownBy(() -> inTransaction(() -> {
+            jdbc.update("""
+                INSERT INTO idempotency_records (principal_id,operation_id,idempotency_key,
+                    fingerprint_version,fingerprint_key_id,request_fingerprint,response_status,
+                    response_body,response_headers,snapshot_version,completed_at)
+                VALUES (1,'op','partial',1,'test-v1',?,NULL,?,CAST('{}' AS jsonb),1,now())
+                """, digest, new byte[0]);
+            return null;
+        })).isInstanceOf(RuntimeException.class);
+        assertThat(jdbc.queryForObject("select count(*) from idempotency_records",Long.class)).isZero();
+    }
+
+    @Test
+    void rollbackRemovesClaimAndAllowsDifferentFingerprint() {
+        assertThatThrownBy(() -> inTransaction(() -> {
+            repository.claim(1L,"op","rollback",1,"test-v1",digest);
+            throw new IllegalStateException("business failure");
+        })).isInstanceOf(IllegalStateException.class);
+        inTransaction(() -> {
+            byte[] changed=new byte[32];changed[0]=1;
+            long id=repository.claim(1L,"op","rollback",1,"test-v1",changed).orElseThrow();
+            repository.complete(id,new HttpResponseSnapshot(204,new byte[0],Map.of()));
+            return null;
+        });
+    }
+
+    @Test
+    void uniqueInsertWaitsThenSeparateSelectSeesCommittedWinner() throws Exception {
+        try (var pool=Executors.newFixedThreadPool(2)) {
+            var claimed=new CountDownLatch(1);var release=new CountDownLatch(1);var secondStarted=new CountDownLatch(1);
+            Future<?> owner=pool.submit(() -> inTransaction(() -> {
+                long id=repository.claim(1L,"op","wait",1,"test-v1",digest).orElseThrow();
+                claimed.countDown();await(release);
+                repository.complete(id,new HttpResponseSnapshot(200,new byte[]{9},Map.of()));return null;
+            }));
+            assertThat(claimed.await(15,TimeUnit.SECONDS)).isTrue();
+            Future<?> waiter=pool.submit(() -> inTransaction(() -> {
+                secondStarted.countDown();
+                assertThat(repository.claim(1L,"op","wait",1,"test-v1",digest)).isEmpty();
+                assertThat(repository.find(1L,"op","wait").snapshot().body()).containsExactly(9);return null;
+            }));
+            assertThat(secondStarted.await(15,TimeUnit.SECONDS)).isTrue();
+            try {
+                awaitDatabaseWait();
+                assertThat(waiter.isDone()).isFalse();
+            } finally {release.countDown();}
+            owner.get(15,TimeUnit.SECONDS);waiter.get(15,TimeUnit.SECONDS);
+        }
+    }
+
+    @Test
+    void additiveMigrationUpgradesAnExistingV9SchemaWithoutRewritingHistory() {
+        String schema="idem_upgrade_"+java.util.UUID.randomUUID().toString().replace("-","");
+        var before=org.flywaydb.core.Flyway.configure().dataSource(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword())
+            .schemas(schema).defaultSchema(schema).locations("classpath:db/migration").target("9").load();
+        before.migrate();
+        assertThat(before.info().current().getVersion().getVersion()).isEqualTo("9");
+        var upgrade=org.flywaydb.core.Flyway.configure().dataSource(postgres.getJdbcUrl(),postgres.getUsername(),postgres.getPassword())
+            .schemas(schema).defaultSchema(schema).locations("classpath:db/migration").load();
+        assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(1);
+        assertThat(upgrade.info().current().getVersion().getVersion()).isEqualTo("10");
+        assertThat(jdbc.queryForObject("select count(*) from "+schema+".idempotency_records",Long.class)).isZero();
+    }
+
+    private void awaitDatabaseWait() {
+        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);
+        while(System.nanoTime()<deadline) {
+            Long count=jdbc.queryForObject("select count(*) from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like '%idempotency_records%'",Long.class);
+            if(count!=null && count>0)return;
+            Thread.onSpinWait();
+        }
+        fail("Contender never entered PostgreSQL unique-constraint wait");
+    }
+    private static void await(CountDownLatch latch) {
+        try {if(!latch.await(20,TimeUnit.SECONDS))throw new AssertionError("Test gate expired");}
+        catch(InterruptedException exception){Thread.currentThread().interrupt();throw new AssertionError(exception);}
+    }
+}
```

<a id="file-67"></a>

### 67. src/test/java/com/example/demo/idempotency/ProtectedOperationsControllerIT.java

API/DB thật cho năm route còn lại: replay byte/Location/empty-body, fingerprint/defaults, domain/persistence rollback, secret exclusion, quyền/CSRF và scope.

**Tạo mới · +160 / −0 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/idempotency/ProtectedOperationsControllerIT.java)

```diff
--- /dev/null
+++ b/src/test/java/com/example/demo/idempotency/ProtectedOperationsControllerIT.java
@@ -0,0 +1,160 @@
+package com.example.demo.idempotency;
+
+import static org.assertj.core.api.Assertions.*;
+import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
+import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
+import com.example.demo.config.ApiIntegrationSupport;
+import com.example.demo.fixture.catalog.ProductFixtures;
+import com.example.demo.fixture.order.OrderFixtures;
+import com.example.demo.order.enums.OrderStatus;
+import com.example.demo.payment.enums.PaymentStatus;
+import com.example.demo.user.entity.User;
+import com.example.demo.user.enums.PermissionName;
+import java.util.*;
+import org.junit.jupiter.api.BeforeEach;
+import org.junit.jupiter.api.Test;
+import org.springframework.beans.factory.annotation.Autowired;
+import org.springframework.http.MediaType;
+import org.springframework.mock.web.MockHttpServletResponse;
+import org.springframework.security.crypto.password.PasswordEncoder;
+import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
+
+class ProtectedOperationsControllerIT extends ApiIntegrationSupport {
+    @Autowired PasswordEncoder passwords;
+    ProductFixtures.Catalog catalog;Long buyer,cart,item,address;
+    @BeforeEach void fixtures(){
+        catalog=products.catalog();buyer=identities.user(PermissionName.CART_MANAGE,PermissionName.ORDER_MANAGE,
+            PermissionName.PAYMENT_MANAGE,PermissionName.ADDRESS_MANAGE,PermissionName.REVIEW_MANAGE);
+        cart=carts.cart(buyer);item=carts.item(cart,catalog.variantId(),2,true);address=users.address(buyer,true);
+        inTransaction(()->{entityManager.find(User.class,buyer).setPassword(passwords.encode("old-password"));return null;});
+    }
+
+    @Test void checkoutRequiresKeyAndReplaysWithoutCreatingAnotherOrderOrReservation() throws Exception {
+        var body=Map.of("addressId",address,"paymentMethod","COD");
+        mvc.perform(req(post("/api/me/cart/checkout"),body,null)).andExpect(status().isBadRequest());
+        MockHttpServletResponse first=mvc.perform(req(post("/api/me/cart/checkout"),body,"checkout"))
+            .andExpect(status().isOk()).andReturn().getResponse();
+        Long reserved=jdbc.queryForObject("select reserved_quantity from inventories where product_variant_id=?",Long.class,catalog.variantId());
+        MockHttpServletResponse replay=mvc.perform(req(post("/api/me/cart/checkout"),body,"checkout")).andExpect(status().isOk()).andReturn().getResponse();
+        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());
+        assertThat(jdbc.queryForObject("select count(*) from checkouts",Long.class)).isEqualTo(1);
+        assertThat(jdbc.queryForObject("select count(*) from payments",Long.class)).isEqualTo(1);
+        assertThat(jdbc.queryForObject("select reserved_quantity from inventories where product_variant_id=?",Long.class,catalog.variantId())).isEqualTo(reserved);
+        mvc.perform(req(post("/api/me/cart/checkout"),Map.of("addressId",address,"paymentMethod","MOMO"),"checkout")).andExpect(status().isConflict());
+    }
+    @Test void checkoutBusinessFailureLeavesNoClaimAndSameKeyCanExecuteAfterCorrection() throws Exception {
+        jdbc.update("update cart_items set is_selected=false where id=?",item);
+        var body=Map.of("addressId",address,"paymentMethod","COD");
+        mvc.perform(req(post("/api/me/cart/checkout"),body,"retry-after-abort")).andExpect(status().isBadRequest());
+        assertThat(count()).isZero();assertThat(jdbc.queryForObject("select count(*) from checkouts",Long.class)).isZero();
+        jdbc.update("update cart_items set is_selected=true where id=?",item);
+        mvc.perform(req(post("/api/me/cart/checkout"),body,"retry-after-abort")).andExpect(status().isOk());
+    }
+    @Test void paymentReplaysOriginalEmptySuccessInsteadOfPendingValidationFailure() throws Exception {
+        var purchase=orders.purchase(buyer,catalog,OrderStatus.PENDING);payments.payment(purchase.orderId(),PaymentStatus.PENDING);
+        String path="/api/me/orders/"+purchase.orderId()+"/pay";
+        mvc.perform(req(post(path),null,null)).andExpect(status().isBadRequest());
+        var first=mvc.perform(req(post(path),null,"pay")).andExpect(status().isOk()).andReturn().getResponse();
+        var paidAt=jdbc.queryForObject("select paid_at from payments where order_id=?",Object.class,purchase.orderId());
+        var replay=mvc.perform(req(post(path),null,"pay")).andExpect(status().isOk()).andReturn().getResponse();
+        assertThat(first.getContentAsByteArray()).isEmpty();assertThat(replay.getContentAsByteArray()).isEmpty();
+        assertThat(jdbc.queryForObject("select paid_at from payments where order_id=?",Object.class,purchase.orderId())).isEqualTo(paidAt);
+        mvc.perform(req(post(path),null,"new-payment-intent")).andExpect(status().isConflict());assertThat(count()).isEqualTo(1);
+    }
+    @Test void paymentOrderPathIsPartOfFingerprintAndForeignOwnershipIsEnforced() throws Exception {
+        var a=orders.purchase(buyer,catalog,OrderStatus.PENDING);var b=orders.purchase(buyer,catalog,OrderStatus.PENDING);
+        payments.payment(a.orderId(),PaymentStatus.PENDING);payments.payment(b.orderId(),PaymentStatus.PENDING);
+        mvc.perform(req(post("/api/me/orders/"+a.orderId()+"/pay"),null,"order-path")).andExpect(status().isOk());
+        mvc.perform(req(post("/api/me/orders/"+b.orderId()+"/pay"),null,"order-path")).andExpect(status().isConflict());
+        assertThat(jdbc.queryForObject("select payment_status from payments where order_id=?",String.class,b.orderId())).isEqualTo("PENDING");
+    }
+    @Test void addressReplaysOriginalLocationAndBodyAfterResourceChanges() throws Exception {
+        Map<String,Object> body=addressBody();
+        mvc.perform(req(post("/api/me/addresses"),body,null)).andExpect(status().isBadRequest());
+        var first=mvc.perform(req(post("/api/me/addresses"),body,"address")).andExpect(status().isCreated()).andReturn().getResponse();
+        Long created=objectMapper.readTree(first.getContentAsString()).get("id").asLong();
+        jdbc.update("update addresses set address_text='later' where id=?",created);
+        var replay=mvc.perform(req(post("/api/me/addresses"),body,"address")).andExpect(status().isCreated()).andReturn().getResponse();
+        assertThat(replay.getHeader("Location")).isEqualTo(first.getHeader("Location"));
+        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());
+        assertThat(jdbc.queryForObject("select count(*) from addresses where user_id=?",Long.class,buyer)).isEqualTo(2);
+        body.put("addressText","another");mvc.perform(req(post("/api/me/addresses"),body,"address")).andExpect(status().isConflict());
+    }
+    @Test void addressOmittedNullAndFalseDefaultAreEquivalent() throws Exception {
+        var body=addressBody();mvc.perform(req(post("/api/me/addresses"),body,"defaults")).andExpect(status().isCreated());
+        body.put("isDefault",null);mvc.perform(req(post("/api/me/addresses"),body,"defaults")).andExpect(status().isCreated());
+        body.put("isDefault",false);mvc.perform(req(post("/api/me/addresses"),body,"defaults")).andExpect(status().isCreated());
+        assertThat(count()).isEqualTo(1);
+    }
+    @Test void addressPersistenceFailureRollsBackDefaultChangesAndClaim() throws Exception {
+        jdbc.execute("alter table addresses add constraint ck_test_address_abort check (address_text <> 'reject-this') not valid");
+        var body=addressBody();body.put("addressText","reject-this");body.put("isDefault",true);
+        try {
+            mvc.perform(req(post("/api/me/addresses"),body,"address-abort")).andExpect(status().isConflict());
+            assertThat(count()).isZero();
+            assertThat(jdbc.queryForObject("select count(*) from addresses where user_id=?",Long.class,buyer)).isEqualTo(1);
+            assertThat(jdbc.queryForObject("select is_default from addresses where id=?",Boolean.class,address)).isTrue();
+        } finally { jdbc.execute("alter table addresses drop constraint ck_test_address_abort"); }
+        mvc.perform(req(post("/api/me/addresses"),body,"address-abort")).andExpect(status().isCreated());
+        assertThat(count()).isEqualTo(1);
+    }
+    @Test void reviewReplaysOriginalEvenAfterCurrentReviewChanges() throws Exception {
+        var purchase=orders.purchase(buyer,catalog,OrderStatus.COMPLETED);String path=reviewPath(purchase);
+        var body=new LinkedHashMap<String,Object>();body.put("rating",5);body.put("comment","original");
+        mvc.perform(req(post(path),body,null)).andExpect(status().isBadRequest());
+        var first=mvc.perform(req(post(path),body,"review")).andExpect(status().isOk()).andReturn().getResponse();
+        jdbc.update("update reviews set rating=3, comment='later' where order_item_id=?",purchase.itemId());
+        body.put("imageIds",List.of());
+        var replay=mvc.perform(req(post(path),body,"review")).andExpect(status().isOk()).andReturn().getResponse();
+        assertThat(replay.getContentAsByteArray()).isEqualTo(first.getContentAsByteArray());
+        body.put("rating",4);mvc.perform(req(post(path),body,"review")).andExpect(status().isConflict());
+        assertThat(jdbc.queryForObject("select count(*) from reviews",Long.class)).isEqualTo(1);
+    }
+    @Test void reviewFailureRollsBackClaimAndImageInputsDoNotTriggerStorageCalls() throws Exception {
+        var purchase=orders.purchase(buyer,catalog,OrderStatus.COMPLETED);
+        var body=Map.of("rating",5,"imageIds",List.of(Long.MAX_VALUE));
+        mvc.perform(req(post(reviewPath(purchase)),body,"bad-image")).andExpect(status().isNotFound());
+        assertThat(count()).isZero();assertThat(jdbc.queryForObject("select count(*) from reviews",Long.class)).isZero();
+    }
+    @Test void passwordReplaysWithoutCheckingOldPasswordAndStoresNoCredentials() throws Exception {
+        var body=Map.of("currentPassword","old-password","newPassword","new-password");
+        mvc.perform(req(put("/api/auth/password"),body,null)).andExpect(status().isBadRequest());
+        mvc.perform(req(put("/api/auth/password"),body,"password")).andExpect(status().isNoContent());
+        String hash=jdbc.queryForObject("select password from users where id=?",String.class,buyer);
+        mvc.perform(req(put("/api/auth/password"),body,"password")).andExpect(status().isNoContent());
+        assertThat(jdbc.queryForObject("select password from users where id=?",String.class,buyer)).isEqualTo(hash);
+        assertThat(passwords.matches("new-password",hash)).isTrue();
+        mvc.perform(req(put("/api/auth/password"),Map.of("currentPassword","old-password","newPassword","another-password"),"password"))
+            .andExpect(status().isConflict());
+        mvc.perform(req(put("/api/auth/password"),body,"different-command")).andExpect(status().isBadRequest());
+        String record=jdbc.queryForObject("select row_to_json(r)::text from idempotency_records r",String.class);
+        assertThat(record).doesNotContain("old-password","new-password",hash);assertThat(count()).isEqualTo(1);
+    }
+    @Test void passwordFailureDoesNotCacheFailureAndChangedInputCanClaimAfterRollback() throws Exception {
+        mvc.perform(req(put("/api/auth/password"),Map.of("currentPassword","wrong-password","newPassword","new-password"),"correct-later")).andExpect(status().isBadRequest());
+        assertThat(count()).isZero();
+        mvc.perform(req(put("/api/auth/password"),Map.of("currentPassword","old-password","newPassword","new-password"),"correct-later")).andExpect(status().isNoContent());
+    }
+    @Test void permissionRevocationAndCsrfStillApplyToReplay() throws Exception {
+        var body=addressBody();mvc.perform(req(post("/api/me/addresses"),body,"revoked")).andExpect(status().isCreated());
+        jdbc.update("delete from role_permissions where permission_id in (select id from permissions where permission_name='ADDRESS_MANAGE')");
+        mvc.perform(req(post("/api/me/addresses"),body,"revoked")).andExpect(status().isForbidden());
+        mvc.perform(post("/api/me/addresses").cookie(accessToken(buyer)).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)).header("Idempotency-Key","revoked"))
+            .andExpect(status().isForbidden());
+        assertThat(count()).isEqualTo(1);
+    }
+    @Test void sameTextKeyIsIndependentAcrossOperationsAndPrincipals() throws Exception {
+        mvc.perform(req(post("/api/me/addresses"),addressBody(),"shared")).andExpect(status().isCreated());
+        mvc.perform(req(put("/api/auth/password"),Map.of("currentPassword","old-password","newPassword","new-password"),"shared")).andExpect(status().isNoContent());
+        Long other=identities.user(PermissionName.ADDRESS_MANAGE);
+        mvc.perform(withCsrf(post("/api/me/addresses")).cookie(accessToken(other)).header("Idempotency-Key","shared").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(addressBody())))
+            .andExpect(status().isCreated());assertThat(count()).isEqualTo(3);
+    }
+    private String reviewPath(OrderFixtures.Purchase p){return "/api/me/orders/"+p.orderId()+"/items/"+p.itemId()+"/review";}
+    private Map<String,Object> addressBody(){var body=new LinkedHashMap<String,Object>();body.put("recipientName","Alice");body.put("recipientPhone","0901234567");body.put("addressText","original");return body;}
+    private MockHttpServletRequestBuilder req(MockHttpServletRequestBuilder request,Object body,String key)throws Exception {
+        var req=withCsrf(request).cookie(accessToken(buyer));if(key!=null)req.header("Idempotency-Key",key);
+        return body==null?req:req.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
+    }
+    private long count(){return jdbc.queryForObject("select count(*) from idempotency_records",Long.class);}
+}
```

<a id="file-68"></a>

### 68. src/test/java/com/example/demo/order/controller/OrderControllerIT.java

Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật.

**Chỉnh sửa · +6 / −6 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/order/controller/OrderControllerIT.java)

```diff
--- a/src/test/java/com/example/demo/order/controller/OrderControllerIT.java
+++ b/src/test/java/com/example/demo/order/controller/OrderControllerIT.java
@@ -58,9 +58,9 @@
         throws Exception {
         OrderFixtures.Purchase purchase = purchase();
 
         mvc.perform(
-            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId())).cookie(
+            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                 accessToken(purchase.userId())
             )
         ).andExpect(status().isOk());
 
@@ -102,9 +102,9 @@
             purchase.catalog().variantId()
         );
 
         mvc.perform(
-            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId())).cookie(
+            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                 accessToken(purchase.userId())
             )
         ).andExpect(status().isOk());
 
@@ -137,9 +137,9 @@
         OrderFixtures.Purchase purchase = purchase();
         Long other = identities.user(PermissionName.ORDER_MANAGE, PermissionName.PAYMENT_MANAGE);
 
         mvc.perform(
-            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId())).cookie(accessToken(other))
+            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(accessToken(other))
         ).andExpect(status().isNotFound());
 
         assertThat(
             jdbc.queryForObject(
@@ -157,9 +157,9 @@
         OrderFixtures.Purchase purchase = purchase();
         Long caller = identities.user(permission);
 
         mvc.perform(
-            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId())).cookie(
+            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                 accessToken(caller)
             )
         ).andExpect(status().isForbidden());
 
@@ -194,15 +194,15 @@
     @Test
     void payForOrder_shouldRejectRepeatedPaymentWithoutReducingStockTwice() throws Exception {
         OrderFixtures.Purchase purchase = purchase();
         mvc.perform(
-            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId())).cookie(
+            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                 accessToken(purchase.userId())
             )
         ).andExpect(status().isOk());
 
         mvc.perform(
-            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId())).cookie(
+            withCsrf(post("/api/me/orders/{id}/pay", purchase.orderId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString())).cookie(
                 accessToken(purchase.userId())
             )
         ).andExpect(status().isConflict());
 
```

<a id="file-69"></a>

### 69. src/test/java/com/example/demo/order/controller/OrderControllerTest.java

MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB.

**Chỉnh sửa · +9 / −5 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/order/controller/OrderControllerTest.java)

```diff
--- a/src/test/java/com/example/demo/order/controller/OrderControllerTest.java
+++ b/src/test/java/com/example/demo/order/controller/OrderControllerTest.java
@@ -16,9 +16,12 @@
 import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
 
 import com.example.demo.common.exception.DataConsistencyException;
 import com.example.demo.common.exception.ResourceNotFoundException;
-import com.example.demo.config.ControllerTestSupport;
+import com.example.demo.config.IdempotencyControllerTestSupport;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import org.springframework.context.annotation.Import;
+import com.example.demo.order.application.OrderCommandApplicationService;
 import com.example.demo.order.dto.response.OrderResponse;
 import com.example.demo.order.dto.response.OrderSummaryResponse;
 import com.example.demo.order.service.OrderService;
 import com.example.demo.payment.exception.PaymentProcessingException;
@@ -31,10 +34,11 @@
 import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 import org.springframework.security.core.authority.SimpleGrantedAuthority;
 import org.springframework.test.context.bean.override.mockito.MockitoBean;
 
+@Import({OrderCommandApplicationService.class, SnapshotSerializer.class})
 @WebMvcTest(OrderController.class)
-class OrderControllerTest extends ControllerTestSupport {
+class OrderControllerTest extends IdempotencyControllerTestSupport {
 
     @MockitoBean
     OrderService orderService;
 
@@ -69,9 +73,9 @@
     }
 
     @Test
     void payForOrder_shouldReturnOkForPostWithAuthenticatedUser() throws Exception {
-        mvc.perform(post("/api/me/orders/6/pay").with(csrf()))
+        mvc.perform(post("/api/me/orders/6/pay").with(csrf()).header("Idempotency-Key", "mvc-unit-command"))
             .andExpect(status().isOk())
             .andExpect(content().string(""));
 
         verify(orderService).payForOrder(1L, 6L);
@@ -83,9 +87,9 @@
         RuntimeException exception
     ) throws Exception {
         doThrow(exception).when(orderService).payForOrder(1L, 6L);
 
-        mvc.perform(post("/api/me/orders/6/pay").with(csrf()))
+        mvc.perform(post("/api/me/orders/6/pay").with(csrf()).header("Idempotency-Key", "mvc-unit-command"))
             .andExpect(status().isInternalServerError())
             .andExpect(jsonPath("$.status").value(500))
             .andExpect(jsonPath("$.message").value("Internal server error"))
             .andExpect(jsonPath("$.path").value("/api/me/orders/6/pay"))
@@ -101,9 +105,9 @@
         mvc.perform(
             post("/api/me/orders/6/pay")
                 .with(jwt().jwt(token -> token.claim("userId", 1L))
                     .authorities(new SimpleGrantedAuthority(authority)))
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
         ).andExpect(status().isForbidden());
 
         verifyNoInteractions(orderService);
     }
```

<a id="file-70"></a>

### 70. src/test/java/com/example/demo/ratelimit/InitialRateLimitConfigTest.java

Cập nhật số rule và assertion quantity/variant dùng chung cart-item budget sau khi tách route.

**Chỉnh sửa · +3 / −1 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/ratelimit/InitialRateLimitConfigTest.java)

```diff
--- a/src/test/java/com/example/demo/ratelimit/InitialRateLimitConfigTest.java
+++ b/src/test/java/com/example/demo/ratelimit/InitialRateLimitConfigTest.java
@@ -46,9 +46,9 @@
     void importsAllPoliciesAndMapsOnlyExistingControllerMethods() throws ClassNotFoundException {
         var actual = controllerMappings();
         assertThat(properties.enabled()).isTrue();
         assertThat(properties.policies()).hasSize(23);
-        assertThat(properties.endpointRules()).hasSize(27).allSatisfy(rule ->
+        assertThat(properties.endpointRules()).hasSize(28).allSatisfy(rule ->
             assertThat(actual).contains(rule.method() + " " + rule.pattern()));
     }
 
     @Test
@@ -93,8 +93,10 @@
 
         var cart = resolve(request("POST", "/api/me/cart/items"), POST_AUTH);
         assertThat(ids(cart)).containsExactly("api-user", "cart-item-user");
         assertThat(resolve(request("DELETE", "/api/me/cart/items/99"), POST_AUTH)).isEqualTo(cart);
+        assertThat(resolve(request("PUT", "/api/me/cart/items/99/quantity"), POST_AUTH)).isEqualTo(cart);
+        assertThat(resolve(request("POST", "/api/me/cart/items/99/change-variant"), POST_AUTH)).isEqualTo(cart);
         assertThat(resolve(request("PUT", "/api/me/cart/items/12/selection"), POST_AUTH)).isEqualTo(cart);
     }
 
     private static RateLimitProperties loadProperties() {
```

<a id="file-71"></a>

### 71. src/test/java/com/example/demo/user/controller/AddressControllerIT.java

Cập nhật API integration caller cung cấp key cho route được bảo vệ; cart dùng URL/DTO quantity/variant riêng. Giữ kiểm tra business/security trên PostgreSQL thật.

**Chỉnh sửa · +4 / −4 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/user/controller/AddressControllerIT.java)

```diff
--- a/src/test/java/com/example/demo/user/controller/AddressControllerIT.java
+++ b/src/test/java/com/example/demo/user/controller/AddressControllerIT.java
@@ -26,9 +26,9 @@
         Long user = identities.user(PermissionName.ADDRESS_MANAGE);
         Long previous = users.address(user, true);
 
         mvc.perform(
-            withCsrf(post("/api/me/addresses"))
+            withCsrf(post("/api/me/addresses")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(user))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(addressRequest()))
         )
@@ -80,9 +80,9 @@
         Long user = identities.user(PermissionName.ADDRESS_MANAGE);
         Long address = users.address(user, true);
 
         mvc.perform(
-            withCsrf(put("/api/me/addresses/{id}", address))
+            withCsrf(put("/api/me/addresses/{id}", address)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(user))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(addressRequest()))
         )
@@ -139,9 +139,9 @@
         AddressRequest request = addressRequest();
         request.setRecipientName(" ");
 
         mvc.perform(
-            withCsrf(post("/api/me/addresses"))
+            withCsrf(post("/api/me/addresses")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                 .cookie(accessToken(user))
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         ).andExpect(status().isBadRequest());
@@ -155,9 +155,9 @@
         Long addressId = users.address(userId, true);
         AddressRequest request = addressRequest();
         request.setIsDefault(null);
 
-        mvc.perform(withCsrf(put("/api/me/addresses/{id}", addressId)).cookie(accessToken(userId))
+        mvc.perform(withCsrf(put("/api/me/addresses/{id}", addressId)).header("Idempotency-Key", java.util.UUID.randomUUID().toString()).cookie(accessToken(userId))
             .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request)))
             .andExpect(status().isOk())
             .andExpect(jsonPath("$.isDefault").value(true));
 
```

<a id="file-72"></a>

### 72. src/test/java/com/example/demo/user/controller/AddressControllerTest.java

MVC slice import adapter/serializer thật và dùng support executor mock mới; caller protected operation gửi key tường minh, cart caller dùng DTO/route đã tách. Đây không phải bằng chứng transaction DB.

**Chỉnh sửa · +12 / −8 dòng** · [Mở file hiện tại](../src/test/java/com/example/demo/user/controller/AddressControllerTest.java)

```diff
--- a/src/test/java/com/example/demo/user/controller/AddressControllerTest.java
+++ b/src/test/java/com/example/demo/user/controller/AddressControllerTest.java
@@ -16,9 +16,12 @@
 import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
 import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
 
 import com.example.demo.common.exception.ResourceNotFoundException;
-import com.example.demo.config.ControllerTestSupport;
+import com.example.demo.config.IdempotencyControllerTestSupport;
+import com.example.demo.idempotency.response.SnapshotSerializer;
+import org.springframework.context.annotation.Import;
+import com.example.demo.user.application.AddressCommandApplicationService;
 import com.example.demo.testdata.user.AddressTestData;
 import com.example.demo.user.dto.request.AddressRequest;
 import com.example.demo.user.dto.response.AddressResponse;
 import com.example.demo.user.service.AddressService;
@@ -31,10 +34,11 @@
 import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
 import org.springframework.http.MediaType;
 import org.springframework.test.context.bean.override.mockito.MockitoBean;
 
+@Import({AddressCommandApplicationService.class, SnapshotSerializer.class})
 @WebMvcTest(AddressController.class)
-class AddressControllerTest extends ControllerTestSupport {
+class AddressControllerTest extends IdempotencyControllerTestSupport {
 
     @MockitoBean
     AddressService addressService;
 
@@ -46,9 +50,9 @@
         response.setRecipientName("Alice");
         when(addressService.createAddress(eq(1L), any(AddressRequest.class))).thenReturn(response);
         mvc.perform(
             post("/api/me/addresses")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
             .andExpect(status().isCreated())
@@ -67,9 +71,9 @@
     @Test
     void createAddress_shouldReturnBadRequest_whenRequiredFieldsAreMissing() throws Exception {
         mvc.perform(
             post("/api/me/addresses")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content("{}")
         ).andExpect(status().isBadRequest());
 
@@ -115,9 +119,9 @@
             response
         );
         mvc.perform(
             put("/api/me/addresses/9")
-                .with(csrf())
+                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON)
                 .content(objectMapper.writeValueAsString(request))
         )
             .andExpect(status().isOk())
@@ -133,9 +137,9 @@
     void createAddress_shouldReturnBadRequest_whenPhoneHasWrongFormat() throws Exception {
         AddressRequest request = addressRequest();
         request.setRecipientPhone("1234567890");
 
-        mvc.perform(post("/api/me/addresses").with(csrf())
+        mvc.perform(post("/api/me/addresses").with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request)))
             .andExpect(status().isBadRequest());
 
         verifyNoInteractions(addressService);
@@ -147,18 +151,18 @@
     void updateAddress_shouldRejectInvalidPhoneBeforeCallingService(String phone) throws Exception {
         AddressRequest request = addressRequest();
         request.setRecipientPhone(phone);
 
-        mvc.perform(put("/api/me/addresses/9").with(csrf())
+        mvc.perform(put("/api/me/addresses/9").with(csrf()).header("Idempotency-Key", "mvc-unit-command")
                 .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request)))
             .andExpect(status().isBadRequest());
 
         verifyNoInteractions(addressService);
     }
 
     @Test
     void deleteAddress_shouldReturnNoContent_whenAddressIsOwnedByUser() throws Exception {
-        mvc.perform(delete("/api/me/addresses/9").with(csrf())).andExpect(status().isNoContent());
+        mvc.perform(delete("/api/me/addresses/9").with(csrf()).header("Idempotency-Key", "mvc-unit-command")).andExpect(status().isNoContent());
 
         verify(addressService).deleteAddress(1L, 9L);
     }
 
```

<a id="file-73"></a>

### 73. src/test/resources/application-test.properties

Thêm verifier key test cố định, biệt lập với môi trường production; không phải secret production.

**Chỉnh sửa · +4 / −0 dòng** · [Mở file hiện tại](../src/test/resources/application-test.properties)

```diff
--- a/src/test/resources/application-test.properties
+++ b/src/test/resources/application-test.properties
@@ -34,4 +34,8 @@
 spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch=true
 
 # Business test suites use the explicit test-profile rate-limit setting.
 app.rate-limit.enabled=false
+
+# Isolated idempotency HMAC verifier; never used outside the test profile.
+app.idempotency.fingerprint.active-key-id=test-v1
+app.idempotency.fingerprint.keys.test-v1=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=
```

<a id="file-74"></a>

### 74. TODOlist.md

Ghi nhận phần triển khai sáu operation; giữ P7 chưa hoàn tất do lỗi baseline. Giữ các mục auth/media và IDEM-FUTURE đã hoãn, không tạo thêm backlog trùng.

**Chỉnh sửa · +7 / −6 dòng** · [Mở file hiện tại](../TODOlist.md)

```diff
--- a/TODOlist.md
+++ b/TODOlist.md
@@ -19,18 +19,19 @@
 - [x] write CI/CD pipeline for backend service: build, test, docker image, push to registry, deploy to server and rollback.
 - [x] Rate limiting: giới hạn số lượng request theo IP, user, endpoint và các thông số khác.
 - [x] Refresh token and jwt token: cookie HttpOnly, SHA-256 hash trong PostgreSQL, rotation, thu hồi refresh session khi logout/reuse; hạn token 7 ngày mỗi lần cấp và hạn session tuyệt đối 30 ngày.
 - [x] Thu hồi access JWT trước expiry: deferred. Theo xác nhận ngày 2026-10-26, logout/reuse chỉ thu hồi refresh session; đổi mật khẩu giữ các refresh session hiện tại.
-- [ ] Implement the approved Idempotency Key scope only after explicit development authorization: PostgreSQL single-transaction claim/business/snapshot, waiting + exact success-only replay, versioned sensitive fingerprints, mandatory scoped client keys. No application idempotency wait timeout, cleanup/TTL/expiration reuse or automatic retry in this phase. Current protected operations: checkout, pay, address creation, review creation, password change and explicit variant-change command. Login/register/refresh and media deferred. Option 2 split approved: quantity-only PUT /api/me/cart/items/{itemId}/quantity remains unkeyed; new variant POST requires a key. A6/A7 closed: fresh same-target variant commands return validated 200 no-op preserving quantity; architecture finalized; implementation planning documentation prepared in [idempotency-implementation-plan.md](docs/idempotency-implementation-plan.md). See [cart API proposal](docs/cart-item-command-plan.md). See [architecture report](docs/idempotency-plan.md).
+- [ ] Complete P7 release verification for the implemented six-operation Idempotency Key scope. Implementation was explicitly authorized and performed; focused feature gates pass, while existing full-suite blockers remain. See [implementation report](docs/idempotency-implementation-report.md). This is the existing implementation task, not a new duplicate.
+- [ ] research more about pageable, sorting and filtering for list endpoints, apply it to all list endpoints more effectively.
 - [ ] research more about image storage, file upload, file download, file delete, file ownership and apply it to all endpoints and apply strategy pattern.
-- [ ] research more about pageable, sorting and filtering for list endpoints, apply it to all list endpoints more effectively.
 - [ ] apply email and SMS service: send email, send SMS, verify email, verify phone number, handle success/failure and retry.
 - [ ] apply retry, timeout.
 - [ ] DB pooling: connection pool, max size, min idle, timeout, validation query và các thông số khác.
 - [ ] Optimize performance: query, cache, lazy loading, batch processing và các luồng xử lý nặng, solve N+1 problem, redundant data. Performance test và profiling để tìm ra bottleneck. Using analyze explain postgre,...
 - [ ] apply redis cache for frequently accessed data.
   
 - [ ] apply nginx reverse proxy and SSL certificate for backend service.
+- [ ] apply searching techniques: full-text search, fuzzy search, autocomplete, highlight, filter and sort.
 - External transaction/recovery mechanisms for payment, storage, email/SMS and messaging are tracked once in **IDEM-FUTURE-02** below; do not implement them as part of current PostgreSQL-only idempotency.
 - [ ] apply security best practices: OWASP top 10, CSRF, XSS, SQL injection, input validation, output encoding, security headers, CORS, HTTPS, HSTS, CSP, rate limiting, authentication and authorization, httponly cookie, samesite, ...
 - [ ] apply logging and monitoring, pg_stat_statements, execution plan to find bottleneck, slow query, deadlock, lock contention, long running transaction and optimize performance and refine rate limit, transaction management, locking, isolation level, optimistic locking, pessimistic locking, deadlock and apply it to all endpoints.
 - [ ] Xây dựng và hoàn thiện test từ đầu: unit test, integration test và kiểm thử các luồng chính. Hiện xem như chưa làm test; source test cũ đã được xoá.
@@ -56,17 +57,17 @@
 - [ ] research about worker thread, message queue, event bus, pub/sub, kafka, rabbitmq and apply it to all endpoints.
 
 ## Authentication idempotency - finalized planning decisions (2026-11-23)
 
-Planning only; no code, migration or development is authorized. Generic Idempotency Key support for `PUT /api/auth/password` remains approved and is tracked by the main idempotency item and FLOW-10, not a duplicate implementation TODO. Apply keyed sensitive-request fingerprints and minimal non-sensitive replay results; never store plaintext passwords or recoverable credentials. See [the consolidated architecture report](docs/idempotency-plan.md) for requirements and approval-readiness checks. All other previously approved idempotency decisions remain unchanged.
+Implementation authorized on 2026-11-23 for the six approved operations only. Login/register/refresh stay deferred. Generic Idempotency Key support for `PUT /api/auth/password` remains approved and is tracked by the main idempotency item and FLOW-10, not a duplicate implementation TODO. Apply keyed sensitive-request fingerprints and minimal non-sensitive replay results; never store plaintext passwords or recoverable credentials. See [the consolidated architecture report](docs/idempotency-plan.md) for requirements and approval-readiness checks. All other previously approved idempotency decisions remain unchanged.
 
 - [ ] **IDEM-AUTH-LOGIN - Deferred / future work:** design idempotency for `POST /api/auth/login`; preserve existing login behavior and refresh-session creation in the current phase. Address duplicate attempts and secure credential replay/lost-response recovery without unnecessarily storing recoverable access or refresh tokens; do not introduce recoverable credentials solely for replay. Requires future design review before implementation.
 - [ ] **IDEM-AUTH-REGISTER - Deferred / future work:** design idempotency for `POST /api/auth/register`; preserve current registration behavior. Consider duplicate/concurrent requests, existing username uniqueness constraints and secure recovery from lost responses; do not store recoverable authentication credentials solely for replay or allow cross-account credential recovery. Requires future design review before implementation.
 - [ ] **IDEM-AUTH-REFRESH - Deferred / future work:** design safe concurrent-refresh/lost-response handling for `POST /api/auth/refresh`; preserve current rotation, locking, single-use tokens, reuse detection and session revocation. Define legitimate retry versus token theft/reuse, original token/session/attempt binding, successor lifecycle, revocation, credential minimization and client coordination; no generic replay bypass or retry window is approved. Requires future design review before implementation.
 
 ## Idempotency Key — Deferred Features and Future Improvements
 
-**Every item below is DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.** Current work remains architecture/planning only. Do not add code, migrations, dependencies, infrastructure or tests. See [architecture report](docs/idempotency-plan.md), [risk review](docs/idempotency-risk-review.md), [timelines](docs/idempotency-timelines.md) and [testing plan](docs/idempotency-testing-plan.md). Existing IDEM-AUTH-LOGIN/REGISTER/REFRESH entries above remain the single owners of deferred authentication features.
+**Every item below is DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.** The six-operation implementation is authorized; none of these deferred features is authorized or implemented. See [architecture report](docs/idempotency-plan.md), [risk review](docs/idempotency-risk-review.md), [timelines](docs/idempotency-timelines.md) and [testing plan](docs/idempotency-testing-plan.md). Existing IDEM-AUTH-LOGIN/REGISTER/REFRESH entries above remain the single owners of deferred authentication features.
 
 ### IDEM-FUTURE-01 — Business Operation Identifier / Checkout Session ID
 
 - [ ] **DEFERRED / NOT PART OF THE CURRENT IMPLEMENTATION.**
@@ -168,9 +169,9 @@
 - [ ] **FLOW-06 — Admin chưa triển khai:** bốn Admin controller trước đây đã bị xóa khỏi source hiện tại; không tiếp tục ghi “mọi endpoint trả 501”. Nếu admin vào scope, xác định actor/permission/ownership/DTO và business writers mới, đặc biệt product/voucher/status mutation; chưa có route là không có feature.
 - [ ] **FLOW-07 — Vừa · tiền và precision:** price có thể hợp lệ ở field nhưng nhân quantity/cộng totals vượt NUMERIC(38,2) hoặc @Digits của kết quả. Chốt maximum amount và business error trước persist; kiểm tra multiplication, rounding, cap và overflow. Bằng chứng: [ProductVariant](src/main/java/com/example/demo/catalog/entity/ProductVariant.java), [OrderItemServiceImpl](src/main/java/com/example/demo/order/service/impl/OrderItemServiceImpl.java), [OrderItem](src/main/java/com/example/demo/order/entity/OrderItem.java). Chưa có bằng chứng dữ liệu sai đã commit.
 - [ ] **FLOW-08 — Vừa · shipping/allocation demo:** [CheckoutServiceImpl](src/main/java/com/example/demo/order/service/impl/CheckoutServiceImpl.java) hard-code phí 10.000 mỗi shop và phân phối rounding remainder theo thứ tự hiện tại. Chốt tariff, đơn vị weight, thứ tự nhận remainder và exact-sum invariant; không tự đổi tổng tiền/historical snapshots.
 - [ ] **FLOW-09 — Cao trước real gateway · payment invariant:** normal flow tạo payment từ payable rồi reconcile platform discount; nhưng processPayment chỉ validate pending, chưa kiểm tra amount khớp order tại boundary. Chốt trusted internal precondition hay explicit checked invariant trước thu tiền; validate failure phải không đánh SUCCESS; stock chỉ consume khi người mua xác nhận nhận hàng theo quyết định 2026-11-22.
-- [ ] **FLOW-10 - API idempotency / planning only (2026-11-23):** see [architecture](docs/idempotency-plan.md) and [split cart API proposal](docs/cart-item-command-plan.md). Scope: checkout, DB-simulated pay, address/review creation, password change and explicit keyed variant command. Option 2/A6 approved: quantity-only PUT /api/me/cart/items/{itemId}/quantity stays unkeyed; migrate clients from the original mixed URL, with no fallback alias. Recommend POST /api/me/cart/items/{itemId}/change-variant with targetProductVariantId and source/result IDs in response; preserve reset-to-one, target merge selection, inventory validation and Cart locking. Plan legacy-client migration, no unkeyed mixed-operation bypass. A7 approved: fresh same-target command validates current eligibility/stock for existing quantity, returns 200 without changing quantity, persists success snapshot; validation failure follows F1 rollback. No mandatory design approvals remain. Implementation plan P0-P7 prepared: [idempotency-implementation-plan.md](docs/idempotency-implementation-plan.md); task execution remains unchecked pending explicit authorization. Key contract and login/register/refresh/media deferrals unchanged; no waiting deadline, cleanup/TTL, failure replay or automatic retry. No code/test/migration/dependency/client development authorized.
+- [ ] **FLOW-10 — API idempotency / implemented; P7 release gate pending (2026-11-23):** cross-reference the existing main implementation task and [implementation report](docs/idempotency-implementation-report.md), not a second implementation backlog. Six protected commands, mandatory keys and quantity/variant split are implemented. Quantity is PUT /api/me/cart/items/{itemId}/quantity without keys; variant is POST /api/me/cart/items/{itemId}/change-variant with resulting identity and approved validated same-target no-op. No legacy mixed PUT alias. Client cutover and HMAC-secret provisioning are required before rollout. Baseline FIX-09 test compilation and the previously documented catalog product-detail 500 prevent a full-suite/release-ready claim. Login/register/refresh/media and IDEM-FUTURE-01–07 remain deferred.
 
 
 ### Media và storage
 
@@ -307,6 +308,6 @@
 - [x] Checkout tiếp tục reserve inventory. Payment SUCCESS không giảm on-hand, không giảm reserved và không reserve thêm lần nữa; chỉ cập nhật payment, giữ nguyên order status.
 - [x] Người mua xác nhận qua `POST /api/me/orders/{orderId}/confirm-receipt`, yêu cầu đăng nhập, ORDER_MANAGE, CSRF và ownership. Chấp nhận order SHIPPED/DELIVERED có payment SUCCESS; chuyển COMPLETED và giảm cả on-hand/reserved đúng quantity snapshot trong một transaction.
 - [x] Khóa Order trước kiểm tra trạng thái; khóa inventory theo thứ tự variant ID. Request xác nhận lặp khi đã COMPLETED trả 204, không giảm kho thêm. Không đủ reservation thì rollback, giữ nguyên order status. Reservation cũ vẫn được fulfill nếu product/shop ngừng bán; không dùng active-only getter cho stock reduction.
 - [ ] Luồng admin/carrier chuyển order từ PENDING sang SHIPPED/DELIVERED chưa implement; API confirm-receipt không tự đánh dấu shipped hoặc bỏ qua điều kiện giao hàng. Các thay đổi lịch sử đã từng giảm stock khi payment không được tự động sửa/migrate.
-- Idempotency key hiện chỉ trong phạm vi thiết kế xử lý **request lặp**; chưa implement automatic retry, backoff, worker retry hoặc retry external service. Retry là scope tương lai và phải được quyết định riêng. Xử lý no-op trên receipt đã COMPLETED không phải cơ chế tự động retry.
+- Idempotency key đã triển khai cho sáu operation được duyệt để xử lý **request lặp**; chưa implement automatic retry, backoff, worker retry hoặc retry external service. Retry là scope tương lai và phải được quyết định riêng. Xử lý no-op trên receipt đã COMPLETED không phải cơ chế tự động retry.
 - Kiểm thử cuối **60 unit/controller + 27 PostgreSQL integration/API/E2E qua, 0 failures/errors/skipped**, gồm 9 ca receipt: SHIPPED/DELIVERED, xác nhận lặp, chưa shipped, chưa paid, ownership/permission/auth/CSRF, thiếu reservation rollback và product inactive. Log: [receipt-verification-final.log](receipt-verification-final.log). Một E2E multi-shop bị chặn trước checkout bởi API product 500, không nằm trong 27 ca pass; ghi nhận tại [receipt-verification.log](receipt-verification.log), chưa sửa lỗi catalog ngoài scope. Dùng PostgreSQL disposable và POM tạm loại 7 test compile lỗi đã biết; đã xóa POM tạm, không sửa pom.xml chính/DB dev/prod. Không chạy concurrency test.
```

<a id="file-75"></a>

### 75. docs/cart-item-command-plan.md

Chuyển trạng thái tài liệu từ đề xuất sang API đã triển khai; dẫn đến hướng dẫn client và kết quả kiểm thử.

**Chỉnh sửa · +2 / −2 dòng** · [Mở file hiện tại](../docs/cart-item-command-plan.md)

```diff
--- a/docs/cart-item-command-plan.md
+++ b/docs/cart-item-command-plan.md
@@ -1,11 +1,11 @@
 # Cart item quantity / variant command separation
 
-2026-11-23 · Architecture proposal only. **No source, tests, migrations, dependencies or clients are changed.** Parent: [Idempotency Architecture Decision Report](idempotency-plan.md).
+2026-11-23 · Approved API contract, implemented after explicit P0–P7 authorization. See [API/client migration guide](idempotency.md) and [implementation report](idempotency-implementation-report.md). Parent: [Idempotency Architecture Decision Report](idempotency-plan.md).
 
 ## 1. Approved direction and boundaries
 
-The user approved Option 2: separate quantity-only updates and variant changes into distinct API operations. Quantity updates do not require an Idempotency Key. Variant commands require one and inherit waiting, one PostgreSQL transaction, F1/success-only replay, immutable principal/operation/key scope, versioned fingerprints and exact committed HTTP snapshots. A6 is closed by this approval. The user subsequently selected `PUT /api/me/cart/items/{itemId}/quantity` for quantity updates instead of the original mixed route. Other specific contracts below are recommendations, not deployed APIs.
+The user approved Option 2: separate quantity-only updates and variant changes into distinct API operations. Quantity updates do not require an Idempotency Key. Variant commands require one and inherit waiting, one PostgreSQL transaction, F1/success-only replay, immutable principal/operation/key scope, versioned fingerprints and exact committed HTTP snapshots. A6 is closed by this approval. The user subsequently selected `PUT /api/me/cart/items/{itemId}/quantity` for quantity updates instead of the original mixed route. The contracts below are implemented in source; no deployment has occurred.
 
 Preserve current reset-to-one, target merge, selection/addedAt behavior, inventory validation, ownership and Cart lock. No broader cross-product restrictions, reservation behavior, automatic retry, cleanup, media or gateway support is added. A7 is approved: a fresh same-target command returns 200 without changing quantity, subject to existing eligibility/current-quantity stock validation.
 
 ## 2. HTTP method and path recommendations
```

<a id="file-76"></a>

### 76. docs/idempotency-implementation-plan.md

Đánh dấu acceptance checklist theo bằng chứng, cập nhật lệnh verification, ghi P0–P6 hoàn tất và P7 còn blocker.

**Chỉnh sửa · +38 / −32 dòng** · [Mở file hiện tại](../docs/idempotency-implementation-plan.md)

```diff
--- a/docs/idempotency-implementation-plan.md
+++ b/docs/idempotency-implementation-plan.md
@@ -1,13 +1,13 @@
 # Idempotency Key — implementation plan
 
-2026-11-23 · Phase 3: Implementation Planning · **Documentation only. No implementation or deployment is authorized by this plan.**
+2026-11-23 · Phase 3: Implementation Planning · **Implementation explicitly authorized on 2026-11-23; deployment remains unauthorized.** Current results: [implementation report](idempotency-implementation-report.md).
 
 ## 1. Objective and authority
 
 Translate the finalized [architecture](idempotency-plan.md), [cart command contract](cart-item-command-plan.md), [transaction timelines](idempotency-timelines.md), [risk review](idempotency-risk-review.md) and [testing plan](idempotency-testing-plan.md) into reviewable work packages. Business decisions A–J, Q1–Q5A/Q7A, quantity route and A6/A7 are settled; do not ask for them again.
 
-This planning deliverable is complete when task order, file ownership, transaction boundaries, endpoint matrix, migration/configuration proposals, test gates and coordinated release constraints are documented. All task checkboxes below describe **future work after explicit implementation authorization**. No planned Java/SQL/test/config/client file is created in this phase. No development estimate or release date is promised without measuring the baseline.
+This planning deliverable is complete when task order, file ownership, transaction boundaries, endpoint matrix, migration/configuration proposals, test gates and coordinated release constraints are documented. The original task descriptions below are the approved implementation baseline. Checkboxes now describe actual verified completion; the report distinguishes implemented feature gates from the incomplete full-suite/release gate. No development estimate or release date is promised without measuring the baseline.
 
 ## 2. Frozen implementation scope
 
 | Operation / stable proposed operationId | API / input | Success result |
@@ -23,8 +23,13 @@
 
 Quantity-only is **PUT /api/me/cart/items/{itemId}/quantity**, body `{quantity}`, existing 200 CartResponse, no key or engine record. Original mixed PUT URL is not reused as an alias. POST add-item retains existing CartItemRequest/absolute-upsert behavior. Selection, membership, receipt, other setters/deletes and all GETs stay excluded. Login/register/refresh and all media remain deferred; their behavior is preserved.
 
 Variant semantics: actual change validates eligible target and stock for one, resets quantity to 1; existing target survives merge with its selection/addedAt, source is deleted. No merge preserves source ID/selection/addedAt. A7 same-target fresh command validates eligible current variant and stock for **existing quantity**, then returns 200 without cart mutation, source=result/merged=false. Validation failures obey existing errors and F1 rollback. No inventory reservation during cart editing. Preserve existing cross-product/shop behavior.
+
+## Current execution status
+
+- [x] P0–P6 implemented and their focused acceptance gates verified on disposable PostgreSQL 17/18, with package-level evidence in the implementation report.
+- [ ] P7 full-suite/release gate: primary test compilation still has 15 baseline errors; one broader selected catalog flow returns the pre-existing product-detail 500. Verification/reporting/capacity review are complete, but this package remains incomplete until its release gate passes.
 
 ## 3. Execution sequence and dependencies
 
 | Package | Future work | Depends on | Exit gate |
@@ -37,33 +42,33 @@
 | P5 | Remaining five operation adapters and regression updates | P3; coordinate shared controller edits with P4 | All six protected routes pass exact-replay/security/domain-invariant tests |
 | P6 | API docs, Postman, rate-limit/CORS and real-consumer migration preparation | P4 + P5 | No unkeyed legacy bypass; new URLs/headers/body shapes documented and exercised |
 | P7 | Full verification, capacity/readiness report and release proposal | P0–P6 | Evidence-backed implementation review, no false full-suite claims |
 
-P4 and P5 can be separate reviewable changes but must not be deployed with partial user-visible contracts. P1–P3 form the critical correctness path. P0 is reconnaissance after authorization, not permission to fix unrelated historical build failures. Do not begin these packages in this documentation phase.
+P4 and P5 can be separate reviewable changes but must not be deployed with partial user-visible contracts. P1–P3 form the critical correctness path. P0 is reconnaissance after authorization, not permission to fix unrelated historical build failures. Implementation proceeded after the subsequent explicit authorization.
 
 ## 4. P0 — establish an implementation baseline
 
-- [ ] Record repository status/diff and current versions; preserve pre-existing changes. Inspect relevant AGENTS instructions if later introduced. Repository root is Backend/demo, not the workspace parent.
-- [ ] Confirm JDK/toolchain and Maven wrapper/Docker availability. Current pom requests Java 25/Spring Boot 4.1.1; existing tests use Jackson 3 `tools.jackson.databind`. Reuse actual managed APIs, not stale examples from older packages.
-- [ ] Run baseline test compilation/verification only after authorization. TODO FIX-09 reports historical references to removed methods; remeasure before attributing failures to this feature. Record blockers, do not delete tests or silently exclude failures in pom.xml.
-- [ ] Verify one runtime JPA transaction manager/data source and default connection behavior in disposable integration environment. Do not query local/dev/prod data as a substitute for Testcontainers.
-- [ ] Inventory all old cart-update consumers, not only checked-in JS: frontend cart.js is currently empty; Postman collections contain mixed PUT examples. No complete frontend implementation is inferred.
+- [x] Record repository status/diff and current versions; preserve pre-existing changes. Inspect relevant AGENTS instructions if later introduced. Repository root is Backend/demo, not the workspace parent.
+- [x] Confirm JDK/toolchain and Maven wrapper/Docker availability. Current pom requests Java 25/Spring Boot 4.1.1; existing tests use Jackson 3 `tools.jackson.databind`. Reuse actual managed APIs, not stale examples from older packages.
+- [x] Run baseline test compilation/verification only after authorization. TODO FIX-09 reports historical references to removed methods; remeasure before attributing failures to this feature. Record blockers, do not delete tests or silently exclude failures in pom.xml.
+- [x] Verify one runtime JPA transaction manager/data source and default connection behavior in disposable integration environment. Do not query local/dev/prod data as a substitute for Testcontainers.
+- [x] Inventory all old cart-update consumers, not only checked-in JS: frontend cart.js is currently empty; Postman collections contain mixed PUT examples. No complete frontend implementation is inferred.
 
 ## 5. P1 — contracts, fingerprint and snapshot infrastructure
 
 ### Planned files under src/main/java/com/example/demo
 
 | New file/group | Responsibility |
 | --- | --- |
 | idempotency/application/ProtectedOperation.java | Stable operation identifiers and explicit allowlisted endpoint contracts; never scan all POST/PUT methods |
-| idempotency/application/IdempotencyCommand.java | Immutable principal/operation/key and typed canonical request inputs; no retained raw passwords |
+| idempotency/application/OperationInputs.java | Explicit named nullable request inputs; principal/operation/key are passed directly to the executor; no persisted raw passwords |
 | idempotency/fingerprint/CanonicalRequestEncoder.java | Versioned deterministic typed encoding, semantic null/default mapping, exact strings and ordered arrays |
 | idempotency/fingerprint/FingerprintService.java | HMAC-SHA-256, stored-version/key-ID dispatch, constant-time comparison; secret values never in logs/errors |
 | idempotency/response/HttpResponseSnapshot.java | Immutable application status, serialized byte body, allowlisted multi-value headers, snapshot version |
 | idempotency/response/SnapshotSerializer.java | Current configured JSON codec, precommit bytes, true empty 200/204 preservation |
-| idempotency/response/ReplayHeaderPolicy.java | Required Content-Type/Location and endpoint-defined headers; exclude cookies/tokens/dynamic/hop-by-hop values |
+| idempotency/response/SnapshotSerializer.java (integrated policy) | Required Content-Type/Location and endpoint-defined headers; exclude cookies/tokens/dynamic/hop-by-hop values |
 | idempotency/config/IdempotencyProperties.java and IdempotencyConfig.java | Validated HMAC verifier keyring/active key ID and executor wiring; no wait/TTL/retry/cleanup knobs |
-| idempotency/exception/* | Invalid key (400), fingerprint mismatch (409), integrity/configuration fault (safe error); no IN_PROGRESS type |
+| Existing BusinessValidationException / BusinessConflictException / DataConsistencyException | Invalid key (400), fingerprint mismatch (409), integrity/configuration fault (safe error); no IN_PROGRESS type |
 
 Use standard JCA/Spring/JPA/PostgreSQL/Jackson already present. No new dependency is planned; if genuinely required, stop and justify a change before adding it. Do not expose secret-bearing property records through toString/debug binding logs.
 
 Proposed configuration contract for the later implementation: `app.idempotency.fingerprint.active-key-id` plus an explicitly bound ID→secret keyring, with secret material supplied by existing environment/secret deployment facilities. Validate at startup for protected adapters; no hardcoded production secret and no reuse/fallback to JWT signing secret. Recommend at least 32 decoded random bytes for HMAC material, retain historical verification keys/encoders while records persist, and keep key IDs non-sensitive. Tests use isolated fixed test-only fixtures. Do not rotate/generate secrets automatically or introduce a new secret service. Property spelling and validated binding shape are implementation details; secret provisioning remains a rollout prerequisite, not a reopened business decision.
@@ -73,11 +78,11 @@
 Exit gate: unit tests cover allowed/invalid/duplicate headers, historical fingerprint versions, stable encoding vectors, empty body fidelity, header filtering and failed serialization; mock tests are not evidence of DB coordination.
 
 ## 6. P2 — migration and persistence plan
 
-### Planned artifacts only
-
-- Candidate additive migration `src/main/resources/db/migration/V10__idempotency_records.sql`; allocate the next unused number at implementation time (current highest is V9). Do not create it now or edit V1–V9.
+### Approved artifacts
+
+- Additive migration `src/main/resources/db/migration/V10__idempotency_records.sql`; allocate the next unused number at implementation time (current highest is V9). V10 is implemented; V1–V9 remain byte-for-byte unchanged.
 - `idempotency/persistence/IdempotencyRecordRepository.java` using native SQL through the transaction-bound EntityManager/connection; no independently committing repository.
 - Internal stored record/value mapper; no public CRUD/delete/expiry API and no dependency on Hibernate auto-DDL.
 
 Implement the approved architecture table: identity ID, immutable principal/operation/exact key, fingerprint version/key ID/digest, snapshot version/status/bytes/header map, creation/completion timestamps. Non-deferrable unique scope; length/case/digest/status/completion-shape checks; no expiry/lease/attempt counter or duplicate unique index. Do not cascade-delete through user identity. Retention is indefinite; expected index/table growth remains documented.
@@ -185,31 +190,32 @@
 Use [testing plan](idempotency-testing-plan.md) for full matrix. Proposed new suites: CanonicalRequestEncoderTest, FingerprintServiceTest, IdempotencyKeyValidatorTest, SnapshotSerializerTest, IdempotencyExecutorTest; IdempotencyRecordRepositoryIT; IdempotencyExecutorServiceIT; IdempotencyConcurrencyServiceIT; IdempotencyControllerIT/operation API cases. Existing CartController/CartService/CartItemService, Address, Order, Review, Authentication and CheckoutPaymentFlow tests receive meaningful targeted changes, not mirrored implementation tests.
 
 Concurrency harness: independent transactions/connections, CountDownLatch/Phaser/barriers and pg_locks/pg_stat_activity from a separate test connection. Bounded test harness deadlines are allowed to prevent a hung suite; do not add corresponding production timers. Include owner commit/rollback with matching/differing waiters, several waiters, lost HTTP response, serialization failure, confirmed commit abort, unknown commit, cancellation and two-instance coordination. No Thread.sleep-based scheduling assumptions.
 
-Future commands (not executed now), from Backend/demo:
-
-```text
-.\mvnw.cmd test-compile
-.\mvnw.cmd -Dtest=IdempotencyKeyValidatorTest,CanonicalRequestEncoderTest,FingerprintServiceTest,SnapshotSerializerTest,IdempotencyExecutorTest test
-.\mvnw.cmd -Dit.test=IdempotencyRecordRepositoryIT,IdempotencyExecutorServiceIT,IdempotencyConcurrencyServiceIT,IdempotencyControllerIT verify
-.\mvnw.cmd verify
+Executed verification commands, from Backend/demo (see the report for results and baseline blockers):
+
+```powershell
+.\mvnw.cmd -B test-compile
+.\scripts\verify-idempotency.ps1 -PostgresImage postgres:17-alpine
+.\scripts\verify-idempotency.ps1 -PostgresImage postgres:18-alpine -Scope Regression
+.\scripts\verify-idempotency.ps1 -PostgresImage postgres:18-alpine
+.\mvnw.cmd -B verify
 ```
 
 Actual suite names must match implemented files; inspect Failsafe/Surefire reports and zero-skipped/included assertions before claiming coverage. Test PostgreSQL 17/18 using existing disposable support without changing prod DB. Report focused green evidence separately from full-suite failures. Do not use temporary test exclusions as proof of full success or repair unrelated FIX-09 work without scoping it explicitly.
 
 Acceptance checklist:
 
-- [ ] Exactly one business commit + completed snapshot per scope; no committed incomplete/failure records.
-- [ ] Same-key waits resolve correctly after owner commit/rollback; mismatch against committed fingerprint only.
-- [ ] Original status/body/required headers replay byte-for-byte, including Location and empty-body distinctions.
-- [ ] Checked serialization, persistence/flush and confirmed commit failures roll back; unknown outcome does not trigger automatic execution.
-- [ ] Current security/CSRF/rate limits/ownership before replay, including post-wait changes and merged source deletion.
-- [ ] Passwords/credentials absent from persisted request data, snapshots, errors/logs/traces and test artifacts.
-- [ ] Quantity no key; actual variant reset/merge; A7 validated no-op; resulting item IDs authoritative at commit.
-- [ ] Domain inventory/voucher/uniqueness and excluded/deferred routes unchanged.
-- [ ] No wait deadline, cleanup/TTL/reuse, failure cache, automatic retry, external/distributed feature or new dependency added.
-- [ ] Capacity behavior measured/documented, not secretly changed through admission limits or pool/timeout overrides.
+- [x] Exactly one business commit + completed snapshot per scope; no committed incomplete/failure records.
+- [x] Same-key waits resolve correctly after owner commit/rollback; mismatch against committed fingerprint only.
+- [x] Original status/body/required headers replay byte-for-byte, including Location and empty-body distinctions.
+- [x] Checked serialization, persistence/flush and confirmed commit failures roll back; unknown outcome does not trigger automatic execution.
+- [x] Current security/CSRF/rate limits/ownership before replay, including post-wait changes and merged source deletion.
+- [x] No raw passwords/recoverable authentication credentials in idempotency persistence or snapshots; sensitive diagnostic values are redacted/body-free, with request debug logging disabled. Isolated fixture passwords remain in test source by design.
+- [x] Quantity no key; actual variant reset/merge; A7 validated no-op; resulting item IDs authoritative at commit.
+- [x] Selected domain inventory/voucher/uniqueness regressions and auth flows pass; excluded/deferred production behavior is preserved by scoped changes. Full-suite proof remains blocked as documented.
+- [x] No wait deadline, cleanup/TTL/reuse, failure cache, automatic retry, external/distributed feature or new dependency added.
+- [x] Capacity behavior measured/documented, not secretly changed through admission limits or pool/timeout overrides.
 
 ## 12. Release readiness and rollback proposal
 
 This section is a later review gate, **not deployment authorization**. Before release, verify effective PostgreSQL/JDBC/Spring/Hikari/Nginx/client limits and write-primary routing; preserve no idempotency-specific deadline. Confirm live secret provisioning, shared verification keyring/version support across instances, migration compatibility, storage/index growth monitoring and sanitized diagnostics. Existing healthcheck timeouts are not request deadlines; DB_POOL variables are not proven Hikari bindings.
@@ -223,5 +229,5 @@
 Implementation planning is complete as a documentation deliverable. No additional mandatory business/API/architecture decision was discovered while mapping files and tests. Existing approvals cover scope, methods/quantity URL, variant no-op, waiting, atomicity, F1 and replay; technical task decomposition does not reopen them. Detailed Java names/config binding and tests remain implementation choices within those contracts.
 
 Known engineering readiness risks remain: baseline test-build failures must be measured, new rate-limit paths/test cleanup need correct wiring, historical verification material must persist, waiters consume pool capacity, storage grows without cleanup, and external effects remain unprotected. These have verification/release gates rather than silently added features.
 
-**Next authorized step is review of this plan. Application development, migrations, tests, dependencies, configuration and client edits must wait for explicit implementation authorization.** No task checkbox above means that work was run or completed in this planning phase.
+**Implementation is ready for review; P7 remains incomplete because primary full-suite test compilation and one pre-existing catalog flow are blocked.** No deployment was performed or authorized. See the implementation report for commands, evidence and remaining prerequisites.
```

<a id="file-77"></a>

### 77. docs/idempotency-implementation-report.md

Báo cáo mới về kiến trúc, TDD, kết quả test, lỗi baseline, phạm vi A–J, giới hạn vận hành và danh sách file thực sự thay đổi.

**Tạo mới · +254 / −0 dòng** · [Mở file hiện tại](../docs/idempotency-implementation-report.md)

```diff
--- /dev/null
+++ b/docs/idempotency-implementation-report.md
@@ -0,0 +1,254 @@
+# Idempotency Key implementation and verification report
+
+2026-11-23 · Explicit P0–P7 implementation authorization. No deployment, live-database migration, commit or push was performed.
+
+## Outcome and work-package gates
+
+The six approved operations and cart API split are implemented. The engine uses one PostgreSQL transaction for claim, business writes and serialized success snapshot; it returns bytes only after that transaction commits. The implementation is ready for code review. **P7/full-suite release verification remains incomplete because of existing baseline failures.** This is not a production-readiness approval.
+
+| Package | Status and evidence |
+| --- | --- |
+| P0 | Complete: current-file baseline saved before changes; JDK/Maven/Docker inspected; existing compilation failures remeasured; disposable DB/JPA/JDBC transaction verified; consumers inventoried. |
+| P1 | Complete: strict keys, typed/versioned canonical encoding, HMAC keyring and original response bytes/header filtering; contract tests executed. |
+| P2 | Complete: additive V10, immediate unique constraint, transaction-bound JDBC, separate conflict SELECT, deferred completion invariant; clean DB and V9→V10 tested on PostgreSQL 17/18. |
+| P3 | Complete: TransactionTemplate executor, post-wait security, F1 rollback, serialization-before-commit, simulated confirmed-abort/lost-ack behavior; real transaction/concurrency tests executed. |
+| P4 | Complete: quantity/variant split, legacy mixed PUT removal, strict DTOs, reset/merge/no-op identities, current stock checks, existing Cart locks; API and distinct-key/cross-operation concurrency checks executed. |
+| P5 | Complete: six protected routes, exact replay/mismatch/failure/security checks and affected callers migrated; auth session behavior retained. |
+| P6 | Complete for repository integration and migration preparation: OpenAPI, both Postman collections, shared rate-limit mappings, CORS, Compose secret requirements and API/client guide updated. External consumer rollout has not occurred. |
+| P7 | Partial: feature gates, affected regressions, capacity demonstrations and compliance review executed; primary Maven verify is blocked by 15 existing test compilation errors, and the broader selected flow run retains one existing catalog 500. Full-suite/release gate is not complete. |
+
+## Scope and implementation
+
+Mandatory Idempotency-Key applies only to:
+
+| Operation ID | Endpoint | Stored successful result |
+| --- | --- | --- |
+| cart.checkout.v1 | POST /api/me/cart/checkout | 200 CartResponse |
+| orders.pay.v1 | POST /api/me/orders/{orderId}/pay | 200 empty body; DB simulation |
+| addresses.create.v1 | POST /api/me/addresses | 201 AddressResponse + original Location |
+| reviews.create.v1 | POST /api/me/orders/{orderId}/items/{orderItemId}/review | 200 ReviewResponse |
+| auth.change-password.v1 | PUT /api/auth/password | 204 empty body |
+| cart.item.change-variant.v1 | POST /api/me/cart/items/{itemId}/change-variant | 200 sourceItemId/resultingItemId/merged/cart |
+
+The header must be a single exact case-sensitive value matching `[A-Za-z0-9._:-]{1,128}`; missing, duplicate, combined and invalid values return 400. The principal/operation/key tuple scopes durable records. Mismatch against a committed fingerprint returns 409. Null/default normalization is explicit for address isDefault and review imageIds; image order and exact strings remain significant. Path IDs are fingerprint inputs.
+
+The new shared idempotency package contains validation, operation contracts, canonical encoding, HMAC, immutable byte snapshots, header filtering, transaction-bound repository and owning executor. Feature application adapters invoke existing domain services and serialize their DTOs inside the owning transaction. Current authorization uses fresh database queries after waiting; ownership guards do not rerun mutable business eligibility checks on replay.
+
+V10 creates idempotency_records, its nondeferrable scope uniqueness, shape constraints and deferred completion trigger. INSERT ON CONFLICT DO NOTHING RETURNING waits on the database unique constraint. A separate READ COMMITTED SELECT reads the winner. A rolled-back owner releases the entire claim; a waiter can then execute even with different input. Failed operations leave no durable fingerprint or failure response. JDBC and existing JPA services use the same transaction manager/connection; ambient executor transactions are rejected rather than hidden through REQUIRES_NEW.
+
+The quantity route is now PUT /api/me/cart/items/{itemId}/quantity with quantity-only input and no key. The original mixed PUT is absent and cannot mutate. Variant change is an explicit keyed command. Actual change resets quantity to one and returns the surviving identity after merge; same-target fresh requests validate eligibility and current-quantity stock then return a 200 no-op. Replay succeeds after source deletion. Existing selection/addedAt and Cart locking are preserved.
+
+No new library/infrastructure dependency was added. The primary pom.xml and pre-existing V1–V9 migrations were compared byte-for-byte to the saved current-file baseline and are unchanged. Existing unrelated broken tests are also unchanged. Internal planned helper names were consolidated into OperationInputs, SnapshotSerializer and existing exception types; this does not change an approved contract.
+
+## Test commands and results
+
+All counts below refer to tests actually executed. The scoped helper is deliberately distinguished from the primary build. It generates target/idempotency-verification/pom.xml with explicit test compilation/running selections, without changing pom.xml, deleting tests or modifying baseline failures. All reported executed selections have zero skipped tests.
+
+| Command / evidence | Result |
+| --- | --- |
+| `./mvnw.cmd -B test-compile` before implementation; idempotency-baseline.log | Main compilation succeeds; test compilation fails on 15 existing missing-method errors in seven files. |
+| `./scripts/verify-idempotency.ps1 -PostgresImage postgres:17-alpine`; idempotency-p7-postgres17-release.log | Final feature verification; see final recorded totals below. Actual PostgreSQL 17.12. |
+| `./scripts/verify-idempotency.ps1 -PostgresImage postgres:18-alpine -Scope Regression`; idempotency-p7-postgres18-final.log | 129 unit/slice tests pass; 139 integration/API/flow tests execute, 138 pass and one existing catalog flow fails; zero errors/skips. All 52 feature ITs present at this point pass. |
+| `./scripts/verify-idempotency.ps1 -PostgresImage postgres:18-alpine`; idempotency-p7-postgres18-release.log | Final feature verification including the additional address rollback/password-mismatch assertions; see final recorded totals below. Actual PostgreSQL 18.7. |
+| `./mvnw.cmd -B verify`; idempotency-full-verify-final.log | Still fails at the same 15 baseline test compilation errors. Main compiles; the primary full test suite does not run. No full-suite pass claimed. |
+
+The final feature selection consists of 15 unit tests and these real PostgreSQL suites:
+
+| Suite | Tests | Principal evidence |
+| --- | ---: | --- |
+| IdempotencyRecordRepositoryIT | 6 | Completion constraints, case-sensitive scope, rollback, separate-statement winner visibility, empty DB and V9 upgrade |
+| IdempotencyExecutorServiceIT | 9 | JPA/JDBC atomicity, checked/real serializer failure, current guard, mismatch, ambient transaction rejection, confirmed abort, lost acknowledgment, historical verifier key |
+| IdempotencyConcurrencyServiceIT | 8 | Matching/differing waiters after commit/rollback, several waiters, post-wait denial, cancellation, actual deadlock victim |
+| IdempotencyCapacityServiceIT | 2 | Independent-pool shared coordination and pool exhaustion while owner/waiter consume connections |
+| CartIdempotencyConcurrencyServiceIT | 2 | Distinct-key variant commands and quantity-versus-variant serialize through existing Cart row lock |
+| CartCommandControllerIT | 10 | Unkeyed quantity, strict DTOs, removed legacy route, key errors, merge/nonmerge IDs, no-op stock, replay after source deletion, rollback/security |
+| ProtectedOperationsControllerIT | 13 | Checkout/pay/address/review/password replay, mismatch, normalization, failure rollback, CSRF/current permissions and scope isolation |
+| IdempotencyOpenApiControllerIT | 1 | Generated six mandatory header contracts, success DTOs and removed mixed PUT |
+| IdempotencyFlowIT | 2 | Real HTTP cookies/CSRF, address Location, merged-source replay, unkeyed quantity, multi-shop checkout/payment replay |
+| **Total feature integration/API/flow** | **53** | Final runs are recorded below; no mock-only concurrency claim. |
+
+Unit/slice regression coverage includes existing CartItem/Cart services and Cart/Order/Address/Review/Authentication controllers plus rate-limit configuration. Broader PostgreSQL regression coverage includes those API/service suites and CheckoutPaymentFlowIT. Existing auth registration/login behavior is exercised through registration/session-backed real HTTP flows and affected AuthenticationControllerIT.
+
+### TDD evidence and corrections
+
+Red runs were executed before production implementation of each major feature boundary. Files are retained in the repository working directory as verification evidence:
+
+| Behavior | Red evidence | Green evidence |
+| --- | --- | --- |
+| Core contracts | idempotency-p1-red.log: required classes absent | idempotency-p1-green.log: 12 contract tests pass |
+| Repository/migration | idempotency-p2-red.log: repository absent | idempotency-p2-green.log: 12 unit + 4 repository IT pass |
+| Executor | idempotency-p3-red.log: executor absent | idempotency-p3-green.log: 12 unit + 12 repository/executor IT pass |
+| Waiting timelines | Actual PostgreSQL latch/lock-state harness | idempotency-p3-concurrency.log: 12 unit + 19 IT pass |
+| Cart split | idempotency-p4-red.log: new route absent, legacy mixed route still accepted | idempotency-p4-green.log: 12 unit + 10 API IT pass |
+| Protected adapters | idempotency-p5-red.log: duplicate/rollback/key behavior fails against old endpoints | idempotency-p5-green-final.log: 12 unit + 22 API IT pass |
+| Rate limits/CORS | idempotency-p6-red.log: two expected configuration failures | idempotency-p6-green.log: 14 unit tests pass |
+| Generated API contract | idempotency-openapi-red.log: required headers absent | idempotency-openapi-green.log: 14 unit + generated-OpenAPI IT pass |
+| Completion SQL NULL semantics | idempotency-null-invariant-red.log: partial row with NULL status unexpectedly accepted | Explicit non-NULL status check added to the new V10; six repository ITs pass in final version runs |
+
+A P5 test initially expected 409 for an existing empty-selection error that is actually 400; the assertion was corrected to preserve the existing business contract. A newly added verifier environment-binding test initially used an artificial property-source name that does not receive Spring's system-environment adaptation; it was corrected to use the real systemEnvironment source, and verifies the Compose binding shape. Newly added test-container access compilation errors were corrected in the new tests. These were feature/test issues, not hidden as baseline failures. Intermediate failing logs are historical; the final version runs are authoritative.
+
+### Concurrency, transaction and failure boundaries
+
+Tests use independent transactions/connections, CountDownLatch/CyclicBarrier and observed PostgreSQL lock wait state. No Thread.sleep scheduling assumptions are used. Test-only deadlines and the disposable small-pool acquisition timeout prevent hanging verification and do not add production idempotency timeouts. Actual deadlock detection aborts one transaction without an automatic retry; its claim disappears. Statement cancellation does not cancel the owner or commit a failure record.
+
+Unknown-commit tests wrap the real transaction manager: one deliberately rolls back before throwing, another really commits before throwing a synthetic lost-acknowledgment exception. A later same-key request replays the committed result. This demonstrates executor behavior at that boundary; it is not a physical network-partition/failover experiment. The two-pool coordination test uses a second real JDBC transaction manager/repository and a no-op mocked EntityManager flush for that JDBC-only actor; it is not a two-JVM deployment test. Full JPA/JDBC atomicity is independently tested with the application manager.
+
+The HTTP flow tests deliberately repeat a command after its committed response and compare bytes; they do not sever the HTTP socket. Current permissions are verified against the database after waiting, with a separate current-permission revocation API assertion. Full production proxy/browser cancellation, failover, load percentiles and capacity sizing remain unmeasured.
+
+## Full-suite and baseline failures
+
+Primary verify stops on 15 references to removed getUserRoles/getPlatformVoucher methods in:
+
+- src/test/java/com/example/demo/promotion/controller/UserPlatformVoucherControllerTest.java
+- src/test/java/com/example/demo/promotion/service/UserPlatformVoucherServiceIT.java
+- src/test/java/com/example/demo/promotion/service/UserPlatformVoucherServiceImplTest.java
+- src/test/java/com/example/demo/user/controller/MeControllerTest.java
+- src/test/java/com/example/demo/user/service/RoleServiceIT.java
+- src/test/java/com/example/demo/user/service/UserServiceIT.java
+- src/test/java/com/example/demo/user/service/UserServiceImplTest.java
+
+These are the same failures measured before implementation (FIX-09), and those files remain unchanged. No unrelated repair, deletion, dependency change or primary-POM exclusion was introduced.
+
+The broader selected flow failure is CheckoutPaymentFlowIT.checkoutToPayment_shouldPersistMultiShopDiscountSnapshotsAndConsumeOnlySelectedStock: GET /api/products/3 returns 500 at the product detail read, before checkout. This issue was already documented in TODOlist.md and receipt-verification.log before this feature. The test remains enabled and failing. Independent new real-HTTP multi-shop checkout/payment replay tests pass without claiming that the existing product-detail route works. The other two selected existing checkout/payment flows pass.
+
+Docker Desktop was initially stopped and then started; disposable tests required Docker-pipe access through the approved elevated execution path. Final feature tests are not environment-skipped. Only disposable Testcontainers databases were used; no local/dev/prod schema was migrated.
+
+## Architecture compliance A–J
+
+| Decision | Implementation review |
+| --- | --- |
+| A | Application adapters and reusable TransactionTemplate callback executor own commit and serialize before returning. |
+| B | Shared idempotency package; explicit adapters, no blanket mutation interceptor. |
+| C | Version 1 typed canonical encoding, exact strings/ordered arrays, explicit semantic defaults and path IDs, no mutable DB contents. Stored version dispatch fails closed for unsupported versions. |
+| D | PostgreSQL atomic INSERT, immediate unique constraint waiting, separate SELECT at READ COMMITTED; no production polling/advisory lock. |
+| E | One existing application transaction/connection, default REQUIRED domain propagation, no REQUIRES_NEW; incomplete-record commit rejected. |
+| F | Only successful committed 2xx responses persist; all callback/serialization/persistence failures escape and roll back; no failure replay/retry. |
+| G | Original status/body bytes and allowlisted multi-value headers; Location/empty bodies preserved, dynamic/security credentials excluded. |
+| H | Mandatory client key for the exact six routes; principal/operation/exact key scope, strict 400 validation and 409 committed mismatch. |
+| I | PostgreSQL coordination across actors sharing the authoritative DB; no Redis/local lock as correctness authority. |
+| J | PostgreSQL effects only; payment remains simulation and no external exactly-once guarantee is claimed. |
+
+Authentication/CSRF/permission checks remain active; authorization is rechecked after waits. Password inputs are transient HMAC inputs only, and snapshots are empty for password changes. Tests inspect stored rows to exclude password/hash/credential data. Keyring/snapshot diagnostic strings are redacted or body-free; request-body debug logging remains disabled. Fixture passwords in test source are isolated test data, not production credentials. No production secret was created or read.
+
+Login/register/refresh/media remain excluded. Rotation/reuse detection, refresh sessions and registration/login behavior were not redesigned. IDEM-AUTH-LOGIN/REGISTER/REFRESH and IDEM-FUTURE-01–07 remain the existing unique backlog owners. No cross-key intent identity, external side-effect engine, waiting deadline, record TTL/cleanup, failure cache, automatic retry or new infrastructure was implemented.
+
+## Operational limits, client prerequisites and release assessment
+
+- Waiters occupy database connections and request workers. A real test pool of size two with owner/waiter cannot serve a third acquisition. No production pool limit or timeout was changed; this is not a production performance benchmark.
+- Successful snapshots, including personal data, and verification keys persist indefinitely. Access controls, backups, storage monitoring and historical decoder/key preservation are deployment responsibilities.
+- Different keys can represent duplicate business intent; domain locks/invariants still apply but no checkout-session/cross-key deduplication exists.
+- DB commit uncertainty or lost HTTP delivery is not automatically recovered/retried. External effects are not made atomic by this table.
+- Deployment must supply the independent Base64 HMAC secret, coordinate mandatory keys and the breaking cart URL/DTO/response migration, and avoid mixed incompatible instances. No existing production secret is embedded in source/Compose.
+- External clients were documented, not deployed. Use resultingItemId after merge; snapshots can be historical. The original mixed route has no compatibility alias.
+- Existing repository ignore rules exclude docs and Postman files. Updated files are present on disk; no .gitignore changes or force-add was performed. Review/packaging must explicitly include the required documentation and collection artifacts under the repository's chosen policy.
+- Safe rollback retains V10/records/verifiers and uses a compatible protected build. No destructive rollback, migration downgrade or protection bypass is supplied.
+
+No additional business/API/architectural approval is required for this implementation. **Release is blocked:** resolve existing build/catalog defects in their own scope, then obtain a genuine full-suite pass, review secrets/capacity/client rollout, and obtain explicit deployment authorization. No package is reported as production-deployed or P7 complete.
+
+## Final recorded results and change inventory
+
+The final run results and actual baseline-relative file inventory are appended below. Baseline comparison uses the saved pre-implementation current files rather than HEAD, because unrelated working-tree changes predate this task. Generated target files and logs are verification artifacts, not application changes. The pre-existing scripts/start-dev.sh was outside the baseline archive selection and is not attributed to this implementation.
+
+
+### Final version runs
+
+- PostgreSQL 17.12, `idempotency-p7-postgres17-release.log`: **BUILD SUCCESS**, 15 unit + 53 integration/API/flow tests, 0 failures/errors/skips.
+- PostgreSQL 18.7, `idempotency-p7-postgres18-release.log`: **BUILD SUCCESS**, 15 unit + 53 integration/API/flow tests, 0 failures/errors/skips.
+- Final additional unit-only golden-vector verification: `idempotency-p7-golden-vectors.log` **BUILD SUCCESS: 15 unit tests, 0 failures/errors/skips**, including fixed version-1 canonical bytes and HMAC digest vectors.
+- PostgreSQL 18 broader regression: 129 unit pass + 138/139 integration/API/flow pass, one existing catalog 500, 0 errors/skips. That run preceded the final added address-rollback case; its other feature assertions are retained in the final version runs.
+- Primary full verify: 15 baseline compilation errors, not a full test execution or pass.
+
+Machine-readable executed-suite manifests and filtered `executed-unit`/`executed-integration` JUnit evidence are retained under `target/idempotency-verification/evidence/postgres17-final-feature`, `postgres18-final-feature` and `postgres18-final-regression`. Only suites listed in each executed-manifest.json belong to that run. The older raw report folders contain stale XML from previous selections and must not be summed; the helper now allocates a fresh output directory for every invocation to prevent this ambiguity. The target directory is disposable; preserve needed evidence before cleaning it. Root verification logs also remain available. Primary pom.xml, V1–V9 and the seven existing broken test sources are unchanged against the pre-implementation archive.
+
+### Actual files created or modified
+
+82 source/config/test/documentation/client files differ from the saved current-file baseline. No pre-existing source file was deleted.
+
+**Created (36)**
+
+- `docs/idempotency-implementation-report.md`
+- `docs/idempotency.md`
+- `scripts/verify-idempotency.ps1`
+- `src/main/java/com/example/demo/auth/application/PasswordCommandApplicationService.java`
+- `src/main/java/com/example/demo/cart/application/CartCommandApplicationService.java`
+- `src/main/java/com/example/demo/cart/dto/request/ChangeCartItemVariantRequest.java`
+- `src/main/java/com/example/demo/cart/dto/request/UpdateCartItemQuantityRequest.java`
+- `src/main/java/com/example/demo/cart/dto/response/ChangeCartItemVariantResponse.java`
+- `src/main/java/com/example/demo/engagement/application/ReviewCommandApplicationService.java`
+- `src/main/java/com/example/demo/idempotency/application/CurrentAuthorization.java`
+- `src/main/java/com/example/demo/idempotency/application/IdempotencyExecutor.java`
+- `src/main/java/com/example/demo/idempotency/application/IdempotencyKeyValidator.java`
+- `src/main/java/com/example/demo/idempotency/application/OperationInputs.java`
+- `src/main/java/com/example/demo/idempotency/application/ProtectedOperation.java`
+- `src/main/java/com/example/demo/idempotency/config/IdempotencyConfig.java`
+- `src/main/java/com/example/demo/idempotency/config/IdempotencyProperties.java`
+- `src/main/java/com/example/demo/idempotency/fingerprint/CanonicalRequestEncoder.java`
+- `src/main/java/com/example/demo/idempotency/fingerprint/FingerprintService.java`
+- `src/main/java/com/example/demo/idempotency/persistence/IdempotencyRecordRepository.java`
+- `src/main/java/com/example/demo/idempotency/response/HttpResponseSnapshot.java`
+- `src/main/java/com/example/demo/idempotency/response/SnapshotSerializer.java`
+- `src/main/java/com/example/demo/order/application/OrderCommandApplicationService.java`
+- `src/main/java/com/example/demo/user/application/AddressCommandApplicationService.java`
+- `src/main/resources/db/migration/V10__idempotency_records.sql`
+- `src/test/java/com/example/demo/config/IdempotencyControllerTestSupport.java`
+- `src/test/java/com/example/demo/idempotency/CartCommandControllerIT.java`
+- `src/test/java/com/example/demo/idempotency/CartIdempotencyConcurrencyServiceIT.java`
+- `src/test/java/com/example/demo/idempotency/IdempotencyCapacityServiceIT.java`
+- `src/test/java/com/example/demo/idempotency/IdempotencyConcurrencyServiceIT.java`
+- `src/test/java/com/example/demo/idempotency/IdempotencyContractsTest.java`
+- `src/test/java/com/example/demo/idempotency/IdempotencyExecutorServiceIT.java`
+- `src/test/java/com/example/demo/idempotency/IdempotencyFlowIT.java`
+- `src/test/java/com/example/demo/idempotency/IdempotencyIntegrationConfigTest.java`
+- `src/test/java/com/example/demo/idempotency/IdempotencyOpenApiControllerIT.java`
+- `src/test/java/com/example/demo/idempotency/IdempotencyRecordRepositoryIT.java`
+- `src/test/java/com/example/demo/idempotency/ProtectedOperationsControllerIT.java`
+
+**Modified (46)**
+
+- `TODOlist.md`
+- `compose.dev.yml`
+- `compose.prod.yml`
+- `docs/cart-item-command-plan.md`
+- `docs/idempotency-implementation-plan.md`
+- `docs/idempotency-plan.md`
+- `docs/idempotency-risk-review.md`
+- `docs/idempotency-testing-plan.md`
+- `docs/idempotency-timelines.md`
+- `postman/ProjectCV.import.postman_collection.json`
+- `postman/ProjectCV.postman_collection.json`
+- `src/main/java/com/example/demo/auth/config/CorsConfig.java`
+- `src/main/java/com/example/demo/auth/controller/AuthenticationController.java`
+- `src/main/java/com/example/demo/cart/controller/CartController.java`
+- `src/main/java/com/example/demo/cart/dto/request/CartItemRequest.java`
+- `src/main/java/com/example/demo/cart/repository/CartRepository.java`
+- `src/main/java/com/example/demo/cart/service/CartItemService.java`
+- `src/main/java/com/example/demo/cart/service/CartService.java`
+- `src/main/java/com/example/demo/cart/service/impl/CartItemServiceImpl.java`
+- `src/main/java/com/example/demo/cart/service/impl/CartServiceImpl.java`
+- `src/main/java/com/example/demo/engagement/controller/OrderItemReviewController.java`
+- `src/main/java/com/example/demo/order/controller/OrderController.java`
+- `src/main/java/com/example/demo/user/controller/AddressController.java`
+- `src/main/resources/rate-limits.yml`
+- `src/test/java/com/example/demo/auth/controller/AuthenticationControllerIT.java`
+- `src/test/java/com/example/demo/auth/controller/AuthenticationControllerTest.java`
+- `src/test/java/com/example/demo/cart/controller/CartControllerIT.java`
+- `src/test/java/com/example/demo/cart/controller/CartControllerTest.java`
+- `src/test/java/com/example/demo/cart/service/CartItemServiceIT.java`
+- `src/test/java/com/example/demo/cart/service/CartItemServiceImplTest.java`
+- `src/test/java/com/example/demo/cart/service/CartServiceIT.java`
+- `src/test/java/com/example/demo/cart/service/CartServiceImplTest.java`
+- `src/test/java/com/example/demo/config/EndToEndIntegrationSupport.java`
+- `src/test/java/com/example/demo/config/FlowHttpClient.java`
+- `src/test/java/com/example/demo/config/PostgresTestConfiguration.java`
+- `src/test/java/com/example/demo/config/ServiceIntegrationSupport.java`
+- `src/test/java/com/example/demo/e2e/CheckoutPaymentFlowIT.java`
+- `src/test/java/com/example/demo/e2e/UserFlowIT.java`
+- `src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerIT.java`
+- `src/test/java/com/example/demo/engagement/controller/OrderItemReviewControllerTest.java`
+- `src/test/java/com/example/demo/order/controller/OrderControllerIT.java`
+- `src/test/java/com/example/demo/order/controller/OrderControllerTest.java`
+- `src/test/java/com/example/demo/ratelimit/InitialRateLimitConfigTest.java`
+- `src/test/java/com/example/demo/user/controller/AddressControllerIT.java`
+- `src/test/java/com/example/demo/user/controller/AddressControllerTest.java`
+- `src/test/resources/application-test.properties`
+
```

<a id="file-78"></a>

### 78. docs/idempotency-plan.md

Giữ quyết định kiến trúc/phạm vi đã duyệt; cập nhật quyền triển khai và dẫn đến bằng chứng thực thi, không coi là quyền deploy.

**Chỉnh sửa · +5 / −5 dòng** · [Mở file hiện tại](../docs/idempotency-plan.md)

```diff
--- a/docs/idempotency-plan.md
+++ b/docs/idempotency-plan.md
@@ -1,7 +1,7 @@
 # Idempotency Key — consolidated Architecture Decision Report
 
-2026-11-23 · Phase 2: Architecture Decision — finalized. Phase 3 [implementation plan](idempotency-implementation-plan.md) is prepared. **Planning only. Implementation is not authorized.**
+2026-11-23 · Phase 2: Architecture Decision — finalized. Phase 3 [implementation plan](idempotency-implementation-plan.md) is prepared. **Implementation authorized and performed on 2026-11-23; release is not authorized.** See the [implementation report](idempotency-implementation-report.md) and [API guide](idempotency.md) for current evidence and blockers.
 
 ## 1. Authority and review outcome
 
 The user's Consolidated Approvals & Final Architecture Review request supersedes the earlier authentication amendment where it settles waiting, failure handling, storage and retention. Password change remains approved; login, registration and refresh remain deferred. Other previously approved decisions remain unchanged.
@@ -11,9 +11,9 @@
 The approved Option 2 now separates quantity-only PUT and an explicit keyed variant-change command. Six protected operations are in scope; quantity-only updates remain excluded. A6 is closed. [The split-command API proposal](cart-item-command-plan.md) specifies methods, DTOs, merge identity, current business behavior and compatibility. A7 is now approved: a fresh same-target command returns 200 without changing quantity, retaining existing eligibility/current-quantity stock validation.
 
 Deliverables: [implementation plan](idempotency-implementation-plan.md), [timelines](idempotency-timelines.md), [mandatory technical risk review](idempotency-risk-review.md), [testing plan](idempotency-testing-plan.md), [cart command API proposal](cart-item-command-plan.md), and [deferred TODOs](../TODOlist.md#idempotency-key--deferred-features-and-future-improvements).
 
-This is a static review of source, DTOs, repositories, transactions, security, exception handling, configuration and deployment files. No live database settings were queried or concurrency tests run. No code, migrations, dependencies, configuration or tests were modified. Existing working-tree changes were preserved.
+The original review below records the finalized design and its planning-time observations. Subsequent implementation follows the explicit P0–P7 authorization; real disposable PostgreSQL verification and current limitations are recorded in the implementation report. No live databases were queried or migrated. Existing unrelated working-tree changes were preserved.
 
 ## 2. Approved decisions A–J
 
 | ID | Approved direction | Consequence |
@@ -233,9 +233,9 @@
 ## 9. Final approval checklist
 
 ### Category A — no outstanding mandatory approvals
 
-Q1, key validation, media deferral, A6 split operations, the quantity `/quantity` route and A7 same-target behavior are settled. **No further mandatory business, API-contract or architectural approval is required to begin implementation planning.** No implementation authorization is implied.
+Q1, key validation, media deferral, A6 split operations, the quantity `/quantity` route and A7 same-target behavior are settled. **No further mandatory business, API-contract or architectural approval is required for the approved scope.** Subsequent explicit P0–P7 authorization covers implementation; release still requires separate authorization.
 
 Approved A7: when a fresh command targets the current variant, retain quantity, selection, addedAt and item ID. Under the existing Cart lock, validate current variant eligibility and stock for the existing quantity. On success, return 200 with sourceItemId=resultingItemId, merged=false and cart; persist the success snapshot atomically. Validation failure follows existing error handling and F1 rollback, with no failure record. No one-unit reset, merge, inventory reservation or target-equals-current rejection is introduced. Same-key committed replay skips domain revalidation and returns its original authorized snapshot.
 
 The core architecture, endpoint scope, waiting/atomicity/failure/replay guarantees and split-command business branches are now consistent. Proposed Java names and implementation mechanics remain Category B details. Future scope changes, new legacy support windows, rejection caps, destructive historical-key retirement or external integrations would require separate approval if proposed; none is introduced by finalizing this plan. See [cart command contract](cart-item-command-plan.md#8-additional-approval-review).
@@ -258,9 +258,9 @@
 - [x] PostgreSQL-only guarantee; no external exactly-once claim.
 - [x] Six protected operations: five prior routes plus explicit variant-change command under approved Option 2. User-approved quantity-only `PUT /api/me/cart/items/{itemId}/quantity` remains unkeyed; original mixed URL is not reused. A6 and A7 closed; same-target commands are validated 200 no-ops preserving quantity.
 - [x] Single case-sensitive ASCII key, 1–128 characters, approved alphabet; missing/invalid/duplicate values 400.
 - [x] Password generic keys approved; login/register/refresh and media deferred, behavior preserved.
-- [x] Planning only; separate implementation authorization required.
+- [x] Explicit subsequent P0–P7 implementation authorization received and executed; deployment remains unauthorized.
 
 ### Category D — deferred
 
 Business/checkout identity across keys; external payment/S3/API/broker idempotency/outbox/reconciliation; configurable wait/cancellation; cleanup/retention/reuse; failure-specific replay; automatic retry/unknown-outcome recovery; login/register/refresh idempotency; media-specific idempotency (IDEM-FUTURE-07). Owning TODO entries carry requirements and priority, with broader backlog cross-references.
@@ -268,9 +268,9 @@
 ### Residual risks and stopping point
 
 Unbounded connection/worker consumption, proxy failures, permanent PII/storage growth, old HMAC/schema compatibility, unknown commit outcomes and external side effects remain documented limitations. See [risk review](idempotency-risk-review.md) for all mandatory checks and [testing plan](idempotency-testing-plan.md) for verification gates.
 
-**The architecture and six-operation scope are finalized; the [implementation plan](idempotency-implementation-plan.md) is prepared. No additional mandatory business/API/architectural approvals remain.** Q1, key format, media deferral, split-operation decision, quantity route and A7 same-target no-op are closed. No code/test/migration/dependency implementation is authorized. No production-readiness or test-pass claim is made; await explicit implementation authorization.
+**The architecture and six-operation scope are finalized; the [implementation plan](idempotency-implementation-plan.md) is prepared. No additional mandatory business/API/architectural approvals remain.** Q1, key format, media deferral, split-operation decision, quantity route and A7 same-target no-op are closed. The subsequent explicit P0–P7 authorization has been executed; see the implementation report for verified gates and outstanding P7 release blockers. No production deployment is authorized.
 
 ## 10. Source evidence map
 
 These links identify the reviewed current implementation, not feature implementation changes:
```

<a id="file-79"></a>

### 79. docs/idempotency-risk-review.md

Liên kết đánh giá rủi ro ban đầu với verification và các blocker sau triển khai.

**Chỉnh sửa · +1 / −1 dòng** · [Mở file hiện tại](../docs/idempotency-risk-review.md)

```diff
--- a/docs/idempotency-risk-review.md
+++ b/docs/idempotency-risk-review.md
@@ -1,7 +1,7 @@
 # Idempotency — mandatory technical risk review
 
-2026-11-23 · Static analysis/proposal, not executed verification. Parent: [Architecture Decision Report](idempotency-plan.md). Latest reconciliation: Q1 recovered, key contract approved, all media deferred; Option 2 split is approved (A6 closed); A7 is approved: validated 200 same-target no-op preserving quantity. Timelines use one scope K; B means implementation detail, A requires explicit approval/missing contract, D is deliberately deferred. “Addressed” describes the proposed architecture, not an implemented feature. Severities assess consequences if the risk materializes.
+2026-11-23 · Original technical risk review. The [implementation report](idempotency-implementation-report.md) now records executed verification, capacity checks and remaining release blockers. Parent: [Architecture Decision Report](idempotency-plan.md). Latest reconciliation: Q1 recovered, key contract approved, all media deferred; Option 2 split is approved (A6 closed); A7 is approved: validated 200 same-target no-op preserving quantity. Timelines use one scope K; B means implementation detail, A requires explicit approval/missing contract, D is deliberately deferred. “Addressed” describes the proposed architecture, not an implemented feature. Severities assess consequences if the risk materializes.
 
 ## Transaction boundaries and propagation check
 
 | Risk / severity | Concrete scenario | Architecture coverage | Mitigation and disposition |
```

<a id="file-80"></a>

### 80. docs/idempotency-testing-plan.md

Cập nhật trạng thái đã có test; phân biệt ma trận thiết kế với các ca thực sự được chạy trong report.

**Chỉnh sửa · +2 / −2 dòng** · [Mở file hiện tại](../docs/idempotency-testing-plan.md)

```diff
--- a/docs/idempotency-testing-plan.md
+++ b/docs/idempotency-testing-plan.md
@@ -1,9 +1,9 @@
 # Idempotency — testing plan
 
-2026-11-23 · Planning only. No tests have been created, modified or executed. Parent: [Architecture Decision Report](idempotency-plan.md).
+2026-11-23 · Approved verification matrix. Tests are now implemented; actual executed results and incomplete full-suite gates are in the [implementation report](idempotency-implementation-report.md). Parent: [Architecture Decision Report](idempotency-plan.md).
 
-Work-package order and planned suite/file ownership are in the [implementation plan](idempotency-implementation-plan.md); this document remains the detailed verification matrix. No tests have been implemented or run.
+Work-package order and planned suite/file ownership are in the [implementation plan](idempotency-implementation-plan.md); this document remains the detailed verification matrix. The matrix remains a design checklist, not an assertion that every production scenario or the full suite passed.
 
 ## Preconditions and harness
 
 Q1 recovery, key validation and media deferral are recorded in the architecture report. Plan six protected operations under approved Option 2: quantity-only PUT stays outside the engine and the new variant command is protected. A6 and A7 are closed; fresh same-target tests must assert the approved validated 200 no-op and unchanged quantity. See [cart command contract](cart-item-command-plan.md). Obtain implementation authorization before creating tests. Reuse existing JUnit/Spring/MockMvc/Testcontainers tooling and PostgreSQL test support. Current production compose uses PostgreSQL 17, development uses 18; target both for claim/isolation semantics. Do not substitute H2 or mocks for PostgreSQL unique waiting.
```

<a id="file-81"></a>

### 81. docs/idempotency-timelines.md

Ghi nhận timeline đã được hiện thực và kiểm chứng bằng PostgreSQL disposable.

**Chỉnh sửa · +1 / −1 dòng** · [Mở file hiện tại](../docs/idempotency-timelines.md)

```diff
--- a/docs/idempotency-timelines.md
+++ b/docs/idempotency-timelines.md
@@ -1,7 +1,7 @@
 # Idempotency — concurrency and transaction timelines
 
-2026-11-23 · Proposal only. Parent: [Architecture Decision Report](idempotency-plan.md).
+2026-11-23 · Approved timelines, now implemented and exercised in disposable PostgreSQL tests. See [implementation report](idempotency-implementation-report.md). Parent: [Architecture Decision Report](idempotency-plan.md).
 
 These timelines apply to six protected operations, including the explicit keyed variant command under approved Option 2. Quantity-only PUT, media and login/register/refresh stay outside the engine. A6 and A7 are closed; fresh same-target commands return validated 200 no-ops preserving quantity. The approved key is one case-sensitive ASCII value, 1–128 characters; invalid or duplicate values return 400 before a claim.
 
 K means one `(principal, operationId, key)` scope; F1/F2 here mean request fingerprints, not the named F1 failure policy. Each request owns its own READ COMMITTED transaction, connection and security checks. No domain write locks precede the claim. INSERT uses ON CONFLICT DO NOTHING RETURNING; conflict retrieval uses a separate SELECT. Only completed 2xx snapshots can commit. HTTP writing occurs after commit.
```

<a id="file-82"></a>

### 82. docs/idempotency.md

Hướng dẫn mới cho sáu API, key/replay/error contract, chuyển client cart, cấu hình/rotation verifier và giới hạn vận hành/rollback.

**Tạo mới · +82 / −0 dòng** · [Mở file hiện tại](../docs/idempotency.md)

```diff
--- /dev/null
+++ b/docs/idempotency.md
@@ -0,0 +1,82 @@
+# Idempotency Key API and operating guide
+
+Implemented 2026-11-23 under explicit P0–P7 authorization. See the [implementation report](idempotency-implementation-report.md) for executed verification and release blockers. This guide is not deployment authorization.
+
+## Protected API contract
+
+Send exactly one `Idempotency-Key` header on each of these routes:
+
+| Method and path | Original committed success |
+| --- | --- |
+| POST /api/me/cart/checkout | 200 CartResponse |
+| POST /api/me/orders/{orderId}/pay | 200, empty body; payment is a DB simulation |
+| POST /api/me/addresses | 201 AddressResponse and original relative Location |
+| POST /api/me/orders/{orderId}/items/{orderItemId}/review | 200 ReviewResponse |
+| PUT /api/auth/password | 204, empty body |
+| POST /api/me/cart/items/{itemId}/change-variant | 200 sourceItemId, resultingItemId, merged, cart |
+
+The value is case-sensitive and matches `[A-Za-z0-9._:-]{1,128}`. Missing, invalid, duplicate and comma-combined values return 400; no trimming or server key generation occurs. Authentication, permissions, CSRF and rate limits still apply. Keys are scoped by immutable authenticated user ID and stable operation ID. Path IDs belong to the fingerprint, so reusing a key within the same operation for another resource produces 409 after a prior success.
+
+Use one client-generated opaque key for one logical command. Retain that key and the original input when resolving a lost response. A different key represents an independent command; it does not deduplicate the same checkout intent. The backend does not automatically retry. Do not put passwords, tokens, email addresses or other sensitive data in key values.
+
+A matching successful committed request returns the original status, body bytes and required headers without reexecuting business logic. It can return a historical snapshot after resources change or disappear. Fetch current state separately when needed. Matching checks use the stored fingerprint version and historical HMAC key. A committed fingerprint mismatch returns 409. Failed or rolled-back commands leave no record and do not reserve the key or its fingerprint.
+
+Only successful PostgreSQL transactions are retained. A safe error or network disconnect does not prove rollback: a commit acknowledgment can be lost after commit. A later same-key request resolves against the authoritative database. Current account/permission/ownership authorization is checked again after database waiting before returning data; this is a check at that point, not atomic delivery-time revocation.
+
+## Cart client migration
+
+The original mixed `PUT /api/me/cart/items/{itemId}` is removed, with no fallback alias.
+
+Quantity: `PUT /api/me/cart/items/{itemId}/quantity`, body `{"quantity":3}`, returns CartResponse. It sets the absolute quantity and does not require or process an Idempotency Key. Variant fields and other unexpected fields are rejected.
+
+Variant: `POST /api/me/cart/items/{itemId}/change-variant`, body `{"targetProductVariantId":123}`, requires a key. It rejects quantity/selection overrides and returns:
+
+```json
+{
+  "sourceItemId": 10,
+  "resultingItemId": 20,
+  "merged": true,
+  "cart": {}
+}
+```
+
+`cart` is the full CartResponse at commit. If merged, the existing target survives with its ID, selection and addedAt; the source is deleted and quantity resets to one. Otherwise the source identity/selection/addedAt survives and quantity resets to one. A fresh command targeting the current variant validates current eligibility and stock for the existing quantity, then succeeds without changing quantity. Failed validation rolls back. Successful replay does not rerun these mutable validations and works after source deletion. Use resultingItemId for subsequent quantity edits. POST add-item retains its original absolute-upsert CartItemRequest contract.
+
+Both Postman collections contain migrated examples and an `idempotencyKey` variable. Change it for a new logical command and retain it for a repeat of that command. They do not generate keys on resend or install retry scripts. The checked-in frontend cart.js is empty; external consumers must implement this migration.
+
+## Fingerprint secret provisioning
+
+Startup requires independent HMAC verification material, without a JWT-secret fallback. The Compose files require an externally supplied `IDEMPOTENCY_FINGERPRINT_KEY_V1`, Base64 encoding at least 32 cryptographically random bytes. They map it to:
+
+```text
+APP_IDEMPOTENCY_FINGERPRINT_ACTIVE_KEY_ID=v1
+APP_IDEMPOTENCY_FINGERPRINT_KEYS_V1=<externally provisioned Base64 secret>
+```
+
+For a non-Compose deployment, set the same application environment properties. Configuration names are `app.idempotency.fingerprint.active-key-id` and `app.idempotency.fingerprint.keys.<keyId>`. Environment-map keys are lowercase; use simple lowercase IDs such as v1/v2. Unit tests verify actual SystemEnvironment binding. Secret values must not be checked into .env, source, logs or diagnostics. No production secret was generated in this implementation.
+
+For later rotation, first make all instances understand and possess both historical and new key IDs, then coordinate the active ID switch. Preserve every historical key and supported fingerprint/snapshot decoder while corresponding records exist. Never replace bytes under an existing key ID. Without cleanup/expiry, historical verification material is needed indefinitely; removing it causes fail-closed replay errors. Mixed-version instances must remain protocol-compatible. Rotation provisioning and rollout remain operational work, not automatic application features.
+
+Passwords are used transiently to compute a keyed digest. Records contain only the 32-byte HMAC, version/key ID and the empty password-change success result; they do not contain raw request JSON, plaintext passwords or recoverable authentication credentials. Address/review/cart success snapshots can contain personal data: protect database access, backups and diagnostic exports accordingly. Storage has no automatic retention limit.
+
+## Database and capacity behavior
+
+V10 adds idempotency_records and its completion trigger; V1–V9 are unchanged. Claim, domain writes and precommit serialization/completion use one READ COMMITTED transaction with the existing transaction manager. A nondeferrable unique constraint coordinates duplicate requests. INSERT ON CONFLICT DO NOTHING RETURNING can wait; a separate SELECT reads the winner after a conflict. A deferred constraint trigger refuses incomplete records at commit. There is no independently committed claim or recoverable PROCESSING lease.
+
+No application idempotency waiting deadline, TTL, cleanup, automatic retry or failure cache exists. Waiters hold a worker and database connection; unrelated connection acquisition can fail under pool saturation. Existing PostgreSQL/proxy/container/client limits can interrupt requests; this implementation does not override them. Real disposable tests cover lock cancellation, deadlock victim rollback and pool saturation. Those are bounded correctness demonstrations, not a throughput or production sizing benchmark. Measure representative load and actual infrastructure deadlines before rollout.
+
+This engine covers PostgreSQL effects only. Login/register/refresh/media, payment gateways, S3, brokers and other external effects are excluded. Refresh rotation/reuse detection and existing authentication behavior are preserved. Media deferral includes expired presigned URLs and upload-completion error-state commits that conflict with success-only F1 rollback. See the existing unique deferred entries in TODOlist.md.
+
+## Verification and release
+
+From Backend/demo with JDK 25, Maven wrapper and Docker available:
+
+```powershell
+.\scripts\verify-idempotency.ps1 -PostgresImage postgres:17-alpine
+.\scripts\verify-idempotency.ps1 -PostgresImage postgres:18-alpine -Scope Regression
+.\mvnw.cmd -B verify
+```
+
+The helper generates a disposable scoped POM under target/idempotency-verification, leaving the primary pom.xml and all baseline tests intact. It explicitly compiles/runs the feature and affected test packages; it is not a full-suite pass. The regression selection intentionally includes the known baseline flow failure rather than hiding it. Consult the report for counts, commands and limitations.
+
+Release requires review, baseline blockers addressed under their own scope, independent secret provisioning, coordinated client/API cutover and compatible backend instances. Keep the additive schema and successful records during rollback. An older binary that ignores keys or accepts the mixed cart update is not a safe rollback target. Do not drop records, delete the table, disable protection or replay commands automatically as a rollback strategy. No deployment or live-database migration was performed.
```

