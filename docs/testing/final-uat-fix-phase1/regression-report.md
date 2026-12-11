# Báo cáo hồi quy · Phase 1

## Kiểm thử tập trung V4

MySQL 8.4.13 riêng chạy 61 ca Maven khác nhau trong các nhóm tài chính, căn hộ/hộ, tiện ích, phí xe, thống kê và vùng ảnh hưởng của hồ sơ kỹ thuật. Tất cả đạt. Nhóm khoản thu riêng kiểm lại sau cập nhật tổng đợt thu và vẫn đạt. Hai ca Jest lọc khoản thu và chọn người nộp đạt. Production build thành công với cảnh báo ESLint. Không thay đổi baseline ACCEPTED 24/34.

Nâng cấp và khởi động lại trên bản QA có dữ liệu V3 đạt. SQL đối soát hóa đơn hủy, hóa đơn đã thanh toán và ledger. API đọc lại snapshot hủy theo tháng, xác nhận khoản cũ sẵn sàng lập lại, và thử vòng đời loại phí tự tạo, phát hành, hủy, ngừng sử dụng rồi gửi lại cùng khóa. Chờ FINAL QA sau tích hợp.

## Môi trường và kết quả

| Kiểm thử | Kết quả | Bằng chứng |
| --- | --- | --- |
| MySQL | 8.4.13 riêng, loopback cổng 33479. Schema `bm_phase1_tests` và `bm_phase1_qa`. | Flyway V1–V3 lần lượt có checksum `33931021`, `2054242632`, `-459997647`, cả ba thành công. |
| Backend | `mvn -o -B verify` đạt **170/170**, 0 fail, 0 error, 0 skip. | Bao gồm quyền và JWT, OTP stub, VietQR, khoản thu, cư trú, thống kê, MySQL constraint và đồng thời. Lượt QA cuối dùng kết nối JDBC loopback với TLS tắt sau khi môi trường QA từng lỗi bắt tay TLS. |
| Frontend | Production build thành công, còn cảnh báo ESLint của dự án. | Jest `UserModal.test.js` **1/1**, kiểm chuyển sửa/tạo, dữ liệu thiếu, mở lại và chặn gửi không hợp lệ. |
| API QA | **11/11 kịch bản hoặc nhóm** | Bảng bên dưới. |
| Chrome | **9/9 nhóm sau kiểm thử lại**, dùng bản production qua proxy loopback cùng origin. | Các kiểm tra và ảnh ở bảng bên dưới. |

## API thực tế

| Ca | Đầu vào | Mong đợi | Thực tế |
| --- | --- | --- | --- |
| Căn và nhân khẩu sai | @@@, 2.5 phòng, tầng 2.5, tên lẫn số, SĐT 111, năm 2001.5 | 400 | PASS |
| Giới hạn phòng | 4 phòng diện tích 21, 20, 30,5, 15; thêm phòng thứ 5; giảm căn xuống 80 m² hoặc 3 phòng | 409 cho các thao tác vượt ngưỡng, tổng 86,5 m², còn 13,5 m² | PASS. Bỏ diện tích một phòng trả số phòng thiếu diện tích bằng 1 và tổng diện tích đã biết 65,5 m². |
| Xóa lô | Căn có phòng và căn trống, sau đó gửi xóa căn trống | Lần đầu 409 và cả hai còn tồn tại; lần hai xóa được, bộ lọc về trang đầu | PASS |
| Hồ sơ, hộ và tài khoản | Tên đa khoảng trắng, SĐT +84, email có khoảng trắng, SĐT hộ trống, tạo tài khoản trùng hồ sơ | Tên và SĐT chuẩn, email trim và đối chiếu không phân biệt hoa thường, SĐT hộ null, liên kết trùng 409 | PASS |
| Khoản thu/hóa đơn hiện hành | Tạo 500.000, retry, lập hóa đơn, hủy hai lần; tạo khoản riêng 150.000 cùng loại/kỳ/hộ | Một khoản theo khóa đầu; một thông báo hủy; tiền phải thu còn 500.000, không payment; lỗi schema hiện tại tái hiện có kiểm soát | PASS cho hồi quy phần đã thực hiện. UAT-034 vẫn chặn ở 409 khoản thứ hai. |
| Bootstrap | Gửi trực tiếp resident ID bootstrap làm chủ hộ | 400 | PASS |
| Mã hộ sai | `@@@` | 400 | PASS |
| Mã hộ trùng | Gửi lại mã đã có trên căn khác | 409 | PASS |
| Tên đăng nhập sai | Tên có khoảng trắng, hồ sơ chưa gắn tài khoản | 400 | PASS |
| Mật khẩu tài khoản yếu | Chuỗi ngắn không đủ chính sách | 400 | PASS |
| Email đăng ký sai | Email không đúng định dạng | 400 trước bước gửi OTP | PASS |

