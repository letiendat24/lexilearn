package com.lexilearn.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.LearningRepository;
import com.lexilearn.app.data.repository.VocabularyRepository;
import com.lexilearn.app.model.Vocabulary;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.Locale;

/** Vocabulary detail screen matching Stitch 05.png (scoped strictly to MVP fields). */
public final class VocabularyDetailActivity extends AppCompatActivity {
    private static final String EXTRA_TOPIC_ID = "topic_id";
    private static final String EXTRA_WORD_ID = "word_id";
    private static final String EXTRA_TOPIC_NAME = "topic_name";

    private long topicId, wordId;
    private String topicName;
    private Vocabulary current;
    private TextToSpeech tts;
    private boolean ttsReady;

    public static Intent intent(Context context, long topicId, long wordId, String topicName) {
        return new Intent(context, VocabularyDetailActivity.class)
                .putExtra(EXTRA_TOPIC_ID, topicId)
                .putExtra(EXTRA_WORD_ID, wordId)
                .putExtra(EXTRA_TOPIC_NAME, topicName);
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vocabulary_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.vocab_detail_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        topicId = getIntent().getLongExtra(EXTRA_TOPIC_ID, -1);
        wordId = getIntent().getLongExtra(EXTRA_WORD_ID, -1);
        topicName = getIntent().getStringExtra(EXTRA_TOPIC_NAME);
        if (topicId < 1 || wordId < 1) { finish(); return; }

        ((TextView) findViewById(R.id.vocab_detail_breadcrumb)).setText(
                getString(R.string.vocab_detail_breadcrumb_format, topicName == null ? "" : topicName));

        findViewById(R.id.vocab_detail_back).setOnClickListener(v -> finish());
        findViewById(R.id.vocab_detail_speak).setOnClickListener(v -> {
            if (current != null) speak(current.english);
        });
        findViewById(R.id.vocab_detail_speak_example).setOnClickListener(v -> {
            if (current != null && !current.example.isEmpty()) speak(current.example);
        });
        findViewById(R.id.vocab_detail_mark_memorized).setOnClickListener(v -> toggleMemorized());
        findViewById(R.id.vocab_detail_edit).setOnClickListener(v ->
                startActivity(EditFormActivity.word(this, topicId, wordId)));
        findViewById(R.id.vocab_detail_delete).setOnClickListener(v -> confirmDelete());

        tts = new TextToSpeech(getApplicationContext(), status -> {
            if (isDestroyed()) return;
            if (status == TextToSpeech.SUCCESS && tts != null) {
                int res = tts.setLanguage(Locale.ENGLISH);
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    @Override protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        super.onDestroy();
    }

    private void load() {
        DatabaseExecutor.submit(() -> new VocabularyRepository(this).get(wordId, UserSession.id(this)), (word, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (error != null || word == null) { finish(); return; }
            current = word;
            bind(word);
        });
    }

    private void bind(Vocabulary word) {
        ((TextView) findViewById(R.id.vocab_detail_english)).setText(word.english);
        TextView phonetic = findViewById(R.id.vocab_detail_phonetic);
        if (word.phonetic == null || word.phonetic.trim().isEmpty()) {
            phonetic.setVisibility(View.GONE);
        } else {
            phonetic.setVisibility(View.VISIBLE);
            phonetic.setText(word.phonetic);
        }
        ((TextView) findViewById(R.id.vocab_detail_vietnamese)).setText(word.vietnamese);

        TextView statusView = findViewById(R.id.vocab_detail_status);
        MaterialButton markBtn = findViewById(R.id.vocab_detail_mark_memorized);
        if ("memorized".equals(word.status)) {
            statusView.setText(R.string.status_memorized);
            statusView.setBackgroundResource(R.drawable.bg_pill_green);
            statusView.setTextColor(ContextCompat.getColor(this, R.color.color_green_text));
            markBtn.setText(R.string.vocab_detail_btn_learning);
        } else if ("learning".equals(word.status)) {
            statusView.setText(R.string.status_learning);
            statusView.setBackgroundResource(R.drawable.bg_pill_orange);
            statusView.setTextColor(ContextCompat.getColor(this, R.color.color_amber_accent));
            markBtn.setText(R.string.vocab_detail_btn_memorized);
        } else {
            statusView.setText(R.string.status_new);
            statusView.setBackgroundResource(R.drawable.bg_pill_gray);
            statusView.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            markBtn.setText(R.string.vocab_detail_btn_memorized);
        }

        View exCard = findViewById(R.id.vocab_detail_example_card);
        if (word.example == null || word.example.trim().isEmpty()) {
            exCard.setVisibility(View.GONE);
        } else {
            exCard.setVisibility(View.VISIBLE);
            ((TextView) findViewById(R.id.vocab_detail_example)).setText("\"" + word.example + "\"");
            TextView tr = findViewById(R.id.vocab_detail_translation);
            if (word.translation == null || word.translation.trim().isEmpty()) {
                tr.setVisibility(View.GONE);
            } else {
                tr.setVisibility(View.VISIBLE);
                tr.setText(word.translation);
            }
        }
    }

    private void toggleMemorized() {
        if (current == null) return;
        String nextRating = "memorized".equals(current.status) ? "hard" : "remembered";
        long now = System.currentTimeMillis();
        DatabaseExecutor.submit(() -> new LearningRepository(this).rateOnce(UserSession.id(this), wordId, nextRating, now, "flashcard"),
                (ok, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) Toast.makeText(this, R.string.error_db, Toast.LENGTH_SHORT).show();
                    else load();
                });
    }

    private void confirmDelete() {
        if (current == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_delete_vocab_title)
                .setMessage(getString(R.string.dialog_delete_vocab_msg_format, current.english))
                .setNegativeButton(R.string.dialog_delete_cancel, null)
                .setPositiveButton(R.string.dialog_delete_confirm, (d, w) -> DatabaseExecutor.submit(() -> {
                    new VocabularyRepository(this).delete(wordId);
                    return true;
                }, (ok, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) Toast.makeText(this, R.string.error_db, Toast.LENGTH_SHORT).show();
                    else finish();
                })).show();
    }

    private void speak(String text) {
        if (!ttsReady || tts == null) {
            Toast.makeText(this, R.string.vocab_detail_tts_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vocab-detail");
    }
}
