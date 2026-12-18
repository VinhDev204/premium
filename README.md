# BG Player

App Android rất nhẹ (không dùng thư viện ngoài): mở YouTube / TikTok trong app và **vẫn phát tiếng khi tắt màn hình**.

## Cách dùng
- Mở app → bấm **YouTube** hoặc **TikTok** → đăng nhập bình thường nếu muốn.
- Phát video rồi bấm nút nguồn để tắt màn hình, tiếng vẫn tiếp tục.
- Nút **←** quay lại trang trước. Bấm Back ở trang đầu sẽ thu nhỏ app, nhạc vẫn chạy.
- Tắt hẳn: nút **Thoát** trong app, hoặc nút **Thoát** trên thanh thông báo.

## Cài đặt để chạy nền ổn định (quan trọng với máy yếu)
1. Cho phép **Thông báo** khi app hỏi (Android 13+).
2. Vào *Cài đặt → Ứng dụng → BG Player → Pin* và chọn **Không hạn chế** (Unrestricted).
3. Máy Xiaomi/Oppo/Vivo/Samsung: bật thêm **Tự khởi chạy / Cho phép chạy nền** cho BG Player.

## Tạo file APK (cách không cần máy tính)
1. Tạo tài khoản GitHub, tạo repository mới (Private cũng được).
2. Tải toàn bộ thư mục dự án này lên repository (giữ nguyên cấu trúc thư mục, nhớ cả `.github/workflows/build.yml`).
3. Vào tab **Actions** → **Build APK** → **Run workflow**.
4. Chờ khoảng 3–5 phút, mở lần chạy đó, kéo xuống mục **Artifacts**, tải **BGPlayer-apk**, giải nén rồi cài `app-release.apk`.
   (Cần cho phép "Cài ứng dụng từ nguồn không xác định" cho trình duyệt/trình quản lý file.)

Nếu có máy tính: mở thư mục bằng Android Studio, chọn *Build → Build APK(s)*.

## Cách hoạt động (tóm tắt)
- **WebView** hiển thị m.youtube.com / tiktok.com, không gọi `WebView.onPause()` và luôn báo cho Chromium là cửa sổ đang hiển thị.
- Script nhỏ chèn vào trang để `document.hidden` luôn là `false`, nên trang không tự dừng khi mất focus.
- **Foreground service** + wake lock (chỉ bật khi app ở nền, tối đa 6 giờ) giữ tiến trình không bị hệ thống tắt.
- Nếu hệ thống vẫn làm video dừng, app tự gọi `play()` lại.

## Lưu ý
- Đây là cách "lách" ở phía trình duyệt, không phải tính năng chính thức. Nếu YouTube/TikTok đổi cách kiểm tra, có thể cần cập nhật script.
- Một số máy quản lý pin quá gắt vẫn có thể ngắt app; hãy làm đủ bước cài đặt ở trên.
- Không có chặn quảng cáo.
