# G01.01.11 — Baseline Automated Smoke Testing

## 1. Executive Summary

Mục tiêu là xác định baseline BlueMoon có thể dùng cho phát triển nhóm hay chưa. Lần kiểm tra đầu tiên trên workspace chỉ thấy MySQL sẵn sàng. Sau khi khởi động Frontend và Backend cho phiên QA, cả ba thành phần hoạt động, login admin và đọc dữ liệu nghiệp vụ thành công. Chrome headless xác nhận Dashboard render và logout hoạt động. Build Frontend, compile Backend và test Spring Boot hiện có đều thành công.

Baseline **đủ để phát triển local có điều kiện**, **chưa đạt full smoke pass**. ST-002 nhận HTTP 500 khi nhập sai thông tin đăng nhập và ST-009-API nhận HTTP 404 khi navbar tải thông báo. Source Frontend còn có logging password và JWT. HTTP runner trả exit code `1` do ST-002.

## 2. Source Code Inspection

- `AuthController` đăng ký `POST /api/auth/login`. Request JSON có `name` và `password`, dựa trên cách `User.getUsername()` đọc trường `name`. `CustomUserDetailsService` tra user bằng `UserRepository.findByName`, kiểm tra activation, và Spring Security dùng BCrypt. Controller trả JWT thô trong body. `JwtService` ký HS256 và đặt subject, role, expiration. `JwtAuthenticationFilter` đọc Bearer header và xác minh chữ ký. `HomeSecurity` cho phép `/api/auth/**`, yêu cầu `ROLE_ADMIN` tại `/api/admin/**`, và áp dụng `authenticated()` cho các route smoke còn lại.
- `AdminListUserController` trả mảng các map user đã chọn trường và ghép dữ liệu `Resident`. `ApartmentAPIController` ánh xạ `Apartment` sang mảng DTO. `ResidentController` dùng `ResidentService` và dữ liệu user/căn hộ để tạo mảng cư dân. `AdminBillController` trả mảng `Bill`. Các service danh sách đi qua repository JPA và dữ liệu MySQL. Có entity, repository và service `ApartmentFeeUnit`, nhưng chưa thấy route đọc khoản thu độc lập. `BillAPIController` cũng có `GET /api/bills/list`, còn màn hình Bill Management đang gọi `GET /api/admin/bills`.
- `App.js`, `routes.js` và `index.js` dùng BrowserRouter và AuthGuard. Trang login và một số màn hình gọi API bằng fetch/Axios trực tiếp với `REACT_APP_API_BASE_URL`. Axios instance ở `services/apiConfig.js` thêm Bearer từ `localStorage.token`. Login admin điều hướng tới `/admin/data-tables`. `AdminHomePage` render nội dung giới thiệu tĩnh. Navbar dùng `GET /api/notifications/check`. Không có mapping tương ứng trong controller hiện tại. Route legacy `GET /admin/home` không được Dashboard React gọi.
- Logout trong `NavbarLinksAdmin.js` đợi khoảng hai giây, gọi `localStorage.clear()` và điều hướng đến `/auth/sign-in`. Client dùng Bearer JWT. Source luồng logout không gọi API thu hồi JWT hoặc xóa cookie.
- Backend có Spring Boot Starter Test và một test JUnit 5 `DemoApplicationTests.contextLoads` chạy full application context. Frontend có Jest qua CRA. Jest discovery không tìm thấy test.
- `FrontEnd/package.json` nhận diện nền template Horizon UI Chakra, còn các route và service BlueMoon nêu trên là phần tích hợp nghiệp vụ đã có ở baseline. Các thay đổi externalize credential, bootstrap, cấu hình local và pin dependency được xem là đầu vào của nhiệm vụ. Git chưa có commit để đối chiếu lịch sử từng file. Nhiệm vụ này bổ sung runner và tài liệu QA.

## 3. Environment Verification

