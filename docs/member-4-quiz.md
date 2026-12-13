# Thành viên 4 — Trắc nghiệm và lịch sử

## Phạm vi và file chính

| File trong `app/src/main/` | Trách nhiệm |
| --- | --- |
| `java/com/lexilearn/app/domain/QuizGenerator.java` | Tính số câu hợp lệ; sinh đề Anh→Việt, Việt→Anh, hỗn hợp; chọn và xáo trộn bốn đáp án |
| `java/com/lexilearn/app/domain/QuizDuration.java`, `model/QuizAttempt.java` | Đọc thời gian từ bài đã lưu, tính và định dạng thời gian làm bài |
| `java/com/lexilearn/app/ui/QuizActivity.java` | Cài đặt, đổi chủ đề, làm bài, tính điểm, nộp/lưu, kết quả, làm lại và điều hướng |
| `java/com/lexilearn/app/data/repository/QuizRepository.java` | Lưu nguyên bài trong transaction; chống lưu trùng cùng lượt; truy vấn lịch sử/snapshot và xóa từng bài hoặc toàn bộ theo hồ sơ |
| `java/com/lexilearn/app/ui/QuizHistoryActivity.java` | Lọc lịch sử theo chủ đề, xác nhận xóa từng bài/toàn bộ, thời gian làm bài/ngày giờ địa phương, xem đủ bốn lựa chọn và lọc câu đúng/sai |
| `res/layout/activity_quiz.xml`, `activity_quiz_history.xml` | Hai màn hình chính |
| `res/layout/item_quiz_option.xml`, `item_quiz_history.xml`, `item_quiz_review.xml`, `item_quiz_review_option.xml` | Lựa chọn khi làm bài, dòng lịch sử và chi tiết câu hỏi |
| `res/values/strings.xml` | Nhãn, thông báo thiếu dữ liệu, lỗi lưu/xóa và xác nhận thoát/xóa lịch sử |

Không cần đổi schema SQLite v4. Module sử dụng các bảng `quiz_attempts` và `quiz_answers` đã có của thành viên phụ trách cơ sở dữ liệu.

## Mở chức năng và demo

1. **Trang chủ → Hành động nhanh → Làm kiểm tra**, hoặc **Học từ → một chủ đề → Bắt đầu kiểm tra**.
2. Có thể bấm **Đổi chủ đề** ngay trong cài đặt quiz. Chọn hình thức, chọn số câu rồi bắt đầu.
3. Mỗi câu có bốn lựa chọn; chọn một đáp án để bật nút tiếp theo. Có thể đổi lựa chọn trước khi sang câu sau. Không hiện đáp án đúng trong lúc thi. Đồng hồ cạnh số câu đếm thời gian từ lúc bắt đầu.
4. Bấm **Hoàn thành** ở câu cuối. App lưu xong mới hiện số câu đúng, phần trăm chính xác và thời gian làm bài.
5. **Xem lại đáp án** hiển thị đủ A–D của từng câu, đánh dấu đáp án đã chọn và đáp án đúng. Thử bộ lọc **Tất cả / Câu sai / Câu đúng**.
6. **Làm lại** mở cài đặt để tạo một lượt mới. Biểu tượng đồng hồ ở thanh trên mở lịch sử. Chọn **Lọc theo chủ đề → tên chủ đề** để chỉ xem các bài của chủ đề đó, hoặc **Tất cả chủ đề** để bỏ lọc. Chọn một bài để xem lại.
7. **Về trang chủ** mở đúng tab Trang chủ, kể cả khi bắt đầu từ chi tiết chủ đề.
8. Khi đang làm bài, cả nút Back của Android và mũi tên trên màn hình đều hỏi xác nhận trước khi bỏ bài. Bài bỏ dở không ghi vào lịch sử.
9. Trong lịch sử, bấm **thùng rác** cạnh một bài để xóa riêng bài đó, hoặc **Xóa toàn bộ lịch sử** dưới bộ lọc để xóa các bài ở mọi chủ đề của hồ sơ hiện tại. Hộp xác nhận nêu rõ bài/phạm vi bị xóa; bấm **Hủy** để giữ dữ liệu.

