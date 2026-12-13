# VietScreen Translate 0.1 — nguyên mẫu Android

Mở thư mục này trong Android Studio, dùng JDK 17, Android SDK 35. Đồng bộ Gradle (cần Internet), chọn Build > Build Bundle(s) / APK(s) > Build APK(s) (tên menu có thể khác tùy phiên bản). APK debug thường ở app/build/outputs/apk/debug/app-debug.apk. Nếu IDE yêu cầu Gradle, dùng Gradle 8.9. Dự án chưa có Gradle wrapper.

Cài APK lên điện thoại Android 8 trở lên. Cấp quyền hiển thị trên ứng dụng khác, chọn ngôn ngữ nguồn, chế độ tự động và độ đậm nền. Bắt đầu dịch và đồng ý chia sẻ toàn màn hình. Lần đầu tải mô hình dịch qua Internet. Chạm VI để tạm ẩn/tiếp tục hoặc dịch thủ công; kéo nút để di chuyển; giữ rồi thả để dừng. Có thể dừng từ màn hình chính hoặc thông báo.

Nguyên mẫu chưa được biên dịch hay thử trên thiết bị. Dịch tự động theo chu kỳ, có thể nhấp nháy khi ẩn lớp dịch để chụp lại. Chưa xử lý xoay màn hình, vùng chọn, nhận diện ngôn ngữ tự động hoặc thay đổi kích thước khi chia sẻ một ứng dụng. Chọn chia sẻ toàn màn hình và giữ hướng màn hình cố định. Văn bản dài có thể bị cắt. Màn hình được bảo vệ không thể chụp. Ảnh xử lý trong bộ nhớ, không lưu hoặc gửi tới máy chủ của ứng dụng; ML Kit tải mô hình từ Google. Không có máy chủ riêng.
