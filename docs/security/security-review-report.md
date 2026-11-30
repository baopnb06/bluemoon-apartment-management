# G01.01.12 — Pre-baseline security review

## 1. Executive Summary

**Private development baseline — READY WITH KNOWN LIMITATIONS. Production deployment — NOT READY.** Trong phạm vi scan cục bộ, không xác nhận secret hoạt động trong các file dự kiến đưa vào Git. Đã sửa log xác thực, OTP, dữ liệu cá nhân và các đối tượng Axios có thể chứa credential. Đồng thời xóa ví dụ credential cũ trong README và bổ sung ignore rules cho artifacts nhạy cảm. Core auth qua HTTP và Chrome vẫn hoạt động. Production còn bị chặn bởi authorization/DTO, OTP và các dependency runtime có advisory.

## 2. Scope và phương pháp

Đọc source hiện tại, Git index/ignore, Docker Compose, application properties, env templates, startup script, README và kết quả G01.01.11. Git có 0 commit, vì vậy không suy diễn phiên bản source template nguyên bản. Quét offline bằng Python/regex trên danh sách từ `git ls-files --cached --others --exclude-standard`, đối chiếu literal với config local trong bộ nhớ và kiểm tra bốn Git blob đã index. Dấu hiệu gồm password/secret assignment, provider token, JWT, Bearer/Basic literal, private key và URI có credential. Lần quét cuối kiểm tra 6.494 file text, nhận dạng 183 binary và kiểm tra danh mục của 2 ZIP trong số binary. Kết quả có 3 false positives và 0 literal khớp secret local. Tập file gồm source, web assets, lockfile, docs, scripts và reports. Binary được nhận dạng/kiểm tra marker phù hợp, chưa phân tích nội dung hình ảnh hoặc mọi binary. Gitleaks, TruffleHog, OSV-Scanner và Grype không có sẵn. Không gửi nội dung repo cho dịch vụ scan.

## 3. Phát hiện trước remediation

Các số dòng dưới đây là vị trí lúc phát hiện, trước khi file được sửa. Giá trị credential và PII được lược bỏ.

| ID | File và dòng | Category | Severity | Exposure và hướng xử lý |
|---|---|---|---|---|
| SEC-01 | `FrontEnd/src/views/auth/signIn/index.jsx:134,145,156,170`, `FrontEnd/src/services/apiConfig.js:19,49,79,83` | Password, JWT, Bearer, raw Axios diagnostics, decoded JWT errors | High | Console có thể giữ mật khẩu, token và request config. Gỡ raw data, giữ status hoặc thông báo theo thao tác. |
| SEC-02 | `FrontEnd/src/views/auth/signUp/index.jsx:117,129,149`, `verify/index.jsx:111`, `verifyForgot/index.jsx:120`, `forgotPassword/index.jsx:91,102` cùng thư mục auth | Registration/recovery payload, OTP, new password, PII | High | Log có thể lộ OTP và dữ liệu đăng ký/khôi phục. Gỡ payload, response và exception chi tiết. |
| SEC-03 | `Backend/src/main/java/com/example/demo/controller/RegisterAuthController.java:61–65`, `security/JwtAuthenticationFilter.java:54`, `service/NotificationService.java:67` | Session ID, email, JWT parser và notification exception | High | Log Backend có thể giữ dữ liệu xác thực hoặc PII. Gỡ session/email, giữ thông báo tĩnh về loại lỗi. |
| SEC-04 | `FrontEnd/src/views/admin/profile/components/General.js:81,95,105`, file tương ứng phía user, `FrontEnd/src/views/admin/user/UserTable.js:579,597,658,703,734` | Password change, PII và response admin | High | Log chứa form đổi mật khẩu, form user hoặc dữ liệu phản hồi. Bỏ log raw payload và exception có thể mang header. Áp dụng cùng nguyên tắc cho các điểm Axios/DTO tương đương đã đối chiếu. |
| SEC-05 | `README.md:17–21,26–33` | DB credential mẫu cũ, hướng dẫn SMTP thiếu an toàn | Medium | Có literal root của hướng dẫn template. Không khớp DB passwords trong env local. Hướng dẫn cũ yêu cầu chèn SMTP credential vào application properties. Thay bằng hướng dẫn local env. |
| SEC-06 | `.gitignore` trước remediation | Artifact exclusion | Medium | HAR có thể chứa cookie/header. Dump, keystore và report tạm có thể chứa credential hoặc PII. Bổ sung ignore rules theo loại artifact. |

