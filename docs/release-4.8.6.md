## 📥 Tải về — dành cho người dùng

| Thiết bị | Tải / mở | Cách cài |
|---|---|---|
| **Điện thoại Android** (Android 7 trở lên) | [**So-Xe-To-Chuc-Android.apk**](https://github.com/lehuynhanhtu-prog/so-xe-to-chuc/releases/latest/download/So-Xe-To-Chuc-Android.apk) | Bấm tải → mở tệp vừa tải → chọn **Cài đặt**. Đã có bản cũ thì cứ cài đè, dữ liệu không mất. |
| **Máy tính Windows 10/11** | [**So-Xe-To-Chuc-Windows.zip**](https://github.com/lehuynhanhtu-prog/so-xe-to-chuc/releases/latest/download/So-Xe-To-Chuc-Windows.zip) | Giải nén → mở **SoXeLauncher.exe**. Ứng dụng mở trong cửa sổ riêng. |
| **iPhone / iPad** | [**Mở bằng Safari**](https://lehuynhanhtu-prog.github.io/so-xe-to-chuc/app/) | Bấm **Chia sẻ → Thêm vào MH chính → Thêm**. |
| **Trình duyệt (mọi máy)** | [**Mở trang đăng nhập**](https://lehuynhanhtu-prog.github.io/so-xe-to-chuc/app/) | Không cần cài. |

Đăng nhập bằng **tên đăng nhập và mật khẩu do Admin cấp** — không cần tài khoản Google. Cần giúp đỡ: [Hướng dẫn sử dụng](https://lehuynhanhtu-prog.github.io/so-xe-to-chuc/huong-dan-su-dung.html).

## Có gì mới trong 4.8.6

- **Một phiên bản chung cho mọi thiết bị**: Android, Windows, iPhone và Web cùng là 4.8.6, cùng một trang tải.
- **Giao diện mới, gọn và dễ đọc hơn**: phông chữ Be Vietnam Pro, biển số hiển thị như biển số xe thu nhỏ, menu có biểu tượng rõ ràng.
- **Máy tính**: menu nằm ở cột bên trái; bản Windows mở trong cửa sổ riêng như một phần mềm.
- **Điện thoại**: thẻ chi phí gọn (ngày, biển số, số tiền), không phải cuộn ngang.
- **iPhone và Windows** dùng chung ứng dụng web, không còn thanh cảnh báo của Google; giao diện tự cập nhật, không phải tải lại.

<details><summary>Chi tiết kỹ thuật (dành cho Admin / người vận hành)</summary>

- Android: `versionCode 488`, `versionName 4.8.6`, cùng package `vn.soxe.organization` và cùng khóa ký với 4.7–4.8.5 nên cài đè được. Giao diện Android vẫn là mã Android riêng (giữ đăng nhập vân tay), được chỉnh theo bảng màu và biển số của bản web.
- Web/iPhone/Windows: ứng dụng tại `docs/app/` gọi thẳng API Apps Script; trang gốc `…/so-xe-to-chuc/` chuyển vào `app/`.
- Trang Apps Script vẫn hoạt động (dùng cho khởi tạo tổ chức lần đầu).
- Tên tệp tải về không kèm số phiên bản để link "latest" luôn đúng; số phiên bản xem ở tiêu đề bản phát hành và chân trang ứng dụng.
- Không đổi API máy chủ; các bản 4.8.4–4.8.5 vẫn dùng được song song.

</details>
