package com.lexilearn.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.QuizRepository;
import com.lexilearn.app.data.repository.TopicRepository;
import com.lexilearn.app.data.repository.VocabularyRepository;
import com.lexilearn.app.domain.QuizGenerator;
import com.lexilearn.app.model.Topic;
import com.lexilearn.app.model.Vocabulary;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Quiz setup, questions and persisted result. In-progress questions are restored from saved state. */
public final class QuizActivity extends AppCompatActivity {
    private static final String[] FORMATS = {QuizGenerator.EN_VI, QuizGenerator.VI_EN, QuizGenerator.MIXED};
    private static final String STATE_QUESTIONS = "questions", STATE_STAGE = "stage", STATE_INDEX = "index";
    private static final String STATE_STARTED = "started", STATE_COMPLETED = "completed", STATE_ATTEMPT = "attempt";
    private static final String STATE_TOPIC_NAME = "topic_name", STATE_FORMAT = "format", STATE_TOKEN = "token";
    private long topicId, startedAt, completedAt, attemptId;
    private String topicName, selectedFormat, clientToken;
    private int stage, index, capacity;
    private ArrayList<QuizGenerator.Question> questions = new ArrayList<>();
    private List<QuizGenerator.Word> words = new ArrayList<>();
    private View setup, play, result;
    private TextView title, message, topic, progress, questionText, score, accuracy;
    private ChipGroup formatChips;
    private Spinner count;
    private LinearLayout options;
    private LinearProgressIndicator progressBar;
    private MaterialButton start, next;
    private ProgressBar loading;
    private int formatIndex = 0;

