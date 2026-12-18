package com.lexilearn.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.EditText;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.lexilearn.app.ui.OnboardingActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DashboardNavigationInstrumentedTest {
    @Test public void switchingTabsKeepsSearchAndBackReturnsHome() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                activity.switchToTab(R.id.nav_topics);
                Fragment topics = activity.getSupportFragmentManager().findFragmentByTag(String.valueOf(R.id.nav_topics));
                ((EditText) topics.requireView().findViewById(R.id.topic_search)).setText("travel");
                topics.requireView().findViewById(R.id.topic_chip_new).performClick();
                activity.switchToTab(R.id.nav_profile);
                assertEquals(Lifecycle.State.STARTED, topics.getLifecycle().getCurrentState());
                activity.switchToTab(R.id.nav_topics);
                assertSame(topics, activity.getSupportFragmentManager().findFragmentByTag(String.valueOf(R.id.nav_topics)));
                assertEquals("travel", ((EditText) topics.requireView().findViewById(R.id.topic_search)).getText().toString());
                assertTrue(((com.google.android.material.chip.Chip) topics.requireView().findViewById(R.id.topic_chip_new)).isChecked());
                activity.getOnBackPressedDispatcher().onBackPressed();
                assertEquals(R.id.nav_home, ((BottomNavigationView) activity.findViewById(R.id.bottom_navigation)).getSelectedItemId());
                assertTrue(topics.isHidden());
                assertEquals(3, activity.getSupportFragmentManager().getFragments().size());
            });
        }
    }

    @Test public void recreationRestoresSelectedTabAndSearchWithoutDuplicateFragments() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                activity.switchToTab(R.id.nav_topics);
                Fragment topics = activity.getSupportFragmentManager().findFragmentByTag(String.valueOf(R.id.nav_topics));
                ((EditText) topics.requireView().findViewById(R.id.topic_search)).setText("hello");
                topics.requireView().findViewById(R.id.topic_chip_new).performClick();
                activity.switchToTab(R.id.nav_review);
            });
            scenario.recreate();
            scenario.onActivity(activity -> {
                assertEquals(R.id.nav_review, ((BottomNavigationView) activity.findViewById(R.id.bottom_navigation)).getSelectedItemId());
                Fragment review = activity.getSupportFragmentManager().findFragmentByTag(String.valueOf(R.id.nav_review));
                assertFalse(review.isHidden());
                assertEquals(Lifecycle.State.RESUMED, review.getLifecycle().getCurrentState());
                activity.switchToTab(R.id.nav_topics);
                Fragment topics = activity.getSupportFragmentManager().findFragmentByTag(String.valueOf(R.id.nav_topics));
                assertEquals("hello", ((EditText) topics.requireView().findViewById(R.id.topic_search)).getText().toString());
                assertTrue(((com.google.android.material.chip.Chip) topics.requireView().findViewById(R.id.topic_chip_new)).isChecked());
                assertEquals(3, activity.getSupportFragmentManager().getFragments().size());
            });
        }
    }

    @Test public void onboardingRestoresPageAndBackMovesToPreviousPage() {
        try (ActivityScenario<OnboardingActivity> scenario = ActivityScenario.launch(OnboardingActivity.class)) {
            scenario.onActivity(activity -> ((ViewPager2) activity.findViewById(R.id.onboarding_pager)).setCurrentItem(2, false));
            scenario.recreate();
            scenario.onActivity(activity -> {
                ViewPager2 pager = activity.findViewById(R.id.onboarding_pager);
                assertEquals(2, pager.getCurrentItem());
                activity.getOnBackPressedDispatcher().onBackPressed();
                assertEquals(1, pager.getCurrentItem());
                assertFalse(activity.isFinishing());
            });
        }
    }

    @Test public void replayFinishesIntoTheSameMainActivity() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences prefs = context.getSharedPreferences("lexilearn_onboarding", Context.MODE_PRIVATE);
        boolean hadValue = prefs.contains("onboarding_done");
        boolean oldValue = prefs.getBoolean("onboarding_done", false);
        for (int button : new int[]{R.id.onboarding_skip, R.id.onboarding_start, R.id.onboarding_continue}) {
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                final MainActivity[] original = new MainActivity[1];
                scenario.onActivity(activity -> {
                    original[0] = activity;
                    activity.switchToTab(R.id.nav_profile);
                    activity.startActivity(new Intent(activity, OnboardingActivity.class));
                });
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                    java.util.Collection<android.app.Activity> resumed = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
                            .getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED);
                    OnboardingActivity onboarding = null;
                    for (android.app.Activity activity : resumed)
                        if (activity instanceof OnboardingActivity) onboarding = (OnboardingActivity) activity;
                    assertNotNull(onboarding);
                    if (button == R.id.onboarding_continue)
                        ((ViewPager2) onboarding.findViewById(R.id.onboarding_pager)).setCurrentItem(2, false);
                    onboarding.findViewById(button).performClick();
                });
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                scenario.onActivity(activity -> {
                    assertSame(original[0], activity);
                    assertEquals(R.id.nav_profile, ((BottomNavigationView) activity.findViewById(R.id.bottom_navigation)).getSelectedItemId());
                    assertEquals(View.VISIBLE, activity.findViewById(R.id.profile_frag_onboarding_btn).getVisibility());
                });
                assertTrue(prefs.getBoolean("onboarding_done", false));
            } finally {
                SharedPreferences.Editor editor = prefs.edit();
                if (hadValue) editor.putBoolean("onboarding_done", oldValue);
                else editor.remove("onboarding_done");
                editor.commit();
            }
        }
    }
}