Triage secret scan ban đầu có ba kết quả named literal. `Backend/src/main/resources/static/assets/extensions/@fortawesome/fontawesome-free/less/_variables.less:1371` là mã icon LESS, `Backend/src/main/resources/static/assets/extensions/rater-js/package-lock.json:2653` là metadata dependency và `scripts/smoke-test.ps1:60` là Bearer ghép biến runtime. Cả ba là false positive. Secret fields trong env templates để trống. Các giá trị tham chiếu cấu hình, JWT dùng biến và payment example để lại dưới dạng code comment/biến, không có credential thật được xác nhận. Hai marker trong Java regression test là test fixtures tạo tại chỗ.

## 4. Findings đã sửa

SEC-01 đến SEC-06 đã xử lý. Interceptor vẫn gắn Bearer và xử lý 401 như trước. Login, OTP/password recovery và hồ sơ vẫn gửi request như thiết kế, log giới hạn ở thao tác hoặc HTTP status. Dùng các sửa hẹp theo callsite đã xác minh. Auto-review loại phương án sửa hàng loạt 196 console calls vì có thể ảnh hưởng chẩn đoán hợp lệ. Phương án sửa theo callsite sau đó giữ thông báo lỗi an toàn và chỉ bỏ dữ liệu nhạy cảm hoặc raw error đã xác minh. Hai regression tests Backend kiểm tra JWT parser details và OTP session/email bằng fixtures.

## 5. Findings còn lại và auth configuration

| ID | Severity | Phát hiện từ source hoặc runtime | Hướng xử lý |
|---|---|---|---|
| SEC-07 | High | `AdminController.java:30–32` trả trực tiếp `List<User>`, `User.java:42` công khai getter password. `HomeSecurity.java:29–37` bảo vệ prefix `/api/admin/**` theo role, còn `/admin/home` và `/api/residents/admin/filter` rơi vào auth mặc định. Có `@PreAuthorize` nhưng không tìm thấy `@EnableMethodSecurity` trong source. | Rà role, ownership, method security và DTO. Xác minh bằng test theo role trong task riêng. Chưa gọi route có nguy cơ trả dữ liệu nhạy cảm. |
| SEC-08 | High | `OTPService.java:40,53–64,80–104` sinh mã bằng `Random` và key đọc/ghi bộ đếm gửi chưa nhất quán. Cache code có TTL 5 phút. | Thiết kế lại cách sinh mã, giới hạn gửi/xác minh và scope mã. Review source, chưa xác minh end-to-end vì không có SMTP thật. |
| SEC-09 | Medium | `GlobalExceptionHandler.java:8–13` đưa exception message vào response. Invalid login vẫn 500 trong regression. | Trả lỗi auth rõ ràng với nội dung an toàn trong KI-01. |
| SEC-10 | Medium | BCrypt dùng trong login và bootstrap. Dependency đang ở bản có advisory. JWT service ký HS256 bằng key Base64 externalized và xác minh chữ ký/expiry khi parse. Default expiration 1 giờ. Filter lấy role trong JWT. Logout xóa localStorage ở client, không thấy cơ chế thu hồi server. | Nâng dependency theo BOM hỗ trợ. Xác định chính sách key, expiry, logout và hiệu lực role/account thay đổi. |
| SEC-11 | Medium | `HomeSecurity` dùng CORS allowlist có cả origin ngoài local, cho credentials, tắt CSRF và tạo session khi cần. Session flow OTP dùng cookie với HttpOnly, mặc định SameSite=Lax, Secure=false. | Tách origin local/production, yêu cầu HTTPS và secure cookie ở production, kiểm chứng CSRF cho thao tác dùng session. |
| SEC-12 | Low | Bootstrap lấy credential từ env, mặc định tắt và bỏ qua tài khoản đã tồn tại. Startup local có thể chạy Hibernate theo cấu hình local. | Điều khiển bootstrap và DB migration riêng ở production. Giữ production secret ngoài file template. |
| SEC-13 | High | Version match với advisory runtime của Spring Security và Tomcat. Full SCA chưa có. | Chặn production đến khi remediation và chạy SCA đủ coverage. Xem [dependency audit](dependency-audit.md). |

