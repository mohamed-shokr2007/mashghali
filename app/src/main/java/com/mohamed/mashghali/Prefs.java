package com.mohamed.mashghali;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public class Prefs {
    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("mashghali", Context.MODE_PRIVATE);
    }

    private static String metaKey(Track t, String field) {
        return "meta_" + field + "_" + (t.video ? "v" : "a") + t.id;
    }

    public static void setMeta(Context c, Track t, String field, String v) {
        if (v == null) v = "";
        v = v.trim();
        if (v.length() == 0) sp(c).edit().remove(metaKey(t, field)).apply();
        else sp(c).edit().putString(metaKey(t, field), v).apply();
    }

    public static String meta(Context c, Track t, String field, String def) {
        String v = sp(c).getString(metaKey(t, field), null);
        return (v == null || v.length() == 0) ? def : v;
    }

    public static void setBoost(Context c, int pct) {
        sp(c).edit().putInt("boost", pct).apply();
    }

    public static int getBoost(Context c) {
        int v = sp(c).getInt("boost", 100);
        return (v < 100 || v > 200) ? 100 : v;
    }

    /** 0 auto-next, 1 stop, 2 repeat same file, 3 back to first in queue */
    public static void setPostAction(Context c, int v) {
        sp(c).edit().putInt("post_action", v).apply();
    }

    public static int getPostAction(Context c) {
        int v = sp(c).getInt("post_action", 0);
        return (v < 0 || v > 3) ? 0 : v;
    }

    public static void setSkipSilence(Context c, boolean on) {
        sp(c).edit().putBoolean("skip_silence", on).apply();
    }

    public static boolean isSkipSilence(Context c) {
        return sp(c).getBoolean("skip_silence", false);
    }

    public static void setSilThreshold(Context c, int idx) {
        sp(c).edit().putInt("sil_thresh", idx).apply();
    }

    public static int getSilThreshold(Context c) {
        int v = sp(c).getInt("sil_thresh", 1);
        return (v < 0 || v > 2) ? 1 : v;
    }

    public static void setSilMinMs(Context c, long ms) {
        sp(c).edit().putLong("sil_min", ms).apply();
    }

    public static long getSilMinMs(Context c) {
        long v = sp(c).getLong("sil_min", 2000L);
        return v < 500 ? 2000L : v;
    }

    public static void setSilenceMap(Context c, String key, String map) {
        sp(c).edit().putString("silmap_" + key, map).apply();
    }

    public static String getSilenceMap(Context c, String key) {
        return sp(c).getString("silmap_" + key, null);
    }

    public static void setLastError(Context c, String v) {
        sp(c).edit().putString("last_error", v).apply();
    }

    public static String getLastError(Context c) {
        return sp(c).getString("last_error", "");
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

    public static void setLyrics(Context c, boolean on) {
        sp(c).edit().putBoolean("lyrics", on).apply();
    }

    public static boolean isLyrics(Context c) {
        return sp(c).getBoolean("lyrics", true);
    }

    public static void setEqGains(Context c, float[] gains, int bands) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bands && i < gains.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(gains[i]);
        }
        sp(c).edit().putString("eq_gains", sb.toString()).putBoolean("eq_custom", true).apply();
    }

    public static float[] getEqGains(Context c, int bands) {
        float[] out = new float[Math.max(1, bands)];
        String s = sp(c).getString("eq_gains", "");
        if (s != null && s.length() > 0) {
            String[] parts = s.split(",");
            for (int i = 0; i < parts.length && i < out.length; i++) {
                try { out[i] = Float.parseFloat(parts[i]); } catch (Exception ignored) { }
            }
        }
        return out;
    }

    public static void setEqPreamp(Context c, float v) {
        sp(c).edit().putFloat("eq_preamp", v).apply();
    }

    public static float getEqPreamp(Context c) {
        return sp(c).getFloat("eq_preamp", 0f);
    }

    public static boolean isEqCustom(Context c) {
        return sp(c).getBoolean("eq_custom", false);
    }

    public static void bumpPlay(Context c, long id) {
        android.content.SharedPreferences s = sp(c);
        s.edit().putInt("plays_" + id, s.getInt("plays_" + id, 0) + 1).apply();
    }

    public static int playCount(Context c, long id) {
        return sp(c).getInt("plays_" + id, 0);
    }

    public static java.util.List<String> playlists(Context c) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String raw = sp(c).getString("playlists", "");
        if (raw != null && raw.length() > 0) {
            for (String n : raw.split("\u0001")) if (n.trim().length() > 0) out.add(n);
        }
        return out;
    }

    public static void createPlaylist(Context c, String name) {
        java.util.List<String> l = playlists(c);
        if (l.contains(name)) return;
        l.add(name);
        savePlaylists(c, l);
    }

    public static void deletePlaylist(Context c, String name) {
        java.util.List<String> l = playlists(c);
        l.remove(name);
        savePlaylists(c, l);
        sp(c).edit().remove("pl_" + name).apply();
    }

    private static void savePlaylists(Context c, java.util.List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String n : l) {
            if (sb.length() > 0) sb.append('\u0001');
            sb.append(n);
        }
        sp(c).edit().putString("playlists", sb.toString()).apply();
    }

    public static java.util.List<Long> playlistTracks(Context c, String name) {
        java.util.List<Long> out = new java.util.ArrayList<>();
        String raw = sp(c).getString("pl_" + name, "");
        if (raw != null && raw.length() > 0) {
            for (String s : raw.split(",")) {
                try { out.add(Long.parseLong(s)); } catch (Exception ignored) { }
            }
        }
        return out;
    }

    public static void addToPlaylist(Context c, String name, long id) {
        java.util.List<Long> l = playlistTracks(c, name);
        if (!l.contains(id)) l.add(id);
        savePlaylistTracks(c, name, l);
    }

    public static void removeFromPlaylist(Context c, String name, long id) {
        java.util.List<Long> l = playlistTracks(c, name);
        l.remove(id);
        savePlaylistTracks(c, name, l);
    }

    private static void savePlaylistTracks(Context c, String name, java.util.List<Long> l) {
        StringBuilder sb = new StringBuilder();
        for (Long id : l) {
            if (sb.length() > 0) sb.append(',');
            sb.append(id);
        }
        sp(c).edit().putString("pl_" + name, sb.toString()).apply();
    }
}
