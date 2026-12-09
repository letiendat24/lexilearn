package com.lexilearn.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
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
    private ViewPager2 pager;
    private LinearLayout dots;
    private MaterialButton continueBtn;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.onboarding_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left + 20, bars.top + 16, bars.right + 20, bars.bottom + 20);
            return insets;
        });

        pager = findViewById(R.id.onboarding_pager);
        dots = findViewById(R.id.onboarding_dots);
        continueBtn = findViewById(R.id.onboarding_continue);

        OnboardingPagerAdapter adapter = new OnboardingPagerAdapter();
        pager.setAdapter(adapter);
        renderDots(0, adapter.getItemCount());

        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int position) {
                renderDots(position, adapter.getItemCount());
                continueBtn.setText(position == adapter.getItemCount() - 1
                        ? R.string.onboarding_finish
                        : R.string.onboarding_continue);
            }
        });

        findViewById(R.id.onboarding_skip).setOnClickListener(v -> finishOnboarding());
        findViewById(R.id.onboarding_start).setOnClickListener(v -> finishOnboarding());
        continueBtn.setOnClickListener(v -> {
            int next = pager.getCurrentItem() + 1;
            if (next < adapter.getItemCount()) pager.setCurrentItem(next, true);
            else finishOnboarding();
        });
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
        SplashActivity.markOnboardingDone(this);
        if (isTaskRoot()) {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }
}