Xoay/tạo lại màn hình giữ chủ đề, hình thức, số câu, câu hỏi, đáp án đang chọn và thời gian đã trôi qua; màn lịch sử/xem lại giữ bộ lọc. Đây là trạng thái Android lưu trong `Bundle`, không phải chức năng lưu bản nháp vào SQLite. Khi đang lưu, app chờ tác vụ hoàn tất trước khi cho quay lại.

Đồng hồ đếm lên, không giới hạn thời gian thi. Thời gian tính từ lúc bắt đầu đến lúc bấm Hoàn thành, bao gồm thời gian app ở nền. Kết quả/lịch sử hiển thị `phút:giây`, hoặc `giờ:phút:giây` khi từ một giờ trở lên. Bài cũ sử dụng `started_at` và `completed_at` sẵn có; bản ghi cũ thiếu thời gian hợp lệ hiện `--:--`. Không cần migration. Bộ lọc dùng tên chủ đề lưu trong bài thi, kể cả sau khi xóa chủ đề; các tên chụp ở thời điểm khác nhau vẫn được giữ nguyên.

Để demo hai phần này: làm một bài ngắn ở **Công nghệ**, đợi đồng hồ tăng rồi nộp; đối chiếu thời gian ở kết quả, lịch sử và xem lại. Làm thêm một bài ở **Du lịch**, sau đó mở lịch sử và chuyển bộ lọc giữa **Công nghệ / Du lịch / Tất cả chủ đề**. Xoay màn hình ở giữa bài hoặc khi đang lọc để kiểm tra đồng hồ và lựa chọn được giữ.

## Thuật toán cần giải thích khi bảo vệ

- So sánh nội dung sau khi bỏ khoảng trắng đầu/cuối và chuyển về chữ thường.
- Anh→Việt chỉ hỏi cách viết tiếng Anh không bị trùng và cần ít nhất bốn nghĩa tiếng Việt khác nhau làm lựa chọn.
- Việt→Anh chỉ hỏi nghĩa không bị trùng và cần ít nhất bốn cách viết tiếng Anh khác nhau. Ví dụ hai từ cùng nghĩa “một” không được dùng làm câu hỏi chiều ngược, vì câu hỏi sẽ mơ hồ.
- Hỗn hợp lấy hợp của các từ có thể hỏi ở từng chiều. Với ít nhất hai câu và dữ liệu cho phép, dành hai từ khác nhau cho hai chiều rồi xáo trộn thứ tự. Nếu chỉ một chiều hợp lệ thì sử dụng chiều đó.
- Mỗi câu lấy một đáp án đúng và ba đáp án nhiễu khác nhau; xáo trộn A–D. Một từ chỉ xuất hiện một lần trong cùng bài. Danh sách số câu dùng cùng điều kiện hợp lệ với hàm sinh đề.
- Kết quả là số đáp án trùng đáp án đúng; phần trăm là phép chia nguyên `100 × số đúng / tổng câu`.

## Lưu bài và giữ lịch sử

`quiz_attempts` lưu hồ sơ, chủ đề, hình thức, tổng câu, số đúng và thời gian UTC. `quiz_answers` lưu bản sao câu hỏi, bốn lựa chọn, đáp án chọn và đáp án đúng. Cả bài nằm trong một transaction: lỗi ở bất kỳ câu nào sẽ rollback cả bài.

Mỗi lần bắt đầu có `clientToken` riêng. Gửi lại cùng token sau khi Android tạo lại màn hình sẽ trả về bài đã lưu; bấm Làm lại tạo token mới nên có bản ghi độc lập. Hồ sơ được cố định cho lượt thi để kết quả lưu đúng người đã bắt đầu bài.

Sửa/xóa từ hoặc chủ đề gốc không làm đổi bản sao lịch sử. Các khóa tham chiếu được đặt `NULL` khi dữ liệu gốc bị xóa. Màn lịch sử chuyển thời gian UTC sang múi giờ và cách hiển thị ngày giờ của thiết bị.