| Hạng mục | Trước và trong phiên QA | Kết quả |
|---|---|---|
| Docker / MySQL | `bluemoon-mysql` `running healthy`, TCP 3307 mở. `SELECT 1` qua TCP với application user thành công. | PASS |
| Backend | Cổng 9090 chưa mở ở lần đầu. Khởi động Spring Boot bằng JDK 17, HikariPool khởi tạo, Tomcat lắng nghe 9090 và các request trả HTTP. | PASS |
| Frontend | Cổng 3000 chưa mở ở lần đầu. `npm.cmd start` compile thành công, Frontend trả React HTML. | PASS |
| Cấu hình | Các biến DB/JWT/admin cần thiết có giá trị local, JDBC URL trỏ cổng 3307 và DB `bluemoon_db`. Frontend cấu hình origin Backend trên cổng 9090. Các file môi trường local được Git ignore. Không trích giá trị bí mật. SMTP nằm ngoài scope. | PASS |
| Frontend → Backend | Preflight cho login trả 200 và cho phép origin Frontend. Login thực trên Chrome headless trả 200 và hoàn tất điều hướng. | PASS |
| Backend → MySQL | Hikari kết nối, Hibernate validate schema, xác thực admin tra được user, và các danh sách đọc thành công. | PASS |
| Phạm vi dữ liệu | Backend và Surefire dùng JDBC session chỉ đọc, `DDL_AUTO=validate`, tắt SQL init và admin bootstrap. Trước/sau phép kiểm tra giữ cùng số lượng 50 căn hộ, 1 cư dân, 1 user, 0 hóa đơn. | PASS |

## 4. Test Cases

Các hợp đồng method, path, body và auth đã được đối chiếu với source trước khi gửi request. HTTP runner thực hiện ST-001 đến ST-008 và CORS. Production build, Maven compile, Surefire, Jest discovery và Chrome headless được chạy riêng để kiểm tra những mục còn lại. Browser automation dùng Chrome DevTools Protocol với profile tạm. Chỉ thu thập method/path/status cho các API liên quan và kiểm tra sự hiện diện của khóa storage dưới dạng boolean. Xem [kế hoạch và cách chạy lại](smoke-test-plan.md).

## 5. Actual Test Results

