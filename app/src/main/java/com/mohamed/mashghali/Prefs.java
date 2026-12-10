package com.mohamed.mashghali;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public class Prefs {
    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("mashghali", Context.MODE_PRIVATE);
    }

    public static boolean isFav(Context c, long id) {
        return sp(c).getStringSet("favs", new HashSet<String>()).contains(String.valueOf(id));
    }

    public static void toggleFav(Context c, long id) {
        Set<String> s = new HashSet<>(sp(c).getStringSet("favs", new HashSet<String>()));
        String k = String.valueOf(id);
        if (!s.remove(k)) s.add(k);
        sp(c).edit().putStringSet("favs", s).apply();
    }

    public static void savePos(Context c, String key, long ms) {
        sp(c).edit().putLong("pos_" + key, ms).apply();
    }

    public static long getPos(Context c, String key) {
        return sp(c).getLong("pos_" + key, 0);
    }

    public static void setEq(Context c, int preset) {
        sp(c).edit().putInt("eq", preset).apply();
    }

    public static int getEq(Context c) {
        return sp(c).getInt("eq", -1);
    }

    public static void setSpeed(Context c, float speed) {
        sp(c).edit().putFloat("speed", speed).apply();
    }

    public static float getSpeed(Context c) {
        return sp(c).getFloat("speed", 1f);
    }

    public static void setHw(Context c, boolean on) {
        sp(c).edit().putBoolean("hw", on).apply();
    }

    public static boolean isHw(Context c) {
        return sp(c).getBoolean("hw", true);
    }

    public static void setBgPlay(Context c, boolean on) {
        sp(c).edit().putBoolean("bgplay", on).apply();
    }

    public static boolean isBgPlay(Context c) {
        return sp(c).getBoolean("bgplay", false);
    }

    public static void setResume(Context c, boolean on) {
        sp(c).edit().putBoolean("resume", on).apply();
    }

    public static boolean isResume(Context c) {
        return sp(c).getBoolean("resume", true);
    }

    public static void setKeepScreen(Context c, boolean on) {
        sp(c).edit().putBoolean("keepscreen", on).apply();
    }

    public static boolean isKeepScreen(Context c) {
        return sp(c).getBoolean("keepscreen", false);
    }

    public static void setTheme(Context c, int mode) {
        sp(c).edit().putInt("theme", mode).apply();
    }

    public static int getTheme(Context c) {
        return sp(c).getInt("theme", 0);
    }

    public static void setRestartFinished(Context c, boolean on) {
        sp(c).edit().putBoolean("restart_finished", on).apply();
    }

    public static boolean isRestartFinished(Context c) {
        return sp(c).getBoolean("restart_finished", true);
    }

    public static void clearPos(Context c, String key) {
        sp(c).edit().remove("pos_" + key).apply();
    }
}
