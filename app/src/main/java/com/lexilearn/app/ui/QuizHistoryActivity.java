package com.lexilearn.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.QuizRepository;
import com.lexilearn.app.domain.QuizDuration;
import com.lexilearn.app.domain.QuizGenerator;
import com.lexilearn.app.model.QuizAttempt;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.text.Collator;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/** Reads completed quiz snapshots, including after source vocabulary is edited or deleted. */
public final class QuizHistoryActivity extends AppCompatActivity {
    private static final String EXTRA_ATTEMPT = "attempt_id";
    private static final String STATE_FILTER = "filter";
    private static final String STATE_TOPIC_FILTER = "topic_filter";
    private long attemptId, userId;
    private int filter;
    private RecyclerView list;
    private ProgressBar loading;
    private TextView title, message, reviewAccuracy, reviewCountsPill, reviewDuration;
    private View reviewHeader, reviewFooter, historyFilters, deleteAll;
    private AlertDialog deleteDialog;
    private boolean historyBusy;
    private Spinner topicFilter;
    private String selectedTopic;
    private List<QuizAttempt> attempts = new ArrayList<>();
    private ChipGroup filterChips;
    private Chip chipAll, chipWrong, chipCorrect;
    private List<QuizGenerator.Question> answers = new ArrayList<>();

    public static Intent history(Context context) { return new Intent(context, QuizHistoryActivity.class); }

    public static Intent review(Context context, long attemptId) {
        return history(context).putExtra(EXTRA_ATTEMPT, attemptId);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_quiz_history);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.history_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        attemptId = getIntent().getLongExtra(EXTRA_ATTEMPT, 0);
        userId = UserSession.id(this);
        if (state != null) filter = state.getInt(STATE_FILTER, 0);
        if (state != null) selectedTopic = state.getString(STATE_TOPIC_FILTER);
        title = findViewById(R.id.history_title);
        message = findViewById(R.id.history_message);
        loading = findViewById(R.id.history_loading);
        list = findViewById(R.id.history_list);
        reviewHeader = findViewById(R.id.history_review_header);
        reviewFooter = findViewById(R.id.history_review_footer);
        reviewAccuracy = findViewById(R.id.history_review_accuracy);
        reviewCountsPill = findViewById(R.id.history_review_counts_pill);
        reviewDuration = findViewById(R.id.history_review_duration);
        historyFilters = findViewById(R.id.history_filters);
        deleteAll = findViewById(R.id.history_delete_all);
        deleteAll.setOnClickListener(v -> confirmDelete(null));
        topicFilter = findViewById(R.id.history_topic_filter);
        topicFilter.setSaveEnabled(false);
        filterChips = findViewById(R.id.history_filter_chips);
        chipAll = findViewById(R.id.review_chip_all);
        chipWrong = findViewById(R.id.review_chip_wrong);
        chipCorrect = findViewById(R.id.review_chip_correct);
        list.setLayoutManager(new LinearLayoutManager(this));

        findViewById(R.id.history_back).setOnClickListener(v -> finish());
        findViewById(R.id.history_close).setOnClickListener(v -> finish());
        findViewById(R.id.history_review_done).setOnClickListener(v -> finish());

