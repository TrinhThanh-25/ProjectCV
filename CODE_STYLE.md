# Backend code conventions

Clean code trong dự án này là code thể hiện rõ ý định, dễ đọc theo từng luồng,
có trách nhiệm rõ ràng và có thể thay đổi mà không gây tác động ngoài dự kiến.
Không đánh giá chất lượng chỉ bằng số dòng hoặc số helper method.

## Trình bày

- Dùng UTF-8, LF, 4 spaces cho Java và giới hạn dòng mục tiêu 100 ký tự.
- Dùng Prettier với `prettier-plugin-java` và cấu hình `.prettierrc.json` cho Java.
- Sắp import theo alphabet, static imports trước; bỏ import thừa hoặc cùng package.
- Production code dùng import tường minh; static wildcard imports trong test được giữ
  khi giúp đọc assertion, Mockito và MockMvc thuận tiện.
- Tách các bước có ý nghĩa bằng dòng trống; không thêm dòng trống giữa mọi statement.

## Class và method

- Thứ tự: constants, fields, constructors, public methods, private helpers.
- Giữ các overload hoặc method cùng chức năng gần nhau. Converter đặt mapping một
  phần tử trước mapping collection tương ứng; test theo thứ tự source khi phù hợp.
- Constructor injection; dependency là `final`. Không đổi cách inject chỉ để rút gọn code.
- Dùng kiểu dữ liệu tường minh thay cho `var`; tên biến chỉ rõ đối tượng hoặc vai trò.
- Predicate trả `boolean` nên dùng tên `is...`, `has...`, `can...`; validation ném lỗi
  giữ tên `validate...`. Không đổi public API chỉ vì mục đích trình bày.
- Tách helper khi nó diễn đạt một bước nghiệp vụ hoặc loại bỏ lặp thực sự;
  không tách mỗi statement thành một method.
- Comment giải thích lý do, điều kiện hoặc thứ tự quan trọng. Giữ TODO phản ánh phần
  chưa implement; không biến code giả lập thành code hoàn chỉnh trong một lần cleanup.

## Trách nhiệm theo nhóm

- Controller: HTTP binding, Bean Validation, authorization và gọi service.
- Service: điều phối nghiệp vụ; truy cập repository của domain mình và service khác.
- Method trả entity theo convention `get...Entity`; method trả DTO theo convention
  hiện có của use case. Giữ exception và transaction boundary khi cleanup.
- Converter: xây DTO; DTO lồng nhau được tạo qua converter tương ứng.
- Validator: các business rule và exception tương ứng, không xây response.
- Repository: truy vấn và fetch plan theo use case, không chứa nghiệp vụ.
- Entity/DTO: field, mapping và constraints rõ ràng; không thay fetch, cascade,
  constraint hoặc schema trong một lần refactor trình bày.

## Test và kiểm tra

- Giữ package theo domain và trách nhiệm; unit/slice test dùng `*Test`, integration
  test dùng convention `*IT` hiện tại.
- Tên test: `method_shouldExpectedBehavior_whenCondition`.
- Giữ Arrange → Act/Assert → Verify, scenario và coverage; không thêm mock/helper
  chỉ để đồng nhất hình thức.
- `mvn test` chạy unit/slice tests; `mvn verify` chạy thêm integration/API/E2E tests
  với PostgreSQL Testcontainers và cần Docker.
- Kiểm tra format, compile và regression sau refactor. Test pass là bằng chứng
  giữ hành vi đã được kiểm thử, không phải kết luận mọi nghiệp vụ đã hoàn thiện.
