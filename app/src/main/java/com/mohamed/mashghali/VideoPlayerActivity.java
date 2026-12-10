package com.mohamed.mashghali;

import android.app.PictureInPictureParams;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.interfaces.IMedia;
import org.videolan.libvlc.util.VLCVideoLayout;

public class VideoPlayerActivity extends AppCompatActivity {

    private static final int REQ_SUB = 501;
    private static final int REQ_FILE = 502;

    private VLCVideoLayout videoLayout;
    private MediaPlayer mp;
    private PlayerService svc;
    private View controls;
    private ImageButton play, back, lockBtn, unlockBtn, moreBtn, back10, fwd10;
    private SeekBar seek;
    private TextView title, sub, pos, dur, hint;
    private View gaugeLeft, gaugeRight, gaugeLeftFill, gaugeRightFill;
    private TextView gaugeLeftText, gaugeRightText;

    private boolean attached = false;
    private boolean dragging = false;
    private boolean locked = false;
    private boolean resumed = false;
    private boolean muted = false;
    private long lastId = -1;
    private int scaleIndex = 0;

    private final Handler h = new Handler(Looper.getMainLooper());

    private GestureDetector gd;
    private ScaleGestureDetector scaleDetector;
    private float downX, downY;
    private int gesture = 0;              // 0 none, 1 seek, 2 volume, 3 brightness
    private long seekStart = 0;
    private int startVolume = 100;
    private float startBrightness = 0.5f;
    private float zoom = 1f;
    private boolean tempSpeed = false;

