package com.lexilearn.app.ui;

import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButton;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.LearningRepository;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.Locale;

/** Smart Review tab displaying due words and launching due review flashcard session. */
public final class ReviewFragment extends Fragment {
    private int requestVersion;
    private TextToSpeech tts;
    private boolean ttsReady;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_review, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        RecyclerView list = view.findViewById(R.id.review_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        view.findViewById(R.id.review_start_btn).setOnClickListener(v ->
                startActivity(FlashcardActivity.dueIntent(requireContext())));

        tts = new TextToSpeech(requireContext().getApplicationContext(), status -> {
            if (!isAdded()) return;
            if (status == TextToSpeech.SUCCESS && tts != null) {
                int res = tts.setLanguage(Locale.ENGLISH);
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
    }

    @Override public void onResume() {
        super.onResume();
        if (getView() != null) load(getView());
    }

    @Override public void onDestroyView() {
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
        ProgressBar loading = view.findViewById(R.id.review_loading);
        View emptyCard = view.findViewById(R.id.review_empty_card);
        View listHeader = view.findViewById(R.id.review_list_header);
        RecyclerView list = view.findViewById(R.id.review_list);
        MaterialButton startBtn = view.findViewById(R.id.review_start_btn);
        TextView headline = view.findViewById(R.id.review_due_headline);
        TextView subtitle = view.findViewById(R.id.review_subtitle);
        TextView emptyTitle = view.findViewById(R.id.review_empty_title);

        loading.setVisibility(View.VISIBLE);
        emptyCard.setVisibility(View.GONE);
        listHeader.setVisibility(View.GONE);

        DatabaseExecutor.submit(() -> new LearningRepository(requireContext()).dueToday(userId, System.currentTimeMillis()),
                (words, error) -> {
                    if (getView() != view || version != requestVersion) return;
                    loading.setVisibility(View.GONE);
                    if (error != null) {
                        emptyTitle.setText(R.string.error_db);
                        emptyCard.setVisibility(View.VISIBLE);
                        startBtn.setEnabled(false);
                        return;
                    }
                    int count = words.size();
                    headline.setText(getString(R.string.review_due_count_format, count));
                    subtitle.setText(getString(R.string.review_due_count_format, count));
                    startBtn.setEnabled(count > 0);
                    startBtn.setText(count > 0
                            ? getString(R.string.review_btn_start_format, count)
                            : getString(R.string.phase5_start_review));

                    if (words.isEmpty()) {
                        emptyTitle.setText(R.string.review_empty_title);
                        emptyCard.setVisibility(View.VISIBLE);
                        listHeader.setVisibility(View.GONE);
                        list.setAdapter(null);
                    } else {
                        emptyCard.setVisibility(View.GONE);
                        listHeader.setVisibility(View.VISIBLE);
                        list.setAdapter(new VocabularyAdapter(words,
                                word -> startActivity(FlashcardActivity.dueIntent(requireContext())),
                                word -> speak(word.english)));
                    }
                });
    }

    private void speak(String text) {
        if (!ttsReady || tts == null) {
            Toast.makeText(requireContext(), R.string.vocab_detail_tts_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "review-word");
    }
}