## Chrome và đối soát

| Ca | Thực tế |
| --- | --- |
| Dashboard laptop | API đều 200. Ở lượt cuối có 7 căn, 2 hộ, 2 cư dân, 1.150.000 đ phải thu, 650.000 đ công nợ toàn QA và 500.000 đ thực thu. SQL khớp các giá trị. Khoản 150.000 đ sắp đến hạn thuộc hộ QA khác. [Tổng quan](screenshots/dashboard-1366-final.png), [Sắp đến hạn](screenshots/dashboard-upcoming.png) |
| Validation căn và xóa nguyên lô | Không gửi tạo với số phòng 2.5. Khi chọn căn có phòng, API trả 409 và modal báo tên/lý do. Hủy rồi đặt lại xóa tìm kiếm và lựa chọn. [Validation](screenshots/apartment-validation.png), [Xóa lô](screenshots/batch-delete-protected.png) |
| Form tài khoản | Mở, đóng, mở lại, ô username rỗng và tìm cư dân theo SĐT. Không có lỗi runtime. [Ảnh](screenshots/account-selector.png) |
| Tạo nhân khẩu tại form hộ | Gọi API tạo hồ sơ, chọn hồ sơ vừa tạo, giữ mã hộ đang nhập. Hủy hộ giữ hồ sơ và không tạo hộ. Mở lại form tìm được hồ sơ vừa tạo. [Ảnh](screenshots/household-inline-resident.png) |
| Chọn chủ hộ và lịch sử | Hai hồ sơ cùng tên có email khác nhau. Lưu đúng resident ID. Một thành viên hiện hành, hai bản ghi lịch sử, lọc bản ghi đã kết thúc. [Ảnh](screenshots/household-history.png) |
| Đổi cư dân trong biến động | Chọn cư dân có hộ rồi chọn cư dân chưa có hộ. Xóa lựa chọn membership cũ; request bị hủy khi thay lựa chọn là hành vi mong đợi. [Ảnh](screenshots/event-resident-selection.png) |
| Thanh toán QA trên tablet | Tìm hóa đơn bằng mã giao dịch, API trả người thanh toán hợp lệ. Nhấp nút ghi nhận hai lần chỉ có một POST 200. Ledger tăng 500.000 đ và công nợ giảm 500.000 đ. [Ảnh](screenshots/payment-selectors-tablet.png) |
| Cư dân trên mobile | Một khoản chưa nộp, 0 đ hóa đơn chờ, có lời giải thích, đã thấy trạng thái hóa đơn hủy và lịch sử giao dịch trong fixture. [Ảnh](screenshots/resident-debt-mobile.png) |
| Mã hóa đơn và chế độ in | Tìm theo mã đầy đủ trả đúng một dòng, nút sao chép ghi đúng mã vào Clipboard. Chrome ở chế độ in hiển thị toàn bộ mã, trạng thái và các dòng khoản thu bằng tiếng Việt. [Ảnh](screenshots/invoice-print.png) |

SQL QA xác nhận hóa đơn hủy có tổng 500.000 đ, khoản vẫn `UNPAID`, payment bằng 0 và đúng một thông báo hủy. Hóa đơn QA khác có tổng 500.000 đ, trạng thái `PAID`, một dòng payment `PAID`, và báo cáo sau ghi nhận còn 500.000 đ công nợ cùng 500.000 đ đã thu. Hai hóa đơn thuộc cùng hộ, nhưng khoản thứ hai dùng loại phí cố định do lỗi UAT-034 vẫn chặn hai khoản cùng loại. Việc ghi nhận tiền mặt là thao tác mô phỏng sổ thu trên QA.

Lượt đầu từng báo lỗi kết nối từ Chrome và một lần chạy Maven bị lỗi bắt tay TLS trên máy QA. Đã chuyển Chrome sang proxy loopback cùng origin và xác minh lại riêng phiên cư dân, còn Maven chạy lại đủ 170 ca. Kết quả hiện hành ở bảng trên. Tiêu chí chưa đạt gồm gộp 650.000 đ với hai khoản cùng loại, phát hành lại hóa đơn đã hủy, hủy khoản 150.000 đ, và trọn bộ hồi quy sau thay đổi schema. Gmail OTP thật, ứng dụng ngân hàng quét VietQR và chuyển tiền thật chưa kiểm thử.
