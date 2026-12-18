package com.lexilearn.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.button.MaterialButton;
import com.lexilearn.app.MainActivity;
import com.lexilearn.app.R;

/** Onboarding 3-slide screen matching Stitch 01-introduce.png. */
public final class OnboardingActivity extends AppCompatActivity {
    private static final String KEY_PAGE = "onboarding_page";
    private ViewPager2 pager;
    private LinearLayout dots;
    private MaterialButton continueBtn;
    private int pageCount;
    private boolean completed;
    private final ViewPager2.OnPageChangeCallback pageCallback = new ViewPager2.OnPageChangeCallback() {
        @Override public void onPageSelected(int position) { renderPage(position); }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        View root = findViewById(R.id.onboarding_root);
        int left = root.getPaddingLeft(), top = root.getPaddingTop();
        int right = root.getPaddingRight(), bottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left + left, bars.top + top, bars.right + right, bars.bottom + bottom);
            return insets;
        });

        pager = findViewById(R.id.onboarding_pager);
        dots = findViewById(R.id.onboarding_dots);
        continueBtn = findViewById(R.id.onboarding_continue);

        OnboardingPagerAdapter adapter = new OnboardingPagerAdapter();
        pageCount = adapter.getItemCount();
        pager.setAdapter(adapter);
        pager.registerOnPageChangeCallback(pageCallback);
        int initialPage = savedInstanceState == null ? 0 : savedInstanceState.getInt(KEY_PAGE, 0);
        pager.setCurrentItem(Math.max(0, Math.min(pageCount - 1, initialPage)), false);
        renderPage(pager.getCurrentItem());

        findViewById(R.id.onboarding_skip).setOnClickListener(v -> finishOnboarding());
        findViewById(R.id.onboarding_start).setOnClickListener(v -> finishOnboarding());
        continueBtn.setOnClickListener(v -> {
            int next = pager.getCurrentItem() + 1;
            if (next < adapter.getItemCount()) pager.setCurrentItem(next, true);
            else finishOnboarding();
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (pager.getCurrentItem() > 0) pager.setCurrentItem(pager.getCurrentItem() - 1, true);
                else {
                    setEnabled(false);
                    try { getOnBackPressedDispatcher().onBackPressed(); }
                    finally { setEnabled(true); }
                }
            }
        });
    }

    private void renderPage(int position) {
        renderDots(position, pageCount);
        continueBtn.setText(position == pageCount - 1 ? R.string.onboarding_finish : R.string.onboarding_continue);
        ((TextView) findViewById(R.id.onboarding_page_count)).setText(
                getString(R.string.onboarding_page_count, position + 1, pageCount));
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        state.putInt(KEY_PAGE, pager.getCurrentItem());
        super.onSaveInstanceState(state);
    }

    @Override protected void onDestroy() {
        pager.unregisterOnPageChangeCallback(pageCallback);
        super.onDestroy();
    }

    private void renderDots(int active, int count) {
        dots.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            int width = (int) ((i == active ? 24 : 8) * density);
            int height = (int) (8 * density);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, height);
            lp.setMargins((int) (4 * density), 0, (int) (4 * density), 0);
            dot.setLayoutParams(lp);
            dot.setBackgroundResource(i == active ? R.drawable.bg_dot_active : R.drawable.bg_dot_inactive);
            dots.addView(dot);
        }
    }

    private void finishOnboarding() {
        if (completed) return;
        completed = true;
        SplashActivity.markOnboardingDone(this);
        if (isTaskRoot()) {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }
}
