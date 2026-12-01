# Phân công Hoàng Anh — Apartment & Resident Management

Epic #2 | Schema V3 | Sprint 1: 30/11–04/12/2026 | Sprint 2: 05–09/12/2026

## 1. Kế hoạch

| Issue | Nội dung | Sprint | Deadline | Priority | SP | Branch |
|---|---|---|---|---|---|---|
| RES-01 (#6) | Hộ gia đình và thành viên | 1 | 02/12 | P0 | 5 | feature/6-households |
| RES-02 | Căn hộ, phòng và nhân khẩu | 1 | 03/12 | P0 | 5 | feature/res-02-apartments |
| RES-03 | Biến động, tạm trú, tạm vắng | 1 | 04/12 | P0 | 5 | feature/res-03-residence-events |
| RES-04 | Yêu cầu và phản ánh cư dân | 2 | 06/12 | P1 | 3 | feature/res-04-requests |
| RES-05 | Thống kê và kiểm thử tích hợp | 2 | 08/12 | P0 | 3 | feature/res-05-statistics |

Giữ Issue #6, tạo bốn sub-issue còn lại. Deadline và SP là đề xuất, điều chỉnh khi có blocker thực tế. Không tạo branch trùng.

## 2. RES-01 — Implement household and membership management

### Description (GitHub)

Quản lý hộ gia đình và quan hệ thành viên theo schema V3.

- [ ] Danh sách, chi tiết, tạo và cập nhật hộ; tra cứu theo căn hộ/mã hộ.
- [ ] Thêm thành viên, xác định quan hệ với chủ hộ, chuyển chủ hộ trong một transaction.
- [ ] Kết thúc tư cách thành viên/hộ, giữ lịch sử; không xóa cứng dữ liệu đã được tham chiếu.
- [ ] Khoảng thời gian [start,end), không chồng lấn hộ trên cùng căn hộ, không chồng lấn nơi ở chính của cư dân; đúng một chủ hộ trong thời gian hộ hoạt động.
- [ ] Khoảng membership nằm trong khoảng hộ; kiểm tra cả các khoảng hữu hạn, khóa dòng cha theo thứ tự nhất quán khi ghi đồng thời.
- [ ] Chặn kết thúc hộ/thành viên nếu làm mất hiệu lực tham chiếu nghiệp vụ xe, hợp đồng hoặc khoản thu; phối hợp Leader và Hiếu, không tự xóa dữ liệu liên quan.
- [ ] Backend API, UI admin, phân quyền, validation và kiểm thử đồng thời.

Deliverables: source Backend/Frontend, docs/testing/res-01.md. Dependencies: V3; dùng căn hộ và cư dân có sẵn hoặc fixture riêng, không chờ RES-02.

## 3. RES-02 — Implement apartment, room and resident management

### Description (GitHub)

- [ ] Danh sách, chi tiết, thêm/sửa căn hộ, mã căn hộ duy nhất, diện tích và trạng thái hợp lệ.
- [ ] Quản lý phòng thuộc căn hộ; mã phòng duy nhất trong căn hộ.
- [ ] Danh sách, thêm/sửa hồ sơ nhân khẩu; kiểm tra năm sinh/ngày sinh và email theo hợp đồng V3.
- [ ] Tra cứu cư dân theo căn hộ/hộ bằng membership hiệu lực, không dùng quan hệ legacy làm nguồn sự thật cho dữ liệu mới.
- [ ] Không xóa cứng hồ sơ đang có tham chiếu; xử lý thay đổi trạng thái căn hộ nhất quán với hộ đang hoạt động, không tự suy diễn RENT/OCCUPIED.
- [ ] Chỉ trả DTO cần thiết; không lộ dữ liệu nhạy cảm, phân quyền admin.
- [ ] UI, validation, kiểm thử API và trình duyệt.

Deliverables: docs/testing/res-02.md và source. Dependencies: RES-01. Phối hợp Khôi về resident ID và thông tin xác minh tài khoản; Hiếu về diện tích căn hộ.

## 4. RES-03 — Implement residence events and temporary residence management

### Description (GitHub)

- [ ] Ghi nhận biến động MOVE_IN, MOVE_OUT, RELATIONSHIP_CHANGE, BIRTH, DEATH, TEMPORARY_STAY, TEMPORARY_ABSENCE, OTHER theo enum hiện có.
- [ ] Quản lý ngày hiệu lực, khoảng tạm trú/tạm vắng, lý do, nơi đến, người ghi nhận.
- [ ] Kiểm tra membership/hộ và khoảng thời gian hợp lệ; không thay đổi nơi ở chính chỉ vì ghi nhận tạm vắng.
- [ ] Biến động làm thay đổi membership phải cập nhật lịch sử và event nguyên tử; không tạo sự kiện giả cho dữ liệu cũ.
- [ ] Tìm kiếm, lọc loại biến động, thời gian, hộ; xem lịch sử.
- [ ] Kiểm thử chuyển hộ, kết thúc membership, chủ hộ, khoảng ngày sai và quyền truy cập.

Deliverables: docs/testing/res-03.md. Dependencies: RES-01, RES-02.

## 5. RES-04 — Implement resident requests and complaints

### Description (GitHub)

- [ ] Cư dân gửi UPDATE_INFO, COMPLAINT, SUGGESTION cho chính mình; xem yêu cầu của mình.
- [ ] Admin xem danh sách, lọc trạng thái, phản hồi và duyệt/từ chối theo enum và transition thực tế trong V3.
- [ ] Xác minh resident/household/apartment liên quan, chống truy cập yêu cầu của người khác.
- [ ] Duyệt UPDATE_INFO chỉ cập nhật trường được whitelist; không cho sửa role, password, identity liên kết tài khoản hoặc trường hệ thống.
- [ ] Cập nhật hồ sơ, trạng thái, reviewer và thời điểm xử lý trong cùng transaction; chống duyệt đồng thời hai lần.
- [ ] UI admin/cư dân; kiểm thử quyền, validation, lịch sử và request gửi lại.

Deliverables: docs/testing/res-04.md. Dependencies: RES-02, Auth xác thực resident ID; phối hợp Khôi, không tự sửa security chung.

## 6. RES-05 — Implement resident statistics and integration testing

### Description (GitHub)

- [ ] Tìm kiếm theo căn hộ, hộ, cư dân; lọc trạng thái và phân trang.
- [ ] Thống kê số căn hộ, hộ đang hoạt động, cư dân theo thời điểm, biến động theo kỳ, tạm trú/tạm vắng.
- [ ] Đếm cư dân distinct, tránh đếm trùng do nhiều membership; định nghĩa rõ ngày chốt và phạm vi từng chỉ số.
- [ ] Kiểm thử liên module: xác minh cư dân khi đăng ký tài khoản, chọn hộ/thành viên đăng ký xe, diện tích và hộ khi phát hành khoản thu.
- [ ] Regression RES-01–04, phân quyền, Maven test, frontend build và browser smoke; lưu ảnh minh chứng không chứa PII thật.
- [ ] Ghi kết quả thực tế và lỗi còn tồn tại; không đánh dấu PASS nếu chưa chạy.

Deliverables: docs/testing/res-05.md. Dependencies: RES-01–04; phối hợp Khôi, Leader, Hiếu.

## 7. Ranh giới và hợp đồng tích hợp

- Sở hữu nghiệp vụ apartments, apartment_rooms, residents, households, memberships, residence_events, resident_requests; dùng Entity/Repository V3 hiện có.
- Khôi sở hữu users, JWT và quản lý tài khoản; Hoàng Anh sở hữu hồ sơ cư dân và duyệt yêu cầu cập nhật hồ sơ. Thống nhất whitelist và định danh cư dân.
- Leader sở hữu vehicles, parking_lots, parking_rentals, utility_charges. Khi thu hẹp khoảng hộ hoặc membership, phải kiểm tra tham chiếu xe/hợp đồng. Thống nhất khóa và thứ tự khóa giữa các service; không giả định FK tự bảo đảm khoảng thời gian.
- Hiếu sở hữu khoản thu, hóa đơn, payment. Cung cấp household ID, apartment ID/code, diện tích, khoảng hiệu lực; không tự phát hành phí, không sửa lịch sử hóa đơn. Chính sách căn hộ trống do nhóm thống nhất riêng.
- Không sửa migration đã áp dụng, không bật ddl-auto=update, không reset database chung. Nếu thiếu schema hoặc cần thay đổi Entity chung, báo Leader trước.
- Đọc database-contract.md, database-physical-inventory.md và source thực tế; tên API/field chọn theo convention hiện tại, không suy đoán enum ngoài schema.

## 8. Git workflow và nghiệm thu

1. Kiểm tra working tree, đồng bộ origin/main; giữ branch RES-01 hiện có. Các Issue sau tạo branch từ main mới nhất khi Issue trước đã merge nếu có phụ thuộc.
2. Chuyển Issue đang làm sang In Progress. Mỗi Issue một PR, không push main hoặc tự merge.
3. Backend + Frontend + test + báo cáo tương ứng. Test trên MySQL 8.4 riêng, fixture tổng hợp; không chạy test phá hủy dữ liệu chính.
4. Kiểm tra git status, staged diff, không commit secrets, backup, target, node_modules. Chạy test Maven và npm run build; ghi rõ môi trường, số test và hạn chế thực tế.
5. PR base main, reviewer Leader; thêm Closes #<số issue thật>. In Review → Testing → Done sau khi review, nghiệm thu và merge.
6. Mỗi ngày comment Issue: đã làm, đang làm, blocker, bằng chứng.

## 9. Prompt AI Coding Agent (dùng cho từng Issue)

Thực hiện duy nhất nhiệm vụ RES-XX tương ứng trong docs/assignments/hoang-anh-resident.md. Đọc acceptance criteria, database contract V3, migration và source hiện tại trước khi code. Tái sử dụng Entity, Repository, Security và UI hiện có. Triển khai Backend DTO/validation, Service transaction, Repository query, Controller, Frontend và test. Đảm bảo phân quyền server-side, không lộ dữ liệu cá nhân, kiểm tra khoảng hiệu lực hữu hạn và concurrency ở nghiệp vụ liên quan. Không sửa migration/schema, không can thiệp module của người khác nếu chưa được Leader duyệt. Nếu gặp blocker tích hợp, báo chính xác và đề xuất hợp đồng thay vì tự thay đổi. Kiểm thử trên MySQL 8.4 riêng, chạy regression, Maven test, frontend build và browser smoke phù hợp phạm vi; ghi kết quả thực tế trong docs/testing/res-XX.md, kèm bước tái hiện và hạn chế. Không commit, push, merge, reset database chính hoặc ghi secrets vào log.

Thay RES-XX bằng mã đang thực hiện. Không yêu cầu agent làm cả năm Issue một lượt.
