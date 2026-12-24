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
import java.util.List;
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
    private static volatile Object cachedEmptyImmutableList;
    private static volatile Field xPostMediaField;
    private static volatile Field xRepostPostField;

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

    private static Object getEmptyImmutableList(ClassLoader cl) {
        if (cachedEmptyImmutableList != null) return cachedEmptyImmutableList;
        try {
            Class<?> immCls = Class.forName("kotlinx.collections.immutable.a", false, cl);
            Method toImm = immCls.getMethod("N", Iterable.class);
            cachedEmptyImmutableList = toImm.invoke(null, java.util.Collections.emptyList());
            return cachedEmptyImmutableList;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object readXPostMediaField(Object postContent) {
        if (postContent == null) return null;
        try {
            Field f = xPostMediaField;
            if (f == null) {
                f = postContent.getClass().getDeclaredField("d");
                f.setAccessible(true);
                xPostMediaField = f;
            }
            return f.get(postContent);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isXPostAuthorFollowed(Object postContent) {
        if (postContent == null) return false;
        try {
            Object author = postContent.getClass().getMethod("c").invoke(postContent);
            if (author == null) return false;
            Object friendship = author.getClass().getMethod("p").invoke(author);
            if (friendship == null) return false;
            return friendship.getClass().getField("a").getBoolean(friendship);
        } catch (Throwable ignored) {
            return true;
        }
    }

    /**
     * Returns filtered media list for an X PostContent (com.x.models.v0) using runtime prefs.
     * Safe to invoke from a 1-register getter (p0 only).
     */
    public static Object getXPostMedia(Object postContent) {
        if (postContent == null) return null;
        if (shouldHideXPostMedia(postContent)) {
            Object empty = getEmptyImmutableList(postContent.getClass().getClassLoader());
            if (empty != null) return empty;
        }
        return readXPostMediaField(postContent);
    }

    /**
     * Returns media list only if the X post author is followed.
     * Safe to invoke from a 1-register getter (p0 only).
     */
    public static Object getXPostMediaFollowingOnly(Object postContent) {
        if (postContent == null) return null;
        if (!isXPostAuthorFollowed(postContent)) {
            Object empty = getEmptyImmutableList(postContent.getClass().getClassLoader());
            if (empty != null) return empty;
        }
        return readXPostMediaField(postContent);
    }

    private static Object readXRepostContent(Object repost) {
        if (repost == null) return null;
        try {
            Field f = xRepostPostField;
            if (f == null) {
                f = repost.getClass().getDeclaredField("a");
                f.setAccessible(true);
                xRepostPostField = f;
            }
            return f.get(repost);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Returns filtered media list for an X Repost (com.x.models.u8) using runtime prefs.
     * Safe to invoke from a 1-register getter (p0 only).
     */
    public static Object getXRepostMedia(Object repost) {
        return getXPostMedia(readXRepostContent(repost));
    }

    /**
     * Returns media list for an X Repost (com.x.models.u8) only if the original author is followed.
     * Safe to invoke from a 1-register getter (p0 only).
     */
    public static Object getXRepostMediaFollowingOnly(Object repost) {
        return getXPostMediaFollowingOnly(readXRepostContent(repost));
    }

    /**
     * Checks whether media on an X PostContent (com.x.models.v0) should be hidden
     * based on runtime Text-only / Following-only preferences.
     */
    public static boolean shouldHideXPostMedia(Object postContent) {
        if (isTextOnlyEnabled()) return true;
        if (!isFollowingOnlyEnabled() || postContent == null) return false;
        return !isXPostAuthorFollowed(postContent);
    }

    /**
     * Adds the "NSFW Killer Modes" item into X's ContentYouSeeSettingsList
     * using reflection so no extra Dalvik registers are needed in the hooked method.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addXSettingsEntry(List list) {
        if (list == null) return;
        try {
            ClassLoader cl = NsfwKillerPrefs.class.getClassLoader();
            Class<?> literalCls = Class.forName("com.x.models.gd", false, cl);
            Object title = literalCls.getConstructor(String.class).newInstance("NSFW Killer Modes");

            Class<?> routeCls = Class.forName("com.x.settings.v2", false, cl);
            Object route = routeCls.getField("INSTANCE").get(null);

            Class<?> destIface = Class.forName("com.x.settings.f4", false, cl);
            Class<?> navActionCls = Class.forName("com.x.settings.common.t", false, cl);
            Object action = navActionCls.getConstructor(destIface).newInstance(route);

            Class<?> searchCls = Class.forName("com.x.settings.search.o", false, cl);
            List keywords = (List) searchCls.getField("g").get(null);

            Class<?> textIface = Class.forName("com.x.models.nd", false, cl);
            Class<?> actionIface = Class.forName("com.x.settings.common.x", false, cl);
            Class<?> iconCls = Class.forName("com.x.icons.b", false, cl);
            Class<?> itemCls = Class.forName("com.x.settings.common.d", false, cl);

            Object item = itemCls.getConstructor(
                    textIface, actionIface, iconCls, List.class, List.class, String.class, int.class)
                .newInstance(title, action, null, null, keywords, null, 44);
            list.add(item);
        } catch (Throwable ignored) {
        }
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
