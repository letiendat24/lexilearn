package com.lexilearn.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.lexilearn.app.MainActivity;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.DashboardRepository;
import com.lexilearn.app.domain.ReviewSchedule;
import com.lexilearn.app.model.Dashboard;
import com.lexilearn.app.model.DashboardOverview;
import com.lexilearn.app.model.Topic;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.List;
import java.util.Locale;

/** Home Dashboard matching Stitch 03-home.png using live SQLite data. */
public final class HomeFragment extends Fragment {
    private int requestVersion;
    private TextToSpeech tts;
    private boolean ttsReady;
    private String recentSpeakWord = "";
    private long primaryTopicId = -1;
    private long quizTopicId = -1;
    private int dueCount;
    private boolean ready;
    private String loadedDate;
    private final Handler dateHandler = new Handler(Looper.getMainLooper());
    private final Runnable checkDate = new Runnable() {
        @Override public void run() {
            if (getView() == null || !isResumed()) return;
            if (loadedDate != null && !loadedDate.equals(ReviewSchedule.localStudyDate(System.currentTimeMillis())))
                load(getView());
            dateHandler.postDelayed(this, 30_000L);
        }
    };

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        RecyclerView topicsList = view.findViewById(R.id.home_topics_list);
        topicsList.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        view.findViewById(R.id.home_retry).setOnClickListener(v -> load(view));
        view.findViewById(R.id.home_topics_empty).setOnClickListener(v -> switchTab(R.id.nav_topics));
        view.findViewById(R.id.home_stats_button).setOnClickListener(v -> switchTab(R.id.nav_profile));

