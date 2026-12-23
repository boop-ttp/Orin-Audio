# ORIN HI-RES (Android App)

Ứng dụng điều khiển loa DIY **ORIN HI-RES** (ESP32-WROOM Bluetooth Audio + ESP32-S3-N16R8 DSP + DAC PCM5102A).

## Điểm nổi bật
- Giao diện **Liquid Glass** (AGSL `RuntimeShader` + backdrop `GraphicsLayer` trên Android 13+, tự fallback mượt trên Android 8–12).
- Chế độ **Sáng / Tối theo thiết bị** (tùy chọn khóa trong `Hệ thống → Giao diện`).
- Thanh **Dock 5 icon không chữ** có giọt kính thấu kính đàn hồi khi chạm kéo + **Mini Control Bar** nổi phía trên.
- Đầy đủ tính năng DSP đã chốt:
  - 30 cần **Parametric EQ** (`Hz / Q / Gain` đến `+15 dB`, hiển thị sẵn thông số, **chặn kéo trực tiếp trên đồ thị**, đồ thị tự thu gọn neo đỉnh khi cuộn xuống).
  - Thanh **Test EQ** độc lập dò cộng hưởng (500 Hz – 1 kHz).
  - **Raw Mode** (bypass DSP nhưng vẫn đo phổ FFT & OUT L/R).
  - **Cắt bass (HPF)** 1–150 Hz, độ dốc 12 / 24 dB/oct.
  - **Bù bass động (Loudness)** theo AVRCP Volume `0–127` từ WROOM.
  - **Mở rộng không gian** Mid-Side (chỉ > 150 Hz, giữ bass mono).
  - **Tạo vang nghe nhạc** (tối giản: Bật/Tắt + Độ vang 0–100%).
  - **Soft Limiter** kèm thanh đo Gain Reduction (`GR`).
  - **Preset NVS** (lưu/tải/đổi tên/xóa) + sao lưu JSON trên điện thoại.
  - **Đổi tên Bluetooth** độc lập cho cả WROOM (`Audio`) và S3 (`BLE`), tối đa 24 byte UTF-8.
  - **Wi-Fi OTA** tích hợp HTTP uploader ngay trong app.
  - **Hướng dẫn sử dụng** & màn hình **Cấu hình mạch** chi tiết.
- Tầng BLE thật (`OrinBleManager`): lọc Service UUID cố định, hàng đợi GATT `Mutex`, bắt tay `MTU 247 → CCCD → SYNC_ALL`, retry/backoff và xử lý lỗi `133`/`8`.
- **Chế độ Xem thử (Demo)** tắt mặc định; bật trong `Hệ thống → Bảo trì` nếu muốn test giao diện khi chưa nối mạch.

## Build APK bằng Termux + GitHub Actions
1. Tạo repo trống trên GitHub (ví dụ `orin-hires`).
2. Tạo Personal Access Token (classic) có quyền **`repo`** và **`workflow`**.
3. Trong Termux:
```bash
termux-setup-storage
pkg update -y && pkg install -y unzip git
mkdir -p ~/orin-hires && unzip -o ~/storage/downloads/orin-hires-android.zip -d ~/orin-hires
cd ~/orin-hires
bash push-to-github.sh
```
4. Vào GitHub → tab **Actions** → chọn workflow **Build ORIN HI-RES APK** → chờ tích xanh → tải artifact **`orin-hires-debug-apk`**.
