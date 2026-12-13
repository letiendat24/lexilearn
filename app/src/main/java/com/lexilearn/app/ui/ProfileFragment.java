package com.lexilearn.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.DashboardRepository;
import com.lexilearn.app.model.Dashboard;
import com.lexilearn.app.model.DashboardOverview;
import com.lexilearn.app.model.Topic;
import com.lexilearn.app.ui.common.BarChartView;
import com.lexilearn.app.ui.common.DonutChartView;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Profile & Learning Statistics tab matching Stitch 17.png using live SQLite metrics. */
public final class ProfileFragment extends Fragment {
    private int requestVersion;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        view.findViewById(R.id.profile_frag_settings).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ProfileActivity.class)));
        view.findViewById(R.id.profile_frag_edit_btn).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ProfileActivity.class)));
        view.findViewById(R.id.profile_frag_history_btn).setOnClickListener(v ->
                startActivity(QuizHistoryActivity.history(requireContext())));
        view.findViewById(R.id.profile_frag_onboarding_btn).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), OnboardingActivity.class)));
    }

    @Override public void onResume() {
        super.onResume();
        if (getView() != null) load(getView());
    }

    private void load(View view) {
        int version = ++requestVersion;
        long userId = UserSession.id(requireContext());
        ProgressBar loading = view.findViewById(R.id.profile_frag_loading);
        TextView errorView = view.findViewById(R.id.profile_frag_error);
        loading.setVisibility(View.VISIBLE);
        errorView.setVisibility(View.GONE);

        DatabaseExecutor.submit(() -> new DashboardRepository(requireContext()).getOverview(userId), (overview, error) -> {
            if (getView() != view || version != requestVersion) return;
            loading.setVisibility(View.GONE);
            if (error != null) {
                errorView.setText(R.string.error_db);
                errorView.setVisibility(View.VISIBLE);
                return;
            }
            bind(view, overview);
        });
    }

    private void bind(View view, DashboardOverview overview) {
        Dashboard d = overview.dashboard;
        String initial = d.displayName != null && !d.displayName.trim().isEmpty()
                ? d.displayName.trim().substring(0, 1).toUpperCase(Locale.ROOT)
                : "L";
        ((TextView) view.findViewById(R.id.profile_frag_avatar)).setText(initial);
        ((TextView) view.findViewById(R.id.profile_frag_name)).setText(d.displayName);
        ((TextView) view.findViewById(R.id.profile_frag_goal)).setText(
                getString(R.string.profile_daily_goal_format, d.dailyGoal));
        ((TextView) view.findViewById(R.id.profile_frag_reminder)).setText(
                overview.reminderEnabled
                        ? getString(R.string.profile_reminder_status_on, overview.reminderTime)
                        : getString(R.string.profile_reminder_status_off));

        // Streak & Week
        ((TextView) view.findViewById(R.id.stats_streak_headline)).setText(
                getString(R.string.stats_streak_headline_format, d.streak));
        renderWeekStrip(view.findViewById(R.id.stats_week_strip), overview.weekStudied);

        // 2x2 Metrics
        ((TextView) view.findViewById(R.id.stats_studied_count)).setText(String.valueOf(d.studiedWords));
        ((TextView) view.findViewById(R.id.stats_memorized_count)).setText(String.valueOf(d.memorizedWords));
        int memPct = d.totalWords == 0 ? 0 : (int) (100L * d.memorizedWords / d.totalWords);
        ((TextView) view.findViewById(R.id.stats_memorized_ratio)).setText(
                getString(R.string.stats_total_ratio_format, memPct));
        ((TextView) view.findViewById(R.id.stats_quiz_count)).setText(String.valueOf(d.quizCount));
        ((TextView) view.findViewById(R.id.stats_quiz_detail)).setText(
                getString(R.string.stats_quiz_score_format, d.quizCorrect, d.quizQuestions));
        int acc = d.quizQuestions == 0 ? 0 : (int) (100L * d.quizCorrect / d.quizQuestions);
        ((TextView) view.findViewById(R.id.stats_accuracy_value)).setText(
                getString(R.string.home_goal_percent_format, acc));

        // Bar Chart
        int maxDay = 0;
        for (int c : overview.weekNewCounts) if (c > maxDay) maxDay = c;
        ((TextView) view.findViewById(R.id.stats_weekly_goal_text)).setText(
                getString(R.string.stats_weekly_goal_format, d.dailyGoal));
        ((TextView) view.findViewById(R.id.stats_weekly_max_pill)).setText(
                getString(R.string.stats_weekly_max_format, maxDay));
        String[] dayLabels = {
                getString(R.string.day_mon), getString(R.string.day_tue), getString(R.string.day_wed),
                getString(R.string.day_thu), getString(R.string.day_fri), getString(R.string.day_sat),
                getString(R.string.day_sun)
        };
        ((BarChartView) view.findViewById(R.id.stats_bar_chart)).setData(overview.weekNewCounts, dayLabels, d.dailyGoal);

        // Donut Chart
        ((DonutChartView) view.findViewById(R.id.stats_donut_chart))
                .setCounts(d.memorizedWords, overview.learningWords, overview.newWords);
        int learnPct = d.totalWords == 0 ? 0 : (int) (100L * overview.learningWords / d.totalWords);
        int newPct = d.totalWords == 0 ? 0 : (int) (100L * overview.newWords / d.totalWords);
        ((TextView) view.findViewById(R.id.stats_legend_memorized)).setText(
                String.format(Locale.getDefault(), "● %s: %d (%d%%)", getString(R.string.topic_detail_memorized), d.memorizedWords, memPct));
        ((TextView) view.findViewById(R.id.stats_legend_learning)).setText(
                String.format(Locale.getDefault(), "● %s: %d (%d%%)", getString(R.string.topic_detail_learning), overview.learningWords, learnPct));
        ((TextView) view.findViewById(R.id.stats_legend_new)).setText(
                String.format(Locale.getDefault(), "● %s: %d (%d%%)", getString(R.string.topic_detail_new), overview.newWords, newPct));

        // Top Topics
        LinearLayout container = view.findViewById(R.id.stats_topics_container);
        container.removeAllViews();
        List<Topic> sorted = new ArrayList<>(overview.topics);
        Collections.sort(sorted, (a, b) -> Integer.compare(b.memorizedCount, a.memorizedCount));
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int limit = Math.min(4, sorted.size());
        for (int i = 0; i < limit; i++) {
            Topic t = sorted.get(i);
            View row = inflater.inflate(R.layout.item_stat_topic, container, false);
            ImageView icon = row.findViewById(R.id.stat_topic_icon);
            icon.setImageResource(TopicAppearance.iconRes(t.icon));
            icon.setBackground(TopicAppearance.background(t.color));
            ((TextView) row.findViewById(R.id.stat_topic_name)).setText(t.name);
            ((TextView) row.findViewById(R.id.stat_topic_counts)).setText(
                    getString(R.string.phase2_topic_progress, t.memorizedCount, t.wordCount));
            int pct = t.wordCount == 0 ? 0 : (int) (100L * t.memorizedCount / t.wordCount);
            ((TextView) row.findViewById(R.id.stat_topic_percent)).setText(
                    getString(R.string.home_goal_percent_format, pct));
            LinearProgressIndicator bar = row.findViewById(R.id.stat_topic_progress);
            bar.setIndicatorColor(TopicAppearance.colorInt(t.color));
            bar.setProgressCompat(pct, false);
            row.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), TopicDetailActivity.class);
                intent.putExtra(TopicDetailActivity.EXTRA_TOPIC_ID, t.id);
                startActivity(intent);
            });
            container.addView(row);
        }
    }

    private void renderWeekStrip(LinearLayout container, boolean[] studied) {
        container.removeAllViews();
        int[] labels = {R.string.day_mon, R.string.day_tue, R.string.day_wed,
                R.string.day_thu, R.string.day_fri, R.string.day_sat, R.string.day_sun};
        float density = getResources().getDisplayMetrics().density;
        int circleSize = (int) (32 * density);
        int pad = (int) (7 * density);

        for (int i = 0; i < 7; i++) {
            LinearLayout col = new LinearLayout(requireContext());
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(android.view.Gravity.CENTER);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView label = new TextView(requireContext());
            label.setText(labels[i]);
            label.setTextSize(11f);
            boolean active = studied != null && i < studied.length && studied[i];
            label.setTextColor(ContextCompat.getColor(requireContext(), active ? R.color.indigo_500 : R.color.text_secondary));
            col.addView(label);

            ImageView icon = new ImageView(requireContext());
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(circleSize, circleSize);
            iconLp.topMargin = (int) (5 * density);
            icon.setLayoutParams(iconLp);
            icon.setPadding(pad, pad, pad, pad);
            icon.setBackgroundResource(active ? R.drawable.bg_circle_indigo : R.drawable.bg_circle_gray);
            icon.setImageResource(R.drawable.ic_check);
            icon.setColorFilter(ContextCompat.getColor(requireContext(), active ? R.color.white : R.color.text_disabled));
            col.addView(icon);

            container.addView(col);
        }
    }
}