        view.findViewById(R.id.home_btn_notifications).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ProfileActivity.class)));
        view.findViewById(R.id.home_avatar).setOnClickListener(v -> switchTab(R.id.nav_profile));
        view.findViewById(R.id.home_see_all_topics).setOnClickListener(v -> switchTab(R.id.nav_topics));
        view.findViewById(R.id.home_btn_quiz_history).setOnClickListener(v ->
                startActivity(QuizHistoryActivity.history(requireContext())));
        view.findViewById(R.id.home_quiz_history_btn).setOnClickListener(v ->
                startActivity(QuizHistoryActivity.history(requireContext())));

        view.findViewById(R.id.action_learn_new).setOnClickListener(v -> switchTab(R.id.nav_topics));
        view.findViewById(R.id.action_flashcard).setOnClickListener(v -> {
            if (!ready) return;
            if (primaryTopicId > 0) startActivity(FlashcardActivity.intent(requireContext(), primaryTopicId));
            else switchTab(R.id.nav_topics);
        });
        view.findViewById(R.id.action_quiz).setOnClickListener(v -> {
            if (!ready) return;
            if (quizTopicId > 0) startActivity(QuizActivity.intent(requireContext(), quizTopicId));
            else switchTab(R.id.nav_topics);
        });
        view.findViewById(R.id.action_review).setOnClickListener(v -> {
            if (!ready) return;
            if (dueCount > 0) startActivity(FlashcardActivity.dueIntent(requireContext()));
            else switchTab(R.id.nav_review);
        });

        view.findViewById(R.id.home_recent_continue).setOnClickListener(v -> {
            if (!ready) return;
            if (primaryTopicId > 0) startActivity(FlashcardActivity.intent(requireContext(), primaryTopicId));
            else switchTab(R.id.nav_topics);
        });
        view.findViewById(R.id.home_recent_speak).setOnClickListener(v -> speakRecent());

        ttsReady = false;
        tts = new TextToSpeech(requireContext().getApplicationContext(), status -> {
            if (getView() != view) return;
            if (status == TextToSpeech.SUCCESS && tts != null) {
                int res = tts.setLanguage(Locale.ENGLISH);
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED;
            }
            view.findViewById(R.id.home_recent_speak).setEnabled(ttsReady && !recentSpeakWord.isEmpty());
        });
    }

    @Override public void onResume() {
        super.onResume();
        if (getView() != null) load(getView());
        dateHandler.removeCallbacks(checkDate);
        dateHandler.postDelayed(checkDate, 30_000L);
    }

    @Override public void onPause() {
        dateHandler.removeCallbacks(checkDate);
        if (tts != null) tts.stop();
        super.onPause();
    }

    @Override public void onDestroyView() {
        requestVersion++;
        dateHandler.removeCallbacks(checkDate);
        ttsReady = false;
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        super.onDestroyView();
    }

    private void load(View view) {
        int version = ++requestVersion;
        long userId = UserSession.id(requireContext());
        ProgressBar loading = view.findViewById(R.id.home_loading);
        TextView errorView = view.findViewById(R.id.home_error);
        loading.setVisibility(View.VISIBLE);
        errorView.setVisibility(View.GONE);
        view.findViewById(R.id.home_retry).setVisibility(View.GONE);
        setReady(view, false);
        long nowMillis = System.currentTimeMillis();
        Context app = requireContext().getApplicationContext();
        DatabaseExecutor.submit(() -> new DashboardRepository(app).getOverview(userId, nowMillis), (overview, error) -> {
            if (getView() != view || version != requestVersion || UserSession.id(app) != userId) return;
            loading.setVisibility(View.GONE);
            if (error != null) {
                errorView.setText(R.string.dashboard_load_error);
                errorView.setVisibility(View.VISIBLE);
                view.findViewById(R.id.home_retry).setVisibility(View.VISIBLE);
                return;
            }
            loadedDate = ReviewSchedule.localStudyDate(nowMillis);
            bind(view, overview);
            setReady(view, true);
        });
    }

    private void setReady(View view, boolean value) {
        ready = value;
        int[] actions = {R.id.action_flashcard, R.id.action_quiz, R.id.action_review, R.id.home_recent_continue};
        for (int id : actions) view.findViewById(id).setEnabled(value);
    }

    private void bind(View view, DashboardOverview overview) {
        Dashboard d = overview.dashboard;
        dueCount = d.dueWords;
        String initial = d.displayName != null && !d.displayName.trim().isEmpty()
                ? d.displayName.trim().substring(0, 1).toUpperCase(Locale.ROOT)
                : "L";
        ((TextView) view.findViewById(R.id.home_avatar)).setText(initial);

        // Streak Card
        ((TextView) view.findViewById(R.id.home_streak_title)).setText(getString(R.string.home_streak_format, d.streak));
        ((TextView) view.findViewById(R.id.home_streak_subtitle)).setText(
                d.streak > 0 ? R.string.home_streak_subtitle_good : R.string.home_streak_subtitle_start);
        ((TextView) view.findViewById(R.id.home_memorized_number)).setText(String.valueOf(d.memorizedWords));
        renderWeekStrip(view.findViewById(R.id.home_week_strip), overview.weekStudied);

        // Daily Goal Card
        int goal = Math.max(1, d.dailyGoal);
        int pct = Math.min(100, (int) (100L * d.newWordsToday / goal));
        ((TextView) view.findViewById(R.id.home_goal_percent)).setText(getString(R.string.home_goal_percent_format, pct));
        ((LinearProgressIndicator) view.findViewById(R.id.home_goal_progress)).setProgressCompat(pct, true);
        ((TextView) view.findViewById(R.id.home_goal_count)).setText(
                getString(R.string.home_goal_progress_format, d.newWordsToday, d.dailyGoal));
        int remaining = Math.max(0, d.dailyGoal - d.newWordsToday);
        TextView remShort = view.findViewById(R.id.home_goal_remaining_short);
        TextView tip = view.findViewById(R.id.home_goal_tip);
        if (remaining == 0) {
            remShort.setText(R.string.home_goal_done_short);
            tip.setText(R.string.home_goal_completed);
        } else {
            String remText = getString(R.string.home_goal_remaining_format, remaining);
            remShort.setText(remText);
            tip.setText(remText);
        }

        // Quick Actions
        int unlearned = Math.max(0, d.totalWords - d.studiedWords);
        int toLearn = Math.max(0, d.totalWords - d.memorizedWords);
        ((TextView) view.findViewById(R.id.action_learn_new_desc)).setText(
                getString(R.string.home_action_learn_new_desc_format, unlearned));
        ((TextView) view.findViewById(R.id.action_flashcard_desc)).setText(
                getString(R.string.home_action_flashcard_desc_format, toLearn));
        ((TextView) view.findViewById(R.id.action_review_desc)).setText(
                getString(R.string.home_action_review_desc_format, d.dueWords));

        // Suggested Topics
        RecyclerView topicsList = view.findViewById(R.id.home_topics_list);
        android.os.Parcelable topicScroll = topicsList.getLayoutManager().onSaveInstanceState();
        topicsList.setAdapter(new SuggestedTopicAdapter(overview.topics));
        topicsList.getLayoutManager().onRestoreInstanceState(topicScroll);
        view.findViewById(R.id.home_topics_empty).setVisibility(overview.topics.isEmpty() ? View.VISIBLE : View.GONE);
        topicsList.setVisibility(overview.topics.isEmpty() ? View.GONE : View.VISIBLE);

        // Recent Topic / Word
        TextView recentTopic = view.findViewById(R.id.home_recent_topic_name);
        TextView recentEng = view.findViewById(R.id.home_recent_english);
        TextView recentPhon = view.findViewById(R.id.home_recent_phonetic);
        TextView recentViet = view.findViewById(R.id.home_recent_vietnamese);
        View speakBtn = view.findViewById(R.id.home_recent_speak);

        if (overview.recentTopicId > 0) {
            primaryTopicId = overview.recentTopicId;
            recentTopic.setText(overview.recentTopicName);
            recentEng.setText(overview.recentWordEnglish);
            recentPhon.setText(overview.recentWordPhonetic);
            recentViet.setText(overview.recentWordVietnamese);
            recentSpeakWord = overview.recentWordEnglish;
            speakBtn.setVisibility(View.VISIBLE);
        } else {
            primaryTopicId = -1;
            for (Topic suggested : overview.topics) {
                if (suggested.wordCount > 0) { primaryTopicId = suggested.id; break; }
            }
            recentTopic.setText(R.string.home_no_recent);
            recentEng.setText(R.string.home_action_learn_new);
            recentPhon.setText("");
            recentViet.setText(R.string.home_recent_word_fallback);
            recentSpeakWord = "";
            speakBtn.setVisibility(View.GONE);
        }
        quizTopicId = -1;
        for (Topic suggested : overview.topics) {
            if (suggested.wordCount >= 4) {
                if (quizTopicId < 0) quizTopicId = suggested.id;
                if (suggested.id == primaryTopicId) { quizTopicId = suggested.id; break; }
            }
        }
        speakBtn.setEnabled(ttsReady && !recentSpeakWord.isEmpty());
    }

    private void renderWeekStrip(LinearLayout container, boolean[] studied) {
        container.removeAllViews();
        int[] labels = {R.string.day_mon, R.string.day_tue, R.string.day_wed,
                R.string.day_thu, R.string.day_fri, R.string.day_sat, R.string.day_sun};
        float density = getResources().getDisplayMetrics().density;
        int circleSize = (int) (34 * density);
        int pad = (int) (8 * density);

        for (int i = 0; i < 7; i++) {
            LinearLayout col = new LinearLayout(requireContext());
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            col.setLayoutParams(colLp);

            TextView label = new TextView(requireContext());
            label.setText(labels[i]);
            label.setTextSize(11f);
            boolean active = studied != null && i < studied.length && studied[i];
            col.setContentDescription(getString(R.string.study_day_description, getString(labels[i]),
                    getString(active ? R.string.study_day_active : R.string.study_day_inactive)));
            col.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            label.setTextColor(ContextCompat.getColor(requireContext(), active ? R.color.indigo_500 : R.color.text_secondary));
            col.addView(label);

            ImageView icon = new ImageView(requireContext());
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(circleSize, circleSize);
            iconLp.topMargin = (int) (6 * density);
            icon.setLayoutParams(iconLp);
            icon.setPadding(pad, pad, pad, pad);
            icon.setBackgroundResource(active ? R.drawable.bg_circle_indigo : R.drawable.bg_circle_gray);
            icon.setImageResource(R.drawable.ic_check);
            icon.setColorFilter(ContextCompat.getColor(requireContext(), active ? R.color.white : R.color.text_disabled));
            col.addView(icon);

            container.addView(col);
        }
    }

    private void speakRecent() {
        if (recentSpeakWord.isEmpty()) return;
        if (!ttsReady || tts == null) {
            Toast.makeText(requireContext(), R.string.vocab_detail_tts_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        tts.speak(recentSpeakWord, TextToSpeech.QUEUE_FLUSH, null, "home-recent");
    }

    private void switchTab(int tabId) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).switchToTab(tabId);
        }
    }

    private final class SuggestedTopicAdapter extends RecyclerView.Adapter<SuggestedTopicAdapter.Holder> {
        private final List<Topic> topics;
        SuggestedTopicAdapter(List<Topic> topics) { this.topics = topics; }

        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_home_topic, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull Holder h, int position) {
            Topic t = topics.get(position);
            h.icon.setImageResource(TopicAppearance.iconRes(t.icon));
            h.icon.setBackground(TopicAppearance.background(t.color));
            h.name.setText(t.name);
            h.words.setText(getString(R.string.topic_detail_words_count_format, t.wordCount));
            int pct = t.wordCount == 0 ? 0 : (int) (100L * t.memorizedCount / t.wordCount);
            h.percent.setText(getString(R.string.home_goal_percent_format, pct));
            h.progress.setProgressCompat(pct, false);
            h.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), TopicDetailActivity.class);
                intent.putExtra(TopicDetailActivity.EXTRA_TOPIC_ID, t.id);
                startActivity(intent);
            });
        }

        @Override public int getItemCount() { return topics.size(); }

        final class Holder extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView name, words, percent;
            final LinearProgressIndicator progress;

            Holder(View v) {
                super(v);
                icon = v.findViewById(R.id.home_topic_icon);
                name = v.findViewById(R.id.home_topic_name);
                words = v.findViewById(R.id.home_topic_words);
                percent = v.findViewById(R.id.home_topic_percent);
                progress = v.findViewById(R.id.home_topic_progress);
            }
        }
    }
}