## 6. Files tạo hoặc sửa

- Tạo `docs/security/pre-baseline-security-checklist.md`, `docs/security/security-review-report.md`, `docs/security/dependency-audit.md` và `Backend/src/test/java/com/example/demo/SensitiveAuthenticationLoggingTests.java`.
- Sửa `.gitignore`, `README.md` và `docs/testing/known-issues.md`.
- Sửa Backend `controller/RegisterAuthController.java`, `security/JwtAuthenticationFilter.java` và `service/NotificationService.java` dưới `Backend/src/main/java/com/example/demo`.
- Sửa 39 file Frontend. Danh sách path được ghi bên dưới. Mỗi chỉnh sửa nhằm loại credential, PII hoặc raw đối tượng request/response đã xác nhận.

<details>
<summary>File Frontend</summary>

- `FrontEnd/src/App.js`
- `FrontEnd/src/components/navbar/NavbarLinksAdmin.js`
- `FrontEnd/src/services/apiConfig.js`
- `FrontEnd/src/views/admin/apartment/ApartmentTable.js`
- `FrontEnd/src/views/admin/apartment/FilterModal.js`
- `FrontEnd/src/views/admin/apartment/index.jsx`
- `FrontEnd/src/views/admin/bill/BillModal.js`
- `FrontEnd/src/views/admin/bill/BillTable.js`
- `FrontEnd/src/views/admin/bill/FilterModal.js`
- `FrontEnd/src/views/admin/bill/index.jsx`
- `FrontEnd/src/views/admin/dataTables/components/AppartmentTable.js`
- `FrontEnd/src/views/admin/dataTables/components/BillModal.js`
- `FrontEnd/src/views/admin/dataTables/components/BillTable.js`
- `FrontEnd/src/views/admin/dataTables/components/ColumnsTable.js`
- `FrontEnd/src/views/admin/dataTables/components/ModifiedApartmentModal.js`
- `FrontEnd/src/views/admin/dataTables/components/ModifiedBillModal.js`
- `FrontEnd/src/views/admin/dataTables/components/ModifiedUserModal.js`
- `FrontEnd/src/views/admin/dataTables/index.jsx`
- `FrontEnd/src/views/admin/profile/components/ApartmentList.js`
- `FrontEnd/src/views/admin/profile/components/General.js`
- `FrontEnd/src/views/admin/user/FilterModal.js`
- `FrontEnd/src/views/admin/user/UserTable.js`
- `FrontEnd/src/views/admin/user/index.jsx`
- `FrontEnd/src/views/admin/utilities/BatchBillCreation.jsx`
- `FrontEnd/src/views/admin/utilities/UtilityBillsCreation.jsx`
- `FrontEnd/src/views/auth/forgotPassword/index.jsx`
- `FrontEnd/src/views/auth/signIn/index.jsx`
- `FrontEnd/src/views/auth/signUp/index.jsx`
- `FrontEnd/src/views/auth/verify/index.jsx`
- `FrontEnd/src/views/auth/verifyForgot/index.jsx`
- `FrontEnd/src/views/user/dataTables/components/AppartmentTable.js`
- `FrontEnd/src/views/user/dataTables/components/BillModal.js`
- `FrontEnd/src/views/user/dataTables/components/BillTable.js`
- `FrontEnd/src/views/user/dataTables/components/ColumnsTable.js`
- `FrontEnd/src/views/user/dataTables/index.jsx`
- `FrontEnd/src/views/user/payment/ColumnsTable.js`
- `FrontEnd/src/views/user/payment/index.jsx`
- `FrontEnd/src/views/user/profile/components/ApartmentList.js`
- `FrontEnd/src/views/user/profile/components/General.js`

