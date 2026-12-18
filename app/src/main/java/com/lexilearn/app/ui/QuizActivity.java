package com.lexilearn.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Chronometer;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.lexilearn.app.MainActivity;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.QuizRepository;
import com.lexilearn.app.data.repository.TopicRepository;
import com.lexilearn.app.data.repository.VocabularyRepository;
import com.lexilearn.app.domain.QuizGenerator;
import com.lexilearn.app.domain.QuizDuration;
import com.lexilearn.app.model.Topic;
import com.lexilearn.app.model.Vocabulary;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Quiz setup, questions and persisted result. In-progress questions are restored from saved state. */
public final class QuizActivity extends AppCompatActivity {
    private static final int SETUP = 0, PLAYING = 1, SAVING = 2, RESULT = 3;
    private static final String[] FORMATS = {QuizGenerator.EN_VI, QuizGenerator.VI_EN, QuizGenerator.MIXED};
    private static final String STATE_QUESTIONS = "questions", STATE_STAGE = "stage", STATE_INDEX = "index";
    private static final String STATE_STARTED = "started", STATE_COMPLETED = "completed", STATE_ATTEMPT = "attempt";
    private static final String STATE_TOPIC_NAME = "topic_name", STATE_FORMAT = "format", STATE_TOKEN = "token";
    private static final String STATE_TOPIC = "topic_id", STATE_USER = "user_id";
    private static final String STATE_FORMAT_INDEX = "format_index", STATE_COUNT = "question_count";
    private long topicId, userId, startedAt, completedAt, attemptId;
    private String topicName, selectedFormat, clientToken;
    private int stage, index, capacity;
    private ArrayList<QuizGenerator.Question> questions = new ArrayList<>();
    private List<QuizGenerator.Word> words = new ArrayList<>();
    private View setup, play, result, back, history, reload, changeTopic;
    private TextView title, message, topic, progress, questionText, score, accuracy, duration;
    private Chronometer timer;
    private ChipGroup formatChips;
    private Spinner count;
    private LinearLayout options;
    private LinearProgressIndicator progressBar;
    private MaterialButton start, next, review;
    private ProgressBar loading;
    private int formatIndex = 0;
    private int requestedCount = 10;
    private boolean setupReady;
    private AlertDialog exitDialog, topicDialog;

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
        userId = UserSession.id(this);
        if (state != null) {
            topicId = state.getLong(STATE_TOPIC, topicId); userId = state.getLong(STATE_USER, userId);
            formatIndex = state.getInt(STATE_FORMAT_INDEX, 0); requestedCount = state.getInt(STATE_COUNT, 10);
            stage = state.getInt(STATE_STAGE); index = state.getInt(STATE_INDEX);
            startedAt = state.getLong(STATE_STARTED); completedAt = state.getLong(STATE_COMPLETED);
            attemptId = state.getLong(STATE_ATTEMPT); topicName = state.getString(STATE_TOPIC_NAME);
            selectedFormat = state.getString(STATE_FORMAT); clientToken = state.getString(STATE_TOKEN);
            Object saved = state.getSerializable(STATE_QUESTIONS);
            if (saved instanceof ArrayList) questions = (ArrayList<QuizGenerator.Question>) saved;
        }
        setup = findViewById(R.id.quiz_setup); play = findViewById(R.id.quiz_play); result = findViewById(R.id.quiz_result);
        title = findViewById(R.id.quiz_title); message = findViewById(R.id.quiz_message);
        topic = findViewById(R.id.quiz_topic); progress = findViewById(R.id.quiz_progress);
        progressBar = findViewById(R.id.quiz_progress_bar);
        questionText = findViewById(R.id.quiz_question); score = findViewById(R.id.quiz_score);
        accuracy = findViewById(R.id.quiz_accuracy); loading = findViewById(R.id.quiz_loading);
        duration = findViewById(R.id.quiz_duration); timer = findViewById(R.id.quiz_timer);
        timer.setFormat(getString(R.string.quiz_timer_format));
        formatChips = findViewById(R.id.quiz_format_chips); count = findViewById(R.id.quiz_count);
        options = findViewById(R.id.quiz_options); start = findViewById(R.id.quiz_start); next = findViewById(R.id.quiz_next);
        back = findViewById(R.id.quiz_back); history = findViewById(R.id.quiz_history);
        reload = findViewById(R.id.quiz_reload); changeTopic = findViewById(R.id.quiz_change_topic);
        back.setOnClickListener(v -> requestExit());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { requestExit(); }
        });
        history.setOnClickListener(v -> startActivity(QuizHistoryActivity.history(this)));
        reload.setOnClickListener(v -> loadSetup());
        changeTopic.setOnClickListener(v -> chooseTopic());
        count.setSaveEnabled(false);
        formatChips.check(formatIndex == 1 ? R.id.quiz_fmt_vi_en : formatIndex == 2 ? R.id.quiz_fmt_mixed : R.id.quiz_fmt_en_vi);
        formatChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            rememberCount();
            int id = checkedIds.get(0);
            if (id == R.id.quiz_fmt_vi_en) formatIndex = 1;
            else if (id == R.id.quiz_fmt_mixed) formatIndex = 2;
            else formatIndex = 0;
            updateCount();
        });
        start.setOnClickListener(v -> startQuiz());
        next.setOnClickListener(v -> advance());
        review = findViewById(R.id.quiz_review);
        review.setOnClickListener(v -> startActivity(QuizHistoryActivity.review(this, attemptId)));
        findViewById(R.id.quiz_retry).setOnClickListener(v -> { stage = SETUP; questions.clear(); loadSetup(); });
        findViewById(R.id.quiz_home).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        });
        if (stage == PLAYING && !questions.isEmpty()) { loading.setVisibility(View.GONE); showQuestion(); }
        else if (stage == SAVING && !questions.isEmpty()) persist();
        else if (stage == RESULT && attemptId > 0 && !questions.isEmpty()) { loading.setVisibility(View.GONE); showResult(); }
        else { stage = SETUP; loadSetup(); }
    }

    private void loadSetup() {
        timer.stop();
        setupReady = false;
        changeTopic.setEnabled(true);
        title.setText(R.string.quiz_setup_title);
        setup.setVisibility(View.GONE); play.setVisibility(View.GONE); result.setVisibility(View.GONE);
        message.setVisibility(View.GONE); reload.setVisibility(View.GONE);
        history.setVisibility(View.VISIBLE); back.setEnabled(true);
        loading.setVisibility(View.VISIBLE);
        final long requestedTopic = topicId;
        DatabaseExecutor.submit(() -> {
            Topic current = new TopicRepository(this).get(requestedTopic, userId);
            List<Vocabulary> vocabulary = new VocabularyRepository(this).list(requestedTopic, userId, "", "all");
            return new SetupData(current, vocabulary);
        }, (data, error) -> {
            if (isFinishing() || isDestroyed() || stage != SETUP || topicId != requestedTopic) return;
            loading.setVisibility(View.GONE);
            if (error != null || data.topic == null) {
                showError(error != null ? R.string.error_db : R.string.error_no_data);
                reload.setVisibility(View.VISIBLE); return;
            }
            topicName = data.topic.name;
            words = new ArrayList<>();
            for (Vocabulary value : data.vocabulary) words.add(new QuizGenerator.Word(value.id,value.english,value.vietnamese));
            setupReady = true;
            showSetup();
        });
    }

    private void chooseTopic() {
        if (stage != SETUP || !setupReady) return;
        changeTopic.setEnabled(false);
        DatabaseExecutor.submit(() -> new TopicRepository(this).list("", userId), (topics, error) -> {
            if (isFinishing() || isDestroyed() || stage != SETUP) return;
            changeTopic.setEnabled(true);
            if (error != null) { showError(R.string.error_db); return; }
            String[] names = new String[topics.size()];
            int checked = -1;
            for (int i = 0; i < topics.size(); i++) {
                names[i] = topics.get(i).name;
                if (topics.get(i).id == topicId) checked = i;
            }
            topicDialog = new MaterialAlertDialogBuilder(this).setTitle(R.string.quiz_setup_topic_label)
                    .setSingleChoiceItems(names, checked, (dialog, which) -> {
                        rememberCount(); topicId = topics.get(which).id; dialog.dismiss(); loadSetup();
                    }).setNegativeButton(R.string.btn_cancel, null).show();
        });
    }

    private void requestExit() {
        if (stage == SAVING) return;
        if (stage != PLAYING) { finish(); return; }
        if (exitDialog != null && exitDialog.isShowing()) return;
        exitDialog = new MaterialAlertDialogBuilder(this).setTitle(R.string.quiz_exit_title)
                .setMessage(R.string.quiz_exit_message)
                .setNegativeButton(R.string.quiz_exit_continue, null)
                .setPositiveButton(R.string.quiz_exit_confirm, (dialog, which) -> finish()).show();
    }

    private void showSetup() {
        title.setText(R.string.quiz_setup_title);
        setup.setVisibility(View.VISIBLE); play.setVisibility(View.GONE); result.setVisibility(View.GONE);
        message.setVisibility(View.GONE);
        topic.setText(topicName == null ? "" : topicName);
        updateCount();
    }

    private void updateCount() {
        if (count == null || !setupReady || stage != SETUP) return;
        capacity = QuizGenerator.capacity(words, FORMATS[formatIndex]);
        List<Integer> choices = new ArrayList<>();
        for (int i = 1; i <= capacity; i++) choices.add(i);
        count.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, choices));
        if (capacity > 0) count.setSelection(Math.min(Math.max(1, requestedCount), capacity) - 1);
        count.setEnabled(capacity > 0);
        start.setEnabled(capacity > 0);
        if (stage == SETUP) {
            if (capacity == 0) showError(R.string.quiz_setup_not_enough_words);
            else message.setVisibility(View.GONE);
        }
    }

    private void rememberCount() {
        if (count != null && count.getSelectedItem() instanceof Integer) requestedCount = (Integer) count.getSelectedItem();
    }

    private void startQuiz() {
        if (stage != SETUP || !setupReady || capacity < 1 || count.getSelectedItem() == null) return;
        rememberCount();
        selectedFormat = FORMATS[formatIndex];
        int total = (Integer) count.getSelectedItem();
        try { questions = new ArrayList<>(QuizGenerator.generate(words,total,selectedFormat,new Random())); }
        catch (IllegalArgumentException exception) { showError(R.string.quiz_setup_not_enough_words); return; }
        startedAt = System.currentTimeMillis(); completedAt = 0; attemptId = 0; index = 0; stage = PLAYING;
        clientToken = java.util.UUID.randomUUID().toString();
        showQuestion();
    }

    private void showQuestion() {
        if (questions.isEmpty()) { stage = SETUP; loadSetup(); return; }
        back.setEnabled(true); history.setVisibility(View.GONE);
        setup.setVisibility(View.GONE); play.setVisibility(View.VISIBLE); result.setVisibility(View.GONE);
        title.setText(R.string.quiz_title); message.setVisibility(View.GONE);
        startTimer();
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
            row.setSelected(selected);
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
        if (stage != PLAYING || questions.isEmpty()) return;
        if (questions.get(index).selected < 0) return;
        if (index + 1 < questions.size()) { index++; showQuestion(); return; }
        completedAt = Math.max(startedAt, System.currentTimeMillis()); stage = SAVING; persist();
    }

    private void persist() {
        timer.stop();
        back.setEnabled(false); history.setVisibility(View.GONE);
        title.setText(R.string.quiz_saving);
        setup.setVisibility(View.GONE); play.setVisibility(View.GONE); result.setVisibility(View.GONE);
        loading.setVisibility(View.VISIBLE); message.setVisibility(View.GONE);
        DatabaseExecutor.submit(() -> new QuizRepository(this).save(userId,topicId,topicName,selectedFormat,clientToken,
                questions,startedAt,completedAt), (saved,error) -> {
            if (isFinishing() || isDestroyed() || stage != SAVING) return;
            loading.setVisibility(View.GONE);
            if (error != null) { stage = PLAYING; index = questions.size()-1; showQuestion(); showError(R.string.quiz_save_error); return; }
            attemptId = saved; stage = RESULT; showResult();
        });
    }

    private void showResult() {
        timer.stop();
        review.setEnabled(true);
        back.setEnabled(true); history.setVisibility(View.VISIBLE);
        setup.setVisibility(View.GONE); play.setVisibility(View.GONE); result.setVisibility(View.VISIBLE);
        title.setText(R.string.quiz_result_title); message.setVisibility(View.GONE);
        int correct = 0;
        for (QuizGenerator.Question value : questions) if (value.selected == value.correct) correct++;
        score.setText(getString(R.string.quiz_result_score_format,correct,questions.size()));
        accuracy.setText(getString(R.string.quiz_result_accuracy_format,100*correct/questions.size()));
        duration.setText(getString(R.string.quiz_duration_format, QuizDuration.format(completedAt - startedAt)));
    }

    private void startTimer() {
        timer.setBase(SystemClock.elapsedRealtime() - Math.max(0, System.currentTimeMillis() - startedAt));
        timer.start();
    }

    @Override protected void onStart() {
        super.onStart();
        if (stage == PLAYING && timer != null) startTimer();
    }

    @Override protected void onResume() {
        super.onResume();
        if (stage != RESULT || attemptId < 1) return;
        long savedId = attemptId;
        DatabaseExecutor.submit(() -> new QuizRepository(this).attempt(savedId, userId), (attempt, error) -> {
            if (isFinishing() || isDestroyed() || stage != RESULT || attemptId != savedId || error != null) return;
            review.setEnabled(attempt != null);
            if (attempt == null) showError(R.string.quiz_result_history_deleted);
        });
    }

    @Override protected void onStop() {
        if (timer != null) timer.stop();
        super.onStop();
    }

    private void showError(int resource) { message.setText(resource); message.setVisibility(View.VISIBLE); }

    @Override protected void onSaveInstanceState(Bundle out) {
        rememberCount();
        out.putLong(STATE_TOPIC, topicId); out.putLong(STATE_USER, userId);
        out.putInt(STATE_FORMAT_INDEX, formatIndex); out.putInt(STATE_COUNT, requestedCount);
        out.putInt(STATE_STAGE,stage); out.putInt(STATE_INDEX,index); out.putLong(STATE_STARTED,startedAt);
        out.putLong(STATE_COMPLETED,completedAt); out.putLong(STATE_ATTEMPT,attemptId);
        out.putString(STATE_TOPIC_NAME,topicName); out.putString(STATE_FORMAT,selectedFormat);
        out.putString(STATE_TOKEN,clientToken);
        out.putSerializable(STATE_QUESTIONS,questions);
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        if (exitDialog != null) exitDialog.dismiss();
        if (topicDialog != null) topicDialog.dismiss();
        super.onDestroy();
    }

    private static final class SetupData {
        final Topic topic; final List<Vocabulary> vocabulary;
        SetupData(Topic topic, List<Vocabulary> vocabulary) { this.topic = topic; this.vocabulary = vocabulary; }
    }
}