| Test Case ID | Test Description | Preconditions | Expected Result | Actual Result | Status | Evidence |
|---|---|---|---|---|---|---|
| ST-001 | Frontend availability | CRA dev server trên 3000 | HTTP 200, HTML React hợp lệ | Có mount point và tham chiếu script | PASS | `GET /` → 200 |
| ENV-CORS | Preflight login | Có Frontend origin và Backend | Origin được phép | Header khớp origin Frontend | PASS | `OPTIONS /api/auth/login` → 200 |
| ST-002 | Invalid login | Backend và DB sẵn sàng | HTTP 400/401/403 | Lỗi server khi gửi credential sai | FAIL | `POST /api/auth/login` → 500 |
| ST-003 | Valid admin login API | Credential local hiện hành | HTTP 200, compact JWT | JWT hợp lệ cho ST-005 | PASS | `POST /api/auth/login` → 200, kiểm tra định dạng trong bộ nhớ |
| ST-003-UI | Valid admin login UI | Browser profile riêng, app và credential sẵn sàng | Lưu khóa token và mở Dashboard | Khóa tồn tại, chuyển đến `/admin/data-tables` | PASS | Chrome headless, login POST 200 và kiểm tra DOM/storage |
| ST-004 | Anonymous access | Backend sẵn sàng, request không auth | HTTP 401/403 | Backend từ chối | PASS | `GET /api/admin/users` → 403 |
| ST-005 | Authenticated admin access | JWT từ ST-003 | HTTP 200, mảng user | 1 mục, có các trường đã kiểm tra | PASS | `GET /api/admin/users` → 200 |
| ST-006 | Danh sách căn hộ | JWT từ ST-003 | HTTP 200, mảng căn hộ | 50 mục, có các trường đã kiểm tra | PASS | `GET /api/apartments/list` → 200 |
| ST-007 | Danh sách cư dân | JWT từ ST-003 | HTTP 200, mảng cư dân | 1 mục, có các trường đã kiểm tra | PASS | `GET /api/residents/admin/filter` → 200 |
| ST-008 | Danh sách hóa đơn | JWT từ ST-003 | HTTP 200, mảng hóa đơn | Mảng rỗng, phù hợp DB hiện tại | PASS | `GET /api/admin/bills` → 200, 0 mục |
| ST-008-FEES | Danh sách khoản thu độc lập | Có controller riêng | API trả danh sách khoản thu | Source hiện không có route tương ứng | NOT APPLICABLE | Đối chiếu controller với `ApartmentFeeUnitService` |
| ST-009 | Dashboard UI | Admin đã đăng nhập | Route và nội dung Dashboard render | Hiện “Giới thiệu về BlueMoon” | PASS | Chrome headless, DOM tại `/admin/data-tables` |
| ST-009-API | Request thông báo từ Dashboard | Navbar đã render trong phiên admin | GET trả 2xx | Preflight 200, GET 404 | FAIL | Chrome headless, `GET /api/notifications/check` → 404 |
| ST-010 | Logout UI | Đang ở Dashboard admin | Xóa khóa token, về login và chặn khi mở lại Dashboard | Đủ ba kiểm tra | PASS | Chrome headless, `localStorage` và route sau logout |
| ST-011 | Frontend production build | Có Node/npm và dependencies | Exit 0, tạo `build/index.html` | Build thành công, 123 dòng chẩn đoán lint | PASS | `npm.cmd run build` exit 0 |
| ST-012 | Backend compile | JDK 17 và Maven Wrapper | Compile thành công | 78 source files, `release 17` | PASS | Maven `BUILD SUCCESS` |
| ST-013-BE | Backend existing test | DB có schema và startup ở chế độ chỉ đọc | Context test pass | 1 test, 0 lỗi, 0 bỏ qua | PASS | Surefire và Maven `BUILD SUCCESS` |
| ST-013-FE | Frontend existing tests | CRA/Jest có sẵn | Chạy suite nếu phát hiện test | Discovery exit 0, tìm thấy 0 test | NOT APPLICABLE | `react-scripts test --watchAll=false --runInBand --listTests` |
| QA-RUNNER | Kiểm tra guard và exit code | PowerShell 5.1 | Parse sạch, phân biệt lỗi test và thiếu điều kiện | Parser 0 lỗi, run khi Backend down exit 2, run đầy đủ exit 1, non-loopback bị từ chối exit 2 | PASS | PowerShell Parser và mã thoát của runner |

### Lệnh và bằng chứng đã dùng

- Khảo sát workspace bằng `git status --short`, `git ls-files`, `git check-ignore`, `rg --files`, `rg -n` và `Get-Content` trên source liên quan. Kiểm tra cổng bằng `TcpClient` và `Get-NetTCPConnection`.
- `docker inspect` với format giới hạn vào state và health. `docker exec -i bluemoon-mysql sh -s` dùng application credentials đã có trong container, chạy `SELECT 1`, kiểm tra session chỉ đọc và dùng `SELECT COUNT(*)` cho bốn bảng.
- `npm.cmd start`, `npm.cmd run build`, `npm.cmd test -- '--watchAll=false' '--runInBand' '--listTests'` tại `FrontEnd`.
- `.\mvnw.cmd -B clean compile`, `.\mvnw.cmd -B spring-boot:run` và `.\mvnw.cmd -B test` tại `Backend`. Dùng JDK 17 thay cho Java 25 mặc định trên shell. Lần compile đầu gặp lỗi truyền tùy chọn có dấu chấm trên PowerShell. Lần test đầu bị wrapper QA dừng khi JVM ghi cảnh báo lên stderr dù Surefire đã ghi test pass. Cả hai lệnh đã chạy lại và exit 0.
- `powershell -NoProfile -File scripts/smoke-test.ps1` và lệnh có `-BackendUrl` non-loopback để xác minh guard. `node` chạy browser probe tạm qua CDP hai lần, đều xác nhận login, render và logout. Dừng hai process QA đã khởi động sau khi kiểm tra và xóa helper/profile tạm. Giữ MySQL chạy.

