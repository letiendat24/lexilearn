package com.lexilearn.app;

import android.os.Bundle;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Lifecycle;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.lexilearn.app.ui.HomeFragment;
import com.lexilearn.app.ui.ProfileFragment;
import com.lexilearn.app.ui.ReviewFragment;
import com.lexilearn.app.ui.TopicListFragment;

public final class MainActivity extends AppCompatActivity {
    private static final String KEY_TAB = "selected_tab";
    private int selectedTab = R.id.nav_home;
    private BottomNavigationView nav;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        if (savedInstanceState != null) selectedTab = savedInstanceState.getInt(KEY_TAB, R.id.nav_home);
        nav = findViewById(R.id.bottom_navigation);
        nav.setSaveEnabled(false);
        nav.setOnItemSelectedListener(item -> {
            if (getSupportFragmentManager().isStateSaved()) return false;
            showTab(item.getItemId());
            return true;
        });
        nav.setSelectedItemId(selectedTab);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (selectedTab != R.id.nav_home && nav != null) {
                    nav.setSelectedItemId(R.id.nav_home);
                } else {
                    setEnabled(false);
                    try { getOnBackPressedDispatcher().onBackPressed(); }
                    finally { setEnabled(true); }
                }
            }
        });
    }

    public void switchToTab(int tabId) {
        if (nav != null) nav.setSelectedItemId(tabId);
    }

    private void showTab(int tabId) {
        String tag = String.valueOf(tabId);
        Fragment target = getSupportFragmentManager().findFragmentByTag(tag);
        if (target == null) {
            if (tabId == R.id.nav_topics) target = new TopicListFragment();
            else if (tabId == R.id.nav_review) target = new ReviewFragment();
            else if (tabId == R.id.nav_profile) target = new ProfileFragment();
            else target = new HomeFragment();
        }
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction().setReorderingAllowed(true);
        for (Fragment current : getSupportFragmentManager().getFragments()) {
            if (current != target && current.isAdded()) {
                transaction.hide(current).setMaxLifecycle(current, Lifecycle.State.STARTED);
            }
        }
        if (!target.isAdded()) transaction.add(R.id.fragment_container, target, tag);
        transaction.show(target).setMaxLifecycle(target, Lifecycle.State.RESUMED).setPrimaryNavigationFragment(target);
        transaction.commitNow();
        selectedTab = tabId;
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt(KEY_TAB, selectedTab);
        super.onSaveInstanceState(state);
    }
}
