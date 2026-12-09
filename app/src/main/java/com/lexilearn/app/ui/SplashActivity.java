package com.lexilearn.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.lexilearn.app.MainActivity;
import com.lexilearn.app.R;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.utils.DatabaseExecutor;

/** Splash screen matching Stitch 02-welcome.png while warming up SQLite offline data. */
public final class SplashActivity extends AppCompatActivity {
    private static final String PREFS = "lexilearn_onboarding";
    private static final String KEY_DONE = "onboarding_done";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean navigated;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.splash_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left + 24, bars.top + 24, bars.right + 24, bars.bottom + 24);
            return insets;
        });

        ((TextView) findViewById(R.id.splash_version)).setText(getString(R.string.app_version_format, "1.0.0"));

        long start = System.currentTimeMillis();
        DatabaseExecutor.submit(() -> {
            LexiDatabase.get(this).getReadableDatabase();
            return true;
        }, (ok, error) -> {
            if (isFinishing() || isDestroyed() || navigated) return;
            long elapsed = System.currentTimeMillis() - start;
            long wait = Math.max(0L, 700L - elapsed);
            handler.postDelayed(this::proceed, wait);
        });
    }

    private void proceed() {
        if (isFinishing() || isDestroyed() || navigated) return;
        navigated = true;
        boolean done = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_DONE, false);
        Intent next = done
                ? new Intent(this, MainActivity.class)
                : new Intent(this, OnboardingActivity.class);
        startActivity(next);
        finish();
    }

    public static void markOnboardingDone(android.content.Context context) {
        context.getApplicationContext()
                .getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_DONE, true)
                .apply();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