    private long aPos = -1, bPos = -1;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            update();
        }
    };

    private final Runnable hideControls = new Runnable() {
        @Override
        public void run() {
            if (!locked) setControlsVisible(false);
        }
    };

    private final Runnable hideHint = new Runnable() {
        @Override
        public void run() {
            hint.setVisibility(View.GONE);
            gaugeLeft.setVisibility(View.GONE);
            gaugeRight.setVisibility(View.GONE);
        }
    };

    private final Runnable abTick = new Runnable() {
        @Override
        public void run() {
            if (svc != null && aPos >= 0 && bPos > aPos) {
                long p = svc.position();
                if (p >= bPos || p < aPos - 1500) svc.seekTo(aPos);
            }
            h.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video);
        videoLayout = findViewById(R.id.video);
        controls = findViewById(R.id.controls);
        play = findViewById(R.id.v_play);
        back = findViewById(R.id.v_back);
        lockBtn = findViewById(R.id.v_lock);
        unlockBtn = findViewById(R.id.v_unlock);
        moreBtn = findViewById(R.id.v_more);
        back10 = findViewById(R.id.v_back10);
        fwd10 = findViewById(R.id.v_fwd10);
        seek = findViewById(R.id.v_seek);
        title = findViewById(R.id.v_title);
        sub = findViewById(R.id.v_sub);
        pos = findViewById(R.id.v_pos);
        dur = findViewById(R.id.v_dur);
        hint = findViewById(R.id.v_hint);
        gaugeLeft = findViewById(R.id.gauge_left);
        gaugeRight = findViewById(R.id.gauge_right);
        gaugeLeftFill = findViewById(R.id.gauge_left_fill);
        gaugeRightFill = findViewById(R.id.gauge_right_fill);
        gaugeLeftText = findViewById(R.id.gauge_left_text);
        gaugeRightText = findViewById(R.id.gauge_right_text);

        goFullscreen();
        svc = PlayerService.get();
        if (svc == null) {
            Toast.makeText(this, R.string.please_retry, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        mp = svc.mp;

        try {
            Uri data = getIntent() == null ? null : getIntent().getData();
            if (data != null) {
                String last = data.getLastPathSegment();
                svc.playUri(data, last == null ? "" : last, true);
            }
        } catch (Exception ignored) { }

        play.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (svc != null) svc.toggle(); }
        });
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        back10.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { jump(-10000); }
        });
        fwd10.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { jump(10000); }
        });
        moreBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMore(); }
        });
        lockBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                locked = true;
                setControlsVisible(false);
                unlockBtn.setVisibility(View.VISIBLE);
            }
        });
        unlockBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                locked = false;
                unlockBtn.setVisibility(View.GONE);
                setControlsVisible(true);
            }
        });
        findViewById(R.id.v_subs).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSubtitleMenu(); }
        });
        findViewById(R.id.v_audio).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickTrack(false); }
        });
        findViewById(R.id.v_speed).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickSpeed(); }
        });
        findViewById(R.id.v_scale).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cycleScale(); }
        });
        findViewById(R.id.v_rotate).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { rotate(); }
        });
        findViewById(R.id.v_pip).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { enterPip(); }
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) pos.setText(Fmt.time(progress));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {
                dragging = true;
                h.removeCallbacks(hideControls);
            }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                dragging = false;
                if (svc != null) svc.seekTo(sb.getProgress());
                scheduleHide();
            }
        });

        gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                if (locked) return true;
                setControlsVisible(controls.getVisibility() != View.VISIBLE);
                return true;
            }
            @Override public boolean onDoubleTap(@NonNull MotionEvent e) {
                if (locked || svc == null) return true;
                if (e.getX() < videoLayout.getWidth() / 2f) { jump(-10000); flash("-10s"); }
                else { jump(10000); flash("+10s"); }
                return true;
            }
            @Override public void onLongPress(@NonNull MotionEvent e) {
                if (locked || svc == null) return;
                float w = Math.max(1, videoLayout.getWidth());
                boolean rightEdge = e.getX() >= w * 0.62f;
                tempSpeed = true;
                svc.setSpeed(rightEdge ? 2f : 1.5f);
                h.removeCallbacks(hideHint);
                hint.setText(rightEdge ? "السرعة 2x" : "السرعة 1.5x");
                hint.setVisibility(View.VISIBLE);
            }
            @Override public boolean onScroll(@NonNull MotionEvent e1, @NonNull MotionEvent e2,
                                              float dx, float dy) {
                return false;
            }
        });

        scaleDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                zoom = Math.max(1f, Math.min(4f, zoom * d.getScaleFactor()));
                if (mp != null) {
                    try { mp.setScale(zoom); } catch (Throwable ignored) { }
                }
                return true;
            }
        });

        View touch = findViewById(R.id.touch);
        touch.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                gd.onTouchEvent(e);
                scaleDetector.onTouchEvent(e);
                if (locked || svc == null) return true;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getX();
                        downY = e.getY();
                        gesture = 0;
                        seekStart = svc.position();
                        startVolume = svc.getVolume();
                        startBrightness = currentBrightness();
                        h.removeCallbacks(hideControls);
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (e.getPointerCount() > 1) return true;
                        float dx = e.getX() - downX;
                        float dy = e.getY() - downY;
                        if (gesture == 0) {
                            if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 40) gesture = 1;
                            else if (Math.abs(dy) > 40) gesture = e.getX() > v.getWidth() / 2f ? 2 : 3;
                        }
                        if (gesture == 1) {
                            flash(Fmt.time(clampSeek(seekStart + (long) (dx / Math.max(1, v.getWidth()) * 90000))));
                        } else if (gesture == 2) {
                            int vol = (int) (startVolume - dy / Math.max(1, v.getHeight()) * 120);
                            vol = Math.max(0, Math.min(100, vol));
                            svc.setVolume(vol);
                            showGauge(false, vol);
                        } else if (gesture == 3) {
                            float b = Math.max(0.02f, Math.min(1f, startBrightness - dy / Math.max(1, v.getHeight())));
                            setBrightness(b);
                            showGauge(true, (int) (b * 100));
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (gesture == 1) {
                            float dx2 = e.getX() - downX;
                            svc.seekTo(clampSeek(seekStart + (long) (dx2 / Math.max(1, v.getWidth()) * 90000)));
                        }
                        if (tempSpeed) {
                            tempSpeed = false;
                            svc.setSpeed(Prefs.getSpeed(VideoPlayerActivity.this));
                        }
                        if (gesture == 2 || gesture == 3) {
                            h.removeCallbacks(hideHint);
                            h.postDelayed(hideHint, 700);
                        } else {
                            hint.setVisibility(View.GONE);
                        }
                        gesture = 0;
                        scheduleHide();
                        break;
                    default:
                        break;
                }
                return true;
            }
        });
    }

    private long clampSeek(long t) {
        long len = svc == null ? 0 : svc.duration();
        if (t < 0) return 0;
        if (len > 0 && t > len) return len;
        return t;
    }

    private void jump(long delta) {
        if (svc == null) return;
        svc.seekTo(clampSeek(svc.position() + delta));
    }

    private void showGauge(boolean left, int percent) {
        h.removeCallbacks(hideHint);
        if (left) {
            gaugeLeft.setVisibility(View.VISIBLE);
            gaugeRight.setVisibility(View.GONE);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) gaugeLeftFill.getLayoutParams();
            lp.height = (int) (140 * percent / 100f);
            gaugeLeftFill.setLayoutParams(lp);
            gaugeLeftText.setText(percent + "%");
        } else {
            gaugeRight.setVisibility(View.VISIBLE);
            gaugeLeft.setVisibility(View.GONE);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) gaugeRightFill.getLayoutParams();
            lp.height = (int) (140 * percent / 100f);
            gaugeRightFill.setLayoutParams(lp);
            gaugeRightText.setText(percent + "%");
        }
        h.postDelayed(hideHint, 900);
    }

    private void goFullscreen() {
        try {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            View d = getWindow().getDecorView();
            d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        } catch (Exception ignored) { }
    }

    @Override
    protected void onStart() {
        super.onStart();
        svc = PlayerService.get();
        if (svc == null || svc.mp == null) {
            finish();
            return;
        }
        mp = svc.mp;
        try {
            mp.attachViews(videoLayout, null, false, false);
            attached = true;
        } catch (Throwable t) {
            t.printStackTrace();
        }
        svc.addListener(refresh);
        h.post(refresh);
        h.post(abTick);
        scheduleHide();
    }

    @Override
    protected void onStop() {
        svc = PlayerService.get();
        if (svc != null) {
            svc.removeListener(refresh);
            Track t = svc.current();
            if (t != null) Prefs.savePos(this, String.valueOf(t.id), svc.position());
        }
        h.removeCallbacksAndMessages(null);
        if (attached && mp != null) {
            try { mp.detachViews(); } catch (Throwable ignored) { }
            attached = false;
        }
        super.onStop();
    }

    private void update() {
        if (svc == null) return;
        Track t = svc.current();
        if (t == null) { finish(); return; }
        if (t.id != lastId) {
            lastId = t.id;
            title.setText(t.title);
            String s = t.folder;
            if (t.size > 0) s = s + " · " + android.text.format.Formatter.formatShortFileSize(this, t.size);
            sub.setText(s);
        }
        if (!resumed && svc.isPlaying()) {
            resumed = true;
            long saved = Prefs.getPos(this, String.valueOf(t.id));
            if (saved > 8000) svc.seekTo(saved);
        }
        long len = svc.duration();
        long p = svc.position();
        if (!dragging) {
            seek.setMax((int) Math.max(1, len));
            seek.setProgress((int) Math.max(0, p));
        }
        pos.setText(Fmt.time(p));
        dur.setText(Fmt.time(len));
        play.setImageResource(svc.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private void scheduleHide() {
        h.removeCallbacks(hideControls);
        if (!locked) h.postDelayed(hideControls, 4500);
    }

    private void setControlsVisible(boolean visible) {
        controls.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) scheduleHide();
    }

    private void flash(String text) {
        hint.setText(text);
        hint.setVisibility(View.VISIBLE);
        h.removeCallbacks(hideHint);
        h.postDelayed(hideHint, 900);
    }

    private float currentBrightness() {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        return lp.screenBrightness <= 0 ? 0.5f : lp.screenBrightness;
    }

    private void setBrightness(float b) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = b;
        getWindow().setAttributes(lp);
    }

    private void showSubtitleMenu() {
        String[] items = new String[]{
                getString(R.string.subtitles),
                getString(R.string.load_sub),
                getString(R.string.sub_delay) + " +50ms",
                getString(R.string.sub_delay) + " -50ms"
        };
        new AlertDialog.Builder(this).setTitle(R.string.subtitles)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) pickTrack(true);
                        else if (which == 1) pickSubtitleFile();
                        else if (mp != null) {
                            long delay = mp.getSpuDelay() + (which == 2 ? 50000 : -50000);
                            mp.setSpuDelay(delay);
                            flash(getString(R.string.sub_delay) + " " + (delay / 1000) + "ms");
                        }
                    }
                }).show();
    }

    private void pickSubtitleFile() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_SUB);
        } catch (Exception e) {
            Toast.makeText(this, R.string.sub_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void pickFile() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_FILE);
        } catch (Exception e) {
            Toast.makeText(this, R.string.please_retry, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) { }
        if (requestCode == REQ_SUB) {
            boolean ok = false;
            try {
                if (mp != null) ok = mp.addSlave(IMedia.Slave.Type.Subtitle, uri, true);
            } catch (Throwable t) {
                t.printStackTrace();
            }
            Toast.makeText(this, ok ? R.string.sub_loaded : R.string.sub_failed, Toast.LENGTH_SHORT).show();
        } else if (requestCode == REQ_FILE) {
            if (svc != null) {
                String last = uri.getLastPathSegment();
                svc.playUri(uri, last == null ? "" : last, true);
                lastId = -1;
                resumed = false;
            }
        }
    }

    private void showMore() {
        final String[] items = new String[]{
                getString(R.string.equalizer),
                getString(R.string.audio_delay),
                getString(R.string.ab_loop),
                getString(R.string.sleep_timer),
                getString(R.string.hw_decode),
                getString(R.string.bg_play),
                getString(R.string.keep_screen),
                muted ? getString(R.string.unmute) : getString(R.string.mute),
                getString(R.string.video_info),
                getString(R.string.open_file),
                getString(R.string.share)
        };
        new AlertDialog.Builder(this).setTitle(R.string.more)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        switch (which) {
                            case 0: showEq(); break;
                            case 1: showAudioDelay(); break;
                            case 2: showAbLoop(); break;
                            case 3: showSleep(); break;
                            case 4: toggleHw(); break;
                            case 5: toggleBg(); break;
                            case 6: toggleKeepScreen(); break;
                            case 7: toggleMute(); break;
                            case 8: showInfo(); break;
                            case 9: pickFile(); break;
                            case 10: shareCurrent(); break;
                            default: break;
                        }
                    }
                }).show();
    }

    private void showEq() {
        final int count = MediaPlayer.Equalizer.getPresetCount();
        final String[] names = new String[count + 1];
        names[0] = getString(R.string.eq_off);
        for (int i = 0; i < count; i++) names[i + 1] = MediaPlayer.Equalizer.getPresetName(i);
        new AlertDialog.Builder(this).setTitle(R.string.equalizer)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (svc != null) svc.setEqPreset(w - 1);
                        flash(names[w]);
                    }
                }).show();
    }

    private void showAudioDelay() {
        final String[] items = new String[]{"+50ms", "-50ms", "+200ms", "-200ms", "0"};
        final long[] vals = new long[]{50000, -50000, 200000, -200000, 0};
        new AlertDialog.Builder(this).setTitle(R.string.audio_delay)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (mp == null) return;
                        long delay = w == 4 ? 0 : mp.getAudioDelay() + vals[w];
                        mp.setAudioDelay(delay);
                        flash(getString(R.string.audio_delay) + " " + (delay / 1000) + "ms");
                    }
                }).show();
    }

    private void showAbLoop() {
        String[] items = new String[]{getString(R.string.a_point), getString(R.string.b_point),
                getString(R.string.loop_off)};
        new AlertDialog.Builder(this).setTitle(R.string.ab_loop)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (svc == null) return;
                        if (w == 0) { aPos = svc.position(); flash(getString(R.string.a_point) + " " + Fmt.time(aPos)); }
                        else if (w == 1) {
                            if (aPos < 0) { Toast.makeText(VideoPlayerActivity.this, R.string.a_point, Toast.LENGTH_SHORT).show(); return; }
                            bPos = svc.position();
                            if (bPos <= aPos) { bPos = -1; Toast.makeText(VideoPlayerActivity.this, R.string.loop_off, Toast.LENGTH_SHORT).show(); return; }
                            flash("A-B " + Fmt.time(aPos) + " → " + Fmt.time(bPos));
                        } else { aPos = -1; bPos = -1; flash(getString(R.string.loop_off)); }
                    }
                }).show();
    }

    private void showSleep() {
        final String[] labels = new String[]{"إيقاف المؤقت", "15 دقيقة", "30 دقيقة", "45 دقيقة", "60 دقيقة"};
        final int[] mins = new int[]{0, 15, 30, 45, 60};
        new AlertDialog.Builder(this).setTitle(R.string.sleep_timer)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (svc != null) svc.setSleepTimer(mins[w]);
                        flash(mins[w] == 0 ? getString(R.string.timer_off) : labels[w]);
                    }
                }).show();
    }

    private void toggleHw() {
        boolean on = !Prefs.isHw(this);
        Prefs.setHw(this, on);
        if (svc != null) svc.reload();
        flash(getString(R.string.hw_decode) + " " + getString(on ? R.string.toast_on : R.string.toast_off));
    }

    private void toggleBg() {
        boolean on = !Prefs.isBgPlay(this);
        Prefs.setBgPlay(this, on);
        flash(getString(R.string.bg_play) + " " + getString(on ? R.string.toast_on : R.string.toast_off));
    }

    private void toggleKeepScreen() {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        boolean on = (lp.flags & WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) == 0;
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        flash(getString(R.string.keep_screen) + " " + getString(on ? R.string.toast_on : R.string.toast_off));
    }

    private void toggleMute() {
        if (svc == null) return;
        muted = !muted;
        svc.setVolume(muted ? 0 : 100);
        flash(getString(muted ? R.string.mute : R.string.unmute));
    }

    private void showInfo() {
        Track t = svc == null ? null : svc.current();
        if (t == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append(t.title).append("\n\n");
        sb.append(getString(R.string.video_info)).append(":\n");
        sb.append(t.path).append("\n");
        if (t.size > 0) sb.append(android.text.format.Formatter.formatShortFileSize(this, t.size)).append("\n");
        sb.append(Fmt.time(svc.duration())).append("\n");
        try {
            MediaPlayer.TrackDescription[] v = mp.getVideoTracks();
            if (v != null && v.length > 0) sb.append("Video: ").append(v[0].name).append("\n");
            MediaPlayer.TrackDescription[] a = mp.getAudioTracks();
            if (a != null && a.length > 0) sb.append("Audio: ").append(a[0].name).append("\n");
            sb.append("Speed: ").append(mp.getRate()).append("x");
        } catch (Throwable ignored) { }
        new AlertDialog.Builder(this).setTitle(R.string.video_info).setMessage(sb.toString())
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private void shareCurrent() {
        Track t = svc == null ? null : svc.current();
        if (t == null) return;
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(t.video ? "video/*" : "audio/*");
            i.putExtra(Intent.EXTRA_STREAM, Uri.parse(t.uriString));
            startActivity(Intent.createChooser(i, getString(R.string.share)));
        } catch (Exception e) {
            Toast.makeText(this, R.string.please_retry, Toast.LENGTH_SHORT).show();
        }
    }

    private void pickTrack(final boolean spu) {
        if (mp == null) return;
        final MediaPlayer.TrackDescription[] tracks = spu ? mp.getSpuTracks() : mp.getAudioTracks();
        if (tracks == null || tracks.length == 0) {
            Toast.makeText(this, R.string.none_available, Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[tracks.length];
        for (int i = 0; i < tracks.length; i++) {
            names[i] = tracks[i].name == null ? ("#" + tracks[i].id) : tracks[i].name;
        }
        new AlertDialog.Builder(this).setTitle(spu ? R.string.subtitles : R.string.audio_track)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (spu) mp.setSpuTrack(tracks[which].id);
                        else mp.setAudioTrack(tracks[which].id);
                    }
                }).show();
    }

    private void pickSpeed() {
        final float[] rates = new float[]{0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f, 4f};
        String[] names = new String[rates.length];
        for (int i = 0; i < rates.length; i++) names[i] = rates[i] + "x";
        new AlertDialog.Builder(this).setTitle(R.string.speed)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (svc != null) svc.setSpeed(rates[w]);
                        flash(rates[w] + "x");
                    }
                }).show();
    }

    private void cycleScale() {
        if (mp == null) return;
        MediaPlayer.ScaleType[] types = MediaPlayer.ScaleType.getMainScaleTypes();
        if (types == null || types.length == 0) return;
        scaleIndex = (scaleIndex + 1) % types.length;
        mp.setVideoScale(types[scaleIndex]);
        zoom = 1f;
        try { mp.setScale(1f); } catch (Throwable ignored) { }
        flash(types[scaleIndex].name().replace("SURFACE_", ""));
    }

    private void rotate() {
        int o = getResources().getConfiguration().orientation;
        setRequestedOrientation(o == Configuration.ORIENTATION_LANDSCAPE
                ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }

    private void enterPip() {
        if (Build.VERSION.SDK_INT < 26) {
            Toast.makeText(this, R.string.no_pip, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            PictureInPictureParams.Builder b = new PictureInPictureParams.Builder();
            b.setAspectRatio(new Rational(16, 9));
            enterPictureInPictureMode(b.build());
        } catch (Exception e) {
            Toast.makeText(this, R.string.no_pip, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onUserLeaveHint() {
        if (Build.VERSION.SDK_INT >= 26 && svc != null && svc.isPlaying()) enterPip();
        super.onUserLeaveHint();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, @NonNull Configuration cfg) {
        super.onPictureInPictureModeChanged(inPip, cfg);
        controls.setVisibility(inPip ? View.GONE : View.VISIBLE);
        unlockBtn.setVisibility(View.GONE);
        hint.setVisibility(View.GONE);
        gaugeLeft.setVisibility(View.GONE);
        gaugeRight.setVisibility(View.GONE);
    }
}
