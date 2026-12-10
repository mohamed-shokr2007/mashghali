package com.mohamed.mashghali;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;

public class MediaRepo {
    public static final ArrayList<Track> songs = new ArrayList<>();
    public static final ArrayList<Track> videos = new ArrayList<>();
    public static volatile boolean loaded = false;

    private static String s(String v) {
        return v == null ? "" : v;
    }

    public static void scan(Context ctx) {
        ArrayList<Track> s = new ArrayList<>();
        ArrayList<Track> v = new ArrayList<>();
        Uri au = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] ap = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.SIZE
        };
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(au, ap,
                    MediaStore.Audio.Media.IS_MUSIC + "!=0", null,
                    MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC");
            if (c != null) {
                while (c.moveToNext()) {
                    Track t = new Track();
                    t.id = c.getLong(0);
                    t.title = s(c.getString(1));
                    t.artist = s(c.getString(2));
                    t.album = s(c.getString(3));
                    t.albumId = c.getLong(4);
                    t.duration = c.getLong(5);
                    t.path = s(c.getString(6));
                    t.mime = s(c.getString(7));
                    t.size = c.getLong(8);
                    t.uriString = ContentUris.withAppendedId(au, t.id).toString();
                    t.folder = folderOf(t.path);
                    t.video = false;
                    if (t.title.length() == 0) t.title = nameOf(t.path);
                    t.title = Prefs.meta(ctx, t, "title", t.title);
                    t.artist = Prefs.meta(ctx, t, "artist", t.artist);
                    t.album = Prefs.meta(ctx, t, "album", t.album);
                    if (t.duration >= 5000) s.add(t);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (c != null) c.close();
        }

        Uri vu = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] vp = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        };
        try {
            c = ctx.getContentResolver().query(vu, vp, null, null,
                    MediaStore.Video.Media.DATE_ADDED + " DESC");
            if (c != null) {
                while (c.moveToNext()) {
                    Track t = new Track();
                    t.id = c.getLong(0);
                    t.title = s(c.getString(1));
                    t.duration = c.getLong(2);
                    t.path = s(c.getString(3));
                    t.mime = s(c.getString(4));
                    t.size = c.getLong(5);
                    t.folder = s(c.getString(6));
                    if (t.folder.length() == 0) t.folder = folderOf(t.path);
                    t.uriString = ContentUris.withAppendedId(vu, t.id).toString();
                    t.video = true;
                    if (t.title.length() == 0) t.title = nameOf(t.path);
                    t.title = Prefs.meta(ctx, t, "title", t.title);
                    t.album = Prefs.meta(ctx, t, "album", t.album);
                    v.add(t);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (c != null) c.close();
        }

        Collections.sort(s, new Comparator<Track>() {
            @Override
            public int compare(Track a, Track b) {
                return a.title.compareToIgnoreCase(b.title);
            }
        });
        synchronized (songs) {
            songs.clear();
            songs.addAll(s);
        }
        synchronized (videos) {
            videos.clear();
            videos.addAll(v);
        }
        loaded = true;
    }

    public static String folderOf(String path) {
        if (path == null) return "";
        int i = path.lastIndexOf('/');
        if (i <= 0) return "";
        String dir = path.substring(0, i);
        int j = dir.lastIndexOf('/');
        return j >= 0 ? dir.substring(j + 1) : dir;
    }

    public static String nameOf(String path) {
        if (path == null) return "";
        int i = path.lastIndexOf('/');
        String n = i >= 0 ? path.substring(i + 1) : path;
        int d = n.lastIndexOf('.');
        return d > 0 ? n.substring(0, d) : n;
    }

    /** name -> tracks, in first-seen order */
    public static LinkedHashMap<String, ArrayList<Track>> groupByAlbum() {
        LinkedHashMap<String, ArrayList<Track>> map = new LinkedHashMap<>();
        synchronized (songs) {
            for (Track t : songs) {
                String key = t.albumId + "|" + t.album;
                if (!map.containsKey(key)) map.put(key, new ArrayList<Track>());
                map.get(key).add(t);
            }
        }
        return map;
    }

    public static LinkedHashMap<String, ArrayList<Track>> groupByArtist() {
        LinkedHashMap<String, ArrayList<Track>> map = new LinkedHashMap<>();
        synchronized (songs) {
            for (Track t : songs) {
                String key = t.artist.length() == 0 ? "Unknown" : t.artist;
                if (!map.containsKey(key)) map.put(key, new ArrayList<Track>());
                map.get(key).add(t);
            }
        }
        return map;
    }

    public static LinkedHashMap<String, ArrayList<Track>> groupByFolder(boolean video) {
        LinkedHashMap<String, ArrayList<Track>> map = new LinkedHashMap<>();
        ArrayList<Track> src = video ? videos : songs;
        synchronized (src) {
            for (Track t : src) {
                String key = t.folder.length() == 0 ? "Other" : t.folder;
                if (!map.containsKey(key)) map.put(key, new ArrayList<Track>());
                map.get(key).add(t);
            }
        }
        return map;
    }
}
