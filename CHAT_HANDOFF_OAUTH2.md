# Bổ sung ngữ cảnh cho chat ProjectCV -- Backend

Bản compact từ chat “Kiểm tra dùng OAuth2User cho Google”, ngày 05/10/2026. Đây là thông tin bàn giao; không phải yêu cầu tự động sửa source. Đọc lại file hiện tại trước khi tiếp tục vì người dùng thường tự chỉnh code giữa các lượt.

## Dự án và yêu cầu làm việc

- Workspace: `C:\Users\TrinhThanh\Downloads\ProjectCV`. Backend có sẵn tại `Backend/demo`, source Java tại `Backend/demo/src/main/java/com/example/demo`.
- Backend dùng Spring Boot, Spring Security, JPA/PostgreSQL, JWT và OAuth2 Client. `pom.xml` đã quan sát trong phiên có Spring Boot 4.1.1 và Java 25; kiểm tra lại trước khi dùng.
- Các module hiện có gồm auth, user, cart, catalog, shop, order, payment, shipping, promotion, engagement, media và admin. Backend đang được xây dựng trên source có sẵn, không tạo lại từ đầu.
- Người dùng tập trung backend, đã yêu cầu xóa implementation frontend trong giai đoạn trước; không tự triển khai frontend.
- Tôn trọng phạm vi từng yêu cầu. Người dùng từng phản đối việc sửa controller/cookie service ngoài danh sách file được chỉ định. Nếu chỉ yêu cầu class rỗng thì chỉ tạo skeleton, không implement thêm.
- Convention: service khác module gọi service của module đó, không gọi repository khác module trực tiếp. Repository được bao bọc trong service. Dùng constructor injection. Service phụ trợ có thể là class `@Service` như `UserAccountService`, `ProductAccessService`; service nghiệp vụ thường có interface và `Impl`.
- Tên phương thức thể hiện nghiệp vụ: `find...` trả Optional, `getRequired...` trả entity hoặc lỗi, `register...`, `create...`, `save...`, `process...` theo hành vi.

## Thiết kế xác thực đã thống nhất

- Google dùng OIDC với scope `openid,profile,email`, qua `CustomOidcUserService` và principal `CustomOidcUser` implements `OidcUser`.
- Facebook dùng OAuth2 với scope `public_profile,email`, qua `CustomOAuth2UserService` và principal `CustomOAuth2User` implements `OAuth2User`.
- `OidcUser` kế thừa `OAuth2User`; khi có scope `openid`, Spring chọn luồng OIDC. Không cần tự đặt principal vào Authentication: Spring tạo `OAuth2AuthenticationToken` từ kết quả `loadUser(...)` rồi gọi success handler.
- JWT được ghi vào HttpOnly cookie, không trả trong JSON. `LoginResponse.java` đã bị xóa; record `AuthResult` cũng đã bỏ.
- `AuthService.register/login` trả String JWT nội bộ cho controller ghi cookie. Register trả 201, login/logout trả 204, body rỗng.

## Phần đã triển khai

Trong `auth/oauth2/user`:

- `OAuth2UserInfo`: interface gồm providerUserId, email, name, imageUrl, attributes.
- `GoogleOAuth2UserInfo`: đọc `sub`, `email`, `name`, `picture`.
- `FacebookOAuth2UserInfo`: đọc `id`, `email`, `name`, ảnh từ `picture.data.url`; thiếu ảnh có thể trả null hợp lệ.
- `OAuth2UserInfoFactory`: chọn theo `SocialProvider`, kiểm tra null đầu vào và provider ID không thiếu.
- `CustomOAuth2User(OAuth2User delegate, User user)` và `CustomOidcUser(OidcUser delegate, User user)`: giữ User nội bộ qua `getUser()`, chuyển tiếp name/authorities/attributes từ delegate. OIDC còn chuyển tiếp claims, ID token và UserInfo. Authorities của delegate vẫn là quyền/scope provider, không dùng chúng làm quyền JWT nội bộ.

Trong `auth/oauth2/service`:

- Hai `loadUser(...)` kiểm tra registration ID tương ứng facebook/google, gọi `super.loadUser`, dùng factory chuẩn hóa thông tin, gọi `SocialLoginService.processSocialLogin`, trả custom principal.
- Lỗi RuntimeException ở bước xử lý nội bộ được bọc thành `OAuth2AuthenticationException` với mã `social_login_failed`.

Trong `auth/service` và `user`:

- `SocialAccountService` là class `@Service` bao bọc `SocialAccountRepository`, có `findSocialAccount(provider, providerUserId)` và `saveSocialAccount(account)`.
- `SocialLoginServiceImpl.processSocialLogin` có `@Transactional`, gọi `SocialAccountService`, `UserAccountService`, `CartService`.
- Nếu đã có social account: lấy User liên kết, lỗi nếu User null hoặc email tìm ra User khác, cập nhật providerEmail/lastLoginAt và trả User.
- Nếu chưa có social account: tìm User theo email; có User thì dùng lại, chưa có thì gọi `registerSocialUser` và tạo cart. Sau đó luôn tạo SocialAccount, gán User và các timestamp rồi lưu.
- `return created` trong lambda `orElseGet` chỉ trả giá trị cho lambda, không kết thúc `processSocialLogin`; lệnh tạo SocialAccount phía dưới vẫn chạy.
- `UserAccountService.findUserByEmail` gọi `UserRepository.findByEmail`; `registerSocialUser` tạo username `social_` + UUID, email/tên/ảnh, status ACTIVE, role USER, password null. UserRepository đã thêm `findByEmail`.

Handler và cookie:

