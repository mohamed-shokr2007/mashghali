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
}
