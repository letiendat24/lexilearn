package com.lexilearn.app;

import android.app.Activity;
import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Chronometer;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.Chip;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.data.repository.ProfileRepository;
import com.lexilearn.app.data.repository.QuizRepository;
import com.lexilearn.app.data.repository.TopicRepository;
import com.lexilearn.app.data.repository.VocabularyRepository;
import com.lexilearn.app.domain.QuizGenerator;
import com.lexilearn.app.domain.QuizDuration;
import com.lexilearn.app.model.Vocabulary;
import com.lexilearn.app.model.QuizAttempt;
import com.lexilearn.app.ui.QuizActivity;
import com.lexilearn.app.ui.QuizHistoryActivity;
import com.lexilearn.app.utils.UserSession;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static org.junit.Assert.*;

/** Uses disposable topics/profile; never clears the application's existing database. */
@RunWith(AndroidJUnit4.class)
public class QuizUiInstrumentedTest {
    private static final String[] EN = {"apple", "book", "cat", "dog", "egg", "fish"};
    private static final String[] VI = {"quả táo", "quyển sách", "con mèo", "con chó", "quả trứng", "con cá"};
    private Context context;
    private long originalUser, userId, topicId, emptyTopicId;
    private String topicName, emptyTopicName;

    @Before public void createFixture() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        originalUser = UserSession.id(context);
        String suffix = String.valueOf(System.nanoTime());
        userId = new ProfileRepository(context).save(0, "Quiz UI " + suffix, 10, "20:00", false, 1, 3, 7);
        UserSession.select(context, userId);
        topicName = "Quiz UI " + suffix;
        topicId = new TopicRepository(context).save(0, topicName, "Temporary UI test");
        emptyTopicName = "Quiz empty " + suffix;
        emptyTopicId = new TopicRepository(context).save(0, emptyTopicName, "Temporary UI test");
        for (int i = 0; i < EN.length; i++)
            new VocabularyRepository(context).save(0, topicId, EN[i], VI[i], "", "", "");
    }

    @After public void removeFixture() {
        onMain(() -> {
            for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                activity.finish();
        });
        UserSession.select(context, originalUser);
        android.database.sqlite.SQLiteDatabase db = LexiDatabase.get(context).getWritableDatabase();
        // Drain queued database callbacks before removing only this test's records.
        java.util.concurrent.CountDownLatch drained = new java.util.concurrent.CountDownLatch(1);
        com.lexilearn.app.utils.DatabaseExecutor.submit(() -> true, (value, error) -> drained.countDown());
        try { assertTrue(drained.await(10, java.util.concurrent.TimeUnit.SECONDS)); }
        catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new AssertionError(exception); }
        db.delete("users", "id=?", new String[]{String.valueOf(userId)});
        db.delete("vocabulary", "topic_id IN (?,?)", new String[]{String.valueOf(topicId), String.valueOf(emptyTopicId)});
        db.delete("topics", "id IN (?,?)", new String[]{String.valueOf(topicId), String.valueOf(emptyTopicId)});
    }

    @Test public void everyFormatScoresPersistsAndReviewsAllFourOptions() {
        int[] formats = {R.id.quiz_fmt_en_vi, R.id.quiz_fmt_vi_en, R.id.quiz_fmt_mixed};
        for (int i = 0; i < formats.length; i++) {
            final int historyCount = i + 1;
            try (ActivityScenario<QuizActivity> scenario = ActivityScenario.launch(QuizActivity.intent(context, topicId))) {
                setup(formats[i], 3);
                completeQuiz(true);
                QuizRepository repository = new QuizRepository(context);
                assertEquals(i + 1, repository.history(userId).size());
                QuizAttempt attempt = repository.history(userId).get(0);
                assertEquals(3, attempt.total); assertEquals(2, attempt.correct);
                String duration = context.getString(R.string.quiz_duration_format, QuizDuration.format(attempt.durationMillis));
                assertEquals(duration, readText(R.id.quiz_duration));
                scenario.recreate();
                await(activity -> text(activity, R.id.quiz_score).equals(context.getString(R.string.quiz_result_score_format, 2, 3)));
                assertEquals(i + 1, repository.history(userId).size());
                assertEquals(duration, readText(R.id.quiz_duration));
                onView(withId(R.id.quiz_review)).perform(scrollTo(), click());
                await(activity -> reviewCount(activity) == 3);
                assertEquals(duration, readText(R.id.history_review_duration));
                QuizGenerator.Question snapshot = repository.answers(attempt.id, userId).get(0);
                onMain(() -> {
                    RecyclerView list = resumed().findViewById(R.id.history_list);
                    RecyclerView.ViewHolder row = list.findViewHolderForAdapterPosition(0);
                    assertNotNull(row);
                    LinearLayout options = row.itemView.findViewById(R.id.review_options);
                    assertEquals(4, options.getChildCount());
                    for (int option = 0; option < 4; option++) {
                        View item = options.getChildAt(option);
                        assertEquals(context.getString(R.string.quiz_review_option_format,
                                String.valueOf((char) ('A' + option)), snapshot.options[option]),
                                ((TextView) item.findViewById(R.id.review_option_text)).getText().toString());
                        assertEquals(option == snapshot.correct || option == snapshot.selected,
                                item.findViewById(R.id.review_option_label).getVisibility() == View.VISIBLE);
                    }
                });
                onView(withId(R.id.review_chip_wrong)).perform(click());
                await(activity -> reviewCount(activity) == 1);
                onView(withId(R.id.review_chip_correct)).perform(click());
                await(activity -> reviewCount(activity) == 2);
                Activity previous = current();
                onMain(previous::recreate);
                await(activity -> activity != previous && reviewCount(activity) == 2
                        && ((Chip) activity.findViewById(R.id.review_chip_correct)).isChecked());
                onView(withId(R.id.history_review_done)).perform(click());
                await(activity -> activity instanceof QuizActivity);
                onView(withId(R.id.quiz_history)).perform(click());
                await(activity -> activity instanceof QuizHistoryActivity && reviewCount(activity) == historyCount);
                onMain(() -> {
                    RecyclerView list = resumed().findViewById(R.id.history_list);
                    View row = list.findViewHolderForAdapterPosition(0).itemView;
                    String detail = ((TextView) row.findViewById(R.id.item_history_detail)).getText().toString();
                    assertFalse(detail.contains(attempt.completedAt));
                    assertTrue(detail.contains(duration));
                    row.performClick();
                });
                await(activity -> reviewCount(activity) == 3);
                onView(withId(R.id.history_back)).perform(click());
                onView(withId(R.id.history_back)).perform(click());
            }
        }
    }

    @Test public void recreationKeepsSetupAndAnswerAndBackRequiresConfirmation() {
        try (ActivityScenario<QuizActivity> scenario = ActivityScenario.launch(QuizActivity.intent(context, topicId))) {
            setup(R.id.quiz_fmt_mixed, 3);
            scenario.recreate();
            await(activity -> visible(activity, R.id.quiz_setup));
            onMain(() -> {
                assertTrue(((Chip) resumed().findViewById(R.id.quiz_fmt_mixed)).isChecked());
                assertEquals(3, ((Spinner) resumed().findViewById(R.id.quiz_count)).getSelectedItem());
            });
            onView(withId(R.id.quiz_start)).perform(scrollTo(), click());
            await(activity -> visible(activity, R.id.quiz_play));
            String prompt = readText(R.id.quiz_question);
            await(activity -> {
                Chronometer timer = activity.findViewById(R.id.quiz_timer);
                return SystemClock.elapsedRealtime() - timer.getBase() >= 1100;
            });
            long[] elapsed = {0};
            onMain(() -> elapsed[0] = SystemClock.elapsedRealtime() - ((Chronometer) resumed().findViewById(R.id.quiz_timer)).getBase());
            onMain(() -> ((LinearLayout) resumed().findViewById(R.id.quiz_options)).getChildAt(2).performClick());
            scenario.recreate();
            await(activity -> text(activity, R.id.quiz_question).equals(prompt));
            assertSelected(2);
            onMain(() -> assertTrue(SystemClock.elapsedRealtime() - ((Chronometer) resumed().findViewById(R.id.quiz_timer)).getBase() >= elapsed[0]));
            pressBack();
            onView(withText(R.string.quiz_exit_continue)).perform(click());
            assertSelected(2);
            onView(withId(R.id.quiz_back)).perform(click());
            onView(withText(R.string.quiz_exit_confirm)).perform(click());
            assertTrue(new QuizRepository(context).history(userId).isEmpty());
        }
    }

    @Test public void retryCreatesNewAttemptAndHomeActuallyOpensHomeTab() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                activity.switchToTab(R.id.nav_topics);
                activity.startActivity(QuizActivity.intent(activity, topicId));
            });
            setup(R.id.quiz_fmt_en_vi, 2);
            completeQuiz(false);
            long first = new QuizRepository(context).history(userId).get(0).id;
            onView(withId(R.id.quiz_retry)).perform(scrollTo(), click());
            await(activity -> visible(activity, R.id.quiz_setup));
            completeQuiz(false);
            assertEquals(2, new QuizRepository(context).history(userId).size());
            assertNotEquals(first, new QuizRepository(context).history(userId).get(0).id);
            onView(withId(R.id.quiz_home)).perform(scrollTo(), click());
            await(activity -> activity instanceof MainActivity
                    && ((BottomNavigationView) activity.findViewById(R.id.bottom_navigation)).getSelectedItemId() == R.id.nav_home);
        }
    }

    @Test public void topicCanBeChangedAndAmbiguousDataDisablesStart() {
        try (ActivityScenario<QuizActivity> scenario = ActivityScenario.launch(QuizActivity.intent(context, topicId))) {
            await(activity -> visible(activity, R.id.quiz_setup));
            onView(withId(R.id.quiz_change_topic)).perform(scrollTo(), click());
            onView(withText(emptyTopicName)).perform(click());
            await(activity -> text(activity, R.id.quiz_topic).equals(emptyTopicName) && visible(activity, R.id.quiz_setup));
            onMain(() -> assertFalse(resumed().findViewById(R.id.quiz_start).isEnabled()));
        }
        android.database.sqlite.SQLiteDatabase db = LexiDatabase.get(context).getWritableDatabase();
        db.execSQL("UPDATE vocabulary SET vietnamese='trùng nghĩa' WHERE topic_id=?", new Object[]{topicId});
        try (ActivityScenario<QuizActivity> scenario = ActivityScenario.launch(QuizActivity.intent(context, topicId))) {
            await(activity -> visible(activity, R.id.quiz_setup));
            for (int format : new int[]{R.id.quiz_fmt_en_vi, R.id.quiz_fmt_vi_en, R.id.quiz_fmt_mixed}) {
                onView(withId(format)).perform(click());
                onMain(() -> {
                    assertFalse(resumed().findViewById(R.id.quiz_start).isEnabled());
                    assertEquals(context.getString(R.string.quiz_setup_not_enough_words), text(resumed(), R.id.quiz_message));
                });
            }
        }
    }

    @Test public void saveFailureKeepsAnswersAndCanBeRetried() {
        android.database.sqlite.SQLiteDatabase db = LexiDatabase.get(context).getWritableDatabase();
        String trigger = "quiz_ui_fail_" + userId;
        db.execSQL("CREATE TRIGGER " + trigger + " BEFORE INSERT ON quiz_attempts WHEN NEW.user_id=" + userId
                + " BEGIN SELECT RAISE(ABORT,'test save failure'); END");
        try (ActivityScenario<QuizActivity> scenario = ActivityScenario.launch(QuizActivity.intent(context, topicId))) {
            setup(R.id.quiz_fmt_en_vi, 1);
            onView(withId(R.id.quiz_start)).perform(scrollTo(), click());
            await(activity -> visible(activity, R.id.quiz_play));
            onMain(() -> ((LinearLayout) resumed().findViewById(R.id.quiz_options)).getChildAt(1).performClick());
            onView(withId(R.id.quiz_next)).perform(scrollTo(), click());
            await(activity -> visible(activity, R.id.quiz_play)
                    && text(activity, R.id.quiz_message).equals(context.getString(R.string.quiz_save_error)));
            assertSelected(1);
            assertTrue(new QuizRepository(context).history(userId).isEmpty());
            db.execSQL("DROP TRIGGER " + trigger);
            onView(withId(R.id.quiz_next)).perform(scrollTo(), click());
            await(activity -> visible(activity, R.id.quiz_result));
            assertEquals(1, new QuizRepository(context).history(userId).size());
        } finally { db.execSQL("DROP TRIGGER IF EXISTS " + trigger); }
    }

    @Test public void historyFiltersSavedTopicNamesAndRestoresSelection() {
        for (int i = 0; i < EN.length; i++)
            new VocabularyRepository(context).save(0, emptyTopicId, EN[i], VI[i], "", "", "");
        QuizRepository repository = new QuizRepository(context);
        long first = saveAttempt(topicId, topicName, "first", 1000, 96000);
        saveAttempt(topicId, topicName, "second", 1000, 181000);
        saveAttempt(emptyTopicId, emptyTopicName, "other-topic", 1000, 61000);
        android.database.sqlite.SQLiteDatabase db = LexiDatabase.get(context).getWritableDatabase();
        db.delete("vocabulary", "topic_id=?", new String[]{String.valueOf(topicId)});
        db.delete("topics", "id=?", new String[]{String.valueOf(topicId)});

        try (ActivityScenario<QuizHistoryActivity> scenario = ActivityScenario.launch(QuizHistoryActivity.history(context))) {
            await(activity -> reviewCount(activity) == 3 && visible(activity, R.id.history_filters));
            onMain(() -> {
                Spinner topics = resumed().findViewById(R.id.history_topic_filter);
                assertEquals(3, topics.getAdapter().getCount());
            });
            selectHistoryTopic(topicName);
            await(activity -> reviewCount(activity) == 2);
            assertHistoryTitles(topicName);
            scenario.recreate();
            await(activity -> reviewCount(activity) == 2
                    && topicName.equals(((Spinner) activity.findViewById(R.id.history_topic_filter)).getSelectedItem()));
            assertHistoryTitles(topicName);
            onMain(() -> {
                RecyclerView list = resumed().findViewById(R.id.history_list);
                String detail = textInRow(list, 0, R.id.item_history_detail);
                assertTrue(detail.contains(context.getString(R.string.quiz_duration_format, "03:00")));
                list.findViewHolderForAdapterPosition(0).itemView.performClick();
            });
            await(activity -> visible(activity, R.id.history_review_header));
            assertEquals(context.getString(R.string.quiz_duration_format, "03:00"), readText(R.id.history_review_duration));
            onView(withId(R.id.history_back)).perform(click());
            await(activity -> reviewCount(activity) == 2 && visible(activity, R.id.history_filters));
            selectHistoryTopic(emptyTopicName);
            await(activity -> reviewCount(activity) == 1);
            assertHistoryTitles(emptyTopicName);
            selectHistoryTopic(context.getString(R.string.quiz_history_all_topics));
            await(activity -> reviewCount(activity) == 3);
            assertEquals(95000, repository.attempt(first, userId).durationMillis);
        }
    }

    @Test public void emptyHistoryShowsAllTopicsAndNoAttempts() {
        try (ActivityScenario<QuizHistoryActivity> scenario = ActivityScenario.launch(QuizHistoryActivity.history(context))) {
            await(activity -> visible(activity, R.id.history_filters) && reviewCount(activity) == 0);
            assertEquals(context.getString(R.string.quiz_history_empty_title), readText(R.id.history_message));
            onMain(() -> assertEquals(1, ((Spinner) resumed().findViewById(R.id.history_topic_filter)).getAdapter().getCount()));
            onMain(() -> assertFalse(resumed().findViewById(R.id.history_delete_all).isEnabled()));
        }
    }

    @Test public void historyCanDeleteOneOrAllWithConfirmationWhileFiltered() {
        long first=saveAttempt(topicId,topicName,"first",1000,2000);
        long second=saveAttempt(topicId,topicName,"second",1000,3000);
        // A different saved topic name is enough to test the history filter without extra vocabulary.
        saveAttempt(topicId,emptyTopicName,"other-topic",1000,4000);
        QuizRepository repository=new QuizRepository(context);
        try (ActivityScenario<QuizHistoryActivity> scenario=ActivityScenario.launch(QuizHistoryActivity.history(context))) {
            await(activity -> reviewCount(activity)==3 && activity.findViewById(R.id.history_delete_all).isEnabled());
            selectHistoryTopic(topicName);
            await(activity -> reviewCount(activity)==2);
            clickDeleteRow(0);
            onView(withText(R.string.btn_cancel)).inRoot(isDialog()).perform(click());
            assertEquals(3,repository.history(userId).size());
            assertNotNull(repository.attempt(second,userId));
            clickDeleteRow(0);
            onView(withText(R.string.btn_delete)).inRoot(isDialog()).perform(click());
            await(activity -> reviewCount(activity)==1 && activity.findViewById(R.id.history_delete_all).isEnabled());
            assertEquals(2,repository.history(userId).size());
            assertNull(repository.attempt(second,userId));
            assertTrue(repository.answers(second,userId).isEmpty());
            assertNotNull(repository.attempt(first,userId));
            assertHistoryTitles(topicName);

            onView(withId(R.id.history_delete_all)).perform(click());
            onView(withText(context.getString(R.string.quiz_history_delete_all_message,2)))
                    .inRoot(isDialog())
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(
                            androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
            onView(withText(R.string.btn_cancel)).inRoot(isDialog()).perform(click());
            assertEquals(2,repository.history(userId).size());
            scenario.recreate();
            await(activity -> reviewCount(activity)==1 && topicName.equals(
                    ((Spinner) activity.findViewById(R.id.history_topic_filter)).getSelectedItem()));
            onView(withId(R.id.history_delete_all)).perform(click());
            onView(withText(R.string.btn_delete)).perform(click());
            await(activity -> reviewCount(activity)==0 && visible(activity,R.id.history_message)
                    && !activity.findViewById(R.id.history_delete_all).isEnabled());
            assertTrue(repository.history(userId).isEmpty());
            assertEquals(context.getString(R.string.quiz_history_empty_title),readText(R.id.history_message));
            onMain(() -> assertEquals(context.getString(R.string.quiz_history_all_topics),
                    ((Spinner) resumed().findViewById(R.id.history_topic_filter)).getSelectedItem()));
        }
    }

    @Test public void deletingLastAttemptOfFilteredTopicResetsFilter() {
        saveAttempt(topicId,topicName,"first",1000,2000);
        saveAttempt(topicId,emptyTopicName,"other-topic",1000,3000);
        try (ActivityScenario<QuizHistoryActivity> scenario=ActivityScenario.launch(QuizHistoryActivity.history(context))) {
            await(activity -> reviewCount(activity)==2 && activity.findViewById(R.id.history_delete_all).isEnabled());
            selectHistoryTopic(topicName);
            await(activity -> reviewCount(activity)==1);
            clickDeleteRow(0);
            onView(withText(R.string.btn_delete)).inRoot(isDialog()).perform(click());
            await(activity -> reviewCount(activity)==1 && context.getString(R.string.quiz_history_all_topics).equals(
                    ((Spinner) activity.findViewById(R.id.history_topic_filter)).getSelectedItem()));
            assertHistoryTitles(emptyTopicName);
            onMain(() -> assertEquals(2,((Spinner) resumed().findViewById(R.id.history_topic_filter)).getAdapter().getCount()));
            scenario.recreate();
            await(activity -> reviewCount(activity)==1 && visible(activity,R.id.history_filters));
            assertHistoryTitles(emptyTopicName);
        }
    }

    @Test public void deleteFailureKeepsHistoryAndAllowsRetry() {
        saveAttempt(topicId,topicName,"first",1000,2000);
        android.database.sqlite.SQLiteDatabase db=LexiDatabase.get(context).getWritableDatabase();
        String trigger="quiz_ui_delete_fail_"+userId;
        db.execSQL("CREATE TRIGGER "+trigger+" BEFORE DELETE ON quiz_attempts WHEN OLD.user_id="+userId
                +" BEGIN SELECT RAISE(ABORT,'test delete failure'); END");
        try (ActivityScenario<QuizHistoryActivity> scenario=ActivityScenario.launch(QuizHistoryActivity.history(context))) {
            await(activity -> reviewCount(activity)==1 && activity.findViewById(R.id.history_delete_all).isEnabled());
            onView(withId(R.id.history_delete_all)).perform(click());
            onView(withText(R.string.btn_delete)).perform(click());
            await(activity -> text(activity,R.id.history_message).equals(context.getString(R.string.quiz_history_delete_error)));
            assertEquals(1,new QuizRepository(context).history(userId).size());
            assertHistoryTitles(topicName);
            db.execSQL("DROP TRIGGER "+trigger);
            onView(withId(R.id.history_delete_all)).perform(click());
            onView(withText(R.string.btn_delete)).perform(click());
            await(activity -> reviewCount(activity)==0 && visible(activity,R.id.history_message));
            assertTrue(new QuizRepository(context).history(userId).isEmpty());
        } finally { db.execSQL("DROP TRIGGER IF EXISTS "+trigger); }
    }

    @Test public void returningToResultAfterDeletingHistoryDisablesReview() {
        try (ActivityScenario<QuizActivity> scenario=ActivityScenario.launch(QuizActivity.intent(context,topicId))) {
            setup(R.id.quiz_fmt_en_vi,1);
            completeQuiz(false);
            onView(withId(R.id.quiz_history)).perform(click());
            await(activity -> reviewCount(activity)==1 && activity.findViewById(R.id.history_delete_all).isEnabled());
            onView(withId(R.id.history_delete_all)).perform(click());
            onView(withText(R.string.btn_delete)).perform(click());
            await(activity -> reviewCount(activity)==0 && visible(activity,R.id.history_message));
            onView(withId(R.id.history_back)).perform(click());
            await(activity -> visible(activity,R.id.quiz_result) && !activity.findViewById(R.id.quiz_review).isEnabled());
            assertEquals(context.getString(R.string.quiz_result_history_deleted),readText(R.id.quiz_message));
            assertTrue(new QuizRepository(context).history(userId).isEmpty());
            scenario.recreate();
            await(activity -> visible(activity,R.id.quiz_result) && !activity.findViewById(R.id.quiz_review).isEnabled());
            assertTrue(new QuizRepository(context).history(userId).isEmpty());
            onView(withId(R.id.quiz_retry)).perform(scrollTo(),click());
            await(activity -> visible(activity,R.id.quiz_setup));
        }
    }

    private void clickDeleteRow(int position) {
        onView(withId(R.id.history_list)).perform(new androidx.test.espresso.ViewAction() {
            @Override public org.hamcrest.Matcher<View> getConstraints() {
                return androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(RecyclerView.class);
            }
            @Override public String getDescription() { return "tap the delete button in history row " + position; }
            @Override public void perform(androidx.test.espresso.UiController controller, View view) {
                RecyclerView.ViewHolder row=((RecyclerView) view).findViewHolderForAdapterPosition(position);
                assertNotNull(row);
                View button=row.itemView.findViewById(R.id.item_history_delete);
                assertTrue(button.isEnabled());
                click().perform(controller,button);
            }
        });
    }

    private long saveAttempt(long sourceTopic, String name, String token, long started, long completed) {
        List<QuizGenerator.Word> words = new ArrayList<>();
        for (Vocabulary word : new VocabularyRepository(context).list(sourceTopic, userId, "", "all"))
            words.add(new QuizGenerator.Word(word.id, word.english, word.vietnamese));
        List<QuizGenerator.Question> questions = QuizGenerator.generate(words, 1, QuizGenerator.EN_VI, new Random(3));
        for (QuizGenerator.Question question : questions) question.selected = question.correct;
        return new QuizRepository(context).save(userId, sourceTopic, name, QuizGenerator.EN_VI, token, questions, started, completed);
    }

    private void selectHistoryTopic(String name) {
        onView(withId(R.id.history_topic_filter)).perform(click());
        onView(withText(name)).perform(click());
    }

    private void assertHistoryTitles(String expected) {
        onMain(() -> {
            RecyclerView list = resumed().findViewById(R.id.history_list);
            for (int i = 0; i < list.getAdapter().getItemCount(); i++)
                assertEquals(expected, textInRow(list, i, R.id.item_history_title));
        });
    }

    private static String textInRow(RecyclerView list, int position, int id) {
        return ((TextView) list.findViewHolderForAdapterPosition(position).itemView.findViewById(id)).getText().toString();
    }

    private void setup(int format, int count) {
        await(activity -> visible(activity, R.id.quiz_setup));
        onView(withId(format)).perform(click());
        onMain(() -> ((Spinner) resumed().findViewById(R.id.quiz_count)).setSelection(count - 1));
    }

    private void completeQuiz(boolean firstWrong) {
        int[] total = {0};
        onMain(() -> total[0] = (Integer) ((Spinner) resumed().findViewById(R.id.quiz_count)).getSelectedItem());
        onView(withId(R.id.quiz_start)).perform(scrollTo(), click());
        await(activity -> visible(activity, R.id.quiz_play));
        for (int question = 0; question < total[0]; question++) {
            final boolean chooseWrong = firstWrong && question == 0;
            onMain(() -> {
                Activity activity = resumed();
                String prompt = text(activity, R.id.quiz_question);
                String correct = null;
                for (int i = 0; i < EN.length; i++) {
                    if (prompt.contains("\"" + EN[i] + "\"")) correct = VI[i];
                    if (prompt.contains("\"" + VI[i] + "\"")) correct = EN[i];
                }
                assertNotNull(correct);
                LinearLayout options = activity.findViewById(R.id.quiz_options);
                int choice = -1;
                for (int i = 0; i < 4; i++) {
                    String option = ((TextView) options.getChildAt(i).findViewById(R.id.quiz_option_text)).getText().toString();
                    if (correct.equals(option)) choice = i;
                }
                assertTrue(choice >= 0);
                if (chooseWrong) choice = (choice + 1) % 4;
                options.getChildAt(choice).performClick();
            });
            onView(withId(R.id.quiz_next)).perform(scrollTo(), click());
        }
        await(activity -> visible(activity, R.id.quiz_result));
        assertEquals(context.getString(R.string.quiz_result_score_format, total[0] - (firstWrong ? 1 : 0), total[0]), readText(R.id.quiz_score));
    }

    private void assertSelected(int index) {
        onMain(() -> assertTrue(((LinearLayout) resumed().findViewById(R.id.quiz_options)).getChildAt(index).isSelected()));
    }

    private static int reviewCount(Activity activity) {
        RecyclerView list = activity.findViewById(R.id.history_list);
        return list == null || list.getAdapter() == null ? -1 : list.getAdapter().getItemCount();
    }

    private static boolean visible(Activity activity, int id) {
        View view = activity.findViewById(id);
        return view != null && view.isShown();
    }

    private static String text(Activity activity, int id) {
        TextView view = activity.findViewById(id);
        return view == null ? "" : view.getText().toString();
    }

    private static String readText(int id) {
        String[] value = {""}; onMain(() -> value[0] = text(resumed(), id)); return value[0];
    }

    private static Activity current() {
        Activity[] value = {null}; onMain(() -> value[0] = resumed()); return value[0];
    }

    private static Activity resumed() {
        for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)) return activity;
        return null;
    }

    private static void onMain(Runnable action) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(action);
    }

    private static void await(Predicate<Activity> condition) {
        long deadline = SystemClock.uptimeMillis() + 10000;
        AtomicBoolean matched = new AtomicBoolean();
        do {
            onMain(() -> { Activity activity = resumed(); matched.set(activity != null && condition.test(activity)); });
            if (matched.get()) { InstrumentationRegistry.getInstrumentation().waitForIdleSync(); return; }
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        fail("Quiz UI did not reach the expected state within 10 seconds");
    }
}
