package com.lexilearn.app.data.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Single owner of the offline schema. Version upgrades must migrate user data. */
public final class LexiDatabase extends SQLiteOpenHelper {
    public static final String NAME = "lexilearn.db";
    public static final int VERSION = 4;
    private static volatile LexiDatabase instance;

    public static LexiDatabase get(Context context) {
        if (instance == null) {
            synchronized (LexiDatabase.class) {
                if (instance == null) instance = new LexiDatabase(context.getApplicationContext());
            }
        }
        return instance;
    }

    public LexiDatabase(Context context) { super(context, NAME, null, VERSION); }

    @Override public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users (id INTEGER PRIMARY KEY AUTOINCREMENT, first_name TEXT NOT NULL DEFAULT '', last_name TEXT NOT NULL DEFAULT '', display_name TEXT NOT NULL CHECK(length(trim(display_name)) > 0), daily_goal INTEGER NOT NULL DEFAULT 10 CHECK(daily_goal BETWEEN 1 AND 100), reminder_time TEXT NOT NULL DEFAULT '20:00' CHECK(length(reminder_time) = 5), reminder_enabled INTEGER NOT NULL DEFAULT 0 CHECK(reminder_enabled IN (0,1)), forgot_days INTEGER NOT NULL DEFAULT 1 CHECK(forgot_days BETWEEN 1 AND 30), hard_days INTEGER NOT NULL DEFAULT 3 CHECK(hard_days BETWEEN 1 AND 30), remembered_days INTEGER NOT NULL DEFAULT 7 CHECK(remembered_days BETWEEN 1 AND 30), create_token TEXT)");
        db.execSQL("CREATE UNIQUE INDEX idx_users_create_token ON users(create_token)");
        db.execSQL("CREATE TABLE topics (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL COLLATE NOCASE UNIQUE CHECK(length(trim(name)) BETWEEN 1 AND 100), description TEXT NOT NULL DEFAULT '', icon TEXT NOT NULL DEFAULT 'book', color TEXT NOT NULL DEFAULT '#3F51B5')");
        db.execSQL("CREATE TABLE vocabulary (id INTEGER PRIMARY KEY AUTOINCREMENT, topic_id INTEGER NOT NULL REFERENCES topics(id) ON DELETE RESTRICT, english TEXT NOT NULL COLLATE NOCASE CHECK(length(trim(english)) > 0), vietnamese TEXT NOT NULL CHECK(length(trim(vietnamese)) > 0), phonetic TEXT NOT NULL DEFAULT '', example TEXT NOT NULL DEFAULT '', translation TEXT NOT NULL DEFAULT '', UNIQUE(topic_id, english))");
        db.execSQL("CREATE INDEX idx_vocabulary_topic ON vocabulary(topic_id)");
        db.execSQL("CREATE TABLE learning_progress (user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, vocabulary_id INTEGER NOT NULL REFERENCES vocabulary(id) ON DELETE CASCADE, status TEXT NOT NULL DEFAULT 'new' CHECK(status IN ('new','learning','memorized')), review_count INTEGER NOT NULL DEFAULT 0 CHECK(review_count >= 0), last_reviewed_at TEXT, next_review_at TEXT, PRIMARY KEY(user_id,vocabulary_id))");
        db.execSQL("CREATE INDEX idx_progress_due ON learning_progress(user_id,next_review_at)");
        db.execSQL("CREATE TABLE quiz_attempts (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, topic_id INTEGER REFERENCES topics(id) ON DELETE SET NULL, topic_name TEXT NOT NULL, format TEXT NOT NULL CHECK(format IN ('en_vi','vi_en','mixed')), total_questions INTEGER NOT NULL CHECK(total_questions > 0), correct_count INTEGER NOT NULL CHECK(correct_count BETWEEN 0 AND total_questions), started_at TEXT NOT NULL, completed_at TEXT NOT NULL, client_token TEXT)");
        db.execSQL("CREATE INDEX idx_quiz_attempts_user ON quiz_attempts(user_id,completed_at)");
        db.execSQL("CREATE UNIQUE INDEX idx_quiz_attempts_token ON quiz_attempts(user_id,client_token)");
        db.execSQL("CREATE TABLE quiz_answers (id INTEGER PRIMARY KEY AUTOINCREMENT, attempt_id INTEGER NOT NULL REFERENCES quiz_attempts(id) ON DELETE CASCADE, vocabulary_id INTEGER REFERENCES vocabulary(id) ON DELETE SET NULL, question_order INTEGER NOT NULL CHECK(question_order >= 0), question_text TEXT NOT NULL, option_a TEXT NOT NULL, option_b TEXT NOT NULL, option_c TEXT NOT NULL, option_d TEXT NOT NULL, selected_option TEXT NOT NULL CHECK(selected_option IN ('A','B','C','D')), correct_option TEXT NOT NULL CHECK(correct_option IN ('A','B','C','D')), UNIQUE(attempt_id,question_order))");
        db.execSQL("CREATE INDEX idx_quiz_answers_attempt ON quiz_answers(attempt_id,question_order)");
        db.execSQL("CREATE TABLE study_events (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, vocabulary_id INTEGER NOT NULL REFERENCES vocabulary(id) ON DELETE CASCADE, event_type TEXT NOT NULL CHECK(event_type IN ('flashcard','review')), rating TEXT CHECK(rating IN ('forgot','hard','remembered')), studied_at TEXT NOT NULL, study_date TEXT NOT NULL)");
        db.execSQL("CREATE INDEX idx_study_events_user_date ON study_events(user_id,study_date)");
        seed(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion == 1 && newVersion >= 2) {
            db.execSQL("ALTER TABLE quiz_attempts ADD COLUMN client_token TEXT");
            db.execSQL("CREATE UNIQUE INDEX idx_quiz_attempts_token ON quiz_attempts(user_id,client_token)");
            oldVersion = 2;
        }
        if (oldVersion == 2 && newVersion >= 3) {
            db.execSQL("ALTER TABLE users ADD COLUMN forgot_days INTEGER NOT NULL DEFAULT 1 CHECK(forgot_days BETWEEN 1 AND 30)");
            db.execSQL("ALTER TABLE users ADD COLUMN hard_days INTEGER NOT NULL DEFAULT 3 CHECK(hard_days BETWEEN 1 AND 30)");
            db.execSQL("ALTER TABLE users ADD COLUMN remembered_days INTEGER NOT NULL DEFAULT 7 CHECK(remembered_days BETWEEN 1 AND 30)");
            oldVersion = 3;
        }
        if (oldVersion == 3 && newVersion >= 4) {
            db.execSQL("ALTER TABLE users ADD COLUMN create_token TEXT");
            db.execSQL("CREATE UNIQUE INDEX idx_users_create_token ON users(create_token)");
            oldVersion = 4;
        }
        if (oldVersion != newVersion)
            throw new IllegalStateException("No migration registered from schema " + oldVersion + " to " + newVersion);
    }

    private static void seed(SQLiteDatabase db) {
        ContentValues user = new ContentValues();
        user.put("first_name", "Người"); user.put("last_name", "học");
        user.put("display_name", "Người học");
        db.insertOrThrow("users", null, user);
        seedTopic(db, "Giao tiếp hằng ngày", "Những từ thường gặp trong hội thoại", "chat", "#3F51B5", new String[][]{
            {"hello","xin chào","/həˈləʊ/","Hello, how are you?","Xin chào, bạn khỏe không?"},
            {"thank you","cảm ơn","/ˈθæŋk juː/","Thank you for your help.","Cảm ơn sự giúp đỡ của bạn."},
            {"friend","bạn bè","/frend/","She is my friend.","Cô ấy là bạn của tôi."},
            {"family","gia đình","/ˈfæməli/","My family is kind.","Gia đình tôi rất tốt bụng."},
            {"morning","buổi sáng","/ˈmɔːnɪŋ/","Good morning!","Chào buổi sáng!"},
            {"question","câu hỏi","/ˈkwestʃən/","I have a question.","Tôi có một câu hỏi."}
        });
        seedTopic(db, "Du lịch", "Từ vựng thiết yếu khi đi du lịch", "travel", "#00BCD4", new String[][]{
            {"airport","sân bay","/ˈeəpɔːt/","The airport is busy.","Sân bay rất đông."},
            {"ticket","vé","/ˈtɪkɪt/","I bought a ticket.","Tôi đã mua một tấm vé."},
            {"hotel","khách sạn","/həʊˈtel/","The hotel is nearby.","Khách sạn ở gần đây."},
            {"passport","hộ chiếu","/ˈpɑːspɔːt/","Show your passport.","Hãy xuất trình hộ chiếu."},
            {"luggage","hành lý","/ˈlʌɡɪdʒ/","My luggage is heavy.","Hành lý của tôi nặng."},
            {"journey","hành trình","/ˈdʒɜːni/","Enjoy your journey.","Chúc bạn có hành trình vui vẻ."}
        });
        seedTopic(db, "Công nghệ", "Thuật ngữ máy tính và Internet", "computer", "#009688", new String[][]{
            {"computer","máy tính","/kəmˈpjuːtə/","I use a computer.","Tôi dùng máy tính."},
            {"software","phần mềm","/ˈsɒftweə/","This software is useful.","Phần mềm này hữu ích."},
            {"network","mạng","/ˈnetwɜːk/","The network is slow.","Mạng chạy chậm."},
            {"database","cơ sở dữ liệu","/ˈdeɪtəbeɪs/","The database stores words.","Cơ sở dữ liệu lưu các từ."},
            {"screen","màn hình","/skriːn/","The screen is bright.","Màn hình rất sáng."},
            {"keyboard","bàn phím","/ˈkiːbɔːd/","This keyboard is new.","Bàn phím này mới."}
        });
        seedTopic(db, "Ẩm thực", "Món ăn và đồ uống thông dụng", "food", "#795548", new String[][]{
            {"bread","bánh mì","/bred/","I eat bread for breakfast.","Tôi ăn bánh mì vào bữa sáng."},
            {"rice","cơm","/raɪs/","Rice is popular here.","Cơm rất phổ biến ở đây."},
            {"water","nước","/ˈwɔːtə/","Please drink water.","Hãy uống nước."},
            {"coffee","cà phê","/ˈkɒfi/","She likes coffee.","Cô ấy thích cà phê."},
            {"vegetable","rau","/ˈvedʒtəbl/","Eat more vegetables.","Hãy ăn nhiều rau hơn."},
            {"fruit","trái cây","/fruːt/","Fruit is healthy.","Trái cây tốt cho sức khỏe."}
        });
    }

    private static void seedTopic(SQLiteDatabase db, String name, String description, String icon, String color, String[][] words) {
        ContentValues topic = new ContentValues();
        topic.put("name", name); topic.put("description", description); topic.put("icon", icon); topic.put("color", color);
        long topicId = db.insertOrThrow("topics", null, topic);
        for (String[] word : words) {
            ContentValues value = new ContentValues();
            value.put("topic_id", topicId); value.put("english", word[0]); value.put("vietnamese", word[1]);
            value.put("phonetic", word[2]); value.put("example", word[3]); value.put("translation", word[4]);
            db.insertOrThrow("vocabulary", null, value);
        }
    }
}
