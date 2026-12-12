## 📥 Tải về — dành cho người dùng

| Thiết bị | Tải / mở | Cách cài |
|---|---|---|
| **Điện thoại Android** (Android 7 trở lên) | [**So-Xe-To-Chuc-Android.apk**](https://github.com/lehuynhanhtu-prog/so-xe-to-chuc/releases/latest/download/So-Xe-To-Chuc-Android.apk) | Bấm tải → mở tệp vừa tải → chọn **Cài đặt**. Đã có bản cũ thì cứ cài đè. |
| **Máy tính Windows 10/11** | [**So-Xe-To-Chuc-Windows.zip**](https://github.com/lehuynhanhtu-prog/so-xe-to-chuc/releases/latest/download/So-Xe-To-Chuc-Windows.zip) | Giải nén → mở **SoXeLauncher.exe**. |
| **iPhone / iPad** | [**Mở bằng Safari**](https://lehuynhanhtu-prog.github.io/so-xe-to-chuc/app/) | **Chia sẻ → Thêm vào MH chính → Thêm**. |
| **Trình duyệt (mọi máy)** | [**Mở trang đăng nhập**](https://lehuynhanhtu-prog.github.io/so-xe-to-chuc/app/) | Không cần cài. |

Đăng nhập bằng **tên đăng nhập và mật khẩu do Admin cấp** — không cần tài khoản Google.

## Có gì mới trong 4.8.7

- **App Android dùng chung giao diện với bản web.** Từ nay khi ứng dụng được cập nhật, Android có ngay bản mới mà **không cần tải lại APK** (chỉ cần cài bản 4.8.7 này một lần).
- Android có đủ các chức năng của bản web: ghi nhớ đăng nhập, nút Thoát, đăng xuất, xuất Excel/sao lưu (chọn nơi lưu tệp), in báo cáo, xem ảnh và PDF đính kèm, chọn ảnh/tệp từ máy.
- Mất mạng: hiện màn hình "Chưa kết nối được" với nút **Thử lại**.
- Nút Quay lại của điện thoại: đóng hộp thoại đang mở; ở màn hình chính thì hỏi có thoát không.

<details><summary>Chi tiết kỹ thuật (dành cho Admin / người vận hành)</summary>

- Android: `versionCode 489`, `versionName 4.8.7`, cùng package và khóa ký với các bản trước nên cài đè được. Màn hình khởi động mới là `WebAppActivity` (khung web mở `…/so-xe-to-chuc/app/`), cầu nối `window.SoXeAndroid` cho lưu tệp, mở PDF, in và thoát.
- Đăng nhập vân tay của bản Android cũ không còn trong khung web; "Ghi nhớ đăng nhập trên máy này" thay thế. Người dùng cần đăng nhập lại một lần sau khi cài 4.8.7.
- Khung web chỉ mở trang của ứng dụng; liên kết ngoài được mở bằng trình duyệt của máy.
- Không đổi API máy chủ.

</details>
