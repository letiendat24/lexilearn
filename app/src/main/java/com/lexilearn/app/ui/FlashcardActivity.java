package com.lexilearn.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.LearningRepository;
import com.lexilearn.app.data.repository.ProfileRepository;
import com.lexilearn.app.data.repository.VocabularyRepository;
import com.lexilearn.app.domain.ReviewSchedule;
import com.lexilearn.app.model.UserProfile;
import com.lexilearn.app.model.Vocabulary;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Topic flashcards and a summary for this app session. */
public final class FlashcardActivity extends AppCompatActivity {
    public static final String EXTRA_TOPIC_ID = "topic_id";
    private static final String EXTRA_DUE = "due_review";
    private static final String STATE_INDEX = "index", STATE_FLIPPED = "flipped", STATE_SUMMARY = "summary";
    private static final String STATE_VIEWED = "viewed", STATE_RATED = "rated", STATE_MEMORIZED = "memorized";
    private static final String STATE_PENDING_RATING = "pending_rating", STATE_PENDING_WORD = "pending_word", STATE_PENDING_AT = "pending_at";
    private static final String STATE_CARD_IDS = "session_card_ids";
    private final List<Vocabulary> cards = new ArrayList<>();
    private final Set<Long> viewed = new HashSet<>(), rated = new HashSet<>(), memorized = new HashSet<>();
    /** Consecutive REMEMBERED ratings per word, used to preview the next interval on the button. */
    private final Map<Long, Integer> streaks = new HashMap<>();
    private static final long FLIP_HALF_MS = 170, SLIDE_OUT_MS = 130, SLIDE_IN_MS = 220;
    private static final float FLIP_SCALE = 0.94f, SLIDE_FRACTION = 0.3f;
    private UserProfile profile;
    /** True while a flip or card-change animation runs; input that would change the card is ignored meanwhile. */
    private boolean animating;
    private long topicId;
    private boolean dueMode;
    private int index;
    private boolean flipped, summary, busy, ttsReady;
    private String pendingRating;
    private long pendingWordId, pendingAt;
    private long[] restoredCardIds;
    private TextToSpeech tts;
    private View content, summaryView, cardView, cardFront, cardBack;
    private TextView message, progress, english, phonetic, meaning, example, backWord, wordStatus;
    private LinearProgressIndicator progressBar;
    private MaterialButton speak, previous, next, forgot, hard, remembered, finish;
    private ProgressBar loading;

    public static Intent intent(android.content.Context context, long topicId) {
        return new Intent(context, FlashcardActivity.class).putExtra(EXTRA_TOPIC_ID, topicId);
    }

