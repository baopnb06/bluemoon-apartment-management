# BlueMoon · Demo thanh toán QR qua Wi-Fi

QR mô phỏng hỗ trợ thanh toán hóa đơn và đóng góp tự nguyện. Cư dân đăng nhập vào đúng hộ và chủ động xác nhận. Giao diện hiển thị **Thanh toán mô phỏng — Không phát sinh giao dịch ngân hàng thật**.

## Cấu hình Windows

1. Kết nối điện thoại và máy Windows vào cùng Wi-Fi. Chạy `ipconfig` để lấy địa chỉ IPv4 của kết nối Wi-Fi hiện tại. Nếu chỉ thử trên cùng máy tính, dùng `localhost` và giữ Backend trên loopback.
2. Trong `Backend/.env.local`, dùng MySQL kiểm thử và JWT riêng theo [README](../../README.md#cài-đặt-và-khởi-chạy). Điền địa chỉ lấy ở bước 1 vào chỗ `IP_LAN_CUA_MAY_CHU` bên dưới.
3. Trong `FrontEnd/.env.local`, khai báo API bằng cùng IP. Hai máy phải mở Frontend bằng đúng origin đã khai báo.

```dotenv
# Backend/.env.local
SPRING_PROFILES_ACTIVE=qr-demo
PAYMENT_DEMO_ENABLED=true
PAYMENT_QR_ENABLED=false
PAYMENT_DEMO_FRONTEND_ORIGIN=http://IP_LAN_CUA_MAY_CHU:3000
SERVER_ADDRESS=0.0.0.0
SERVER_PORT=9090
```

Dùng schema MySQL cục bộ `bluemoon_qr_demo` với tài khoản `bluemoon_qr_demo_app`. Nếu dùng `bluemoon_db` cục bộ chỉ chứa dữ liệu thử nghiệm, đặt thêm `PAYMENT_DEMO_TEST_DATABASE=true`. Giữ trống BIN, số tài khoản ngân hàng và `SEPAY_WEBHOOK_SECRET`. Backend chặn profile production, cấu hình thanh toán thật và dữ liệu chuyển khoản hoặc QR chưa được đánh dấu Demo.

```dotenv
# FrontEnd/.env.local
HOST=0.0.0.0
PORT=3000
REACT_APP_API_BASE_URL=http://IP_LAN_CUA_MAY_CHU:9090
```

Mở hai cửa sổ PowerShell từ thư mục gốc dự án.

```powershell
# Cửa sổ Backend
.\Backend\start-local.ps1

# Cửa sổ Frontend
cd FrontEnd
npm.cmd start
```

Nếu điện thoại không truy cập được, thử mở URL Frontend trực tiếp bằng địa chỉ đã điền. Kiểm tra địa chỉ, chế độ cô lập thiết bị Wi-Fi và quyền truy cập TCP **3000 và 9090** từ mạng nội bộ. MySQL dùng loopback. Backend Demo chỉ chấp nhận CORS từ origin Frontend đã khai báo.

## Trình diễn

1. Trên máy tính, dùng USER demo mở **Thanh toán & hóa đơn**. Hóa đơn phải ở trạng thái **Đã phát hành**. Nếu chưa có, Admin tạo khoản thu, lập hóa đơn rồi phát hành.
2. Chọn **Thanh toán QR**. Giữ modal mở trên máy tính và dùng camera điện thoại quét QR. Có thể mở đường dẫn ngay trên máy tính.
3. Trên điện thoại, đăng nhập bằng tài khoản cư dân của hộ nếu được yêu cầu. Kiểm tra mã hóa đơn, căn hộ, kỳ, nội dung và tổng tiền. Chọn **Xác nhận chuyển tiền** để xem biên nhận mô phỏng.
4. Máy tính tự tải lại hóa đơn, công nợ và lịch sử khi thấy giao dịch, thường sau tối đa một nhịp polling 2 giây cộng thời gian mạng. Mở tab **Thông báo** để xem xác nhận.

Với đóng góp tự nguyện, mở mục đóng góp ở cổng cư dân, chọn đợt đang mở, nhập số VND nguyên dương và tạo QR Demo. Sau khi xác nhận, khoản đóng góp xuất hiện trong lịch sử và thực thu của đợt.

Yêu cầu QR có hiệu lực 10 phút và được lưu trong tiến trình Backend local. Khởi động lại Backend cần tạo QR mới. Backend ghi sổ khi cư dân của đúng hộ xác nhận. Khóa giao dịch bảo vệ cả hai luồng khi xác nhận lặp. Giao dịch mô phỏng có `provider_code=BLUEMOON_DEMO`.