`delete(attemptId, userId)` chỉ xóa bài có cả mã bài và hồ sơ khớp; `deleteAll(userId)` xóa toàn bộ bài thuộc hồ sơ đó. Mỗi thao tác là một câu `DELETE` nguyên tử; khóa ngoại `quiz_answers.attempt_id ON DELETE CASCADE` dọn đáp án cùng bài. Nếu câu lệnh lỗi, các bài và đáp án được giữ nguyên. Thống kê truy vấn lại từ các bài còn lại, không cần sửa schema.

Sau khi xóa, danh sách và lựa chọn chủ đề được tải lại. Nếu chủ đề đang lọc không còn bài, bộ lọc về **Tất cả chủ đề**; khi hết lịch sử, nút xóa toàn bộ bị khóa. Trong lúc xử lý, các nút xóa và bộ lọc bị khóa để tránh gửi lặp; lỗi xóa giữ danh sách và cho thử lại. Quay về kết quả của một bài đã xóa sẽ hiện thông báo và khóa **Xem lại đáp án**, vẫn cho **Làm lại**.

Để demo xóa: tạo hai bài thuộc hai chủ đề, chọn một chủ đề rồi thử xóa riêng và **Hủy** trước khi xác nhận lần nữa. Bấm **Xóa toàn bộ lịch sử** khi đang lọc để thấy hộp xác nhận bao gồm cả bài ở chủ đề khác. Dùng hồ sơ tạm nếu muốn giữ dữ liệu demo.

## Kiểm thử

Lần xác nhận ngày 13/12/2026 trên Medium Phone API 37: build debug thành công, 21/21 test local (10 test sinh đề, 3 test thời gian), 22/22 test Android (5 test dữ liệu quiz, 11 test giao diện quiz) đạt. Lint có 0 lỗi và 182 cảnh báo trên toàn dự án.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest :app:lintDebug
```

Các test của module:

- `QuizGeneratorTest`: bốn đáp án khác nhau, hướng hỏi và đáp án đúng, không lặp từ, loại câu hỏi mơ hồ, số câu hợp lệ, hỗn hợp đủ hai chiều khi có thể.
- `QuizDurationTest`: tính thời gian UTC qua ngày, định dạng phút/giờ và xử lý timestamp cũ không hợp lệ.
- `QuizInstrumentedTest`: migration, lưu độc lập/chống trùng token, truy vấn đúng hồ sơ, snapshot giữ đủ nội dung sau khi xóa nguồn, rollback khi một câu không ghi được; xóa riêng/toàn bộ dọn đáp án, cách ly hồ sơ, cập nhật thống kê và rollback khi xóa toàn bộ thất bại.
- `QuizUiInstrumentedTest`: cả ba hình thức, cố ý chọn sai để đối chiếu điểm, kết quả và lịch sử, đủ bốn lựa chọn khi xem lại, lọc và khôi phục màn hình, xác nhận thoát, đổi chủ đề, thiếu dữ liệu, làm lại, về đúng Trang chủ và thử lưu lại sau lỗi. Kiểm tra đồng hồ không về 0 khi tạo lại màn hình, thời gian giống nhau ở kết quả/lịch sử/xem lại, lọc nhiều chủ đề kể cả chủ đề đã xóa và lịch sử rỗng. Kiểm tra hủy/xác nhận xóa riêng/toàn bộ khi đang lọc, tự đổi bộ lọc khi chủ đề hết bài, lỗi xóa/thử lại và kết quả của bài đã xóa.

Test giao diện tạo chủ đề và hồ sơ tạm rồi xóa đúng dữ liệu do test tạo, không chủ động xóa database hoặc lịch sử có sẵn. Tác vụ Gradle chạy instrumented test có thể gỡ/cài lại app trên máy ảo; dùng máy ảo riêng cho test hoặc sao lưu dữ liệu cần giữ trước khi chạy. Để chạy riêng module trên máy ảo:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.lexilearn.app.domain.QuizGeneratorTest" --tests "com.lexilearn.app.domain.QuizDurationTest"
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.lexilearn.app.QuizInstrumentedTest,com.lexilearn.app.QuizUiInstrumentedTest"
```
