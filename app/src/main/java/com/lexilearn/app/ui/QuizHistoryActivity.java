package com.lexilearn.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.QuizRepository;
import com.lexilearn.app.domain.QuizGenerator;
import com.lexilearn.app.model.QuizAttempt;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.ArrayList;
import java.util.List;

/** Reads completed quiz snapshots, including after source vocabulary is edited or deleted. */
public final class QuizHistoryActivity extends AppCompatActivity {
    private static final String EXTRA_ATTEMPT = "attempt_id";
    private long attemptId;
    private RecyclerView list;
    private ProgressBar loading;
    private TextView title, message, reviewAccuracy, reviewCountsPill;
    private View reviewHeader, reviewFooter;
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
        title = findViewById(R.id.history_title);
        message = findViewById(R.id.history_message);
        loading = findViewById(R.id.history_loading);
        list = findViewById(R.id.history_list);
        reviewHeader = findViewById(R.id.history_review_header);
        reviewFooter = findViewById(R.id.history_review_footer);
        reviewAccuracy = findViewById(R.id.history_review_accuracy);
        reviewCountsPill = findViewById(R.id.history_review_counts_pill);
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
        DatabaseExecutor.submit(() -> new QuizRepository(this).history(UserSession.id(this)), (attempts, error) -> {
            if (isFinishing() || isDestroyed()) return;
            loading.setVisibility(View.GONE);
            if (error != null) { showMessage(R.string.error_db); return; }
            if (attempts.isEmpty()) { showMessage(R.string.quiz_history_empty_title); return; }
            list.setAdapter(new AttemptAdapter(attempts));
        });
    }

    private void loadReview() {
        title.setText(R.string.quiz_review_title);
        findViewById(R.id.history_close).setVisibility(View.VISIBLE);
        QuizRepository repository = new QuizRepository(this);
        DatabaseExecutor.submit(() -> {
            QuizAttempt attempt = repository.attempt(attemptId, UserSession.id(this));
            if (attempt == null) return null;
            return new ReviewData(attempt, repository.answers(attemptId, UserSession.id(this)));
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

            chipAll.setText(getString(R.string.quiz_review_filter_all_count, answers.size()));
            chipWrong.setText(getString(R.string.quiz_review_filter_wrong_count, wrong));
            chipCorrect.setText(getString(R.string.quiz_review_filter_correct_count, correct));

            filterChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
                if (checkedIds.isEmpty()) return;
                int id = checkedIds.get(0);
                if (id == R.id.review_chip_wrong) showAnswers(1);
                else if (id == R.id.review_chip_correct) showAnswers(2);
                else showAnswers(0);
            });
            showAnswers(0);
        });
    }

    private void showAnswers(int selection) {
        List<QuizGenerator.Question> visible = new ArrayList<>();
        for (QuizGenerator.Question question : answers) {
            boolean correct = question.selected == question.correct;
            if (selection == 0 || (selection == 1 && !correct) || (selection == 2 && correct)) visible.add(question);
        }
        list.setAdapter(new AnswerAdapter(visible));
        if (visible.isEmpty()) showMessage(R.string.phase4_no_filtered_answers);
        else message.setVisibility(View.GONE);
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
            holder.detail.setText(getString(R.string.quiz_history_score_format, attempt.correct, attempt.total, pct)
                    + "\n" + attempt.completedAt);
            holder.badge.setText(pct + "%");
            holder.itemView.setOnClickListener(v -> startActivity(review(QuizHistoryActivity.this, attempt.id)));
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
                h.status.setText("✓ " + getString(R.string.quiz_review_correct_label));
                h.status.setBackgroundResource(R.drawable.bg_pill_green);
                h.status.setTextColor(ContextCompat.getColor(QuizHistoryActivity.this, R.color.color_green_text));
                h.wrongBox.setVisibility(View.GONE);
                h.correctPill.setText(R.string.quiz_review_your_correct_pill);
                h.correctPill.setTextColor(ContextCompat.getColor(QuizHistoryActivity.this, R.color.indigo_500));
            } else {
                h.status.setText("! " + getString(R.string.quiz_review_wrong_label));
                h.status.setBackgroundResource(R.drawable.bg_pill_red);
                h.status.setTextColor(ContextCompat.getColor(QuizHistoryActivity.this, R.color.color_red_text));
                h.wrongBox.setVisibility(View.VISIBLE);
                h.wrongText.setText(q.options[q.selected]);
                h.correctPill.setText(R.string.quiz_review_correct_pill);
                h.correctPill.setTextColor(ContextCompat.getColor(QuizHistoryActivity.this, R.color.color_green_text));
            }

            h.prompt.setText(q.text);
            h.correctText.setText(q.options[q.correct]);
        }

        @Override public int getItemCount() { return values.size(); }
    }

    private static final class AttemptRow extends RecyclerView.ViewHolder {
        final TextView title, detail, badge;
        AttemptRow(View item) {
            super(item);
            title = item.findViewById(R.id.item_history_title);
            detail = item.findViewById(R.id.item_history_detail);
            badge = item.findViewById(R.id.item_history_badge);
        }
    }

    private static final class ReviewRow extends RecyclerView.ViewHolder {
        final View accentBar, wrongBox;
        final TextView index, status, prompt, wrongText, correctText, correctPill;

        ReviewRow(View item) {
            super(item);
            accentBar = item.findViewById(R.id.review_accent_bar);
            index = item.findViewById(R.id.review_q_index);
            status = item.findViewById(R.id.review_q_status);
            prompt = item.findViewById(R.id.review_q_prompt);
            wrongBox = item.findViewById(R.id.review_wrong_box);
            wrongText = item.findViewById(R.id.review_wrong_text);
            correctText = item.findViewById(R.id.review_correct_text);
            correctPill = item.findViewById(R.id.review_correct_pill);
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
