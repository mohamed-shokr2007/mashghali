package com.mohamed.mashghali;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.ArrayList;

/**
 * Finds silent stretches in a media file by decoding it once with MediaCodec and
 * measuring the level of every 100 ms window. Results are cached per file in Prefs,
 * so the player can seek past those stretches on every later play.
 */
public class SilenceAnalyzer {

    public static class Seg {
        public final long start;
        public final long end;
        public Seg(long s, long e) { start = s; end = e; }
    }

    public static String key(Track t, int thresholdIdx, long minMs) {
        return (t.video ? "v" : "a") + t.id + "_" + thresholdIdx + "_" + minMs;
    }

    public static float thresholdDb(int idx) {
        if (idx == 0) return -50f;
        if (idx == 2) return -30f;
        return -40f;
    }

    /** null when this file has not been analysed with these settings yet */
    public static ArrayList<Seg> cached(Context c, String key) {
        String raw = Prefs.getSilenceMap(c, key);
        if (raw == null) return null;
        ArrayList<Seg> out = new ArrayList<>();
        if (raw.length() == 0) return out;
        for (String part : raw.split(";")) {
            int i = part.indexOf('-');
            if (i <= 0) continue;
            try {
                out.add(new Seg(Long.parseLong(part.substring(0, i)), Long.parseLong(part.substring(i + 1))));
            } catch (Exception ignored) { }
        }
        return out;
    }

    public static void analyzeAsync(final Context c, final Track t, final String key,
                                    final int thresholdIdx, final long minMs, final Runnable done) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    ArrayList<Seg> segs = decode(t.path, thresholdDb(thresholdIdx), minMs);
                    StringBuilder sb = new StringBuilder();
                    for (Seg s : segs) {
                        if (sb.length() > 0) sb.append(';');
                        sb.append(s.start).append('-').append(s.end);
                    }
                    Prefs.setSilenceMap(c, key, sb.toString());
                } catch (Throwable e) {
                    e.printStackTrace();
                }
                if (done != null) done.run();
            }
        }).start();
    }

    private static ArrayList<Seg> decode(String path, float threshDb, long minMs) throws Exception {
        ArrayList<Seg> segs = new ArrayList<>();
        if (path == null || path.length() == 0) return segs;
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(path);
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    fmt = f;
                    break;
                }
            }
            if (track < 0 || fmt == null) return segs;
            ex.selectTrack(track);
            int sampleRate = fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
            int channels = fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
            if (channels < 1) channels = 1;
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            codec.configure(fmt, null, null, 0);
            codec.start();

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long windowShorts = (long) Math.max(1, sampleRate / 10) * channels; // 100 ms
            double sumSq = 0;
            long count = 0;
            boolean inSilence = false;
            long runStart = 0;
            boolean inDone = false, outDone = false;
            int spins = 0;

            while (!outDone) {
                if (++spins > 2000000) break;
                if (!inDone) {
                    int inIdx = codec.dequeueInputBuffer(10000);
                    if (inIdx >= 0) {
                        ByteBuffer ib = codec.getInputBuffer(inIdx);
                        int sz = ib == null ? -1 : ex.readSampleData(ib, 0);
                        if (sz < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inDone = true;
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sz, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int outIdx = codec.dequeueOutputBuffer(info, 10000);
                if (outIdx >= 0) {
                    if (info.size > 0) {
                        ByteBuffer ob = codec.getOutputBuffer(outIdx);
                        if (ob != null) {
                            ob.position(info.offset);
                            ob.limit(info.offset + info.size);
                            ShortBuffer sb = ob.order(ByteOrder.nativeOrder()).asShortBuffer();
                            while (sb.hasRemaining()) {
                                short v = sb.get();
                                sumSq += (double) v * v;
                                count++;
                                if (count >= windowShorts) {
                                    double rms = Math.sqrt(sumSq / count);
                                    double db = rms <= 1.0 ? -90.0 : 20.0 * Math.log10(rms / 32768.0);
                                    long ms = Math.max(0, info.presentationTimeUs / 1000L);
                                    if (db < threshDb) {
                                        if (!inSilence) { inSilence = true; runStart = ms; }
                                    } else if (inSilence) {
                                        inSilence = false;
                                        if (ms - runStart >= minMs) segs.add(new Seg(runStart, ms));
                                    }
                                    sumSq = 0;
                                    count = 0;
                                }
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = codec.getOutputFormat();
                    if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        int ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                        if (ch > 0) channels = ch;
                    }
                    if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        int sr = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                        if (sr > 0) sampleRate = sr;
                    }
                    windowShorts = (long) Math.max(1, sampleRate / 10) * channels;
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inDone) {
                    break;
                }
            }
            if (inSilence) {
                long lastMs = 0;
                try { lastMs = info.presentationTimeUs / 1000L; } catch (Throwable ignored) { }
                if (lastMs - runStart >= minMs) segs.add(new Seg(runStart, lastMs));
            }
            return segs;
        } finally {
            try { if (codec != null) { codec.stop(); codec.release(); } } catch (Throwable ignored) { }
            try { ex.release(); } catch (Throwable ignored) { }
        }
    }
}
