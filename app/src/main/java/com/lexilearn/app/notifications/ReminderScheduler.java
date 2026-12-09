package com.lexilearn.app.notifications;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import com.lexilearn.app.MainActivity;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.DashboardRepository;
import com.lexilearn.app.data.repository.ProfileRepository;
import com.lexilearn.app.model.UserProfile;
import com.lexilearn.app.utils.UserSession;
import java.util.Calendar;

/** Inexact daily local reminder for the active profile. */
public final class ReminderScheduler {
    public static final String CHANNEL = "study_reminders";
    private ReminderScheduler() { }

    public static boolean canNotify(Context context) {
        return Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    public static void refresh(Context context, UserProfile profile) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        PendingIntent pending = alarmIntent(context);
        alarms.cancel(pending);
        if (profile == null || !profile.reminderEnabled || !canNotify(context)) return;
        String[] parts = profile.reminderTime.split(":");
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
        next.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) next.add(Calendar.DAY_OF_YEAR, 1);
        alarms.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY, pending);
    }

    private static PendingIntent alarmIntent(Context context) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, ReminderReceiver.class)
                .setAction("com.lexilearn.app.STUDY_REMINDER"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static final class ReminderReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (!canNotify(context)) return;
            PendingResult pending = goAsync();
            Context app = context.getApplicationContext();
            new Thread(() -> {
                try {
                    long userId = UserSession.id(app);
                    UserProfile profile = new ProfileRepository(app).get(userId);
                    if (profile == null || !profile.reminderEnabled) return;
                    int due = new DashboardRepository(app).get(userId).dueWords;
                    NotificationManager notifications = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
                    if (notifications == null) return;
                    if (Build.VERSION.SDK_INT >= 26) notifications.createNotificationChannel(new NotificationChannel(
                            CHANNEL, app.getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_DEFAULT));
                    PendingIntent open = PendingIntent.getActivity(app, 0, new Intent(app, MainActivity.class),
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    String body = due > 0 ? app.getString(R.string.notification_body_format, due)
                            : app.getString(R.string.notification_body_default);
                    notifications.notify(1, new NotificationCompat.Builder(app, CHANNEL)
                            .setSmallIcon(R.drawable.ic_nav_review)
                            .setContentTitle(app.getString(R.string.notification_title)).setContentText(body)
                            .setContentIntent(open).setAutoCancel(true).build());
                } catch (RuntimeException ignored) { /* A denied or unavailable notification must not crash the app. */ }
                finally { pending.finish(); }
            }, "lexilearn-reminder").start();
        }
    }

    public static final class RescheduleReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            PendingResult pending = goAsync();
            Context app = context.getApplicationContext();
            new Thread(() -> {
                try { refresh(app, new ProfileRepository(app).get(UserSession.id(app))); }
                catch (RuntimeException ignored) { }
                finally { pending.finish(); }
            }, "lexilearn-reschedule").start();
        }
    }
}
