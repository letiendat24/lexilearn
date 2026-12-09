package com.lexilearn.app.ui;

import android.Manifest;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.ProfileRepository;
import com.lexilearn.app.model.UserProfile;
import com.lexilearn.app.notifications.ReminderScheduler;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Creates, edits and selects local learner profiles. */
public final class ProfileActivity extends AppCompatActivity {
    private static final int NOTIFICATION_REQUEST = 41;
    private static final String STATE_EDITING_ID = "editing_id", STATE_NAME = "name", STATE_GOAL = "goal";
    private static final String STATE_FORGOT = "forgot", STATE_HARD = "hard", STATE_REMEMBERED = "remembered";
    private static final String STATE_TIME = "time", STATE_REMINDER = "reminder";
    private static final String STATE_CREATE_TOKEN = "create_token", STATE_SAVE_PENDING = "save_pending";
    private final List<UserProfile> profiles = new ArrayList<>();
    private Bundle pendingFormState;
    private long editingId;
    private String createToken;
    private boolean savePending;
    private String reminderTime = "20:00";
    private Spinner choice;
    private TextInputEditText name, goal, forgotDays, hardDays, rememberedDays;
    private CheckBox reminder;
    private MaterialButton time, save;
    private TextView message;
    private ProgressBar loading;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        pendingFormState = state;
        setContentView(R.layout.activity_profile);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profile_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
        });
        choice = findViewById(R.id.profile_choice);
        name = findViewById(R.id.profile_name); goal = findViewById(R.id.profile_goal);
        forgotDays = findViewById(R.id.profile_forgot_days);
        hardDays = findViewById(R.id.profile_hard_days);
        rememberedDays = findViewById(R.id.profile_remembered_days);
        reminder = findViewById(R.id.profile_reminder); time = findViewById(R.id.profile_time);
        save = findViewById(R.id.profile_save); message = findViewById(R.id.profile_message);
        loading = findViewById(R.id.profile_loading);
        findViewById(R.id.profile_back).setOnClickListener(v -> finish());
        time.setOnClickListener(v -> {
            String[] parts = reminderTime.split(":");
            new TimePickerDialog(this, (picker, hour, minute) -> {
                reminderTime = String.format(Locale.US, "%02d:%02d", hour, minute);
                time.setText(getString(R.string.phase5_reminder_time_value, reminderTime));
            }, Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), true).show();
        });
        findViewById(R.id.profile_new).setOnClickListener(v -> showNew());
        findViewById(R.id.profile_select).setOnClickListener(v -> select());
        save.setOnClickListener(v -> save());
        load();
    }

    private void load() {
        loading.setVisibility(View.VISIBLE);
        DatabaseExecutor.submit(() -> new ProfileRepository(this).list(), (items, error) -> {
            if (isFinishing() || isDestroyed()) return;
            loading.setVisibility(View.GONE);
            if (error != null) { showMessage(R.string.error_db); return; }
            profiles.clear(); profiles.addAll(items);
            List<String> labels = new ArrayList<>();
            int selected = 0;
            for (int i = 0; i < profiles.size(); i++) {
                labels.add(profiles.get(i).displayName);
                if (profiles.get(i).id == UserSession.id(this)) selected = i;
            }
            choice.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
            choice.setSelection(selected);
            if (!profiles.isEmpty()) edit(profiles.get(selected));
            if (pendingFormState != null) {
                restoreForm(pendingFormState);
                pendingFormState = null;
            }
        });
    }

    private void restoreForm(Bundle state) {
        editingId = state.getLong(STATE_EDITING_ID);
        createToken = state.getString(STATE_CREATE_TOKEN);
        name.setText(state.getString(STATE_NAME, ""));
        goal.setText(state.getString(STATE_GOAL, ""));
        forgotDays.setText(state.getString(STATE_FORGOT, ""));
        hardDays.setText(state.getString(STATE_HARD, ""));
        rememberedDays.setText(state.getString(STATE_REMEMBERED, ""));
        reminderTime = state.getString(STATE_TIME, "20:00");
        reminder.setChecked(state.getBoolean(STATE_REMINDER));
        time.setText(getString(R.string.phase5_reminder_time_value, reminderTime));
        if (state.getBoolean(STATE_SAVE_PENDING)) save();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putLong(STATE_EDITING_ID, editingId);
        state.putString(STATE_NAME, text(name));
        state.putString(STATE_GOAL, text(goal));
        state.putString(STATE_FORGOT, text(forgotDays));
        state.putString(STATE_HARD, text(hardDays));
        state.putString(STATE_REMEMBERED, text(rememberedDays));
        state.putString(STATE_TIME, reminderTime);
        state.putBoolean(STATE_REMINDER, reminder.isChecked());
        state.putString(STATE_CREATE_TOKEN, createToken);
        state.putBoolean(STATE_SAVE_PENDING, savePending);
        super.onSaveInstanceState(state);
    }

    private void edit(UserProfile profile) {
        editingId = profile.id;
        createToken = null;
        name.setText(profile.displayName);
        goal.setText(String.valueOf(profile.dailyGoal));
        forgotDays.setText(String.valueOf(profile.forgotDays));
        hardDays.setText(String.valueOf(profile.hardDays));
        rememberedDays.setText(String.valueOf(profile.rememberedDays));
        reminderTime = profile.reminderTime;
        reminder.setChecked(profile.reminderEnabled);
        time.setText(getString(R.string.phase5_reminder_time_value, reminderTime));
        message.setVisibility(View.GONE);
    }

    private void showNew() {
        editingId = 0;
        createToken = UUID.randomUUID().toString();
        name.setText(""); goal.setText("10"); reminder.setChecked(false);
        forgotDays.setText("1"); hardDays.setText("3"); rememberedDays.setText("7");
        reminderTime = "20:00";
        time.setText(getString(R.string.phase5_reminder_time_value, reminderTime));
        message.setVisibility(View.GONE);
    }

    private void select() {
        int position = choice.getSelectedItemPosition();
        if (position < 0 || position >= profiles.size()) return;
        UserProfile profile = profiles.get(position);
        UserSession.select(this, profile.id);
        edit(profile);
        ReminderScheduler.refresh(this, profile);
        if (profile.reminderEnabled && !ReminderScheduler.canNotify(this)) requestNotifications();
        else showMessage(R.string.phase5_profile_selected);
    }

    private void save() {
        if (savePending) return;
        String display = name.getText() == null ? "" : name.getText().toString().trim();
        String value = goal.getText() == null ? "" : goal.getText().toString().trim();
        int dailyGoal, forgot, hard, remembered;
        try {
            dailyGoal = Integer.parseInt(value);
            forgot = Integer.parseInt(text(forgotDays));
            hard = Integer.parseInt(text(hardDays));
            remembered = Integer.parseInt(text(rememberedDays));
        }
        catch (NumberFormatException exception) { showMessage(R.string.phase5_profile_invalid); return; }
        if (display.isEmpty() || display.length() > 100 || dailyGoal < 1 || dailyGoal > 100) {
            showMessage(R.string.phase5_profile_invalid); return;
        }
        if (forgot < 1 || forgot > 30 || hard < 1 || hard > 30 || remembered < 1 || remembered > 30) {
            showMessage(R.string.phase5_intervals_invalid); return;
        }
        final long profileId = editingId;
        if (profileId < 1 && createToken == null) createToken = UUID.randomUUID().toString();
        final String operationToken = profileId < 1 ? createToken : null;
        final String timeValue = reminderTime;
        final boolean enabled = reminder.isChecked();
        savePending = true;
        setSaving(true);
        DatabaseExecutor.submit(() -> new ProfileRepository(this).save(profileId, display, dailyGoal,
                timeValue, enabled, forgot, hard, remembered, operationToken), (id, error) -> {
            if (isFinishing() || isDestroyed()) return;
            savePending = false;
            setSaving(false);
            if (error != null) { showMessage(R.string.error_db); return; }
            editingId = id;
            createToken = null;
            UserSession.select(this, id);
            DatabaseExecutor.submit(() -> new ProfileRepository(this).get(id), (profile, loadError) -> {
                if (isFinishing() || isDestroyed()) return;
                if (loadError == null) ReminderScheduler.refresh(this, profile);
                if (profile != null && profile.reminderEnabled && !ReminderScheduler.canNotify(this)) requestNotifications();
                else showMessage(R.string.phase5_profile_saved);
                load();
            });
        });
    }

    private void setSaving(boolean saving) {
        save.setEnabled(!saving);
        loading.setVisibility(saving ? View.VISIBLE : View.GONE);
        findViewById(R.id.profile_new).setEnabled(!saving);
        findViewById(R.id.profile_select).setEnabled(!saving);
        choice.setEnabled(!saving);
        name.setEnabled(!saving);
        goal.setEnabled(!saving);
        forgotDays.setEnabled(!saving);
        hardDays.setEnabled(!saving);
        rememberedDays.setEnabled(!saving);
        reminder.setEnabled(!saving);
        time.setEnabled(!saving);
    }

    private void requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_REQUEST);
        else showMessage(R.string.phase5_notification_denied);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(requestCode, permissions, grants);
        if (requestCode == NOTIFICATION_REQUEST) {
            if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) {
                DatabaseExecutor.submit(() -> new ProfileRepository(this).get(UserSession.id(this)), (profile, error) -> {
                    if (error == null) ReminderScheduler.refresh(this, profile);
                });
                showMessage(R.string.phase5_notification_enabled);
            } else showMessage(R.string.phase5_notification_denied);
        }
    }

    private void showMessage(int resource) { message.setText(resource); message.setVisibility(View.VISIBLE); }
    private static String text(TextInputEditText input) { return input.getText() == null ? "" : input.getText().toString().trim(); }
}
