# G01.01.13 — Baseline readiness checklist

Ngày kiểm tra 30/11/2026. Xem [Development Baseline v0.1.0](development-baseline.md) để biết quyết định và điều kiện sử dụng.

## Review công việc trước

- [x] Đối chiếu smoke plan, report, security checklist, security review, dependency audit và known issues với file thực tế. Cả sáu tài liệu và `scripts/smoke-test.ps1` hiện diện.
- [x] Kiểm tra các callsite chính. Frontend vẫn gắn Bearer, xử lý response và điều hướng như luồng hiện tại. Backend tiếp tục filter chain và gửi OTP qua service trong regression. Hạn chế dữ liệu log là thay đổi quan sát được. Không có commit gốc để dựng diff toàn bộ source độc lập.
- [x] Hai security regression tests kiểm tra đầu ra thật của logging với fixture giả. Một test giữ filter chain hoạt động khi JWT bị từ chối. Test OTP xác nhận lời gọi mock service và không phát email.
- [x] Giữ Frontend LICENSE, attribution Mazer, notice vendor và phần ghi công của template môn học.
- [ ] Kiểm tra phiên bản/notice của Mazer vendored và quyền chia sẻ template môn học trước khi phân phối source.

## Git index

`git rev-parse --show-toplevel` xác nhận đúng repo. `main` chưa có commit hoặc remote được cấu hình. `git diff --cached --raw` thể hiện staged addition với blob `e69de29…`, `git cat-file -s` trả 0 và `git ls-files --debug` trả `flags: 0`. `git diff --raw` có working-tree modification cho cùng bốn path. Đây là mục stage thông thường mang nội dung rỗng. Dữ liệu hiện có không cho biết thao tác đã tạo chúng.

| File | Trạng thái index và working tree | Byte working tree | Xử lý trước commit |
|---|---|---:|---|
| `Backend/.env.example` | `AM`, blob 0 byte, file có nội dung | 577 | Stage template đã rà, các trường secret để trống. |
| `Backend/start-local.ps1` | `AM`, blob 0 byte, script có nội dung | 1466 | Stage launcher PowerShell hiện tại. |
| `FrontEnd/.env.example` | `AM`, blob 0 byte, file có nội dung | 70 | Stage template chỉ chứa cấu hình public. |
| `mysql/.env.example` | `AM`, blob 0 byte, file có nội dung | 177 | Stage template đã rà, các trường password để trống. |

Bốn blob rỗng không phù hợp với nội dung baseline dự kiến. Không tìm thấy index entry trùng ignore rule với `git ls-files -ci --exclude-standard`. Không cần xóa file hoặc unstage các mục này trước khi stage nội dung đúng.

## Inventory cho baseline

| Quyết định | Thành phần |
|---|---|
| Include — source và tests | `Backend/src/`, `FrontEnd/src/`, `FrontEnd/public/`. Giữ Java tests, Java/React source và static/vendor assets được phân phối cùng template, gồm các notice. |
| Include — cấu hình | `.gitignore`, nested `.gitignore`/`.gitattributes`, `Backend/Dockerfile`, `mysql/docker-compose.yml` và đúng ba `.env.example`. |
| Include — dependencies và build tooling | `Backend/pom.xml`, `Backend/mvnw`, `Backend/mvnw.cmd`, `Backend/.mvn/wrapper/maven-wrapper.properties`, `FrontEnd/package.json`, `FrontEnd/package-lock.json`, `FrontEnd/jsconfig.json` và `FrontEnd/prettier.config.js`. Maven Wrapper là `only-script`, không cần wrapper JAR. |
| Include — script và tài liệu | `Backend/start-local.ps1`, `scripts/smoke-test.ps1`, `README.md`, `docs/`, `FrontEnd/README.md`, `FrontEnd/CHANGELOG.md` và `FrontEnd/LICENSE`. |
| Exclude — secrets và dữ liệu | `Backend/.env.local`, `Backend/.env`, `FrontEnd/.env`, `mysql/.env`, local secret overrides, key stores, database volume/dumps và `mysql/data/`. |
| Exclude — artifacts | `FrontEnd/node_modules/`, `FrontEnd/build/`, `Backend/target/`, coverage, `.idea/`, logs, HAR, temp/test outputs và bản backup template. |
| Exclude khỏi lần stage đề xuất | `Backend/image/anh1.png`, `anh2.png`, `anh3.png` là ảnh có sẵn. Chưa xác minh nội dung và không thấy tham chiếu trong README, docs hoặc source đã kiểm tra. Giữ file trên đĩa cho tới khi có quyết định riêng. |

## Security gate