</details>

## 7. Git safety verification

| Nhóm | Bằng chứng |
|---|---|
| File môi trường | `git check-ignore -v` xác nhận `Backend/.env.local`, `Backend/.env`, `FrontEnd/.env`, `mysql/.env` và các đường dẫn config local đã kiểm tra. `Backend/.env` là đường dẫn thử rule, file thực tế dùng `.env.local`. |
| Artifacts | Ignore rules bao phủ `node_modules`, `target`, static build, IDE metadata, DB data directory, logs và artifacts tạm. MySQL dùng named volume và port bind loopback. |
| File baseline | Ba env templates, `package-lock.json`, `mvnw`, `mvnw.cmd`, Maven Wrapper properties, source, docs, smoke runner đều tồn tại và không bị ignore. Repo dùng wrapper properties, chưa có wrapper JAR cục bộ. |
| Index và history | `git rev-list --all --count` trả 0. `git ls-files --stage` trước/sau có cùng bốn blob rỗng. `git ls-files -ci --exclude-standard` không trả path. Các file env local chỉ có trong working tree và bị ignore. |

## 8. Dependency audit

`npm audit --offline` và `--offline --omit=dev` trả 0 mục nhưng Arborist bỏ qua lookup advisory khi offline. Đã kiểm tra cây cài thực tế và advisory công khai trên phạm vi chọn lọc. Backend Maven dependency tree offline thiếu plugin. Surefire classpath và POM cung cấp version thực tế cho đối chiếu. Xem [version, severity, dependency path và remediation](dependency-audit.md). Dependency files giữ nguyên trong phạm vi tác vụ.

## 9. Regression test results

| ID | Test | Kết quả thực tế | Status |
|---|---|---|---|
| REG-01 | Backend compile bằng JDK 17 | `.\mvnw.cmd -B clean compile`, 78 source files, BUILD SUCCESS. | PASS |
| REG-02 | Existing Spring context test | `DemoApplicationTests.contextLoads`, 1 test, 0 lỗi. JDBC read-only, validate schema. | PASS |
| REG-03 | JWT và OTP Backend logging regression | 2 tests, 0 lỗi. JWT parser details/token fixture và OTP session/email fixture không xuất hiện trong captured output. Mockito OTP xác nhận controller vẫn gọi service. | PASS |
| REG-04 | Frontend production build | `npm.cmd run build` exit 0, sinh index, 123 cảnh báo lint. | PASS |
| REG-05 | Anonymous và valid admin login/API | JWT từ login HTTP 200 được bảo vệ trong bộ nhớ. Anonymous HTTP 403. Admin users, apartments, residents, bills đều HTTP 200. | PASS |
| REG-06 | Chrome login, Dashboard, API, logout | Chrome xác nhận token key, Dashboard render, danh sách căn hộ/cư dân 200, logout xóa key và redirect khi mở lại Dashboard. | PASS |
| REG-07 | Browser console | 28 console events trong lần chạy Chrome cuối gồm login sai/đúng, Dashboard, API và logout. Chỉ kiểm tra marker password thử/trong cấu hình và dạng JWT trong bộ nhớ. Không thấy marker. | PASS |
| REG-08 | Invalid login | HTTP 500, token key không xuất hiện. Cùng lỗi đã ghi nhận ở G01.01.11. | FAIL — có sẵn |
| REG-09 | Dashboard notification | `GET /api/notifications/check` HTTP 404 trên Chrome. Cùng lỗi đã ghi nhận ở G01.01.11. | FAIL — có sẵn |
| REG-10 | OTP/reset password end-to-end và SMTP | Không xác minh mail thật và không chạy luồng đổi mật khẩu. Branch logging Backend được kiểm tra bằng unit test mock. | NOT RUN |
| REG-11 | Kiểm tra tác động DB | MySQL healthy. Read-only session, số lượng trước/sau 50 căn hộ, 1 cư dân, 1 user, 0 hóa đơn. | PASS |
| REG-12 | Full advisory coverage | Offline npm bỏ qua advisory. Maven dependency plugin vắng cache. Các advisory được đối chiếu thủ công theo phiên bản đã xác minh. | BLOCKED |
| REG-14 | Backend runtime log marker check | 0 marker secret local/JWT trong output được xem trong bộ nhớ của phiên Backend QA. | PASS |
| REG-13 | Frontend Jest suite | G01.01.11 đã xác minh Jest discovery trả 0 tests. Regression hiện tại dùng browser và build. | N/A |