- `OAuth2LoginSuccessHandler` đã bỏ SocialAccountService và truy vấn social account trùng. Lấy User trực tiếp từ `CustomOidcUser.getUser()` cho Google hoặc `CustomOAuth2User.getUser()` cho Facebook; từ chối principal sai loại/provider.
- Handler dùng `CustomUserDetails` kiểm tra locked/disabled và username, lấy role/permission nội bộ để tạo Authentication phát JWT. Sau đó clear SecurityContext, invalidate session, ghi cookie và redirect `frontend.url` với `login=success`, bỏ query `error` cũ.
- `OAuth2LoginFailureHandler` clear context/session rồi redirect `frontend.url` với `error=oauth2_login_failed`, không lộ chi tiết exception.
- `JwtCookieService` tập trung ghi/xóa cookie `access_token`: HttpOnly, path `/`, Secure mặc định true, SameSite mặc định Lax, maxAge theo JWT expiration; xóa bằng maxAge 0. Thêm no-store/no-cache.
- AuthenticationController và success handler đã dùng chung JwtCookieService.
- SecurityConfig đã nối oauth2Login, hai user service, hai handler, resource server JWT converter và resolver; SessionCreationPolicy.IF_REQUIRED để hỗ trợ authorization request/state qua session.
- application.properties có Google/Facebook client ID/secret/redirect URI qua biến cấu hình; không chuyển hoặc công khai giá trị secret. Provider console/callback thực tế chưa được kiểm chứng.

## Trạng thái source mới nhất: cần lưu ý thay đổi sau lượt trước

Đã đọc lại các file ngày 05/10/2026 khi chuẩn bị bàn giao:

- `auth/security/CookieBearerTokenResolver.java` hiện lại là stub `resolve(...) { return null; }`.
- `config/CorsConfig.java` hiện lại là stub bean `corsConfigurationSource(@Value("${frontend.url}") String frontendUrl) { return null; }`.
- `config/SecurityConfig.java` hiện dùng `.csrf(csrf -> csrf.disable())`, dù vẫn permit GET `/api/csrf`.
- `auth/controller/CsrfController.java` có GET `/api/csrf`, trả `ResponseEntity<CsrfToken>`, gọi `getToken()` để nạp token và đặt Cache-Control no-store. Khi CSRF bị disable, endpoint này chưa được đảm bảo hoạt động đúng.
- Các lượt trước đã từng implement resolver/CORS và bật CookieCsrfTokenRepository + CsrfTokenRequestAttributeHandler. Tuy nhiên source hiện tại đã khác; không coi implementation cũ còn tồn tại và không tự khôi phục nếu người dùng chưa yêu cầu.
- Vì resolver chưa đọc JWT, CORS chưa có source và CSRF đang disable, chưa thể kết luận luồng cookie/OAuth2 hoàn thành hoặc sẵn sàng dùng thực tế.

## Việc cần kiểm chứng/xử lý sau

- Chính sách tự liên kết user theo email trong SocialLoginServiceImpl: hiện chưa xác minh quyền sở hữu tài khoản/độ tin cậy email. Đã cảnh báo người dùng đây là rủi ro cần quyết định trước khi dùng thực tế. Provider ID (`sub`/`id`) mới là định danh social ổn định.
- Nhánh social đã liên kết vẫn đối chiếu email tìm được với linked User; email thay đổi có thể khiến đăng nhập bị từ chối. Đánh giá chính sách nếu người dùng yêu cầu.
- Khi hoàn thiện cookie resolver, chú ý JWT cũ/hết hạn không nên chặn đăng nhập lại, GET CSRF hoặc OAuth callback. Implementation trước từng bỏ qua cookie ở các endpoint public và từ chối cookie/header xung đột.
- Khi hoàn thiện CORS, lấy origin (không lấy cả đường dẫn) từ frontend.url, cho credentials, phương thức cần thiết và header X-XSRF-TOKEN. Không triển khai frontend nếu chưa được yêu cầu.
- CSRF và đường dẫn phải thống nhất ở `/api/csrf`; frontend cần credentials và CSRF header khi gửi request thay đổi dữ liệu. Cấu hình Secure/SameSite phải phù hợp môi trường HTTP/HTTPS.
- `OAuth2LoginHandlerTests.java` đã cập nhật custom principal, trạng thái User, cookie và redirect. `CookieBearerTokenResolverTests.java` vẫn tồn tại, kỳ vọng resolver đọc cookie/header và bỏ qua cookie ở public endpoints; hiện resolver đã là stub nên những kỳ vọng đó chưa được đáp ứng.
- Nhiều lần chạy mvnw.cmd đều thất bại trước khi Maven khởi động: `icm: Cannot index into a null array` / `Cannot start maven from wrapper`. Lệnh `mvn` không có trên PATH ở các lượt đã thử. Chưa xác nhận build/test/integration end-to-end. Không báo test pass dựa vào kiểm tra source.
- `OAUTH2_FILE_TREE.md` và `HTTPONLY_COOKIE_FILE_TREE.md` là tài liệu scaffold cũ, có thể còn nhắc LoginResponse hoặc trạng thái chưa triển khai trước đây; dùng source làm căn cứ.

## Phạm vi lượt bàn giao

Người dùng yêu cầu compact nội dung chat và bổ sung vào chat có sẵn “ProjectCV — Backend”. Không có yêu cầu sửa source thêm. Link người dùng cung cấp `https://chatgpt.com/s/cx_6ac317b4709c819197301fcb24e070cd` đã được đọc và xác nhận đúng tên chat, nhưng đây là bản chia sẻ; nút Continue chỉ đề xuất tạo task mới từ bản chia sẻ. Chat gốc chưa xuất hiện trong danh sách công cụ và chưa có ID/URL chat gốc để gửi. Không tạo task mới hoặc gửi nhầm chat khác. Bản compact hiện đã lưu trong file này, chưa gửi vào chat đích.