- [x] `git check-ignore -v` xác minh các env local và đường dẫn artifacts. Các file an toàn đã kiểm tra gồm lockfile, Wrapper, scripts, ba templates và docs.
- [x] Scan local trên 6.679 path có thể vào Git, gồm 6.496 file text và 183 binary. Kiểm tra riêng bốn index blobs và 171 text member trong hai ZIP. Không phát hiện local secret match, literal JWT/provider token hoặc private key marker. Ba kết quả named literal là glyph LESS, metadata lockfile vendor và Bearer ghép biến trong test script. Allowlist staging đề xuất loại ba ảnh chưa xác minh, còn 6.676 path tại thời điểm review.
- [x] Không phát hiện bằng chứng secret hoạt động đã bị đưa vào Git. Hai báo cáo trước ghi nhận logging có thể từng lộ credential khi chạy app. Chưa xác nhận credential nào đã được chia sẻ hoặc lưu ra ngoài máy. Nếu nhóm từng xuất console, HAR hoặc log chứa credential, xác minh phạm vi và xin phê duyệt rotate/revoke các giá trị bị ảnh hưởng trước khi chia sẻ. Không cần rotate dựa riêng trên scan này.
- [ ] Đối chiếu stage thực tế sau khi người có quyền chạy lệnh. Scan hiện tập trung text và marker, chưa xác minh trực quan 183 binary. Ảnh chưa tham chiếu đã được loại khỏi allowlist stage.

## Reproducibility verification

| Hạng mục | Bằng chứng | Trạng thái |
|---|---|---|
| Compose config | `docker compose config --quiet` exit 0, không in cấu hình đã resolve. | PASS |
| MySQL runtime | Docker Desktop ban đầu chưa sẵn sàng. Sau khi mở Docker Desktop, xác minh container chạy healthy, bind 127.0.0.1:3307 và chỉ đọc `SELECT 1` bằng application user. | PASS |
| Maven Wrapper và Backend compile | Wrapper 3.3.2, mode only-script, Maven 3.9.9, JDK 17.0.18. `.\mvnw.cmd -B compile` BUILD SUCCESS, classes đã up to date. | PASS |
| Lockfile consistency | `npm ci --dry-run --ignore-scripts --offline` ở bản sao manifests exit 0, hash giữ nguyên và không tạo dependencies. | PASS |
| Cài sạch Frontend với lifecycle | `npm ci --offline` trong thư mục tạm riêng exit 0, cài 1.512 package. Diff JSON ghi nhận `preinstall` chỉ thay đổi entry `react-error-overlay` từ 6.1.0 sang 6.0.9 trong lockfile bản tạm, trong khi package đã cài vẫn là 6.1.0. Lockfile workspace giữ nguyên. | PASS cài đặt, có giới hạn tái lập lockfile |
| Frontend production build sau cài sạch | Build từ bản sao Frontend và cây dependencies vừa cài. `npm.cmd run build` exit 0, sinh `build/index.html`, ghi 123 cảnh báo lint. | PASS |
| Backend clean compile, suite Maven, API và browser | Đối chiếu bằng chứng G01.01.12, 3 tests pass và có các lỗi đã biết HTTP 500/404. `target/surefire-reports` chứa kết quả 1 test context và 2 tests logging. | NOT RUN lại trong G01.01.13 |
| End-to-end onboarding từ volume trống, SMTP, production và full SCA | Dùng volume hiện có và npm cache. Chưa biết khả năng chạy từ registry/cache trống trên máy thành viên khác. | NOT RUN / NOT VERIFIED |

## Lệnh staging và commit đề xuất cho người phụ trách

Chạy từ thư mục gốc sau khi rà file và các điều kiện chia sẻ. Các lệnh sau chỉ là đề xuất cho người thực hiện commit.

```powershell
git add -- .gitignore README.md Backend/.gitattributes Backend/.gitignore Backend/.env.example Backend/.mvn/wrapper/maven-wrapper.properties Backend/Dockerfile Backend/mvnw Backend/mvnw.cmd Backend/pom.xml Backend/src Backend/start-local.ps1 FrontEnd/.gitattributes FrontEnd/.gitignore FrontEnd/.env.example FrontEnd/CHANGELOG.md FrontEnd/LICENSE FrontEnd/README.md FrontEnd/jsconfig.json FrontEnd/package.json FrontEnd/package-lock.json FrontEnd/prettier.config.js FrontEnd/public FrontEnd/src mysql/.env.example mysql/docker-compose.yml docs scripts
git status --short
git diff --cached --stat
git diff --cached --numstat -- Backend/.env.example Backend/start-local.ps1 FrontEnd/.env.example mysql/.env.example
git ls-files -ci --exclude-standard
```

Xác nhận bốn mục có thay đổi dương thay vì 0 dòng, không có file local bị stage, và đã scan index mới. Sau khi người phụ trách chấp nhận nội dung:

```powershell
git commit -m "chore: establish BlueMoon development baseline v0.1.0"
```

## Phạm vi thay đổi G01.01.13

Sửa `README.md`, tạo `docs/project/development-baseline.md` và `docs/project/baseline-readiness-checklist.md`. Giữ các báo cáo cũ cùng repo. Các công cụ QA chạy với bản sao tạm và truy vấn DB chỉ đọc.

