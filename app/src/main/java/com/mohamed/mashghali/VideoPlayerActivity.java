package com.mohamed.mashghali;

import android.app.PictureInPictureParams;
import android.content.DialogInterface;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;

public class VideoPlayerActivity extends AppCompatActivity {

    private VLCVideoLayout videoLayout;
    private MediaPlayer mp;
    private PlayerService svc;
    private View controls;
    private ImageButton play, back, lockBtn, unlockBtn;
    private SeekBar seek;
    private TextView title, pos, dur, hint;
    private boolean attached = false;
    private boolean dragging = false;
    private boolean locked = false;
    private boolean resumed = false;
    private long lastId = -1;

    private final Handler h = new Handler(Looper.getMainLooper());

    private GestureDetector gd;
    private float downX, downY;
    private int gesture = 0;
    private long seekStart = 0;
    private int startVolume = 100;
    private float startBrightness = 0.5f;
    private int scaleIndex = 0;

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
        seek = findViewById(R.id.v_seek);
        title = findViewById(R.id.v_title);
        pos = findViewById(R.id.v_pos);
        dur = findViewById(R.id.v_dur);
        hint = findViewById(R.id.v_hint);

        goFullscreen();
        svc = PlayerService.get();
        if (svc == null) {
            Toast.makeText(this, R.string.please_retry, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        mp = svc.mp;

        try {
            android.net.Uri data = getIntent() == null ? null : getIntent().getData();
            if (data != null) {
                String last = data.getLastPathSegment();
                svc.playUri(data, last == null ? "" : last, true);
            }
        } catch (Exception ignored) { }

        play.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (svc != null) svc.toggle();
            }
        });
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        lockBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                locked = true;
                setControlsVisible(false);
                unlockBtn.setVisibility(View.VISIBLE);
            }
        });
        unlockBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                locked = false;
                unlockBtn.setVisibility(View.GONE);
                setControlsVisible(true);
                scheduleHide();
            }
        });
        findViewById(R.id.v_subs).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTrack(true);
            }
        });
        findViewById(R.id.v_audio).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTrack(false);
            }
        });
        findViewById(R.id.v_speed).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickSpeed();
            }
        });
        findViewById(R.id.v_scale).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleScale();
            }
        });
        findViewById(R.id.v_rotate).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int o = getResources().getConfiguration().orientation;
                setRequestedOrientation(o == Configuration.ORIENTATION_LANDSCAPE
                        ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            }
        });
        findViewById(R.id.v_pip).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                enterPip();
            }
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) pos.setText(Fmt.time(progress));
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
                dragging = true;
                h.removeCallbacks(hideControls);
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                dragging = false;
                if (svc != null) svc.seekTo(sb.getProgress());
                scheduleHide();
            }
        });

        gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                if (locked) return true;
                setControlsVisible(controls.getVisibility() != View.VISIBLE);
                return true;
            }

            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                if (locked || svc == null) return true;
                if (e.getX() < videoLayout.getWidth() / 2f) {
                    svc.seekTo(Math.max(0, svc.position() - 10000));
                    flash("-10s");
                } else {
                    svc.seekTo(svc.position() + 10000);
                    flash("+10s");
                }
                return true;
            }
        });

        View touch = findViewById(R.id.touch);
        touch.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                gd.onTouchEvent(e);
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
                        float dx = e.getX() - downX;
                        float dy = e.getY() - downY;
                        if (gesture == 0) {
                            if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 40) gesture = 1;
                            else if (Math.abs(dy) > 40) gesture = e.getX() > v.getWidth() / 2f ? 2 : 3;
                        }
                        if (gesture == 1) {
                            long target = seekStart + (long) (dx / Math.max(1, v.getWidth()) * 90000);
                            if (target < 0) target = 0;
                            long len = svc.duration();
                            if (len > 0 && target > len) target = len;
                            flash(Fmt.time(target));
                        } else if (gesture == 2) {
                            int vol = (int) (startVolume - dy / Math.max(1, v.getHeight()) * 120);
                            svc.setVolume(Math.max(0, Math.min(100, vol)));
                            flash(getString(R.string.volume) + " " + svc.getVolume() + "%");
                        } else if (gesture == 3) {
                            float b = startBrightness - dy / Math.max(1, v.getHeight());
                            b = Math.max(0.02f, Math.min(1f, b));
                            setBrightness(b);
                            flash(getString(R.string.brightness) + " " + (int) (b * 100) + "%");
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (gesture == 1) {
                            float dx2 = e.getX() - downX;
                            long target = seekStart + (long) (dx2 / Math.max(1, v.getWidth()) * 90000);
                            if (target < 0) target = 0;
                            long len = svc.duration();
                            if (len > 0 && target > len) target = len;
                            svc.seekTo(target);
                        }
                        gesture = 0;
                        hint.setVisibility(View.GONE);
                        scheduleHide();
                        break;
                    default:
                        break;
                }
                return true;
            }
        });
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
        if (t == null) {
            finish();
            return;
        }
        if (t.id != lastId) {
            lastId = t.id;
            title.setText(t.title);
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
        h.postDelayed(hideControls, 4000);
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
        if (lp.screenBrightness <= 0) return 0.5f;
        return lp.screenBrightness;
    }

    private void setBrightness(float b) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = b;
        getWindow().setAttributes(lp);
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
        new AlertDialog.Builder(this)
                .setTitle(spu ? R.string.subtitles : R.string.audio_track)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (spu) mp.setSpuTrack(tracks[which].id);
                        else mp.setAudioTrack(tracks[which].id);
                    }
                })
                .show();
    }

    private void pickSpeed() {
        final float[] rates = new float[]{0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f};
        String[] names = new String[rates.length];
        for (int i = 0; i < rates.length; i++) names[i] = rates[i] + "x";
        new AlertDialog.Builder(this)
                .setTitle(R.string.speed)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (svc != null) svc.setSpeed(rates[which]);
                    }
                })
                .show();
    }

    private void cycleScale() {
        if (mp == null) return;
        MediaPlayer.ScaleType[] types = MediaPlayer.ScaleType.getMainScaleTypes();
        if (types == null || types.length == 0) return;
        scaleIndex = (scaleIndex + 1) % types.length;
        mp.setVideoScale(types[scaleIndex]);
        flash(types[scaleIndex].name().replace("SURFACE_", ""));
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
        if (Build.VERSION.SDK_INT >= 26 && svc != null && svc.isPlaying()) {
            enterPip();
        }
        super.onUserLeaveHint();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, @NonNull Configuration cfg) {
        super.onPictureInPictureModeChanged(inPip, cfg);
        controls.setVisibility(inPip ? View.GONE : View.VISIBLE);
        unlockBtn.setVisibility(View.GONE);
        hint.setVisibility(View.GONE);
    }
}
