package app.template.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Runtime preferences and in-app settings dialog for optional NSFW Killer modes
 * (Text-only mode and Following-only media).
 */
@SuppressWarnings("unused")
public final class NsfwKillerPrefs {
    private static final String PREFS_NAME = "morphe_nsfw_killer_prefs";
    private static final String KEY_TEXT_ONLY = "text_only_mode";
    private static final String KEY_FOLLOWING_ONLY = "following_only_media";

    private static volatile SharedPreferences cachedPrefs;

    private NsfwKillerPrefs() {}

    private static SharedPreferences getPrefs() {
        if (cachedPrefs != null) return cachedPrefs;
        try {
            Class<?> atCls = Class.forName("android.app.ActivityThread");
            Method curApp = atCls.getMethod("currentApplication");
            Application app = (Application) curApp.invoke(null);
            if (app != null) {
                cachedPrefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                return cachedPrefs;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static boolean isTextOnlyEnabled() {
        SharedPreferences prefs = getPrefs();
        return prefs != null && prefs.getBoolean(KEY_TEXT_ONLY, false);
    }

    public static boolean isFollowingOnlyEnabled() {
        SharedPreferences prefs = getPrefs();
        return prefs != null && prefs.getBoolean(KEY_FOLLOWING_ONLY, false);
    }

    public static boolean shouldHideMedia(boolean isFollowed) {
        if (isTextOnlyEnabled()) return true;
        return isFollowingOnlyEnabled() && !isFollowed;
    }

    public static boolean shouldAllowMedia(boolean isFollowed) {
        return !shouldHideMedia(isFollowed);
    }

    private static Activity findResumedActivity() {
        try {
            Class<?> atCls = Class.forName("android.app.ActivityThread");
            Method curAt = atCls.getMethod("currentActivityThread");
            Object thread = curAt.invoke(null);
            if (thread == null) return null;

            Field activitiesField = atCls.getDeclaredField("mActivities");
            activitiesField.setAccessible(true);
            Object mapObj = activitiesField.get(thread);
            if (!(mapObj instanceof Map)) return null;

            for (Object record : ((Map<?, ?>) mapObj).values()) {
                if (record == null) continue;
                Class<?> recCls = record.getClass();
                Field pausedField = recCls.getDeclaredField("paused");
                pausedField.setAccessible(true);
                if (!pausedField.getBoolean(record)) {
                    Field actField = recCls.getDeclaredField("activity");
                    actField.setAccessible(true);
                    Object act = actField.get(record);
                    if (act instanceof Activity) {
                        return (Activity) act;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static void showSettingsDialog() {
        new Handler(Looper.getMainLooper()).post(() -> {
            final Activity activity = findResumedActivity();
            if (activity == null || activity.isFinishing()) return;

            final SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            cachedPrefs = prefs;

            final boolean[] checked = new boolean[] {
                prefs.getBoolean(KEY_TEXT_ONLY, false),
                prefs.getBoolean(KEY_FOLLOWING_ONLY, false)
            };
            final String[] labels = new String[] {
                "Text-only mode (hide all images & videos)",
                "Following-only media (only from followed accounts / subreddits)"
            };

            new AlertDialog.Builder(activity)
                .setTitle("Morphe NSFW Killer Modes")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    checked[which] = isChecked;
                })
                .setPositiveButton("Save", (dialog, which) -> {
                    prefs.edit()
                        .putBoolean(KEY_TEXT_ONLY, checked[0])
                        .putBoolean(KEY_FOLLOWING_ONLY, checked[1])
                        .apply();
                    Toast.makeText(
                        activity,
                        "Saved. Scroll or refresh feed to apply.",
                        Toast.LENGTH_SHORT
                    ).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
    }
}
