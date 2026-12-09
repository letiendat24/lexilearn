package com.lexilearn.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.TopicRepository;
import com.lexilearn.app.data.repository.VocabularyRepository;
import com.lexilearn.app.model.Topic;
import com.lexilearn.app.model.Vocabulary;
import com.lexilearn.app.ui.common.SegmentedProgressBar;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.List;
import java.util.Locale;

public final class TopicDetailActivity extends AppCompatActivity {
    public static final String EXTRA_TOPIC_ID = "topic_id";
    private long topicId;
    private int requestVersion;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private final Runnable searchTask = this::loadWords;
    private Topic topic;
    private TopicRepository topics;
    private VocabularyRepository words;
    private ImageView iconView;
    private TextView title, description, progress, message, legendMemorized, legendLearning, legendNew;
    private SegmentedProgressBar segmentedBar;
    private EditText search;
    private ChipGroup filterChips;
    private Chip chipAll, chipNew, chipLearning, chipMemorized;
    private RecyclerView list;
    private ProgressBar loading;
    private String selectedStatus = "all";
    private TextToSpeech tts;
    private boolean ttsReady;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_topic_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detail_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        topicId = getIntent().getLongExtra(EXTRA_TOPIC_ID, -1);
        if (topicId < 1) { finish(); return; }

        topics = new TopicRepository(this);
        words = new VocabularyRepository(this);
        iconView = findViewById(R.id.detail_icon);
        title = findViewById(R.id.detail_title);
        description = findViewById(R.id.detail_description);
        progress = findViewById(R.id.detail_progress);
        segmentedBar = findViewById(R.id.detail_segmented_bar);
        legendMemorized = findViewById(R.id.detail_legend_memorized);
        legendLearning = findViewById(R.id.detail_legend_learning);
        legendNew = findViewById(R.id.detail_legend_new);
        message = findViewById(R.id.detail_message);
        search = findViewById(R.id.vocab_search);
        filterChips = findViewById(R.id.vocab_filter_chips);
        chipAll = findViewById(R.id.vocab_chip_all);
        chipNew = findViewById(R.id.vocab_chip_new);
        chipLearning = findViewById(R.id.vocab_chip_learning);
        chipMemorized = findViewById(R.id.vocab_chip_memorized);
        list = findViewById(R.id.vocab_list);
        loading = findViewById(R.id.detail_loading);
        list.setLayoutManager(new LinearLayoutManager(this));

        filterChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.vocab_chip_new) selectedStatus = "new";
            else if (id == R.id.vocab_chip_learning) selectedStatus = "learning";
            else if (id == R.id.vocab_chip_memorized) selectedStatus = "memorized";
            else selectedStatus = "all";
            loadWords();
        });

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchHandler.removeCallbacks(searchTask);
                searchHandler.postDelayed(searchTask, 250);
            }
            public void afterTextChanged(Editable e) { }
        });

        findViewById(R.id.detail_back).setOnClickListener(v -> finish());
        findViewById(R.id.detail_menu).setOnClickListener(this::showOverflowMenu);
        findViewById(R.id.vocab_add).setOnClickListener(v -> startActivity(EditFormActivity.word(this, topicId, 0)));
        findViewById(R.id.detail_flashcard).setOnClickListener(v -> startActivity(FlashcardActivity.intent(this, topicId)));
        findViewById(R.id.detail_quiz).setOnClickListener(v -> startActivity(QuizActivity.intent(this, topicId)));
        findViewById(R.id.detail_quiz_history).setOnClickListener(v -> startActivity(QuizHistoryActivity.history(this)));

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
        if (topics != null) {
            loadTopic();
            loadWords();
        }
    }

    @Override protected void onDestroy() {
        searchHandler.removeCallbacks(searchTask);
        requestVersion++;
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        super.onDestroy();
    }

    private void showOverflowMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.btn_edit);
        menu.getMenu().add(0, 2, 1, R.string.btn_delete);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) startActivity(EditFormActivity.topic(this, topicId));
            else if (item.getItemId() == 2) confirmDeleteTopic();
            return true;
        });
        menu.show();
    }

    private void loadTopic() {
        DatabaseExecutor.submit(() -> {
            Topic t = topics.get(topicId, UserSession.id(this));
            List<Vocabulary> allWords = t == null ? java.util.Collections.emptyList()
                    : words.list(topicId, UserSession.id(this), "", "all");
            return new TopicStats(t, allWords);
        }, (result, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (error != null) { showError(R.string.error_db); return; }
            if (result.topic == null) { finish(); return; }
            topic = result.topic;
            iconView.setImageResource(TopicAppearance.iconRes(topic.icon));
            iconView.setBackground(TopicAppearance.background(topic.color));
            title.setText(topic.name);
            if (topic.description == null || topic.description.trim().isEmpty()) {
                description.setVisibility(View.GONE);
            } else {
                description.setVisibility(View.VISIBLE);
                description.setText(topic.description);
            }
            int total = result.allWords.size();
            int mem = 0, learn = 0, fresh = 0;
            for (Vocabulary w : result.allWords) {
                if ("memorized".equals(w.status)) mem++;
                else if ("learning".equals(w.status)) learn++;
                else fresh++;
            }
            int pct = total == 0 ? 0 : (int) (100L * mem / total);
            progress.setText(getString(R.string.topic_detail_progress_format, mem, total, pct));
            segmentedBar.setCounts(mem, learn, fresh);
            legendMemorized.setText("● " + getString(R.string.topic_detail_legend_memorized, mem));
            legendLearning.setText("● " + getString(R.string.topic_detail_legend_learning, learn));
            legendNew.setText("● " + getString(R.string.topic_detail_legend_new, fresh));

            chipAll.setText(getString(R.string.topic_detail_filter_all) + " (" + total + ")");
            chipNew.setText(getString(R.string.topic_detail_filter_new) + " (" + fresh + ")");
            chipLearning.setText(getString(R.string.topic_detail_filter_learning) + " (" + learn + ")");
            chipMemorized.setText(getString(R.string.topic_detail_filter_memorized) + " (" + mem + ")");
        });
    }

    private void loadWords() {
        if (search == null) return;
        int version = ++requestVersion;
        String query = search.getText().toString();
        String status = selectedStatus;
        loading.setVisibility(View.VISIBLE);
        message.setVisibility(View.GONE);
        DatabaseExecutor.submit(() -> words.list(topicId, UserSession.id(this), query, status), (items, error) -> {
            if (version != requestVersion || isFinishing() || isDestroyed()) return;
            loading.setVisibility(View.GONE);
            if (error != null) { list.setAdapter(null); showError(R.string.error_db); return; }
            list.setAdapter(new VocabularyAdapter(items, this::openWordDetail, word -> speak(word.english)));
            if (items.isEmpty()) {
                message.setText(query.trim().isEmpty() && "all".equals(status)
                        ? R.string.topic_detail_vocab_empty_title
                        : R.string.phase2_no_search_results);
                message.setVisibility(View.VISIBLE);
            }
        });
    }

    private void openWordDetail(Vocabulary word) {
        String topicName = topic != null ? topic.name : "";
        startActivity(VocabularyDetailActivity.intent(this, topicId, word.id, topicName));
    }

    private void speak(String word) {
        if (!ttsReady || tts == null) {
            Toast.makeText(this, R.string.vocab_detail_tts_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        tts.speak(word, TextToSpeech.QUEUE_FLUSH, null, "topic-detail-word");
    }

    private void confirmDeleteTopic() {
        if (topic == null) return;
        if (topic.wordCount > 0) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.dialog_delete_topic_title)
                    .setMessage(getString(R.string.topic_detail_delete_error_has_words, topic.wordCount))
                    .setPositiveButton(R.string.btn_ok, null)
                    .show();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_delete_topic_title)
                .setMessage(getString(R.string.dialog_delete_topic_msg_format, topic.name))
                .setNegativeButton(R.string.dialog_delete_cancel, null)
                .setPositiveButton(R.string.dialog_delete_confirm, (d, w) -> DatabaseExecutor.submit(() -> {
                    topics.delete(topicId);
                    return true;
                }, (ok, error) -> {
                    if (error != null) showError(error instanceof IllegalStateException ? R.string.phase2_topic_has_words : R.string.error_db);
                    else finish();
                })).show();
    }

    private void showError(int stringId) {
        message.setText(stringId);
        message.setVisibility(View.VISIBLE);
    }

    private static final class TopicStats {
        final Topic topic;
        final List<Vocabulary> allWords;
        TopicStats(Topic topic, List<Vocabulary> allWords) { this.topic = topic; this.allWords = allWords; }
    }
}
