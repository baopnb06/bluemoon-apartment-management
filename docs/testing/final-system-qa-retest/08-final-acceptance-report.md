# Báo cáo nghiệm thu sau khắc phục — BlueMoon

## 1. Phạm vi và môi trường

Kiểm thử trên nhánh fix/final-qa, từ commit 28ce37f4fc3e7b75fda9d32fb42d8be6fa26adf9, ngày 14/12/2026. Môi trường sử dụng MySQL 8.4.13 trên hai tiến trình độc lập, JDK 17, Maven 3.9.13, Node 22.17.0, pnpm 10.34.10 và Chrome 158. Backend nghiệp vụ ở cổng loopback 19190, hai bản frontend phục vụ tại 3310 và 3311. Các tệp Flyway V1–V4 được giữ nguyên.

## 2. Kết quả trước và sau

Đợt gốc ghi nhận 394 ca đạt, 3 ca lỗi, 3 ca bị chặn, 49 ca chưa chạy và 1 ca không áp dụng. 288 PASS / 0 FAIL trong bộ tự động cuối. 129 PASS / 0 FAIL ở các kiểm tra hiện hành ngoài bộ tự động. Trong 52 ca còn mở từ đợt gốc, 17 ca đạt, 0 ca không đạt, 6 ca bị chặn và 29 ca chưa hoàn tất. Hai đợt được thống kê độc lập. [Bảng kết quả](02-regression-results.md)

## 3. Khắc phục lỗi đã xác nhận

- **BUG-INV-002** — Trang hoá đơn đang mở cập nhật theo chu kỳ khi đang hiển thị. Luồng phát hành đơn lẻ được kiểm tra bằng hai phiên độc lập. Kết quả chạy lại **PASS**.
- **BUG-APT-001** — Tầng hợp lệ là số nguyên từ 1 đến 30. Ràng buộc áp dụng ở giao diện và API, kể cả tạo lô. Kết quả chạy lại **PASS**.
- **BUG-UI-002** — Nút hiện và ẩn mật khẩu dùng nhãn trợ năng tiếng Việt trên thành phần dùng chung. Kết quả chạy lại **PASS**.

[Biên bản xử lý lỗi](01-defect-resolution.md)

## 4. Nghiệp vụ, giao diện và phân quyền

Hồ sơ kiểm thử đi qua dữ liệu tổng hợp, cư trú, phương tiện, tiện ích, tạo khoản thu và hoá đơn, thanh toán tiền mặt và QR mô phỏng, đóng góp và báo cáo. Các bước thực hiện qua API và trình duyệt được tách riêng. Các ca thao tác lô, quyền truy cập chéo hộ, trạng thái đã thanh toán và chi tiết hoá đơn được lưu bằng chứng. Độ tương đương giữa hai frontend còn một phần. Chuỗi nghiệm thu đủ 30 bước trong một phiên xuyên suốt chưa hoàn tất. [Độ phủ](03-remaining-test-results.md) · [Tương đương frontend](06-frontend-feature-parity.md)

## 5. Tài chính

Hoá đơn mẫu bảy khoản là **3.470.000 đ**. Dữ liệu cuối ghi nhận phải thu bắt buộc **32.314.300 đ**, công nợ **28.794.300 đ**, thực thu có chứng từ **3.622.000 đ**, trong đó đóng góp **102.000 đ**. Kết quả truy vấn độc lập, API và Dashboard được ghi tại [báo cáo đối soát](05-financial-reconciliation.md).

## 6. Bảo mật và kết luận bàn giao

**NO-GO.** Chưa ghi nhận lỗi ứng dụng mới được xác nhận. Kết quả quét phụ thuộc có các cảnh báo cần đánh giá khả năng ảnh hưởng theo cấu hình triển khai. Tiếp tục nghiệm thu các thao tác thực tế còn mở và hoàn tất rà soát phụ thuộc trước quyết định bàn giao cuối. Xác minh Gmail thật, quét QR trên thiết bị thật và đối soát ngân hàng cần điều kiện kiểm thử được phê duyệt. Các tài liệu của đợt gốc được giữ nguyên, mọi thao tác ghi dữ liệu diễn ra trên schema QA. [Tiêu chí và hướng dẫn xác minh](07-release-readiness.md) · [Kết quả quét](evidence/security/dependency-review.md)
