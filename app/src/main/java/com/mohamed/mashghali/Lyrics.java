package com.mohamed.mashghali;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Lyrics {

    public static class Line implements Comparable<Line> {
        public final long time;
        public final String text;

        public Line(long t, String s) {
            time = t;
            text = s;
        }

        @Override public int compareTo(Line o) { return Long.compare(time, o.time); }
    }

    public static final List<Line> EMPTY = Collections.emptyList();
    private static final Pattern TAG = Pattern.compile("\\[(\\d{1,2}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]");

    public static List<Line> load(Context c, Track t) {
        List<Line> out = new ArrayList<>();
        if (t == null) return out;
        try {
            if (t.path != null && !t.path.isEmpty()) {
                File f = new File(t.path);
                File lrc = new File(f.getParentFile(), stripExt(f.getName()) + ".lrc");
                if (lrc.exists()) parse(read(lrc), out);
            }
        } catch (Throwable ignored) { }
        if (!out.isEmpty()) {
            Collections.sort(out);
            return out;
        }
        try {
            if (t.path != null && !t.path.isEmpty()) {
                String embedded = readId3Lyrics(new File(t.path));
                if (embedded != null && !embedded.trim().isEmpty()) {
                    parse(embedded, out);
                    if (out.isEmpty()) {
                        for (String line : embedded.split("\\r?\\n")) {
                            String str = line.trim();
                            if (!str.isEmpty()) out.add(new Line(0, str));
                        }
                    }
                }
            }
        } catch (Throwable ignored) { }
        Collections.sort(out);
        return out;
    }

    public static boolean isTimed(List<Line> l) {
        for (Line x : l) if (x.time > 0) return true;
        return false;
    }

    public static int indexAt(List<Line> l, long ms) {
        int idx = -1;
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).time <= ms) idx = i;
            else break;
        }
        return idx;
    }

    private static String readId3Lyrics(File f) {
        java.io.RandomAccessFile raf = null;
        try {
            raf = new java.io.RandomAccessFile(f, "r");
            byte[] head = new byte[10];
            if (raf.read(head) != 10) return null;
            if (head[0] != 'I' || head[1] != 'D' || head[2] != '3') return null;
            int size = ((head[6] & 0x7f) << 21) | ((head[7] & 0x7f) << 14) | ((head[8] & 0x7f) << 7) | (head[9] & 0x7f);
            size = Math.min(size, 4 * 1024 * 1024);
            byte[] tag = new byte[size];
            raf.readFully(tag);
            for (int i = 0; i + 10 < tag.length; i++) {
                if (tag[i] == 'U' && tag[i + 1] == 'S' && tag[i + 2] == 'L' && tag[i + 3] == 'T') {
                    int fsize = ((tag[i + 4] & 0xff) << 24) | ((tag[i + 5] & 0xff) << 16)
                            | ((tag[i + 6] & 0xff) << 8) | (tag[i + 7] & 0xff);
                    int start = i + 10;
                    if (fsize <= 0 || start + fsize > tag.length) continue;
                    int enc = tag[start] & 0xff;
                    int p = start + 4;
                    if (enc == 1 || enc == 2) {
                        while (p + 1 < start + fsize && !(tag[p] == 0 && tag[p + 1] == 0)) p += 2;
                        p += 2;
                    } else {
                        while (p < start + fsize && tag[p] != 0) p++;
                        p += 1;
                    }
                    if (p >= start + fsize) continue;
                    int len = start + fsize - p;
                    String txt = enc == 1 || enc == 2
                            ? new String(tag, p, len, java.nio.charset.Charset.forName("UTF-16"))
                            : enc == 3 ? new String(tag, p, len, java.nio.charset.Charset.forName("UTF-8"))
                            : new String(tag, p, len, java.nio.charset.Charset.forName("ISO-8859-1"));
                    return txt.replace("\u0000", "").trim();
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (raf != null) raf.close(); } catch (Throwable ignored) { }
        }
        return null;
    }

    private static void parse(String text, List<Line> out) {
        for (String raw : text.split("\r?\n")) {
            Matcher m = TAG.matcher(raw);
            List<Long> times = new ArrayList<>();
            int last = 0;
            while (m.find()) {
                int min = Integer.parseInt(m.group(1));
                int sec = Integer.parseInt(m.group(2));
                int frac = 0;
                if (m.group(3) != null) {
                    String fr = m.group(3);
                    frac = Integer.parseInt(fr) * (fr.length() == 1 ? 100 : fr.length() == 2 ? 10 : 1);
                }
                times.add(min * 60000L + sec * 1000L + frac);
                last = m.end();
            }
            if (times.isEmpty()) continue;
            String txt = raw.substring(last).trim();
            for (long tm : times) out.add(new Line(tm, txt));
        }
    }

    private static String read(File f) throws Exception {
        StringBuilder sb = new StringBuilder();
        BufferedReader br = new BufferedReader(new FileReader(f));
        String l;
        while ((l = br.readLine()) != null) sb.append(l).append('\n');
        br.close();
        return sb.toString();
    }

    private static String stripExt(String n) {
        int i = n.lastIndexOf('.');
        return i > 0 ? n.substring(0, i) : n;
    }
}
