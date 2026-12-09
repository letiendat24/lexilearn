
0. Quy trình làm việc bắt buộc
Bạn là Lead Android Engineer + Planner của dự án LexiLearn. KHÔNG viết code ngay khi đọc tài liệu này.
1. Đọc toàn bộ repository hiện tại, liệt kê những gì đã tồn tại, môi trường build, các điểm còn thiếu. Không đoán rằng repo đã có mã nguồn.
2. Đưa ra implementation plan theo phase: mục tiêu, file dự kiến tạo/sửa, schema, UI, phụ thuộc, rủi ro, tiêu chí nghiệm thu và lệnh kiểm thử.
3. DỪNG để người dùng phê duyệt plan. Không tạo/sửa/xóa bất kỳ file nào trước khi được phê duyệt.
4. Sau khi phê duyệt, chỉ thực hiện phase đã được duyệt, chạy build và test phù hợp, báo cáo file thay đổi, kết quả và bước tiếp theo. Nếu có quyết định kiến trúc lớn hoặc thay đổi phạm vi, hỏi trước.
5. Không xóa code/dữ liệu người dùng; không chạy lệnh phá hủy. Không tự ý thêm backend, Kotlin, Jetpack Compose, Firebase, API trả phí, hoặc thay đổi yêu cầu công nghệ.
6. Không tuyên bố một chức năng đã hoàn thành nếu chưa có mã nguồn, luồng UI, database và kiểm thử/kiểm tra tương ứng.
1. Tổng quan sản phẩm
- Tên: LexiLearn — Ứng dụng hỗ trợ học và ôn tập từ vựng tiếng Anh.
- Mục tiêu: Giúp sinh viên học từ vựng theo chủ đề, ôn Flashcard, tự kiểm tra Quiz, ôn lại các từ khó và theo dõi tiến độ.
- Nền tảng: Android native, Java, XML layouts, Android Studio, SQLite on-device.
- Hoạt động: Offline-first. Không cần đăng nhập mạng, server hay Internet để sử dụng tính năng chính.
- Ngôn ngữ giao diện: Tiếng Việt; nội dung từ vựng có tiếng Anh, tiếng Việt và phiên âm.
- Đối tượng: Sinh viên và người tự học tiếng Anh.
- Dự án: Bài tập lớn đại học, nhóm 5 người; tính ổn định, code dễ hiểu và demo được quan trọng hơn việc dùng framework phức tạp.
2. Phạm vi sản phẩm (MVP bắt buộc)
2.1 Quản lý chủ đề/từ vựng
- Danh sách chủ đề, số lượng từ, trạng thái học theo chủ đề; tìm kiếm và lọc.
- CRUD chủ đề và từ vựng; xác nhận trước khi xóa; thông báo lỗi validation rõ ràng.
- Từ vựng gồm: English, Vietnamese meaning, IPA (tùy chọn), example (tùy chọn), example translation (tùy chọn).
- Một từ vựng thuộc đúng một chủ đề; cùng cách viết có thể xuất hiện ở nhiều chủ đề.
- Cài sẵn seed data có thể sử dụng offline để demo (tối thiểu 4 chủ đề và đủ từ trong từng chủ đề để tạo quiz 4 lựa chọn); seed chỉ chạy khi database được khởi tạo, không lặp lại khi mở app.
2.2 Flashcard
- Chọn chủ đề → học từng từ → lật thẻ để xem nghĩa, ví dụ; chuyển trước/sau.
- TextToSpeech phát âm bằng hệ thống; xử lý khi thiết bị không có voice/data tiếng Anh.
- Đánh dấu chưa thuộc/đang học/đã thuộc; lưu tiến độ theo người học và từ vựng.
- Hiển thị tổng kết phiên học (số thẻ đã xem và số đã đánh giá).
2.3 Quiz
- Chọn chủ đề; chọn số câu hợp lệ; định dạng EN→VI, VI→EN hoặc mixed.
- Sinh ngẫu nhiên câu hỏi và 4 lựa chọn từ dữ liệu từ vựng; chính xác 1 đáp án đúng; không lặp đáp án hiển thị; không hỏi quá số từ phù hợp.
- Hiển thị tiến độ, cho chọn đáp án, tính kết quả.
- Mỗi lần làm bài là một quiz_attempt, độc lập dù cùng chủ đề/format; lưu snapshot từng câu hỏi, 4 lựa chọn, đáp án đã chọn và đáp án đúng.
- Xem lịch sử quiz và review từng câu; vẫn xem được nội dung quiz cũ nếu từ vựng hoặc chủ đề gốc được sửa/xóa.
2.4 Ôn tập thông minh, thống kê, cài đặt
- Trạng thái từ vựng: new, learning, memorized.
- Ôn tập theo quy tắc rõ ràng, không quảng cáo là AI. MVP có thể dùng: FORGOT → đến hạn ngày kế tiếp; HARD → sau 3 ngày; REMEMBERED → sau 7 ngày (chỉ là quy tắc đơn giản, cần ghi rõ và cho phép điều chỉnh). Ngày/giờ lưu nhất quán.
- Danh sách từ đến hạn ôn; kết thúc phiên và ghi lịch sử hoạt động.
- Dashboard: tổng từ, từ đã học, đã thuộc, từ đến hạn, lịch sử quiz, tỷ lệ đúng, số ngày học liên tiếp.
- Mục tiêu số từ mới/ngày; cấu hình giờ nhắc học; notification nếu được cấp quyền; từ chối quyền không làm app crash.
- Dữ liệu riêng biệt theo hồ sơ người dùng trên cùng thiết bị; không cần đăng nhập mật khẩu. Nếu đa hồ sơ làm tăng độ khó MVP, trình bày phương án giảm phạm vi và đợi duyệt trước khi đổi.
3. Phạm vi KHÔNG thực hiện (trừ khi được duyệt thêm)
- Backend, Firebase, đăng nhập Google, đồng bộ nhiều thiết bị, thanh toán, social/chat, học bằng AI, nhận diện giọng nói, tải từ vựng online.
- Điểm XP/huy hiệu, Leitner/Ebbinghaus phức tạp, phân loại CEFR nâng cao, giọng US/UK riêng: chỉ làm nếu là optional enhancement và sau MVP.
- Không coi tất cả chi tiết trong ảnh Stitch là chức năng đã cam kết. Ảnh là bản thiết kế UI, có thể chứa phần mở rộng không thuộc MVP.
4. Công nghệ và cấu trúc code
- Bắt buộc: Android native Java, XML layouts, SQLite (SQLiteOpenHelper + repository/DAO Java), RecyclerView, Material Components nếu phù hợp và có dependency ổn định.
- Không sử dụng: Kotlin, Jetpack Compose, Room (trừ khi được duyệt thay đổi), backend hay Firebase.
- Thiết kế theo separation of concerns: ui/ (Activity, Fragment, Adapter), model/, data/db/, data/repository/, domain/ (quiz generation, review scheduler, statistics), utils/.
- Một MainActivity + bottom navigation (Trang chủ / Học từ / Ôn tập / Cá nhân), màn hình chi tiết có điều hướng quay lại hợp lý.
- Không thực hiện SQLite queries hoặc tác vụ nặng trên main thread; đóng cursor/database resources đúng cách; xử lý lifecycle.
- Các string hiển thị phải nằm trong strings.xml càng nhiều càng tốt.
- Target/min SDK: kiểm tra project có sẵn và đề xuất lựa chọn tương thích Android Studio của nhóm, không tự đoán phiên bản Gradle/SDK.
5. Thiết kế database tham chiếu
Một dòng trong mỗi bảng tương ứng một thực thể/sự kiện. Thiết kế tham chiếu gồm 7 bảng, phải đối chiếu lại khi lập kế hoạch:
1. users: id PK, first_name, last_name, display_name, daily_goal, reminder_time, reminder_enabled.
2. topics: id PK, name, description, icon.
3. vocabulary: id PK, topic_id FK, english, vietnamese, phonetic, example, translation.
4. learning_progress: composite PK (user_id, vocabulary_id), status, review_count, last_reviewed_at, next_review_at.
5. quiz_attempts: id PK, user_id FK, topic_id nullable FK, topic_name snapshot, format, total_questions, correct_count, started_at, completed_at.
6. quiz_answers: id PK, attempt_id FK, vocabulary_id nullable FK, question_order, question_text, option_a…`option_d`, selected_option, correct_option; unique (attempt_id,question_order).
7. study_events: id PK, user_id FK, vocabulary_id FK, event_type, rating, studied_at, study_date.
Bắt buộc về integrity:
- Bật foreign keys cho mỗi connection (SQLiteOpenHelper.onConfigure).
- INTEGER PRIMARY KEY AUTOINCREMENT chỉ khai báo PK một lần.
- Dùng NOT NULL, CHECK, UNIQUE, index và ON DELETE phù hợp.
- quiz_attempts.topic_id / quiz_answers.vocabulary_id dùng ON DELETE SET NULL vì snapshot giữ lịch sử quiz.
- vocabulary.topic_id có thể dùng ON DELETE RESTRICT: yêu cầu xử lý từ trước khi xóa topic. Thông báo rõ trong UI.
- Dữ liệu lịch sử flashcard (study_events) bị xóa theo từ gốc nếu ON DELETE CASCADE — cần nêu rõ hệ quả lên thống kê; nếu cần giữ lịch sử bất biến, phải đề xuất điều chỉnh trước khi code.
- Lưu ngày giờ chuẩn hóa: ví dụ ISO-8601 UTC cho timestamp và ngày local cho mục tiêu ngày/streak. Chỉ tính study_date từ một quy tắc múi giờ thống nhất.
- quiz_attempts và toàn bộ quiz_answers của một lần làm bài phải lưu trong một transaction; rollback toàn bộ nếu có lỗi.
- Tránh lặp dữ liệu trừ các snapshot lịch sử có chủ đích.
- Cân nhắc chính sách unique cho từ trong cùng chủ đề; không UNIQUE(english) toàn hệ thống.
- correct_count và số câu được persist phải khớp. Không lưu trạng thái quiz đang làm dở trong MVP.
6. Yêu cầu UI và tài nguyên Stitch
- Người dùng có thể đưa ảnh/thiết kế từ Google Stitch vào repository, ví dụ design/stitch/ hoặc đường dẫn được chỉ định.
- Trước khi dựng giao diện, kiểm tra xem ảnh Stitch đã có trong repo chưa; nếu chưa có, tạo layout chức năng sạch, dễ thay hình và ghi rõ nơi cần đối chiếu. Không tự tuyên bố đã tuân thủ thiết kế chưa được cung cấp.
- Ảnh Stitch là UI tham chiếu; không được dùng ảnh chụp màn hình làm toàn bộ giao diện không tương tác.
- Dùng XML Views thật và native navigation, có validation, empty/loading/error states.
- Ưu tiên thống nhất màu indigo, nền sáng, card bo góc, navigation 4 tab; chú ý kích thước chữ/touch target và máy ảo Android.
7. Acceptance criteria tối thiểu
- Tạo/sửa/xóa chủ đề và từ, tắt/mở app vẫn còn dữ liệu.
- Flashcard đúng nội dung, lật, phát âm (hoặc báo TTS không có), đánh dấu và cập nhật tiến độ.
- Quiz tạo 4 lựa chọn hợp lệ, câu trả lời được tính đúng; làm nhiều lần tạo nhiều attempts; review đúng lịch sử.
- Sửa/xóa từ hoặc chủ đề sau khi quiz không phá lịch sử quiz đã hoàn thành.
- Ôn tập theo due date và lưu events; thống kê thay đổi đúng từ dữ liệu.
- Chuyển giữa tab, xoay/khôi phục màn hình trong phạm vi được hỗ trợ không crash; xử lý danh sách rỗng, thiếu dữ liệu, permission denial.
- Build debug thành công bằng Gradle; chạy test logic thuần Java (quiz generator, review schedule, stats) và test database/instrumented nếu môi trường cho phép.
- README có hướng dẫn mở project Android Studio, chạy emulator, seed data, module và phân công code.
8. Lộ trình triển khai đề xuất (phải lập plan cụ thể trước khi code)
- Phase 0: Audit repo, chốt architecture, package, min/target SDK, mapping Stitch, acceptance checklist.
- Phase 1: Project skeleton, navigation, theme, database schema/versioning, seed data, repositories.
- Phase 2: Topics + Vocabulary CRUD, tìm kiếm và lọc.
- Phase 3: Flashcards + TTS + Learning Progress.
- Phase 4: Quiz generation, attempt persistence, result review/history.
- Phase 5: Smart Review + Study Events + Statistics + Goal + Notifications.
- Phase 6: Polish UI đối chiếu Stitch, validation/error states, tests, README và demo script.
Sau mỗi phase: báo cáo triển khai, cách chạy, bằng chứng build/test, lỗi còn tồn tại, và xin duyệt phase kế tiếp.
9. Phân công tham khảo cho nhóm 5 người
1. Chủ đề, từ vựng CRUD và tìm kiếm.
2. Flashcard, TextToSpeech và learning progress.
3. Quiz generation, kết quả và lịch sử.
4. Database schema, DAO/repository, data integrity, migrations, seed.
5. Smart review, statistics, notifications, UI integration & QA.
Đề xuất phân công Git branches theo tính năng; không tạo nhiều nguồn định nghĩa schema. Đảm bảo workload cân bằng và mọi người cùng tham gia review/tích hợp.
10. Định dạng phản hồi đầu tiên của agent
Trả lời bằng tiếng Việt theo cấu trúc:
1. Repo audit: trạng thái hiện tại (đã kiểm tra những gì, có/không có code và assets).
2. Giả định và vấn đề cần chốt: nêu rõ điều chưa biết; nếu không bị chặn, đưa ra phương án mặc định.
3. Kiến trúc & database đề xuất: package, navigation, bảng, lifecycle dữ liệu, chính sách xóa.
4. Implementation plan từng phase: mục tiêu, files, dependencies, commands/tests và acceptance criteria.
5. Rủi ro / điểm cần điều chỉnh: bao gồm UI Stitch có feature vượt MVP nếu có.
6. Yêu cầu phê duyệt: hỏi người dùng có đồng ý bắt đầu Phase 1 sau audit/plan hay không.
