# MT Dev Kit — Onboarding Walkthrough (thiết kế ngắn)

Ngày: 2026-12-06 · Trạng thái: chờ MT duyệt

## Ý định
Người mới mở app lần đầu cần được dẫn từng bước: app làm được gì, tạo dự án ở đâu,
và quan trọng nhất — kết nối nhà cung cấp AI + cách lấy API key của từng nơi.
Mục tiêu: user mới bấm xong 7 bước là tự kết nối được provider đầu tiên.
Anti-goal: không chặn màn hình, không ép đăng nhập, không animation phức tạp.

## Cách làm đã chọn (phương án C)
Chuỗi dialog nhỏ theo pattern `WhatsNewDialog` có sẵn (AlertDialog + chấm tiến độ,
Back / Next / Skip), KHÔNG khoét sáng UI. Bước Provider có nút tự chuyển sang tab
Cài đặt và bung đúng mục nhà cung cấp.

Đã cân nhắc và loại: spotlight overlay (phải sửa layout 4+ màn hình trong file
~6.000 dòng, rủi ro lỗi và khó giữ khi update từ upstream); dialog thuần không
nhảy màn hình (thiếu trực quan cho bước quan trọng nhất).

## Điều kiện hiện & mở lại
- Tự hiện 1 lần: khi `onboardingComplete && runtimeSetupComplete` và
  `walkthroughSeenVersionCode < VERSION_CODE` (flag mới trong AppPreferences,
  theo đúng pattern `whatsNewSeenVersionCode`). Bấm Skip/Finish = set flag.
- Mở lại bất cứ lúc nào: icon 💡 (`Icons.Outlined.TipsAndUpdates`) trên thanh trên
  của màn hình chính, và 1 dòng "Hướng dẫn sử dụng" trong Settings.

## 7 bước nội dung
1. Chào mừng — MT Dev Kit là gì (workspace AI trên điện thoại).
2. Tạo dự án — New Project / Quick Project.
3. Bốn tab bàn làm việc — Chat / Files / Terminal / Preview.
4. Kết nối nhà cung cấp AI — nút "Mở Cài đặt nhà cung cấp" → chuyển tab Settings,
   bung section RUNTIME và mục provider.
5. Lấy API key ở đâu — 6 thẻ: Anthropic (console.anthropic.com), OpenRouter
   (openrouter.ai/settings/keys — 1 key dùng nhiều model), DeepSeek
   (platform.deepseek.com), Kimi (platform.moonshot.ai), Antigravity (không cần
   key — Sign in with Google trong app), Custom (từ gateway riêng). Mỗi thẻ có
   nút mở URL trong trình duyệt.
6. Build Android ngay trên máy — toolchain Android, không cần USB/ADB.
7. Hoàn tất — nhắc icon 💡 để xem lại bất kỳ lúc nào.

## Chỗ sửa trong code
- `ui/WalkthroughDialog.kt` (mới): composable dialog + provider guide cards.
- `MainViewModel`: `showWalkthrough` (tính như showWhatsNew) + `dismissWalkthrough()`.
- `AppPreferences`: `walkthroughSeenVersionCode`.
- `PocketDevApp`: hiện dialog khi `state.showWalkthrough`; icon 💡 trên thanh trên;
  state `settingsFocusProvider` truyền xuống `SettingsScreen`.
- `SettingsScreenModern`: tham số `focusProviderSection` (bung RUNTIME + provider
  khi mở từ walkthrough); dòng "Hướng dẫn sử dụng" để mở lại.
- Chuỗi: `values/strings_walkthrough.xml` (EN) + `values-vi/strings_walkthrough.xml` (VI).

## Còn lại cho người làm (đã chốt ở trên)
Icon cụ thể, wording từng bước, vị trí dòng Settings — làm theo pattern hiện có.