Lệnh chính gồm `rg`, `git status --short`, `git ls-files --stage`, `git rev-list --all --count`, `git check-ignore -v`, scanner Python cục bộ, `npm ls --all --offline`, `npm audit --offline`, `npm.cmd run build`, `npm.cmd start`, Maven Wrapper `clean compile`, `test`, `spring-boot:run` và `-o dependency:tree`. Đã chạy `powershell -NoProfile -File scripts/smoke-test.ps1` và Chrome DevTools Protocol qua Node với profile tạm. Wrapper QA Maven có lần lỗi cách truyền goal dạng một phần tử. Đã sửa tại helper tạm và chạy lại thành công. Bằng chứng DB từ `docker inspect` và `docker exec` với `SELECT COUNT(*)`. Chỉ lưu báo cáo đã lọc, không ghi raw logs, HAR hoặc token. Dừng tiến trình QA Frontend/Backend sau kiểm thử. Maven `spring-boot:run` kết thúc khi process QA bị dừng. MySQL vẫn healthy.

## 10. Remaining security risks

Các kiểm tra tĩnh và regression tập trung vào baseline text, auth và log runtime đã chạy. Chưa đánh giá toàn bộ binary/ảnh, mọi adapter dependency, browser route chưa chạy, quyền của user thường, hiệu lực token sau logout, mail thật hoặc môi trường production. Dữ liệu cũ trong console của các phiên sử dụng trước tác vụ này nằm ngoài kiểm thử. Khi xác nhận secret thực sự rời khỏi máy, thực hiện thu hồi/xoay vòng theo phê duyệt trong checklist.

## 11. Baseline readiness và Acceptance Criteria

- **Private development repository — READY WITH KNOWN LIMITATIONS.** Các log credential đã xác nhận được sửa, scan không xác nhận active secret trong baseline candidate, template và ignore rules kiểm chứng được. Core auth pass. Tạo commit đầu tiên vẫn cần người phụ trách chọn và kiểm tra index vì bốn mục hiện là blob rỗng.
- **Production deployment — NOT READY.** Authorization/DTO, OTP/password recovery, cấu hình cookie/CORS và advisory runtime là các rủi ro cần xử lý. Full dependency scan còn thiếu và hai lỗi smoke đã biết vẫn tái hiện.
- Báo cáo đã ghi phạm vi quét, output test thực tế, hạn chế và issue đề xuất. MySQL giữ đủ số bản ghi kiểm tra, credential và Git index/history không bị tác vụ chỉnh sửa. Secret values của cấu hình local và JWT không xuất hiện trong báo cáo.

## 12. Proposed GitHub issues và commit message

- KI-01 — Trả mã lỗi xác thực đúng và response an toàn cho invalid login.
- KI-03 — Đồng bộ endpoint thông báo Dashboard.
- KI-04 — Sửa role policy, object ownership và DTO ở endpoint cũ.
- KI-06 — Rà soát OTP và password recovery.
- KI-07 — Tách CORS, cookie, CSRF và JWT lifecycle cho production.
- KI-08 — Nâng dependency có advisory theo kế hoạch kiểm thử tương thích.

Xem [known issues](../testing/known-issues.md) để lấy tiêu chí cho từng issue.

```text
security: sanitize credential logging and document pre-baseline review
```