        if (attemptId > 0) loadReview();
        else loadHistory();
    }

    private void loadHistory() {
        setHistoryBusy(true);
        loading.setVisibility(View.VISIBLE);
        message.setVisibility(View.GONE);
        DatabaseExecutor.submit(() -> new QuizRepository(this).history(userId), (loaded, error) -> {
            if (isFinishing() || isDestroyed()) return;
            loading.setVisibility(View.GONE);
            if (error != null) { setHistoryBusy(false); showMessage(R.string.error_db); return; }
            attempts = loaded;
            setupTopicFilter();
            setHistoryBusy(false);
        });
    }

    private void setupTopicFilter() {
        // Use saved names so deleted topics remain available in the filter.
        Set<String> names = new HashSet<>();
        for (QuizAttempt attempt : attempts) names.add(attempt.topicName);
        List<String> choices = new ArrayList<>();
        choices.addAll(names);
        choices.sort(Collator.getInstance());
        choices.add(0, getString(R.string.quiz_history_all_topics));
        int selection = selectedTopic == null ? 0 : choices.subList(1, choices.size()).indexOf(selectedTopic) + 1;
        if (selection == 0) selectedTopic = null;
        topicFilter.setOnItemSelectedListener(null);
        topicFilter.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, choices));
        topicFilter.setSelection(selection);
        topicFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedTopic = position == 0 ? null : choices.get(position);
                showAttempts();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        historyFilters.setVisibility(View.VISIBLE);
        showAttempts();
    }

    private void showAttempts() {
        List<QuizAttempt> visible = new ArrayList<>();
        for (QuizAttempt attempt : attempts)
            if (selectedTopic == null || selectedTopic.equals(attempt.topicName)) visible.add(attempt);
        list.setAdapter(new AttemptAdapter(visible));
        if (visible.isEmpty()) showMessage(selectedTopic == null ? R.string.quiz_history_empty_title : R.string.quiz_history_topic_empty);
        else message.setVisibility(View.GONE);
    }

    private void setHistoryBusy(boolean busy) {
        historyBusy = busy;
        topicFilter.setEnabled(!busy);
        deleteAll.setEnabled(!busy && !attempts.isEmpty());
        if (list.getAdapter() != null) list.getAdapter().notifyDataSetChanged();
    }

    private void confirmDelete(QuizAttempt attempt) {
        if (historyBusy || attempts.isEmpty() || deleteDialog != null && deleteDialog.isShowing()) return;
        String detail = attempt == null
                ? getString(R.string.quiz_history_delete_all_message, attempts.size())
                : getString(R.string.quiz_history_delete_message, attempt.topicName, localTime(attempt.completedAt));
        deleteDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(attempt == null ? R.string.quiz_history_delete_all_title : R.string.quiz_history_delete_title)
                .setMessage(detail)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_delete, (dialog, which) -> deleteHistory(attempt)).show();
    }

    private void deleteHistory(QuizAttempt attempt) {
        if (historyBusy) return;
        setHistoryBusy(true);
        loading.setVisibility(View.VISIBLE);
        message.setVisibility(View.GONE);
        Context app = getApplicationContext();
        DatabaseExecutor.submit(() -> {
            QuizRepository repository = new QuizRepository(app);
            return attempt == null ? repository.deleteAll(userId) : repository.delete(attempt.id, userId) ? 1 : 0;
        }, (deleted, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (error != null) {
                loading.setVisibility(View.GONE);
                setHistoryBusy(false);
                showMessage(R.string.quiz_history_delete_error);
                return;
            }
            Toast.makeText(this, R.string.quiz_history_deleted, Toast.LENGTH_SHORT).show();
            loadHistory();
        });
    }

    @Override protected void onDestroy() {
        if (deleteDialog != null) deleteDialog.dismiss();
        super.onDestroy();
    }

    private void loadReview() {
        title.setText(R.string.quiz_review_title);
        findViewById(R.id.history_close).setVisibility(View.VISIBLE);
        QuizRepository repository = new QuizRepository(this);
        DatabaseExecutor.submit(() -> {
            QuizAttempt attempt = repository.attempt(attemptId, userId);
            if (attempt == null) return null;
            return new ReviewData(attempt, repository.answers(attemptId, userId));
        }, (data, error) -> {
            if (isFinishing() || isDestroyed()) return;
            loading.setVisibility(View.GONE);
            if (error != null) { showMessage(R.string.error_db); return; }
            if (data == null) { showMessage(R.string.error_no_data); return; }
            answers = data.answers;
            int total = Math.max(1, data.attempt.total);
            int correct = data.attempt.correct;
            int wrong = Math.max(0, total - correct);
            int accuracy = 100 * correct / total;

            reviewHeader.setVisibility(View.VISIBLE);
            reviewFooter.setVisibility(View.VISIBLE);
            reviewAccuracy.setText(getString(R.string.quiz_review_accuracy_label, accuracy));
            reviewCountsPill.setText(getString(R.string.quiz_review_counts_pill, correct, wrong));
            reviewDuration.setText(getString(R.string.quiz_duration_format, QuizDuration.format(data.attempt.durationMillis)));

            chipAll.setText(getString(R.string.quiz_review_filter_all_count, answers.size()));
            chipWrong.setText(getString(R.string.quiz_review_filter_wrong_count, wrong));
            chipCorrect.setText(getString(R.string.quiz_review_filter_correct_count, correct));

            filterChips.check(filter == 1 ? R.id.review_chip_wrong : filter == 2 ? R.id.review_chip_correct : R.id.review_chip_all);
            filterChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
                if (checkedIds.isEmpty()) return;
                int id = checkedIds.get(0);
                if (id == R.id.review_chip_wrong) showAnswers(1);
                else if (id == R.id.review_chip_correct) showAnswers(2);
                else showAnswers(0);
            });
            showAnswers(filter);
        });
    }

    private void showAnswers(int selection) {
        filter = selection;
        List<QuizGenerator.Question> visible = new ArrayList<>();
        for (QuizGenerator.Question question : answers) {
            boolean correct = question.selected == question.correct;
            if (selection == 0 || (selection == 1 && !correct) || (selection == 2 && correct)) visible.add(question);
        }
        list.setAdapter(new AnswerAdapter(visible));
        if (visible.isEmpty()) showMessage(R.string.phase4_no_filtered_answers);
        else message.setVisibility(View.GONE);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt(STATE_FILTER, filter);
        state.putString(STATE_TOPIC_FILTER, selectedTopic);
        super.onSaveInstanceState(state);
    }

    private String localTime(String timestamp) {
        SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        utc.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            Date value = utc.parse(timestamp);
            return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(value);
        } catch (ParseException exception) { return timestamp; }
    }

    private String formatLabel(String format) {
        return getString(QuizGenerator.EN_VI.equals(format) ? R.string.quiz_setup_format_en_vi
                : QuizGenerator.VI_EN.equals(format) ? R.string.quiz_setup_format_vi_en : R.string.quiz_setup_format_mixed);
    }

    private void showMessage(int id) {
        message.setText(id);
        message.setVisibility(View.VISIBLE);
    }

    private final class AttemptAdapter extends RecyclerView.Adapter<AttemptRow> {
        private final List<QuizAttempt> attempts;
        AttemptAdapter(List<QuizAttempt> attempts) { this.attempts = attempts; }

        @NonNull @Override public AttemptRow onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new AttemptRow(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_quiz_history, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull AttemptRow holder, int position) {
            QuizAttempt attempt = attempts.get(position);
            holder.title.setText(attempt.topicName);
            int pct = attempt.total == 0 ? 0 : 100 * attempt.correct / attempt.total;
            holder.detail.setText(getString(R.string.quiz_history_detail_format,
                    getString(R.string.quiz_history_score_format, attempt.correct, attempt.total, pct),
                    formatLabel(attempt.format), localTime(attempt.completedAt),
                    getString(R.string.quiz_duration_format, QuizDuration.format(attempt.durationMillis))));
            holder.badge.setText(getString(R.string.quiz_history_accuracy_format, pct));
            holder.delete.setEnabled(!historyBusy);
            holder.delete.setContentDescription(getString(R.string.quiz_history_delete_description,
                    attempt.topicName, localTime(attempt.completedAt)));
            holder.delete.setOnClickListener(v -> confirmDelete(attempt));
            holder.itemView.setOnClickListener(v -> {
                if (!historyBusy) startActivity(review(QuizHistoryActivity.this, attempt.id));
            });
        }

        @Override public int getItemCount() { return attempts.size(); }
    }

    private final class AnswerAdapter extends RecyclerView.Adapter<ReviewRow> {
        private final List<QuizGenerator.Question> values;
        AnswerAdapter(List<QuizGenerator.Question> values) { this.values = values; }

        @NonNull @Override public ReviewRow onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new ReviewRow(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_quiz_review, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull ReviewRow h, int position) {
            QuizGenerator.Question q = values.get(position);
            int order = answers.indexOf(q) + 1;
            boolean isCorrect = q.selected == q.correct;

            h.index.setText(getString(R.string.quiz_review_question_index_format, order));
            h.index.setTextColor(ContextCompat.getColor(QuizHistoryActivity.this,
                    isCorrect ? R.color.text_primary : R.color.color_red_text));
            h.accentBar.setVisibility(isCorrect ? View.GONE : View.VISIBLE);

            if (isCorrect) {
                h.status.setText(R.string.quiz_review_correct_label);
                h.status.setBackgroundResource(R.drawable.bg_pill_green);
                h.status.setTextColor(ContextCompat.getColor(QuizHistoryActivity.this, R.color.color_green_text));
            } else {
                h.status.setText(R.string.quiz_review_wrong_label);
                h.status.setBackgroundResource(R.drawable.bg_pill_red);
                h.status.setTextColor(ContextCompat.getColor(QuizHistoryActivity.this, R.color.color_red_text));
            }

            h.prompt.setText(q.text);
            h.options.removeAllViews();
            for (int i = 0; i < q.options.length; i++) {
                View option = LayoutInflater.from(h.itemView.getContext()).inflate(R.layout.item_quiz_review_option, h.options, false);
                TextView text = option.findViewById(R.id.review_option_text);
                TextView label = option.findViewById(R.id.review_option_label);
                text.setText(getString(R.string.quiz_review_option_format, String.valueOf((char) ('A' + i)), q.options[i]));
                boolean correctOption = i == q.correct, selectedOption = i == q.selected;
                option.setBackgroundResource(correctOption ? R.drawable.bg_option_correct
                        : selectedOption ? R.drawable.bg_option_wrong : R.drawable.bg_option_card);
                int color = ContextCompat.getColor(QuizHistoryActivity.this, correctOption ? R.color.color_green_text
                        : selectedOption ? R.color.color_red_text : R.color.text_primary);
                text.setTextColor(color); label.setTextColor(color);
                label.setVisibility(correctOption || selectedOption ? View.VISIBLE : View.GONE);
                if (correctOption && selectedOption) label.setText(R.string.quiz_review_selected_correct);
                else if (correctOption) label.setText(R.string.quiz_review_correct_answer);
                else if (selectedOption) label.setText(R.string.quiz_review_your_answer);
                h.options.addView(option);
            }
        }

        @Override public int getItemCount() { return values.size(); }
    }

    private static final class AttemptRow extends RecyclerView.ViewHolder {
        final TextView title, detail, badge;
        final View delete;
        AttemptRow(View item) {
            super(item);
            title = item.findViewById(R.id.item_history_title);
            detail = item.findViewById(R.id.item_history_detail);
            badge = item.findViewById(R.id.item_history_badge);
            delete = item.findViewById(R.id.item_history_delete);
        }
    }

    private static final class ReviewRow extends RecyclerView.ViewHolder {
        final View accentBar;
        final TextView index, status, prompt;
        final LinearLayout options;

        ReviewRow(View item) {
            super(item);
            accentBar = item.findViewById(R.id.review_accent_bar);
            index = item.findViewById(R.id.review_q_index);
            status = item.findViewById(R.id.review_q_status);
            prompt = item.findViewById(R.id.review_q_prompt);
            options = item.findViewById(R.id.review_options);
        }
    }

    private static final class ReviewData {
        final QuizAttempt attempt;
        final List<QuizGenerator.Question> answers;
        ReviewData(QuizAttempt attempt, List<QuizGenerator.Question> answers) {
            this.attempt = attempt;
            this.answers = answers;
        }
    }
}