## 6. Files Created or Modified

| Thay đổi | File | Nội dung |
|---|---|---|
| Tạo | `scripts/smoke-test.ps1` | HTTP runner có timeout, kiểm tra CORS/JWT/API và kết quả an toàn để đưa vào báo cáo. |
| Tạo | `docs/testing/smoke-test-plan.md` | Điều kiện chạy, ma trận và cách tái kiểm tra. |
| Tạo | `docs/testing/smoke-test-report.md` | Kết quả thực tế, bằng chứng và đánh giá baseline. |
| Tạo | `docs/testing/known-issues.md` | Phát hiện runtime, rủi ro source và tiêu chí cho issue. |

Build sinh artifact trong các thư mục đã được Git ignore. Không sửa source nghiệp vụ, dependency, cấu hình runtime hoặc Git index.

## 7. Known Issues

ST-002 và ST-009-API có lỗi runtime. Logging password/JWT và hai đường dẫn Backend cũ cần rà soát theo kết quả source inspection. Frontend build còn cảnh báo lint. Xem [known issues](known-issues.md) để lấy tiêu đề và tiêu chí sửa cho từng GitHub Issue.

## 8. Blockers

Không có blocker còn mở đối với smoke test áp dụng. ST-008 chỉ xác minh hợp đồng danh sách rỗng vì DB local chưa có hóa đơn. Suite này chưa đánh giá các trường trên bản ghi hóa đơn thực, user thường, thao tác ghi, SMTP hay thu hồi JWT phía server. Frontend chưa có test Jest để chạy. Browser probe là công cụ dùng một lần, repo cung cấp các bước tái kiểm tra UI trong test plan.

## 9. Baseline Readiness Assessment

| Acceptance Criterion | Đánh giá |
|---|---|
| Xác minh trạng thái ba thành phần | Đạt. Xác minh ban đầu và xác minh lại khi dịch vụ sẵn sàng. |
| Xác định đúng API theo source | Đạt. Đối chiếu method, path, request body, auth và response tương ứng. |
| Thực hiện các authentication smoke test khả thi | Đạt về thực thi. Login hợp lệ, chặn anonymous và logout pass. Login sai fail do 500. |
| Kiểm tra API nghiệp vụ cơ bản hiện có | Đạt cho API đọc căn hộ, cư dân, hóa đơn. API thông báo của Dashboard fail. |
| Script tái sử dụng | Đạt. Đã parse và chạy ở trạng thái Backend chưa sẵn sàng và đã sẵn sàng. |
| Tài liệu và báo cáo | Đạt. Có plan, report và known issues. |
| Bảo toàn dữ liệu | Đạt theo phạm vi. Request đọc, JDBC chỉ đọc và số lượng bản ghi trước/sau trùng khớp. |
| Bảo mật thông tin trong phiên QA | Đạt cho runner và báo cáo. Logging nhạy cảm trong app là tồn tại của baseline. |
| Không thay đổi nghiệp vụ ngoài phạm vi | Đạt. Bốn file QA được thêm vào workspace. |
| Báo cáo đúng kết quả đã thực hiện | Đạt. PASS/FAIL dựa trên kết quả thực. Các mục không áp dụng được ghi rõ. |

Nhóm có thể dùng baseline cho phát triển và kiểm thử local. Cần xử lý các lỗi xác thực, logging nhạy cảm và API thông báo, sau đó chạy lại smoke trước khi coi baseline đã đạt chuẩn nghiệm thu.

## 10. Recommended Next Steps

1. Xử lý KI-01 và KI-02 trước để login sai trả đúng HTTP status và console không ghi credential/JWT.
2. Đồng bộ API thông báo của navbar theo KI-03 và rà soát DTO/quyền truy cập ở KI-04.
3. Chạy lại các mục đang FAIL và toàn bộ smoke. Đưa test UI và test phân quyền vào backlog khi nhóm có môi trường kiểm thử riêng.

## 11. Suggested Commit Message

```text
test(qa): add baseline smoke tests and report for G01.01.11
```

