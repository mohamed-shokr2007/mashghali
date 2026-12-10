package com.mohamed.mashghali;

import java.io.Serializable;

public class Track implements Serializable {
    public long id;
    public String title = "";
    public String artist = "";
    public String album = "";
    public String path = "";
    public String folder = "";
    public String mime = "";
    public String uriString = "";
    public long albumId;
    public long duration;
    public long size;
    public boolean video;

    public String sub() {
        if (video) return android.text.format.Formatter.formatShortFileSize(null, size) + "";
        if (artist != null && artist.length() > 0 && !"<unknown>".equals(artist)) return artist;
        return album == null ? "" : album;
    }
}
