package com.lexilearn.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.DashboardRepository;
import com.lexilearn.app.data.repository.LearningRepository;
import com.lexilearn.app.model.Dashboard;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;

/** Dashboard, due review, and active profile tabs. */
public final class ShellFragment extends Fragment {
    public static final String HOME = "home", TOPICS = "topics", REVIEW = "review", PROFILE = "profile";
    private static final String ARG_TAB = "tab";
    private int requestVersion;

    public static ShellFragment newInstance(String tab) {
        ShellFragment fragment = new ShellFragment();
        Bundle args = new Bundle(); args.putString(ARG_TAB, tab); fragment.setArguments(args);
        return fragment;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_shell, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        String tab = requireArguments().getString(ARG_TAB, HOME);
        RecyclerView list = view.findViewById(R.id.shell_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        view.findViewById(R.id.shell_quiz_history).setOnClickListener(v ->
                startActivity(QuizHistoryActivity.history(requireContext())));
        view.findViewById(R.id.shell_profile_edit).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ProfileActivity.class)));
        view.findViewById(R.id.shell_review_start).setOnClickListener(v ->
                startActivity(FlashcardActivity.dueIntent(requireContext())));
        view.findViewById(R.id.shell_profile_edit).setVisibility(PROFILE.equals(tab) ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.shell_review_start).setVisibility(REVIEW.equals(tab) ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.shell_quiz_history).setVisibility(REVIEW.equals(tab) ? View.GONE : View.VISIBLE);
        ((TextView)view.findViewById(R.id.shell_title)).setText(REVIEW.equals(tab) ? R.string.review_title :
                PROFILE.equals(tab) ? R.string.profile_title : R.string.home_title);
    }

    @Override public void onResume() {
        super.onResume();
        if (getView() != null) load(getView());
    }

    private void load(View view) {
        String tab = requireArguments().getString(ARG_TAB, HOME);
        int version = ++requestVersion;
        long userId = UserSession.id(requireContext());
        ProgressBar loading = view.findViewById(R.id.shell_loading);
        TextView message = view.findViewById(R.id.shell_message);
        loading.setVisibility(View.VISIBLE);
        message.setVisibility(View.GONE);
        DatabaseExecutor.submit(() -> new DashboardRepository(requireContext()).get(userId), (data, error) -> {
            if (getView() != view || version != requestVersion) return;
            loading.setVisibility(View.GONE);
            if (error != null) { message.setText(R.string.error_db); message.setVisibility(View.VISIBLE); return; }
            bind(view, tab, data);
            if (REVIEW.equals(tab)) loadDue(view, userId, version);
        });
    }

    private void loadDue(View view, long userId, int version) {
        DatabaseExecutor.submit(() -> new LearningRepository(requireContext()).dueToday(userId, System.currentTimeMillis()),
                (words, error) -> {
                    if (getView() != view || version != requestVersion) return;
                    TextView message = view.findViewById(R.id.shell_message);
                    RecyclerView list = view.findViewById(R.id.shell_list);
                    if (error != null) { message.setText(R.string.error_db); message.setVisibility(View.VISIBLE); return; }
                    list.setAdapter(new VocabularyAdapter(words, word -> startActivity(FlashcardActivity.dueIntent(requireContext()))));
                    view.findViewById(R.id.shell_review_start).setEnabled(!words.isEmpty());
                    if (words.isEmpty()) { message.setText(R.string.review_empty_title); message.setVisibility(View.VISIBLE); }
                });
    }

    private void bind(View view, String tab, Dashboard data) {
        TextView summary = view.findViewById(R.id.shell_summary);
        TextView section = view.findViewById(R.id.shell_section);
        TextView metrics = view.findViewById(R.id.shell_metrics);
        TextView message = view.findViewById(R.id.shell_message);
        if (REVIEW.equals(tab)) {
            summary.setText(getString(R.string.review_due_count_format, data.dueWords));
            section.setText(R.string.shell_review_section);
            metrics.setText(R.string.phase5_review_rule);
        } else if (PROFILE.equals(tab)) {
            summary.setText(data.displayName);
            section.setText(getString(R.string.profile_daily_goal_format, data.dailyGoal));
            metrics.setText(getString(R.string.phase5_stats_summary, data.studiedWords, data.memorizedWords,
                    data.quizCount, data.quizQuestions == 0 ? 0 : 100 * data.quizCorrect / data.quizQuestions,
                    data.streak));
        } else {
            summary.setText(getString(R.string.shell_home_summary, data.displayName, data.totalWords));
            section.setText(getString(R.string.phase5_goal_progress, data.newWordsToday, data.dailyGoal));
            metrics.setText(getString(R.string.phase5_home_metrics, data.studiedWords, data.memorizedWords,
                    data.dueWords, data.quizCount, data.quizQuestions == 0 ? 0 : 100 * data.quizCorrect / data.quizQuestions,
                    data.streak));
        }
        message.setVisibility(View.GONE);
    }
}
