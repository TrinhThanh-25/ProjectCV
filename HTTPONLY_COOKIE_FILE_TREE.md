# Cây file cho JWT qua HttpOnly cookie

Các file đánh dấu [mới] là file rỗng 0 byte để tự triển khai. Chưa thay đổi luồng
đăng nhập hiện tại: JWT vẫn trả trong JSON và API vẫn đọc Bearer header.

```text
Backend/demo/src/main/java/com/example/demo/
├── auth/
│   ├── controller/
│   │   ├── AuthenticationController.java    [đã có: cần ghi cookie khi login/register và xóa khi logout]
│   │   └── CsrfController.java              [mới: endpoint cung cấp CSRF token cho frontend]
│   ├── security/
│   │   ├── JwtCookieService.java            [mới: tạo, ghi và xóa cookie JWT]
│   │   └── CookieBearerTokenResolver.java   [mới: đọc JWT từ cookie cho resource server]
│   ├── oauth2/
│   │   ├── OAuth2LoginSuccessHandler.java   [đã có: cần ghi cookie rồi redirect]
│   │   └── OAuth2LoginFailureHandler.java   [đã có: redirect lỗi]
│   └── service/
│       ├── AuthService.java                 [đã có: điều chỉnh contract khi bỏ JWT response body]
│       ├── AuthServiceImpl.java             [đã có: điều chỉnh kết quả login/register]
│       └── JwtService.java                  [đã có: tạo JWT]
└── config/
    ├── CorsConfig.java                      [mới: allowed origins và credentials]
    └── SecurityConfig.java                  [đã có: nối resolver, bật CSRF cho xác thực bằng cookie]
```

File hiện có cần điều chỉnh khi triển khai:

```text
Backend/demo/src/main/resources/application.properties  → Cookie Secure/SameSite, origin và redirect URL
Backend/demo/src/main/java/com/example/demo/auth/dto/response/LoginResponse.java → Bỏ JWT khỏi body nếu không còn dùng
Frontend/assets/js/api/http-client.js                    → credentials: include và header CSRF
Frontend/assets/js/api/auth-api.js                       → Login/register/logout theo cookie
Frontend/assets/js/config/api-config.js                 → Địa chỉ API
```

CSRF token là token riêng, không phải JWT. Cookie JWT là HttpOnly; frontend không đọc JWT.
Nếu dùng resource server với resolver đọc cookie, cần bảo đảm request chứa cookie vẫn
bị kiểm tra CSRF; không áp dụng mặc định miễn CSRF cho Bearer token vào cookie.
