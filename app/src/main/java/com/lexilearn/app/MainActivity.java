package com.lexilearn.app;

import android.os.Bundle;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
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
        nav.setOnItemSelectedListener(item -> {
            selectedTab = item.getItemId();
            showTab(selectedTab);
            return true;
        });
        if (savedInstanceState == null) {
            nav.setSelectedItemId(selectedTab);
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (selectedTab != R.id.nav_home && nav != null) {
                    nav.setSelectedItemId(R.id.nav_home);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    public void switchToTab(int tabId) {
        if (nav != null) nav.setSelectedItemId(tabId);
    }

    private void showTab(int tabId) {
        Fragment fragment;
        if (tabId == R.id.nav_topics) fragment = new TopicListFragment();
        else if (tabId == R.id.nav_review) fragment = new ReviewFragment();
        else if (tabId == R.id.nav_profile) fragment = new ProfileFragment();
        else fragment = new HomeFragment();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment, String.valueOf(tabId))
                .commit();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt(KEY_TAB, selectedTab);
        super.onSaveInstanceState(state);
    }
}
