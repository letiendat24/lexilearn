# LexiLearn

Ứng dụng Android học và ôn tập từ vựng tiếng Anh bằng tiếng Việt. Các chức năng chính chạy trên thiết bị, không cần tài khoản mạng hoặc máy chủ. Giao diện dùng Java và XML Views; dữ liệu lưu bằng SQLite.

## Mở và chạy dự án

1. Mở thư mục gốc `LexiLearn` bằng Android Studio, để IDE đồng bộ Gradle và cài Android SDK được dự án yêu cầu.
2. Chọn một máy ảo hoặc thiết bị Android từ API 24 trở lên, rồi chạy cấu hình `app`.
3. Lần mở đầu tiên tạo database `lexilearn.db`, một hồ sơ mặc định và dữ liệu mẫu **4 chủ đề, 24 từ**. Seed chỉ chạy khi database được tạo mới; mở lại app không thêm bản sao.

Cấu hình hiện tại: Gradle wrapper 9.5, Android Gradle Plugin 9.3.3, Java 11, `minSdk 24`, `compileSdk 37`, `targetSdk 37`. Package và application ID đều là `com.lexilearn.app`. Dự án dùng các thư viện AndroidX và Material đã khai báo trong `gradle/libs.versions.toml`.

Từ terminal trong thư mục gốc:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

Lệnh cuối cần một máy ảo hoặc thiết bị đang kết nối. APK debug, nếu build thành công, nằm trong `app/build/outputs/apk/debug/`.

## Luồng sử dụng và demo

Thanh điều hướng có bốn tab: **Trang chủ**, **Học từ**, **Ôn tập**, **Cá nhân**.

1. Vào **Học từ**, mở một chủ đề mẫu, tìm/lọc từ. Tạo một chủ đề, chọn biểu tượng và màu, thêm một từ, sửa từ rồi đóng/mở app để kiểm tra dữ liệu vẫn còn. Khi xóa, app yêu cầu xác nhận; chủ đề còn từ không thể xóa trực tiếp.
2. Trong chi tiết chủ đề, mở **Flashcard**. Chạm thẻ để xem nghĩa/ví dụ, chuyển trước/sau, thử nút phát âm và đánh giá **Quên rồi / Hơi nhớ / Đã thuộc**. Màn hình cuối cho biết số thẻ đã xem và đã đánh giá. Phát âm dùng TextToSpeech của thiết bị; app báo nếu thiếu giọng hoặc dữ liệu tiếng Anh.
3. Mở **Quiz** của chủ đề, chọn hướng Anh→Việt, Việt→Anh hoặc hỗn hợp và số câu hợp lệ. Đồng hồ đếm thời gian từ lúc bắt đầu; hoàn thành bài để xem điểm và thời gian làm bài. Mở **Lịch sử kiểm tra**, dùng **Lọc theo chủ đề** hoặc **Tất cả chủ đề**, chọn bài để **Xem lại đáp án**. Nút thùng rác xóa từng bài; **Xóa toàn bộ lịch sử** xóa bài ở mọi chủ đề của hồ sơ hiện tại, kể cả khi đang lọc. Cả hai đều hỏi xác nhận. Làm lại tạo một lượt mới. Lịch sử lưu bản chụp câu hỏi và bốn lựa chọn, nên vẫn xem và lọc được sau khi sửa hoặc xóa từ/chủ đề gốc.
4. Vào **Ôn tập** để xem từ đến hạn và bắt đầu phiên ôn. Đánh giá một từ sẽ cập nhật lịch ôn và lịch sử hoạt động. Quy tắc mặc định là **Quên rồi: 1 ngày; Hơi nhớ: 3 ngày; Đã thuộc: 7 ngày**. Có thể đổi ba khoảng này trong hồ sơ; đây là quy tắc cố định, không phải AI.
5. Vào **Cá nhân** để sửa tên, mục tiêu từ mới mỗi ngày, giờ nhắc và các khoảng ôn; tạo/chọn hồ sơ khác để kiểm tra tiến độ, lịch sử quiz và thống kê tách riêng. Chủ đề và danh sách từ dùng chung trên thiết bị. Khi bật nhắc học, quyền thông báo có thể được hỏi trên Android 13 trở lên; từ chối quyền không chặn việc học.

Trang chủ hiển thị tổng từ, tiến độ học, số từ đến hạn, kết quả quiz, chuỗi ngày học và mục tiêu từ mới hôm nay. Chuỗi ngày dùng ngày địa phương của thiết bị; thời điểm ôn và thời điểm làm quiz lưu dưới dạng UTC.

Hướng dẫn code, thuật toán và demo phần **thành viên 4 — Quiz và lịch sử**: [docs/member-4-quiz.md](docs/member-4-quiz.md).

