package com.mohamed.mashghali;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;

import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

public class PlayerService extends Service implements MediaPlayer.EventListener {

    public static final String ACTION_TOGGLE = "com.mohamed.mashghali.TOGGLE";
    public static final String ACTION_NEXT = "com.mohamed.mashghali.NEXT";
    public static final String ACTION_PREV = "com.mohamed.mashghali.PREV";
    public static final String ACTION_STOP = "com.mohamed.mashghali.STOP";

    private static final String CH = "playback";
    private static final int NID = 1101;

    private static PlayerService instance;

    public static PlayerService get() {
        return instance;
    }

    public static void ensureStarted(Context c) {
        try {
            Intent i = new Intent(c, PlayerService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public LibVLC libVlc;
    public MediaPlayer mp;

    private MediaSessionCompat session;
    private AudioManager am;
    private AudioFocusRequest afr;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long pendingResume = -1;
    private final Runnable saveTick = new Runnable() {
        @Override public void run() {
            savePosNow();
            handler.postDelayed(this, 5000);
        }
    };
    private final Random rnd = new Random();

    private final ArrayList<Track> queue = new ArrayList<>();
    private int index = -1;
    private int repeat = 0;          // 0 off, 1 all, 2 one
    private boolean shuffle = false;
    private int volume = 100;
    private boolean foreground = false;
    private boolean userPaused = false;

    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) pause();
        }
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateSession();
            notifyListeners();
            handler.postDelayed(this, 1000);
        }
    };

    private final android.content.BroadcastReceiver noisyReceiver = new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context context, android.content.Intent intent) {
            if (android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) pause();
        }
    };

    private final AudioManager.OnAudioFocusChangeListener focusListener = new AudioManager.OnAudioFocusChangeListener() {
        @Override public void onAudioFocusChange(int change) {
            if (change == AudioManager.AUDIOFOCUS_LOSS) {
                pause();
            } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                pause();
            } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                if (mp != null) mp.setVolume(25);
            } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                applyVolume();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        createChannel();
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        try {
            libVlc = new LibVLC(this, new ArrayList<>(Arrays.asList(
                    "--audio-time-stretch", "--no-drop-late-frames", "--no-skip-frames")));
            mp = new MediaPlayer(libVlc);
            mp.setEventListener(this);
            applyVolume();
        } catch (Throwable t) {
            t.printStackTrace();
        }
        handler.postDelayed(silCheck, 1500);
        session = new MediaSessionCompat(this, "Mashghali");
        try {
            session.setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS
                    | MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS);
            session.setMediaButtonReceiver(androidx.media.session.MediaButtonReceiver
                    .buildMediaButtonPendingIntent(this,
                            android.support.v4.media.session.PlaybackStateCompat.ACTION_PLAY_PAUSE));
        } catch (Throwable ignored) { }
        session.setCallback(new MediaSessionCompat.Callback() {
            @Override public void onPlay() { play(); }
            @Override public void onPause() { pause(); }
            @Override public void onStop() { stopPlayback(); }
            @Override public void onSkipToNext() { next(); }
            @Override public void onSkipToPrevious() { prev(); }
            @Override public void onSeekTo(long pos) { seekTo(pos); }
        });
        session.setActive(true);
        try {
            IntentFilter f = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(noisy, f, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(noisy, f);
        } catch (Exception e) {
            e.printStackTrace();
        }
        startForegroundCompat(buildNotification());
        handler.postDelayed(tick, 1000);
        handler.postDelayed(saveTick, 5000);
        try {
            registerReceiver(noisyReceiver, new android.content.IntentFilter(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY));
        } catch (Throwable ignored) { }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            String a = intent.getAction();
            if (ACTION_TOGGLE.equals(a)) toggle();
            else if (ACTION_NEXT.equals(a)) next();
            else if (ACTION_PREV.equals(a)) prev();
            else if (ACTION_STOP.equals(a)) stopPlayback();
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        try { unregisterReceiver(noisyReceiver); } catch (Throwable ignored) { }
        handler.removeCallbacksAndMessages(null);
        try { unregisterReceiver(noisy); } catch (Exception ignored) {}
        try { if (session != null) { session.setActive(false); session.release(); } } catch (Exception ignored) {}
        try { if (mp != null) { mp.stop(); mp.release(); } } catch (Exception ignored) {}
        try { if (libVlc != null) libVlc.release(); } catch (Exception ignored) {}
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (mp == null || !mp.isPlaying()) stopSelf();
        super.onTaskRemoved(rootIntent);
    }

    // ---------- playback api ----------

    public Track current() {
        if (index >= 0 && index < queue.size()) return queue.get(index);
        return null;
    }

    public List<Track> getQueue() {
        return queue;
    }

    public int getIndex() {
        return index;
    }

    public boolean isPlaying() {
        return mp != null && mp.isPlaying();
    }

    public long position() {
        return mp == null ? 0 : mp.getTime();
    }

    public long duration() {
        if (mp == null) return 0;
        long l = mp.getLength();
        if (l > 0) return l;
        Track t = current();
        return t == null ? 0 : t.duration;
    }

    public int getRepeat() { return repeat; }
    public boolean isShuffle() { return shuffle; }
    public void setRepeat(int r) { repeat = r; notifyListeners(); updateNotification(); }
    public void setShuffle(boolean s) { shuffle = s; notifyListeners(); }

    public void playQueue(List<Track> list, int pos) {
        if (list == null || list.isEmpty()) return;
        queue.clear();
        queue.addAll(list);
        index = Math.max(0, Math.min(pos, queue.size() - 1));
        userPaused = false;
        playCurrent();
    }

    public void playUri(Uri uri, String title, boolean video) {
        Track t = new Track();
        t.uriString = uri.toString();
        t.title = title == null || title.length() == 0 ? uri.toString() : title;
        t.video = video;
        t.path = uri.toString();
        queue.clear();
        queue.add(t);
        index = 0;
        userPaused = false;
        playCurrent();
    }

    public void addNext(Track t) {
        if (t == null) return;
        if (queue.isEmpty()) {
            queue.add(t);
            index = 0;
        } else {
            queue.add(index + 1, t);
        }
        notifyListeners();
    }

    public void enqueue(Track t) {
        if (t == null) return;
        queue.add(t);
        if (index < 0) index = 0;
        notifyListeners();
    }

    public void playAt(int pos) {
        if (pos < 0 || pos >= queue.size()) return;
        index = pos;
        userPaused = false;
        playCurrent();
    }

    private android.os.ParcelFileDescriptor fdRef;

    /**
     * libvlc cannot open content:// MRLs, so play from the real file path when it is
     * readable and fall back to an fd:// handle from the content resolver.
     */
    private Uri playUri(Track t) {
        closeFd();
        try {
            if (t.path != null && t.path.length() > 0) {
                java.io.File f = new java.io.File(t.path);
                if (f.exists() && f.canRead()) return Uri.fromFile(f);
            }
        } catch (Throwable ignored) { }
        try {
            android.os.ParcelFileDescriptor pfd = getContentResolver()
                    .openFileDescriptor(Uri.parse(t.uriString), "r");
            if (pfd != null) {
                fdRef = pfd;
                return Uri.parse("fd://" + pfd.getFd());
            }
        } catch (Throwable ignored) { }
        return Uri.parse(t.uriString);
    }

    private void closeFd() {
        try {
            if (fdRef != null) { fdRef.close(); fdRef = null; }
        } catch (Throwable ignored) { }
    }

    private void playCurrent() {
        Track t = current();
        if (t == null || mp == null || libVlc == null) return;
        try {
            Media m = new Media(libVlc, playUri(t));
            if (!t.video) m.addOption(":no-video");
            m.setHWDecoderEnabled(Prefs.isHw(this), false);
            mp.setMedia(m);
            m.release();
            Prefs.bumpPlay(this, t.id);
            mp.setRate(Prefs.getSpeed(this));
            applyEq();
            applyEqCustomIfSet();
            pendingResume = -1;
            if (Prefs.isResume(this)) {
                long saved = Prefs.getPos(this, String.valueOf(t.id));
                if (saved > 3000) pendingResume = saved;
            }
            mp.play();
        } catch (Throwable e) {
            e.printStackTrace();
            Prefs.setLastError(this, "playCurrent: " + e);
            Toast.makeText(this, R.string.play_error + "\n" + e, Toast.LENGTH_LONG).show();
        }
        requestFocus();
        updateSession();
        updateNotification();
        notifyListeners();
    }

    public void play() {
        if (mp == null) return;
        userPaused = false;
        if (current() == null) return;
        if (mp.isPlaying()) return;
        requestFocus();
        if (mp.getPlayerState() == 5 || mp.getPlayerState() == 6 || mp.getPlayerState() == 7) {
            playCurrent();
        } else {
            mp.play();
        }
        updateSession();
        updateNotification();
        notifyListeners();
    }

    public void pause() {
        if (mp == null) return;
        userPaused = true;
        try { mp.pause(); } catch (Exception ignored) {}
        abandonFocus();
        updateSession();
        updateNotification();
        notifyListeners();
    }

    public void toggle() {
        if (isPlaying()) pause();
        else play();
    }

    public void next() {
        if (queue.isEmpty()) return;
        if (shuffle && queue.size() > 1) {
            int n = index;
            for (int i = 0; i < 12 && n == index; i++) n = rnd.nextInt(queue.size());
            index = n;
        } else if (index + 1 < queue.size()) {
            index++;
        } else if (repeat == 1) {
            index = 0;
        } else {
            seekTo(0);
            pause();
            return;
        }
        userPaused = false;
        playCurrent();
    }

    public void prev() {
        if (queue.isEmpty()) return;
        if (position() > 4000) {
            seekTo(0);
            return;
        }
        if (index > 0) index--;
        else index = queue.size() - 1;
        userPaused = false;
        playCurrent();
    }

    public void seekTo(long ms) {
        if (mp == null) return;
        try { mp.setTime(ms); } catch (Exception ignored) {}
        updateSession();
        notifyListeners();
    }

    public float getSpeed() {
        return mp == null ? 1f : mp.getRate();
    }

    public void reload() {
        long pos = position();
        playCurrent();
        if (pos > 1000) seekTo(pos);
    }

    public void setSpeed(float rate) {
        Prefs.setSpeed(this, rate);
        if (mp != null) mp.setRate(rate);
        notifyListeners();
    }

    public void setVolume(int v) {
        volume = Math.max(0, Math.min(100, v));
        applyVolume();
        notifyListeners();
    }

    /** volume * boost, applied to the engine. libvlc accepts up to 200%. */
    public void applyVolume() {
        applyVolume(1f);
    }

    private void applyVolume(float k) {
        if (mp == null) return;
        int pct = Prefs.getBoost(this);
        int v = (int) ((volume * pct / 100f) * Math.max(0f, k));
        try {
            mp.setVolume(Math.max(0, Math.min(v, 200)));
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public void refreshBoost() {
        applyVolume();
    }

    public int getVolume() {
        return volume;
    }

    public void applyCustomEq(float[] gains, float preamp, int bands) {
        if (mp == null) return;
        try {
            MediaPlayer.Equalizer eq = MediaPlayer.Equalizer.create();
            int count = MediaPlayer.Equalizer.getBandCount();
            for (int i = 0; i < count && i < bands && i < gains.length; i++) eq.setAmp(i, gains[i]);
            eq.setPreAmp(preamp);
            mp.setEqualizer(eq);
        } catch (Throwable ignored) { }
    }

    public void setEqPreset(int preset) {
        Prefs.setEq(this, preset);
        applyEq();
    }

    private void applyEqCustomIfSet() {
        try {
            if (!Prefs.isEqCustom(this)) return;
            int bands = MediaPlayer.Equalizer.getBandCount();
            applyCustomEq(Prefs.getEqGains(this, bands), Prefs.getEqPreamp(this), bands);
        } catch (Throwable ignored) { }
    }

    private void applyEq() {
        if (mp == null) return;
        try {
            int p = Prefs.getEq(this);
            if (p >= 0 && p < MediaPlayer.Equalizer.getPresetCount()) {
                mp.setEqualizer(MediaPlayer.Equalizer.createFromPreset(p));
            } else {
                mp.setEqualizer(null);
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public void stopPlayback() {
        try { if (mp != null) mp.stop(); } catch (Exception ignored) {}
        closeFd();
        queue.clear();
        index = -1;
        abandonFocus();
        updateSession();
        notifyListeners();
        stopForegroundCompat();
        stopSelf();
    }

    public void setSleepTimer(int minutes) {
        handler.removeCallbacks(sleep);
        handler.removeCallbacks(fade);
        fadeStep = 0;
        applyVolume();
        if (minutes <= 0) return;
        long total = minutes * 60_000L;
        long fadeAt = Math.max(0, total - 30_000L);
        handler.postDelayed(fade, fadeAt);
        handler.postDelayed(sleep, total);
    }

    private int fadeStep = 0;

    // ---- skip silence ----
    private java.util.ArrayList<SilenceAnalyzer.Seg> silSegs;
    private String silKey;

    private final Runnable silCheck = new Runnable() {
        @Override public void run() {
            try {
                if (mp != null && mp.isPlaying() && Prefs.isSkipSilence(PlayerService.this)) {
                    Track t = current();
                    if (t != null) {
                        ensureSilence(t);
                        if (silSegs != null && !silSegs.isEmpty()) {
                            long now = mp.getTime();
                            for (SilenceAnalyzer.Seg sg : silSegs) {
                                if (now >= sg.start && now < sg.end - 200) {
                                    try { mp.setTime(sg.end); } catch (Throwable ignored) { }
                                    break;
                                }
                            }
                        }
                    }
                }
            } catch (Throwable ignored) { }
            handler.postDelayed(this, 400);
        }
    };

    private void ensureSilence(final Track t) {
        final String k = SilenceAnalyzer.key(t, Prefs.getSilThreshold(this), Prefs.getSilMinMs(this));
        if (k.equals(silKey)) return;
        silKey = k;
        silSegs = SilenceAnalyzer.cached(this, k);
        if (silSegs == null) {
            SilenceAnalyzer.analyzeAsync(this, t, k, Prefs.getSilThreshold(this),
                    Prefs.getSilMinMs(this), new Runnable() {
                        @Override public void run() {
                            if (k.equals(silKey)) silSegs = SilenceAnalyzer.cached(PlayerService.this, k);
                        }
                    });
        }
    }

    public void refreshSilence() {
        silKey = null;
        silSegs = null;
    }

    private final Runnable fade = new Runnable() {
        @Override
        public void run() {
            if (mp == null) return;
            fadeStep++;
            float k = 1f - (fadeStep / 30f);
            applyVolume(Math.max(0f, k));
            if (fadeStep < 30) handler.postDelayed(this, 1000);
        }
    };

    private final Runnable sleep = new Runnable() {
        @Override
        public void run() {
            pause();
            fadeStep = 0;
            applyVolume();
            Toast.makeText(PlayerService.this, R.string.sleep_done, Toast.LENGTH_LONG).show();
        }
    };

    // ---------- listeners ----------

    public void addListener(Runnable r) {
        if (r != null && !listeners.contains(r)) listeners.add(r);
    }

    public void removeListener(Runnable r) {
        listeners.remove(r);
    }

    private void notifyListeners() {
        try { WidgetProvider.refresh(this); } catch (Throwable ignored) { }
        for (Runnable r : listeners) {
            try { r.run(); } catch (Exception ignored) {}
        }
    }

    private String posKey(Track t) {
        return t == null ? null : String.valueOf(t.id);
    }

    private void savePosNow() {
        try {
            Track t = current();
            if (t == null || mp == null) return;
            if (!mp.isPlaying()) return;
            long p = mp.getTime();
            if (p > 1000) Prefs.savePos(this, posKey(t), p);
        } catch (Throwable ignored) { }
    }

    // ---------- events ----------

    @Override
    public void onEvent(MediaPlayer.Event event) {
        switch (event.type) {
            case MediaPlayer.Event.Playing:
                userPaused = false;
                if (pendingResume > 0) {
                    long d = duration();
                    if (d <= 0 || pendingResume < d - 2000) {
                        try { mp.setTime(pendingResume); } catch (Throwable ignored) { }
                    }
                    pendingResume = -1;
                }
                applyEq();
                updateSession();
                updateNotification();
                notifyListeners();
                break;
            case MediaPlayer.Event.Paused:
            case MediaPlayer.Event.Stopped:
                updateSession();
                updateNotification();
                notifyListeners();
                break;
            case MediaPlayer.Event.EndReached:
                if (Prefs.isRestartFinished(this)) {
                    Track done = current();
                    if (done != null) Prefs.clearPos(this, posKey(done));
                }
                int pa = Prefs.getPostAction(this);
                if (pa == 1) {
                    try { if (mp != null) mp.stop(); } catch (Throwable ignored) { }
                    updateSession();
                    updateNotification();
                    notifyListeners();
                } else if (pa == 2 || repeat == 2) playCurrent();
                else if (pa == 3) { index = 0; playCurrent(); }
                else if (index + 1 < queue.size()) { index++; playCurrent(); }
                else if (repeat == 1 && !queue.isEmpty()) { index = 0; playCurrent(); }
                else { updateSession(); updateNotification(); notifyListeners(); }
                break;
            case MediaPlayer.Event.EncounteredError:
                Track bad = current();
                String what = bad == null ? "" : (bad.path == null || bad.path.length() == 0 ? bad.uriString : bad.path);
                Prefs.setLastError(this, "EncounteredError: " + what);
                Toast.makeText(this, R.string.play_error + "\n" + what, Toast.LENGTH_LONG).show();
                updateSession();
                notifyListeners();
                break;
            default:
                break;
        }
    }

    // ---------- focus ----------

    private void requestFocus() {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                if (afr == null) {
                    AudioAttributes attrs = new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build();
                    afr = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                            .setAudioAttributes(attrs)
                            .setOnAudioFocusChangeListener(focusListener)
                            .build();
                }
                am.requestAudioFocus(afr);
            } else {
                am.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void abandonFocus() {
        try {
            if (Build.VERSION.SDK_INT >= 26 && afr != null) am.abandonAudioFocusRequest(afr);
            else am.abandonAudioFocus(focusListener);
        } catch (Exception ignored) {}
    }

    // ---------- notification ----------

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CH, getString(R.string.playback_channel),
                NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    private PendingIntent action(String a) {
        Intent i = new Intent(this, PlayerService.class);
        i.setAction(a);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getService(this, a.hashCode(), i, flags);
    }

    private Notification buildNotification() {
        Track t = current();
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, flags);
        boolean playing = mp != null && mp.isPlaying();

        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CH)
                .setSmallIcon(R.drawable.ic_note)
                .setContentTitle(t == null ? getString(R.string.app_name) : t.title)
                .setContentText(t == null ? getString(R.string.nothing_playing) : t.artist)
                .setContentIntent(pi)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setOngoing(playing)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(R.drawable.ic_prev, getString(R.string.prev), action(ACTION_PREV))
                .addAction(playing ? R.drawable.ic_pause : R.drawable.ic_play,
                        getString(R.string.play), action(ACTION_TOGGLE))
                .addAction(R.drawable.ic_next, getString(R.string.next), action(ACTION_NEXT))
                .addAction(R.drawable.ic_close, getString(R.string.stop), action(ACTION_STOP))
                .setStyle(new androidx.media.app.NotificationCompat.MediaStyle()
                        .setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2));
        return b.build();
    }

    private void updateNotification() {
        if (!foreground) return;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NID, buildNotification());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void startForegroundCompat(Notification n) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NID, n);
            }
            foreground = true;
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void stopForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
            else stopForeground(true);
        } catch (Exception ignored) {}
        foreground = false;
    }

    private void updateSession() {
        if (session == null) return;
        long pos = mp == null ? 0 : mp.getTime();
        boolean playing = mp != null && mp.isPlaying();
        session.setPlaybackState(new PlaybackStateCompat.Builder()
                .setActions(PlaybackStateCompat.ACTION_PLAY
                        | PlaybackStateCompat.ACTION_PAUSE
                        | PlaybackStateCompat.ACTION_PLAY_PAUSE
                        | PlaybackStateCompat.ACTION_SKIP_TO_NEXT
                        | PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
                        | PlaybackStateCompat.ACTION_SEEK_TO
                        | PlaybackStateCompat.ACTION_STOP)
                .setState(playing ? PlaybackStateCompat.STATE_PLAYING : PlaybackStateCompat.STATE_PAUSED,
                        pos, playing ? 1f : 0f)
                .build());
        Track t = current();
        if (t != null) {
            session.setMetadata(new MediaMetadataCompat.Builder()
                    .putString(MediaMetadataCompat.METADATA_KEY_TITLE, t.title)
                    .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, t.artist)
                    .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, t.album)
                    .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, duration())
                    .build());
        }
    }
}
