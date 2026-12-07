# Báo cáo kiểm thử RES-01 — Household & Membership Management

## 1. Môi trường kiểm thử
- **Branch**: `feature/6-households`
- **Backend**: Java 21, Spring Boot 3.4.3, Maven Wrapper (`mvnw.cmd`)
- **Frontend**: Node.js / React (`react-scripts build`)
| **Database** | MySQL 8.4.13 (đang chạy trên máy local, cấu hình từ `Backend/.env.local`) |

## 2. Kết quả kiểm thử thực tế
| Hạng mục | Lệnh chạy | Kết quả | Ghi chú |
|---|---|---|---|
| Frontend Build | `cd FrontEnd; npm run build` | **PASS** | Build thành công (`build/static/js/main.91e2fc5b.js`), có các cảnh báo ESLint không chặn build. |
| Backend Integration Test (`HouseholdHttpTests`) | Load `Backend/.env.local` + `.\mvnw.cmd test -Dtest=HouseholdHttpTests` | **PASS (5/5)** | `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0` (25.265 s). |

## 3. Hướng dẫn chạy lại test
1. Đảm bảo MySQL 8.4 đang chạy.
2. Load biến môi trường từ `Backend/.env.local` và chạy:
   ```powershell
   cd Backend
   Get-Content .env.local | ForEach-Object { if ($_ -match '^([^#=]+)=(.*)$') { [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process') } }
   .\mvnw.cmd test -Dtest=HouseholdHttpTests
   ```