## Cấu trúc mã nguồn

| Thư mục | Trách nhiệm |
| --- | --- |
| `app/src/main/java/com/lexilearn/app/ui/` | Activity, Fragment, adapter và các luồng màn hình |
| `data/db/` | `LexiDatabase`, schema SQLite, seed và migration |
| `data/repository/` | Truy vấn và ghi dữ liệu cho chủ đề, từ, học, quiz, hồ sơ, dashboard |
| `domain/` | Sinh câu quiz, lịch ôn và tính chuỗi ngày học |
| `model/` | Đối tượng dữ liệu dùng giữa repository và UI |
| `notifications/` | Lên lịch nhắc học không chính xác tuyệt đối và BroadcastReceiver |
| `utils/` | Executor chạy database ngoài main thread và hồ sơ đang chọn |
| `app/src/main/res/` | XML layout, màu, chuỗi hiển thị và icon |
| `design/stitch/` | Ảnh tham chiếu giao diện; app dùng XML Views thật, không dùng ảnh chụp làm màn hình |

SQLite hiện ở **version 4**, gồm bảy bảng: `users`, `topics`, `vocabulary`, `learning_progress`, `quiz_attempts`, `quiz_answers`, `study_events`. Foreign keys được bật trong `onConfigure`. Tiến độ học có khóa `(user_id, vocabulary_id)`. Một từ thuộc một chủ đề; cùng cách viết được phép xuất hiện ở nhiều chủ đề. Việc lưu một bài quiz hoàn thành và tất cả đáp án dùng một transaction. Migration v1→v2 thêm token riêng cho lượt quiz; v2→v3 thêm các khoảng ôn theo hồ sơ; v3→v4 thêm token chống tạo trùng hồ sơ khi màn hình được tạo lại. Các migration giữ bản ghi cũ.

Xóa từ sẽ xóa tiến độ và hoạt động học gắn với từ đó, nên thống kê hoạt động có thể thay đổi. Khóa tham chiếu từ/chủ đề trong lịch sử quiz chuyển thành `NULL`, còn bản chụp nội dung quiz được giữ lại. Xóa lịch sử quiz sẽ xóa cả đáp án của bài bằng `ON DELETE CASCADE` và cập nhật thống kê quiz; chỉ áp dụng cho hồ sơ hiện tại.

## Kiểm thử và giới hạn xác nhận

Test logic nằm trong `app/src/test/`; test SQLite/instrumented nằm trong `app/src/androidTest/`. Các test hiện bao phủ sinh lựa chọn quiz, lịch ôn, streak, seed và khóa ngoại, CRUD, dữ liệu theo hồ sơ, lưu/xóa kết quả quiz, các luồng giao diện quiz và các migration. Có thể chạy từ Android Studio hoặc bằng lệnh Gradle ở trên. Tác vụ instrumented test có thể gỡ/cài lại app trên máy ảo; dùng máy ảo test riêng hoặc sao lưu dữ liệu cần giữ trước khi chạy.

Đã xác nhận ngày 13/12/2026: build debug, **21/21 test JUnit local** và **22/22 test Android đạt** trên môi trường Windows có Android SDK 37. Các test giao diện quiz chạy trên máy ảo Medium Phone API 37 và tạo/dọn dữ liệu tạm theo hồ sơ; dữ liệu demo trên máy ảo được sao lưu trước lượt chạy. `lintDebug` đạt với **0 lỗi, 182 cảnh báo** trên toàn dự án. Báo cáo Gradle nằm trong `app/build/reports/tests/`, `app/build/reports/androidTests/connected/` và `app/build/reports/lint-results-debug.html`. Khi bàn giao, chạy lại các lệnh trên với SDK và máy ảo của nhóm.

## Phân công nhóm 5 người

1. **Nhóm trưởng:** Chủ đề và từ vựng, CRUD, tìm kiếm/lọc, form thêm/sửa và TextToSpeech.
2. **Thành viên 2:** SQLite, migration, đa hồ sơ và nhắc học bằng AlarmManager/Notification.
3. **Thành viên 3:** Flashcard, tiến độ học, lịch ôn và lọc từ đến hạn.
4. **Thành viên 4:** Sinh đề quiz, giao diện bốn đáp án, kết quả, lịch sử và xem lại câu đúng/sai.
5. **Thành viên 5:** Dashboard, mục tiêu/streak, biểu đồ Canvas, onboarding và điều hướng chính.

Mọi thay đổi schema nên đi qua `LexiDatabase` và có migration giữ dữ liệu cũ. Nhóm nên review chéo các thay đổi liên quan đến khóa ngoại, hồ sơ và lịch sử quiz.
