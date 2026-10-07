# Cây file đăng nhập Google và Facebook

Phạm vi: khung file cho tích hợp social login, chưa triển khai logic và chưa bật OAuth2 login.
Hai file principal mới chỉ có package và class rỗng, chưa implements interface, chưa được nối vào service.

## Cây file

Đường dẫn gốc Java: `src/main/java/com/example/demo/`.

```text
auth/
├── controller/
│   └── AuthenticationController.java       [đã có: login/register bằng mật khẩu]
├── dto/response/
│   └── LoginResponse.java                  [đã có: JWT response]
├── entity/
│   └── SocialAccount.java                  [đã có: liên kết provider với User]
├── enums/
│   └── SocialProvider.java                 [đã có: GOOGLE, FACEBOOK]
├── repository/
│   └── SocialAccountRepository.java        [đã có]
├── oauth2/
│   ├── OAuth2LoginSuccessHandler.java      [đã có khung]
│   ├── OAuth2LoginFailureHandler.java      [đã có khung]
│   ├── service/
│   │   ├── CustomOAuth2UserService.java    [đã có khung: Facebook]
│   │   └── CustomOidcUserService.java      [đã có khung: Google với openid]
│   └── user/
│       ├── CustomOAuth2User.java           [mới: placeholder principal]
│       ├── CustomOidcUser.java             [mới: placeholder principal]
│       ├── OAuth2UserInfo.java             [đã có: dữ liệu provider dùng chung]
│       ├── OAuth2UserInfoFactory.java      [đã có khung]
│       ├── GoogleOAuth2UserInfo.java       [đã có khung]
│       └── FacebookOAuth2UserInfo.java     [đã có khung]
├── security/
│   ├── CustomUserDetails.java              [đã có: principal cho mật khẩu]
│   └── CustomJwtAuthenticationConverter.java [đã có: quyền của JWT]
└── service/
    ├── SocialLoginService.java             [đã có: contract dùng chung]
    ├── SocialLoginServiceImpl.java         [đã có khung]
    └── JwtService.java                     [đã có: phát hành JWT ứng dụng]
config/
└── SecurityConfig.java                     [đã có: cần nối oauth2Login sau]
```

Các file cấu hình và frontend hiện có để tiếp tục sau:

```text
Backend/demo/pom.xml                         [đã có oauth2-client dependency]
Backend/demo/src/main/resources/application.properties [chưa khai báo provider]
Backend/demo/src/main/resources/db/migration/V1__initial_schema.sql [đã có social_accounts]
Frontend/pages/auth/login.html               [đã có]
Frontend/assets/js/pages/login.js            [đã có, rỗng]
Frontend/assets/js/api/auth-api.js           [đã có, rỗng]
```

## Google có dùng OAuth2User được không?

Có, ở mức interface: `OidcUser extends OAuth2User`. Handler hoặc logic chung có thể nhận
`OAuth2User` cho cả Google và Facebook. Nếu cần ID token hay các API riêng của OIDC,
phần đó vẫn cần `OidcUser`. Tên đúng là `OidcUser`.

Ở mức luồng Spring Security, scope `openid` chọn OpenID Connect và `OidcUserService`;
không có scope này thì sử dụng OAuth2 và `DefaultOAuth2UserService`.
Muốn Google đi qua service OAuth2 thuần cần cấu hình scope tường minh bỏ `openid`
(ví dụ `profile,email`) và bảo đảm cấu hình UserInfo endpoint cùng thuộc tính định danh phù hợp.
Đây là lựa chọn cấu hình cần kiểm thử với Google, chưa được áp dụng trong source.

Đề xuất cho cấu trúc hiện tại: giữ Google OIDC và Facebook OAuth2, dùng chung
`OAuth2UserInfoFactory`, `SocialLoginService` và success/failure handler.
Hai custom principal là lựa chọn thiết kế để mang thông tin User nội bộ;
Spring Security không bắt buộc phải tạo chúng, có thể dùng principal mặc định nếu handler
tra cứu User bằng provider và providerUserId.

## Các điểm cần nối khi triển khai sau

- `SecurityConfig` hiện có JWT resource server nhưng chưa có `oauth2Login`, chưa nối hai user service và handler.
- Khai báo client registration Google/Facebook, scope và redirect URI qua cấu hình; credential lấy từ môi trường.
- Chuẩn hóa thuộc tính provider rồi xử lý tài khoản qua `SocialLoginService`.
- Giữ định danh provider tách khỏi username nội bộ. `JwtService` hiện tra User bằng `authentication.getName()`;
  principal mặc định thường trả định danh provider, vì vậy không gọi trực tiếp rồi kỳ vọng tìm đúng username nội bộ.
- Quyền cấp cho JWT phải lấy từ role/permission nội bộ, không dùng scope provider làm permission ứng dụng.
- Luồng hiện tại dùng `STATELESS`; khi triển khai cần quyết định nơi lưu authorization request/state
  giữa lúc chuyển hướng tới provider và callback (repository mặc định của Spring dùng HTTP session).
- Dùng bảng `social_accounts` hiện có; chỉ thêm migration khi có thay đổi schema thực sự.

## Tài liệu tham khảo

- [Spring Security: OidcUser kế thừa OAuth2User](https://docs.spring.io/spring-security/reference/7.0/api/java/org/springframework/security/oauth2/core/oidc/user/OidcUser.html)
- [Spring Security: cấu hình OAuth2 và OIDC user service](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/advanced.html)