    public static Intent intent(Context context, long topicId) {
        return new Intent(context, QuizActivity.class).putExtra(TopicDetailActivity.EXTRA_TOPIC_ID, topicId);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_quiz);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.quiz_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
        });
        topicId = getIntent().getLongExtra(TopicDetailActivity.EXTRA_TOPIC_ID, -1);
        if (topicId < 1) { finish(); return; }
        setup = findViewById(R.id.quiz_setup); play = findViewById(R.id.quiz_play); result = findViewById(R.id.quiz_result);
        title = findViewById(R.id.quiz_title); message = findViewById(R.id.quiz_message);
        topic = findViewById(R.id.quiz_topic); progress = findViewById(R.id.quiz_progress);
        progressBar = findViewById(R.id.quiz_progress_bar);
        questionText = findViewById(R.id.quiz_question); score = findViewById(R.id.quiz_score);
        accuracy = findViewById(R.id.quiz_accuracy); loading = findViewById(R.id.quiz_loading);
        formatChips = findViewById(R.id.quiz_format_chips); count = findViewById(R.id.quiz_count);
        options = findViewById(R.id.quiz_options); start = findViewById(R.id.quiz_start); next = findViewById(R.id.quiz_next);
        findViewById(R.id.quiz_back).setOnClickListener(v -> finish());
        formatChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.quiz_fmt_vi_en) formatIndex = 1;
            else if (id == R.id.quiz_fmt_mixed) formatIndex = 2;
            else formatIndex = 0;
            updateCount();
        });
        start.setOnClickListener(v -> startQuiz());
        next.setOnClickListener(v -> advance());
        findViewById(R.id.quiz_review).setOnClickListener(v -> startActivity(QuizHistoryActivity.review(this, attemptId)));
        findViewById(R.id.quiz_retry).setOnClickListener(v -> { stage = 0; questions.clear(); loadSetup(); });
        findViewById(R.id.quiz_home).setOnClickListener(v -> finish());
        if (state != null) {
            stage = state.getInt(STATE_STAGE); index = state.getInt(STATE_INDEX);
            startedAt = state.getLong(STATE_STARTED); completedAt = state.getLong(STATE_COMPLETED);
            attemptId = state.getLong(STATE_ATTEMPT); topicName = state.getString(STATE_TOPIC_NAME);
            selectedFormat = state.getString(STATE_FORMAT);
            clientToken = state.getString(STATE_TOKEN);
            Object saved = state.getSerializable(STATE_QUESTIONS);
            if (saved instanceof ArrayList) questions = (ArrayList<QuizGenerator.Question>) saved;
        }
        if (stage == 1 && !questions.isEmpty()) { loading.setVisibility(View.GONE); showQuestion(); }
        else if (stage == 2 && !questions.isEmpty()) { loading.setVisibility(View.GONE); persist(); }
        else if (stage == 3 && attemptId > 0) { loading.setVisibility(View.GONE); showResult(); }
        else { stage = 0; loadSetup(); }
    }

    private void loadSetup() {
        loading.setVisibility(View.VISIBLE);
        DatabaseExecutor.submit(() -> {
            Topic current = new TopicRepository(this).get(topicId, UserSession.id(this));
            List<Vocabulary> vocabulary = new VocabularyRepository(this).list(topicId, UserSession.id(this), "", "all");
            return new SetupData(current, vocabulary);
        }, (data, error) -> {
            if (isFinishing() || isDestroyed() || stage != 0) return;
            loading.setVisibility(View.GONE);
            if (error != null || data.topic == null) { showError(R.string.error_db); return; }
            topicName = data.topic.name;
            words = new ArrayList<>();
            for (Vocabulary value : data.vocabulary) words.add(new QuizGenerator.Word(value.id,value.english,value.vietnamese));
            showSetup();
        });
    }

    private void showSetup() {
        title.setText(R.string.quiz_setup_title);
        setup.setVisibility(View.VISIBLE); play.setVisibility(View.GONE); result.setVisibility(View.GONE);
        message.setVisibility(View.GONE);
        topic.setText(topicName == null ? "" : topicName);
        updateCount();
    }

    private void updateCount() {
        if (count == null) return;
        capacity = QuizGenerator.capacity(words, FORMATS[formatIndex]);
        List<Integer> choices = new ArrayList<>();
        for (int i = 1; i <= capacity; i++) choices.add(i);
        count.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, choices));
        if (capacity >= 10) count.setSelection(9);
        else if (capacity > 0) count.setSelection(capacity - 1);
        start.setEnabled(capacity > 0);
        if (stage == 0) {
            if (capacity == 0) showError(R.string.quiz_setup_not_enough_words);
            else message.setVisibility(View.GONE);
        }
    }

    private void startQuiz() {
        if (capacity < 1 || count.getSelectedItem() == null) return;
        selectedFormat = FORMATS[formatIndex];
        int total = (Integer) count.getSelectedItem();
        try { questions = new ArrayList<>(QuizGenerator.generate(words,total,selectedFormat,new Random())); }
        catch (IllegalArgumentException exception) { showError(R.string.quiz_setup_not_enough_words); return; }
        startedAt = System.currentTimeMillis(); attemptId = 0; index = 0; stage = 1;
        clientToken = java.util.UUID.randomUUID().toString();
        showQuestion();
    }

    private void showQuestion() {
        if (questions.isEmpty()) { stage = 0; loadSetup(); return; }
        setup.setVisibility(View.GONE); play.setVisibility(View.VISIBLE); result.setVisibility(View.GONE);
        title.setText(R.string.quiz_title); message.setVisibility(View.GONE);
        QuizGenerator.Question current = questions.get(index);
        progress.setText(getString(R.string.quiz_progress_format, index + 1, questions.size()));
        progressBar.setProgressCompat((int) (100L * (index + 1) / Math.max(1, questions.size())), true);
        questionText.setText(current.text);
        renderOptionCards(current);
        next.setEnabled(current.selected >= 0);
        next.setText(index == questions.size() - 1 ? R.string.quiz_btn_finish : R.string.quiz_btn_next);
    }

    private void renderOptionCards(QuizGenerator.Question current) {
        options.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < 4; i++) {
            final int choice = i;
            View row = inflater.inflate(R.layout.item_quiz_option, options, false);
            TextView letter = row.findViewById(R.id.quiz_option_letter);
            TextView text = row.findViewById(R.id.quiz_option_text);
            letter.setText(String.valueOf((char) ('A' + i)));
            text.setText(current.options[i]);
            boolean selected = current.selected == i;
            row.setBackgroundResource(selected ? R.drawable.bg_option_selected : R.drawable.bg_option_card);
            letter.setBackgroundResource(selected ? R.drawable.bg_circle_indigo : R.drawable.bg_circle_indigo_light);
            letter.setTextColor(ContextCompat.getColor(this, selected ? R.color.white : R.color.indigo_500));
            row.setOnClickListener(v -> {
                current.selected = choice;
                renderOptionCards(current);
                next.setEnabled(true);
            });
            options.addView(row);
        }
    }

    private void advance() {
        if (questions.get(index).selected < 0) return;
        if (index + 1 < questions.size()) { index++; showQuestion(); return; }
        completedAt = System.currentTimeMillis(); stage = 2; persist();
    }

    private void persist() {
        setup.setVisibility(View.GONE); play.setVisibility(View.GONE); result.setVisibility(View.GONE);
        loading.setVisibility(View.VISIBLE); message.setVisibility(View.GONE);
        DatabaseExecutor.submit(() -> new QuizRepository(this).save(UserSession.id(this),topicId,topicName,selectedFormat,clientToken,
                questions,startedAt,completedAt), (saved,error) -> {
            if (isFinishing() || isDestroyed() || stage != 2) return;
            loading.setVisibility(View.GONE);
            if (error != null) { stage = 1; index = questions.size()-1; showQuestion(); showError(R.string.error_db); return; }
            attemptId = saved; stage = 3; showResult();
        });
    }

    private void showResult() {
        setup.setVisibility(View.GONE); play.setVisibility(View.GONE); result.setVisibility(View.VISIBLE);
        title.setText(R.string.quiz_result_title); message.setVisibility(View.GONE);
        int correct = 0;
        for (QuizGenerator.Question value : questions) if (value.selected == value.correct) correct++;
        score.setText(getString(R.string.quiz_result_score_format,correct,questions.size()));
        accuracy.setText(getString(R.string.quiz_result_accuracy_format,100*correct/questions.size()));
    }

    private void showError(int resource) { message.setText(resource); message.setVisibility(View.VISIBLE); }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt(STATE_STAGE,stage); out.putInt(STATE_INDEX,index); out.putLong(STATE_STARTED,startedAt);
        out.putLong(STATE_COMPLETED,completedAt); out.putLong(STATE_ATTEMPT,attemptId);
        out.putString(STATE_TOPIC_NAME,topicName); out.putString(STATE_FORMAT,selectedFormat);
        out.putString(STATE_TOKEN,clientToken);
        out.putSerializable(STATE_QUESTIONS,questions);
        super.onSaveInstanceState(out);
    }

    private static final class SetupData {
        final Topic topic; final List<Vocabulary> vocabulary;
        SetupData(Topic topic, List<Vocabulary> vocabulary) { this.topic = topic; this.vocabulary = vocabulary; }
    }
}
