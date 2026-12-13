# BlueMoon · Demo thanh toán QR qua Wi-Fi

QR mô phỏng mở màn hình xem hóa đơn. Cư dân đăng nhập vào đúng hộ và chủ động chọn **Xác nhận chuyển tiền**. Cảnh báo luôn hiển thị **Thanh toán mô phỏng — Không phát sinh giao dịch ngân hàng thật**. VietQR và xác nhận sao kê tiếp tục chạy trong cấu hình thanh toán thật hiện có.

## Cấu hình Windows

1. Kết nối điện thoại và máy Windows vào cùng Wi-Fi. Chạy `ipconfig` và lấy địa chỉ IPv4 của kết nối Wi-Fi đang dùng, ví dụ `192.168.1.42`.
2. Trong `Backend/.env.local`, giữ cấu hình MySQL và JWT hiện tại của môi trường kiểm thử. Thêm hoặc cập nhật các biến dưới đây. IP chỉ là ví dụ.
3. Trong `FrontEnd/.env.local`, khai báo API bằng cùng IP. Hai máy phải mở Frontend bằng đúng origin đã khai báo.

```dotenv
# Backend/.env.local
SPRING_PROFILES_ACTIVE=qr-demo
PAYMENT_DEMO_ENABLED=true
PAYMENT_DEMO_TEST_DATABASE=true
PAYMENT_QR_ENABLED=false
PAYMENT_DEMO_FRONTEND_ORIGIN=http://192.168.1.42:3000
SERVER_ADDRESS=0.0.0.0
SERVER_PORT=9090
```

`PAYMENT_DEMO_TEST_DATABASE=true` xác nhận `bluemoon_db` hiện tại chỉ chứa dữ liệu kiểm thử. Chỉ dùng MySQL cục bộ. Giữ trống cấu hình nhận tiền ngân hàng và webhook thật trong môi trường này. Backend chặn profile production, cấu hình VietQR thật và database đã có khoản chuyển khoản/QR hoặc mã giao dịch ngân hàng chưa được đánh dấu demo. Nếu cần giữ nguyên cả fixture chuyển khoản, dùng database demo riêng `bluemoon_qr_demo` với tài khoản `bluemoon_qr_demo_app` thay cho việc chỉnh/xóa lịch sử trong database hiện tại.

```dotenv
# FrontEnd/.env.local
HOST=0.0.0.0
PORT=3000
REACT_APP_API_BASE_URL=http://192.168.1.42:9090
```

Mở hai cửa sổ PowerShell từ thư mục gốc dự án.

```powershell
# Cửa sổ Backend
.\Backend\start-local.ps1

# Cửa sổ Frontend
cd FrontEnd
npm start
```

Nếu điện thoại không truy cập được, thử mở `http://192.168.1.42:3000` trực tiếp. Kiểm tra IP mới, mạng Wi-Fi có cô lập thiết bị hay không và cho phép TCP **3000 và 9090** trên Windows Firewall cho profile **Private** và dải mạng nội bộ. MySQL vẫn dùng loopback. Backend demo chỉ chấp nhận CORS từ origin Frontend đã khai báo.

## Trình diễn

1. Trên máy tính, dùng USER demo mở **Thanh toán & hóa đơn**. Hóa đơn phải ở trạng thái **Đã phát hành**. Nếu chưa có, Admin tạo khoản thu, lập hóa đơn rồi phát hành.
2. Chọn **Thanh toán QR**. Giữ modal mở trên máy tính và dùng camera điện thoại quét QR. Có thể mở đường dẫn ngay trên máy tính.
3. Trên điện thoại, đăng nhập bằng tài khoản cư dân của hộ nếu được yêu cầu. Kiểm tra mã hóa đơn, căn hộ, kỳ, nội dung và tổng tiền. Chọn **Xác nhận chuyển tiền** để xem biên nhận mô phỏng.
4. Máy tính tự tải lại hóa đơn, công nợ và lịch sử khi thấy giao dịch, thường sau tối đa một nhịp polling 2 giây cộng thời gian mạng. Mở tab **Thông báo** để xem xác nhận.

Token ngẫu nhiên có hiệu lực 10 phút, gắn với một hóa đơn và lưu trong tiến trình Backend local. Khởi động lại Backend cần tạo QR mới. Backend chỉ ghi sổ khi có POST xác nhận từ cư dân đúng hộ và lấy số tiền từ database. Khóa ledger theo hóa đơn giữ một giao dịch khi xác nhận lặp. Các khoản mô phỏng có `provider_code=BLUEMOON_DEMO`.
