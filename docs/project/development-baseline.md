# Development Baseline v0.1.0

**Task G01.01.13 — Development Baseline Preparation**  
**Ngày chuẩn bị 30/11/2026, múi giờ UTC+07:00**

## Mục tiêu và quyết định

Baseline đề xuất ghi lại source, dependency lock, cấu hình mẫu và bằng chứng QA để nhóm bốn thành viên có thể thiết lập local theo cùng hướng dẫn. Nhánh hiện tại là `main` và chưa có commit. Tên baseline là mốc đề xuất cho lần lưu đầu tiên.

**Repo phát triển riêng tư — READY WITH KNOWN LIMITATIONS.** Có thể chấp nhận ba thay đổi tài liệu của tác vụ. Trước khi tạo commit, người phụ trách cần rà và stage nội dung thật theo allowlist. Trước khi chia sẻ bản sao source, xác minh phạm vi sử dụng template môn học và các notice vendor còn thiếu trong bản chép.

**Production deployment — NOT READY.** Các lỗi nghiệp vụ, khoảng trống SCA và rủi ro auth/DTO/OTP vẫn đang mở.

## Provenance và chức năng hiện có

| Nguồn | Dữ kiện xác minh |
|---|---|
| Template môn học | README gốc ghi nhận đây là project mẫu. Phần liên hệ và lời cảm ơn gốc được giữ trong README. Chưa có commit/tag hoặc bản đối chiếu đủ để gán tính năng cụ thể cho từng tác giả. |
| Horizon UI Chakra | `FrontEnd/README.md`, package name, route/layout và assets nhận diện Horizon UI. Layout Dashboard, UI components và bảng/biểu đồ mẫu là phần kế thừa có thể nhận diện. MIT notice có trong [FrontEnd/LICENSE](../../FrontEnd/LICENSE). |
| Mazer | HTML template Backend giữ title, đường dẫn tài liệu upstream và credit Saugi. Upstream công bố MIT. Chưa xác định được phiên bản vendored và chưa tìm thấy Mazer LICENSE độc lập trong snapshot local. [Mazer template trong repo](../../Backend/src/main/resources/templates/index.html) · [Mazer upstream license](https://github.com/zuramai/mazer/blob/main/LICENSE) |
| Tích hợp BlueMoon đã có | JWT login, admin Dashboard, logout, đọc danh sách căn hộ/cư dân/hóa đơn và các luồng khác hiện diện trong source. Các tác vụ G01.01.11–G01.01.13 xác minh hoặc harden những luồng đã có. Lịch sử phát triển từng tính năng chưa xác minh được từ Git. |

## Các thay đổi chuẩn bị baseline

- Cấu hình database và signing key đọc từ môi trường. Admin bootstrap tùy chọn và mặc định tắt. Docker Compose dùng env, named volume và bind loopback. Có ba mẫu env và launcher PowerShell Backend.
- Ghim `react-scripts` 5.0.1 và `eslint-plugin-jest` 25.6.0. `package-lock.json` giữ tree cài đặt. `preinstall` hiện ghi lại lockfile khi chạy `npm ci`. Sai lệch giữa resolution khai báo và dependency cài thực tế là technical debt. Xem [kết quả kiểm tra lockfile](baseline-readiness-checklist.md).
- G01.01.11 bổ sung smoke runner, test plan, report và known issues. G01.01.12 làm sạch log auth/OTP và dữ liệu nhạy cảm, bảo vệ artifact bằng ignore rules, thêm hai Backend regression tests, lập checklist và dependency audit.
- G01.01.13 cập nhật README và thêm hai tài liệu baseline. Application source, dependencies và Git index nằm ngoài diff của tác vụ này.

## Bằng chứng năng lực và phạm vi kiểm thử

| Hạng mục | Kết quả |
|---|---|
| Cấu hình và build | Compose parse thành công, health MySQL và application user được kiểm tra. Maven Wrapper chạy với JDK 17. `npm ci` chạy trong bản sao tạm, dùng dependency cache và bật lifecycle scripts. Xem [ma trận xác minh](baseline-readiness-checklist.md). |
| Core auth và UI | Dùng lại G01.01.11/G01.01.12. Admin login nhận JWT, anonymous request bị chặn, authenticated API đáp ứng, Dashboard và logout hoạt động. |
| API nghiệp vụ cơ bản | Smoke trước đây đọc được danh sách căn hộ, cư dân và hóa đơn. Hóa đơn rỗng trong DB lúc thử nên chưa kiểm tra payload hóa đơn có bản ghi. |
| Security regression | Bằng chứng G01.01.12 gồm 3 Maven tests pass, 28 browser console events không có marker credential/JWT và kiểm thử read-only trên MySQL. |
| Setup từ đầu | Chưa tạo MySQL volume mới và chưa chạy lại toàn bộ onboarding có bootstrap. Chưa xác minh SMTP thật hoặc production deployment. |

Bằng chứng gốc nằm trong [smoke-test report](../testing/smoke-test-report.md) và [security review report](../security/security-review-report.md).

## Bugs, technical debt và security limitations

| Nhóm | Chi tiết |
|---|---|
| Known bugs | Invalid login HTTP 500. Dashboard notification check HTTP 404. [Known issues](../testing/known-issues.md) |
| Technical debt | 123 cảnh báo lint từng ghi nhận, chưa có Frontend Jest suite trong lần khảo sát trước. Review lifecycle `npm ci` vì `npm-force-resolutions` ghi lại lockfile. Chưa xác minh Maven Wrapper cold download hoặc setup MySQL từ volume trống. |
| Security limitations | Authorization/DTO ở đường dẫn cũ, OTP/password recovery, CORS/secure cookie/CSRF và JWT lifecycle cần task riêng. Runtime dependencies có advisory và full SCA còn thiếu. [Dependency audit](../security/dependency-audit.md) |
| Secret và license review | Quét cục bộ có giới hạn đối với binary và ảnh. Không phát hiện secret đang hoạt động trong các candidate đã kiểm tra. Giữ notice trong repository và kiểm tra provenance trước khi chia sẻ bản sao. |

## Acceptance criteria của baseline

- Thành viên có hướng dẫn local đối chiếu với launcher, Compose, Maven Wrapper và npm scripts thực tế.
- Lập danh mục file baseline và exclusions. Xác minh working tree và index riêng biệt.
- Kiểm tra secret và bỏ local env, runtime outputs, dữ liệu DB, IDE metadata và artifacts chưa xác minh khỏi tập stage đề xuất.
- Giữ attribution, license hiện có, bằng chứng kiểm thử cũ và các issue đã biết.
- Chạy các bước xác minh khả thi, ghi rõ phần dùng lại bằng chứng và phần chưa chạy.
- Chỉ tạo commit sau khi người phụ trách rà nội dung stage. Xem [baseline-readiness-checklist](baseline-readiness-checklist.md).

## Điều kiện sử dụng

**Private development** dùng cấu hình riêng từng máy, giới hạn dev services ở local, dùng dữ liệu thử nghiệm, giữ credentials ngoài Git và kiểm tra điều kiện phân phối template trước khi chia sẻ. Tiếp tục theo dõi lockfile lifecycle, bug và security issues.

**Production** cần xử lý authorization/DTO, OTP và lỗi đăng nhập. Cần SCA đủ coverage và cập nhật dependency theo phiên bản được hỗ trợ. Thiết lập HTTPS, cookie/CORS/CSRF, secret management, migration, backup và SMTP được xác minh. Chạy lại regression trên môi trường gần production và xác nhận chính sách phân phối source/assets trước khi phát hành.

