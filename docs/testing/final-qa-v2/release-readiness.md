# Quyết định phát hành · BlueMoon V2.0

**NO-GO cho phát hành v2.0.0 ở thời điểm báo cáo.** Cần hoàn tất các mục nghiệm thu còn mở trong [sổ UAT](uat-final-results.md), chốt ánh xạ FR và xác minh tích hợp thật trên cấu hình do quản lý kiểm soát.

| Cổng nghiệm thu | Điều kiện |
| --- | --- |
| Toàn vẹn tài chính và migration | Cài mới V1–V4, nâng V3 có dữ liệu, bảo toàn lịch sử và đối soát số liệu. Kết quả chi tiết nằm trong báo cáo QA. |
| Quyền và công nợ | Xác thực hai role, kiểm tra quyền theo hộ, hủy, lập lại, chống ghi trùng và đối soát thủ công theo mã BMHD. |
| Nghiệm thu thủ công | Kiểm tra hộp thư Gmail, quét QR bằng ứng dụng ngân hàng, đối chiếu cấu hình người nhận và xác nhận phạm vi giao dịch thật nếu có. |
| Dữ liệu lịch sử | Ban quản lý xác nhận cách xử lý tư cách thành viên của hồ sơ kỹ thuật và đợt phí ô tô cũ trước mọi điều chỉnh trực tiếp. |
| Triển khai | Sao lưu và đối soát nguồn trước khi áp dụng V4 trên môi trường phát hành. Lượt này chỉ áp dụng V4 lên QA. |

[Các mục còn mở](remaining-issues.md) · [Kết quả kiểm thử](final-qa-report.md)

