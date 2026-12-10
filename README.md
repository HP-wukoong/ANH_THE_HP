# Ảnh Thẻ HP

App Android làm ảnh thẻ: chụp hoặc chọn ảnh, tự tách nền, căn theo chuẩn cỡ ảnh, thay áo, làm đẹp, xếp lên giấy và in. Chạy **offline**, không quảng cáo.

## Tải về
Vào mục **[Releases](../../releases/latest)** và tải file `AnhTheHP-v1.0.x.apk` mới nhất.

## Tính năng
| Nhóm | Chi tiết |
|---|---|
| Cỡ ảnh | 3x4, 4x6, 2x3, 3.5x4.5, hộ chiếu VN, visa Mỹ / Schengen / Nhật / Hàn / Trung / Úc / Canada…, tự tạo cỡ theo mm |
| Tự động | Nhận diện khuôn mặt, căn thẳng đầu theo mắt, cắt khung đúng tỉ lệ đầu (ML Kit, offline) |
| Nền | Tách nền, 8 màu có sẵn + chọn màu RGB, chỉnh viền tóc |
| Áo | Mẫu áo ảnh thật, tự dò cổ áo để ghép; chỉnh cỡ, độ rộng vai, vị trí; nạp mẫu áo PNG của mình |
| Làm đẹp | Mịn da (giữ chi tiết), sáng da, độ sáng, tương phản, bão hoà, độ nét; lưu mức yêu thích |
| Căn chỉnh | Kéo / phóng / xoay bằng 2 ngón tay, thanh trượt, đường căn chuẩn |
| In | Khổ 10x15, 13x18, A6, A5, A4, Letter; số ảnh, khoảng cách, lề, đường cắt; in trực tiếp, lưu PDF / JPG 300 DPI |
| Lưu | JPEG 300/600 DPI (ghi DPI vào file), vào `Ảnh/AnhTheHP` |
| AI (tuỳ chọn) | Nhập Gemini API key: làm nét/phục hồi ảnh, mặc vest, sơ mi, áo dài… |

## Thêm mẫu áo
Trong tab **Áo** → **Thêm mẫu** → chọn ảnh áo **PNG nền trong suốt** (ảnh nền trắng trơn cũng được, app tự xoá nền). App tự dò vị trí cổ áo.
Mẫu mặc định đặt trong `app/src/main/assets/shirts/` và khai báo trong `Shirts.kt`.

## Build
GitHub Actions tự build mỗi lần đẩy code lên nhánh `main` và tạo Release kèm file APK.

Để các bản cập nhật cài đè được lên nhau, thêm 2 secret trong *Settings → Secrets and variables → Actions*:
- `KEYSTORE_B64`: file keystore mã hoá base64
- `KEYSTORE_PASSWORD`: mật khẩu keystore (alias `anhthe`)

Chưa có secret thì APK được ký bằng khoá debug.