    public static Intent dueIntent(android.content.Context context) {
        return new Intent(context, FlashcardActivity.class).putExtra(EXTRA_DUE, true);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_flashcard);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.flash_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        topicId = getIntent().getLongExtra(EXTRA_TOPIC_ID, -1);
        dueMode = getIntent().getBooleanExtra(EXTRA_DUE, false);
        if (!dueMode && topicId < 1) { finish(); return; }
        if (dueMode) {
            ((TextView) findViewById(R.id.flash_title)).setText(R.string.review_session_title);
            ((TextView) findViewById(R.id.flash_mode_badge)).setText(R.string.review_session_title);
        }
        content = findViewById(R.id.flash_content);
        summaryView = findViewById(R.id.flash_summary);
        cardView = findViewById(R.id.flash_card);
        cardFront = findViewById(R.id.flash_card_front);
        cardBack = findViewById(R.id.flash_card_back);
        backWord = findViewById(R.id.flash_back_word);
        wordStatus = findViewById(R.id.flash_word_status);
        progressBar = findViewById(R.id.flash_progress_bar);
        message = findViewById(R.id.flash_message);
        progress = findViewById(R.id.flash_progress);
        english = findViewById(R.id.flash_english);
        phonetic = findViewById(R.id.flash_phonetic);
        meaning = findViewById(R.id.flash_meaning);
        example = findViewById(R.id.flash_example);
        loading = findViewById(R.id.flash_loading);
        speak = findViewById(R.id.flash_speak);
        previous = findViewById(R.id.flash_prev);
        next = findViewById(R.id.flash_next);
        forgot = findViewById(R.id.flash_forgot);
        hard = findViewById(R.id.flash_hard);
        remembered = findViewById(R.id.flash_remembered);
        finish = findViewById(R.id.flash_finish);
        findViewById(R.id.flash_back).setOnClickListener(v -> finish());
        finish.setOnClickListener(v -> showSummary());
        // A far camera keeps the 3D rotation from looking stretched or clipping into the screen.
        float camera = 12000 * getResources().getDisplayMetrics().density;
        cardFront.setCameraDistance(camera);
        cardBack.setCameraDistance(camera);
        cardFront.setOnClickListener(v -> flipCard());
        cardBack.setOnClickListener(v -> flipCard());
        speak.setOnClickListener(v -> speakCurrent());
        previous.setOnClickListener(v -> { if (!animating && index > 0) moveTo(index - 1, -1); });
        next.setOnClickListener(v -> {
            if (animating) return;
            if (index + 1 < cards.size()) moveTo(index + 1, 1); else showSummary();
        });
        forgot.setOnClickListener(v -> rate("forgot"));
        hard.setOnClickListener(v -> rate("hard"));
        remembered.setOnClickListener(v -> rate("remembered"));
        findViewById(R.id.flash_retry).setOnClickListener(v -> {
            viewed.clear(); rated.clear(); memorized.clear(); index = 0; flipped = false; summary = false; renderCard();
        });
        findViewById(R.id.flash_home).setOnClickListener(v -> finish());
        if (state != null) {
            index = state.getInt(STATE_INDEX);
            flipped = state.getBoolean(STATE_FLIPPED);
            summary = state.getBoolean(STATE_SUMMARY);
            restore(viewed, state.getLongArray(STATE_VIEWED));
            restore(rated, state.getLongArray(STATE_RATED));
            restore(memorized, state.getLongArray(STATE_MEMORIZED));
            pendingRating = state.getString(STATE_PENDING_RATING);
            pendingWordId = state.getLong(STATE_PENDING_WORD);
            pendingAt = state.getLong(STATE_PENDING_AT);
            restoredCardIds = state.getLongArray(STATE_CARD_IDS);
        }
        tts = new TextToSpeech(getApplicationContext(), status -> speak.post(() -> {
            if (isDestroyed()) return;
            if (status == TextToSpeech.SUCCESS && tts != null) {
                int available = tts.setLanguage(Locale.ENGLISH);
                ttsReady = available != TextToSpeech.LANG_MISSING_DATA && available != TextToSpeech.LANG_NOT_SUPPORTED;
            }
            if (!ttsReady) showMessage(R.string.vocab_detail_tts_unavailable);
        }));
        if (dueMode) findViewById(R.id.flash_retry).setVisibility(View.GONE);
        DatabaseExecutor.submit(() -> {
            UserProfile loadedProfile = new ProfileRepository(this).get(UserSession.id(this));
            List<Vocabulary> loaded;
            if (!dueMode) loaded = new VocabularyRepository(this).list(topicId, UserSession.id(this), "", "all");
            else if (restoredCardIds == null) loaded = new LearningRepository(this).dueToday(UserSession.id(this), System.currentTimeMillis());
            else {
                // A rating can finish while Android recreates the Activity. Keep the session's original
                // order so removing that word from the due query cannot shift the restored index.
                List<Vocabulary> restored = new ArrayList<>();
                VocabularyRepository repository = new VocabularyRepository(this);
                for (long id : restoredCardIds) {
                    Vocabulary word = repository.get(id, UserSession.id(this));
                    if (word != null) restored.add(word);
                }
                loaded = restored;
            }
            return new LoadBundle(loadedProfile, loaded,
                    new LearningRepository(this).rememberedStreaks(UserSession.id(this), loaded));
        }, (bundle, error) -> {
            if (isFinishing() || isDestroyed()) return;
            loading.setVisibility(View.GONE);
            if (error != null) { showMessage(R.string.error_db); return; }
            profile = bundle.profile;
            streaks.clear(); streaks.putAll(bundle.streaks);
            cards.clear(); cards.addAll(bundle.words);
            if (cards.isEmpty()) { showMessage(dueMode ? R.string.review_empty_title : R.string.flashcard_no_words); return; }
            index = Math.min(index, cards.size() - 1);
            if (pendingRating != null) {
                busy = true;
                renderCard();
                finish.setEnabled(false);
                runRating();
            } else if (summary) showSummary(); else renderCard();
        });
    }

    private void renderCard() {
        if (cards.isEmpty()) return;
        summary = false;
        summaryView.setVisibility(View.GONE);
        content.setVisibility(View.VISIBLE);
        message.setVisibility(View.GONE);
        Vocabulary word = cards.get(index);
        viewed.add(word.id);
        progress.setText(getString(R.string.flashcard_progress_format, index + 1, cards.size()));
        int pct = (int) (100L * (index + 1) / Math.max(1, cards.size()));
        progressBar.setProgressCompat(pct, true);

        if ("memorized".equals(word.status)) {
            wordStatus.setText(R.string.status_memorized);
            wordStatus.setBackgroundResource(R.drawable.bg_pill_green);
            wordStatus.setTextColor(ContextCompat.getColor(this, R.color.color_green_text));
        } else if ("learning".equals(word.status)) {
            wordStatus.setText(R.string.status_learning);
            wordStatus.setBackgroundResource(R.drawable.bg_pill_orange);
            wordStatus.setTextColor(ContextCompat.getColor(this, R.color.color_amber_accent));
        } else {
            wordStatus.setText(R.string.status_new);
            wordStatus.setBackgroundResource(R.drawable.bg_pill_gray);
            wordStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }

        english.setText(word.english);
        if (word.phonetic == null || word.phonetic.trim().isEmpty()) {
            phonetic.setVisibility(View.GONE);
        } else {
            phonetic.setVisibility(View.VISIBLE);
            phonetic.setText(word.phonetic);
        }
        meaning.setText(word.vietnamese);
        backWord.setText(word.english);
        String extra = word.example.isEmpty() ? "" : "\"" + word.example + "\"" + (word.translation.isEmpty() ? "" : "\n→ " + word.translation);
        example.setText(extra);
        // Both faces sit in one FrameLayout cell, so the taller face sets the height of both: no jump on flip.
        example.setVisibility(extra.isEmpty() ? View.GONE : View.VISIBLE);
        cardFront.setContentDescription(getString(R.string.flashcard_card_accessibility, word.english,
                getString(R.string.flashcard_tap_hint)));
        cardBack.setContentDescription(getString(R.string.flashcard_card_accessibility, word.vietnamese,
                getString(R.string.flashcard_tap_hide)));
        showFace();
        previous.setEnabled(index > 0 && !busy);
        next.setEnabled(!busy);
        next.setText(index + 1 < cards.size() ? R.string.flashcard_next : R.string.phase3_finish);
        setRatingEnabled(!busy);
        updateRatingLabels(word);
    }

    /** Shows on each button how many days until this word comes back, including the REMEMBERED streak growth. */
    private void updateRatingLabels(Vocabulary word) {
        if (profile == null) return;
        Integer streak = streaks.get(word.id);
        int s = streak == null ? 0 : streak;
        setRatingLabel(forgot, R.string.flashcard_btn_forgot, ReviewSchedule.FORGOT, s);
        setRatingLabel(hard, R.string.flashcard_btn_hard, ReviewSchedule.HARD, s);
        setRatingLabel(remembered, R.string.flashcard_btn_remembered, ReviewSchedule.REMEMBERED, s);
    }

    private void setRatingLabel(MaterialButton button, int labelId, String rating, int streak) {
        int days = ReviewSchedule.intervalDays(rating, profile.forgotDays, profile.hardDays, profile.rememberedDays, streak);
        button.setText(getString(R.string.flashcard_rating_label_format, getString(labelId),
                getString(R.string.flashcard_days_format, days)));
    }

    /** Shows the face matching {@link #flipped} with no rotation; the hidden face stays laid out (INVISIBLE). */
    private void showFace() {
        resetFace(cardFront);
        resetFace(cardBack);
        cardFront.setVisibility(flipped ? View.INVISIBLE : View.VISIBLE);
        cardBack.setVisibility(flipped ? View.VISIBLE : View.INVISIBLE);
    }

    private static void resetFace(View face) {
        face.setRotationY(0f);
        face.setScaleX(1f);
        face.setScaleY(1f);
    }

    /**
     * 3D flip between two faces of equal height: the visible face turns edge-on while shrinking slightly,
     * then the other face turns in from the opposite side. Both halves run on a hardware layer.
     */
    private void flipCard() {
        if (cards.isEmpty() || animating || busy) return;
        animating = true;
        final View from = flipped ? cardBack : cardFront;
        final View to = flipped ? cardFront : cardBack;
        final float direction = flipped ? -1f : 1f;
        flipped = !flipped;
        from.animate().rotationY(90f * direction).scaleX(FLIP_SCALE).scaleY(FLIP_SCALE)
                .setDuration(FLIP_HALF_MS).setInterpolator(new AccelerateInterpolator(1.5f)).withLayer()
                .withEndAction(() -> {
                    if (isDestroyed()) return;
                    from.setVisibility(View.INVISIBLE);
                    resetFace(from);
                    to.setRotationY(-90f * direction);
                    to.setScaleX(FLIP_SCALE);
                    to.setScaleY(FLIP_SCALE);
                    to.setVisibility(View.VISIBLE);
                    to.animate().rotationY(0f).scaleX(1f).scaleY(1f)
                            .setDuration(FLIP_HALF_MS).setInterpolator(new DecelerateInterpolator(1.5f)).withLayer()
                            .withEndAction(() -> animating = false).start();
                }).start();
    }

    /**
     * Slides the current card out, swaps in the card at {@code newIndex} face-up (front) and slides it in from
     * the other side. direction: 1 = next (moves left), -1 = previous (moves right).
     */
    private void moveTo(int newIndex, int direction) {
        cancelCardAnimation();
        animating = true;
        final float offset = cardView.getWidth() * SLIDE_FRACTION;
        cardView.animate().translationX(-offset * direction).alpha(0f)
                .setDuration(SLIDE_OUT_MS).setInterpolator(new AccelerateInterpolator()).withLayer()
                .withEndAction(() -> {
                    if (isDestroyed()) return;
                    index = newIndex;
                    flipped = false;
                    renderCard();
                    cardView.setTranslationX(offset * direction);
                    cardView.animate().translationX(0f).alpha(1f)
                            .setDuration(SLIDE_IN_MS).setInterpolator(new DecelerateInterpolator()).withLayer()
                            .withEndAction(() -> animating = false).start();
                }).start();
    }

    /** Stops any running card animation and snaps the card to its resting state. */
    private void cancelCardAnimation() {
        cardView.animate().cancel();
        cardFront.animate().cancel();
        cardBack.animate().cancel();
        cardView.setTranslationX(0f);
        cardView.setAlpha(1f);
        showFace();
        animating = false;
    }

    private void rate(String rating) {
        if (busy || animating || cards.isEmpty()) return;
        pendingWordId = cards.get(index).id;
        pendingRating = rating;
        pendingAt = System.currentTimeMillis();
        busy = true;
        setRatingEnabled(false);
        previous.setEnabled(false); next.setEnabled(false); finish.setEnabled(false);
        runRating();
    }

    private void runRating() {
        final long wordId = pendingWordId;
        final long timestamp = pendingAt;
        final String rating = pendingRating;
        DatabaseExecutor.submit(() -> new LearningRepository(this).rateOnce(UserSession.id(this), wordId, rating, timestamp,
                dueMode ? "review" : "flashcard"), (saved, error) -> {
            if (isFinishing() || isDestroyed()) return;
            busy = false; finish.setEnabled(true);
            pendingRating = null;
            if (error != null) { renderCard(); showMessage(R.string.error_db); return; }
            rated.add(wordId);
            if ("remembered".equals(rating)) memorized.add(wordId); else memorized.remove(wordId);
            // Only advance the streak when this call actually stored the rating (it is idempotent on restore).
            Integer old = streaks.get(wordId);
            if (Boolean.TRUE.equals(saved)) streaks.put(wordId, ReviewSchedule.nextStreak(rating, old == null ? 0 : old));
            if (index + 1 == cards.size()) showSummary();
            else moveTo(index + 1, 1);
        });
    }

    private void setRatingEnabled(boolean enabled) {
        forgot.setEnabled(enabled); hard.setEnabled(enabled); remembered.setEnabled(enabled);
    }

    private void showSummary() {
        if (busy || cards.isEmpty()) return;
        cancelCardAnimation();
        summary = true;
        content.setVisibility(View.GONE);
        summaryView.setVisibility(View.VISIBLE);
        message.setVisibility(View.GONE);
        ((TextView) findViewById(R.id.flash_viewed)).setText(getString(R.string.flashcard_summary_viewed_format, viewed.size()));
        ((TextView) findViewById(R.id.flash_rated)).setText(getString(R.string.flashcard_summary_rated_format, rated.size()));
        ((TextView) findViewById(R.id.flash_memorized)).setText(getString(R.string.flashcard_summary_memorized_format, memorized.size()));
    }

    private void speakCurrent() {
        if (!ttsReady || tts == null) { Toast.makeText(this, R.string.vocab_detail_tts_unavailable, Toast.LENGTH_LONG).show(); return; }
        if (!cards.isEmpty() && tts.speak(cards.get(index).english, TextToSpeech.QUEUE_FLUSH, null, "lexi-word") == TextToSpeech.ERROR)
            Toast.makeText(this, R.string.error_tts_unavailable, Toast.LENGTH_SHORT).show();
    }

    private void showMessage(int textId) { message.setText(textId); message.setVisibility(View.VISIBLE); }
    private static void restore(Set<Long> target, long[] ids) { if (ids != null) for (long id : ids) target.add(id); }
    private static long[] values(Set<Long> ids) { long[] result = new long[ids.size()]; int i = 0; for (Long id : ids) result[i++] = id; return result; }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt(STATE_INDEX, index);
        state.putBoolean(STATE_FLIPPED, flipped);
        state.putBoolean(STATE_SUMMARY, summary);
        state.putLongArray(STATE_VIEWED, values(viewed));
        state.putLongArray(STATE_RATED, values(rated));
        state.putLongArray(STATE_MEMORIZED, values(memorized));
        state.putString(STATE_PENDING_RATING, pendingRating);
        state.putLong(STATE_PENDING_WORD, pendingWordId);
        state.putLong(STATE_PENDING_AT, pendingAt);
        long[] sessionIds = new long[cards.size()];
        for (int i = 0; i < cards.size(); i++) sessionIds[i] = cards.get(i).id;
        if (sessionIds.length > 0) state.putLongArray(STATE_CARD_IDS, sessionIds);
        super.onSaveInstanceState(state);
    }

    @Override protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        super.onDestroy();
    }

    private static final class LoadBundle {
        final UserProfile profile;
        final List<Vocabulary> words;
        final Map<Long, Integer> streaks;
        LoadBundle(UserProfile profile, List<Vocabulary> words, Map<Long, Integer> streaks) {
            this.profile = profile; this.words = words; this.streaks = streaks;
        }
    }
}
