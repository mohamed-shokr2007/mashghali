package com.mohamed.mashghali;

import android.content.ContentUris;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.bumptech.glide.Glide;
import com.google.android.material.snackbar.Snackbar;

import org.videolan.libvlc.MediaPlayer;

public class NowPlayingActivity extends AppCompatActivity {

    private ImageView art, bgart;
    private TextView title, artist, pos, dur, lyric;
    private ImageButton lyricsBtn;
    private java.util.List<Lyrics.Line> lines = Lyrics.EMPTY;
    private int lyricIdx = -1;
    private SeekBar seek;
    private ImageButton play, prev, next, shuffle, repeat, eq, speed, sleep, fav;
    private boolean dragging = false;
    private long lastId = -1;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            update();
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_now_playing);
        Toolbar tb = findViewById(R.id.toolbar);
        setSupportActionBar(tb);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("");
        }
        art = findViewById(R.id.art);
        bgart = findViewById(R.id.bgart);
        title = findViewById(R.id.title);
        artist = findViewById(R.id.artist);
        lyric = findViewById(R.id.lyric);
        lyricsBtn = findViewById(R.id.lyrics);
        pos = findViewById(R.id.pos);
        dur = findViewById(R.id.dur);
        seek = findViewById(R.id.seek);
        play = findViewById(R.id.play);
        prev = findViewById(R.id.prev);
        next = findViewById(R.id.next);
        shuffle = findViewById(R.id.shuffle);
        repeat = findViewById(R.id.repeat);
        eq = findViewById(R.id.eq);
        eq.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new android.content.Intent(NowPlayingActivity.this, EqActivity.class));
            }
        });
        speed = findViewById(R.id.speed);
        sleep = findViewById(R.id.sleep);
        fav = findViewById(R.id.fav);
        if (lyricsBtn != null) lyricsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showLyrics(); }
        });

        play.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerService s = PlayerService.get();
                if (s != null) s.toggle();
            }
        });
        prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerService s = PlayerService.get();
                if (s != null) s.prev();
            }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerService s = PlayerService.get();
                if (s != null) s.next();
            }
        });
        shuffle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerService s = PlayerService.get();
                if (s != null) {
                    s.setShuffle(!s.isShuffle());
                    update();
                }
            }
        });
        repeat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerService s = PlayerService.get();
                if (s != null) {
                    s.setRepeat((s.getRepeat() + 1) % 3);
                    update();
                }
            }
        });
        eq.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEq();
            }
        });
        speed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSpeed();
            }
        });
        sleep.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSleep();
            }
        });
        fav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerService s = PlayerService.get();
                Track t = s == null ? null : s.current();
                if (t == null) return;
                Prefs.toggleFav(NowPlayingActivity.this, t.id);
                update();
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
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                dragging = false;
                PlayerService s = PlayerService.get();
                if (s != null) s.seekTo(sb.getProgress());
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        PlayerService s = PlayerService.get();
        if (s != null) s.addListener(refresh);
        h.post(refresh);
    }

    @Override
    protected void onStop() {
        PlayerService s = PlayerService.get();
        if (s != null) s.removeListener(refresh);
        super.onStop();
    }

    private void loadLyrics(final Track t) {
        lines = Lyrics.EMPTY;
        lyricIdx = -1;
        if (lyric != null) lyric.setText("");
        new Thread(new Runnable() {
            @Override public void run() {
                final java.util.List<Lyrics.Line> got = Lyrics.load(NowPlayingActivity.this, t);
                h.post(new Runnable() {
                    @Override public void run() {
                        lines = got;
                        lyricIdx = -1;
                    }
                });
            }
        }).start();
    }

    private void updateLyricLine(long ms) {
        if (lyric == null) return;
        if (!Prefs.isLyrics(this) || lines.isEmpty() || !Lyrics.isTimed(lines)) {
            lyric.setVisibility(View.GONE);
            return;
        }
        int idx = Lyrics.indexAt(lines, ms);
        if (idx < 0) idx = 0;
        if (idx == lyricIdx) return;
        lyricIdx = idx;
        String txt = lines.get(idx).text;
        lyric.setVisibility(txt.isEmpty() ? View.GONE : View.VISIBLE);
        lyric.setText(txt);
    }

    private void showLyrics() {
        if (lines.isEmpty()) {
            Toast.makeText(this, R.string.lyrics_none, Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Lyrics.Line l : lines) sb.append(l.text.isEmpty() ? "♪" : l.text).append('\n');
        final android.widget.ScrollView sv = new android.widget.ScrollView(this);
        TextView tv = new TextView(this);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        tv.setPadding(pad, pad, pad, pad);
        tv.setTextSize(16);
        tv.setTextColor(getResources().getColor(R.color.text));
        tv.setText(sb.toString());
        sv.addView(tv);
        new AlertDialog.Builder(this).setTitle(R.string.lyrics).setView(sv)
                .setPositiveButton(android.R.string.ok, null).show();
        PlayerService s2 = PlayerService.get();
        int cur = s2 == null ? 0 : Math.max(0, Lyrics.indexAt(lines, s2.position()));
        final int y = (int) (cur * tv.getLineHeight());
        sv.post(new Runnable() {
            @Override public void run() { sv.scrollTo(0, y); }
        });
    }

    private void update() {
        PlayerService s = PlayerService.get();
        if (s == null) return;
        Track t = s.current();
        if (t == null) {
            finish();
            return;
        }
        if (t.id != lastId) {
            lastId = t.id;
            title.setText(t.title);
            String sub = t.artist;
            if (t.album != null && t.album.length() > 0) sub = sub + " · " + t.album;
            artist.setText(sub);
            if (t.albumId > 0) {
                Uri artUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"), t.albumId);
                Glide.with(this).load(artUri).centerCrop().placeholder(R.drawable.ic_note).into(art);
                Glide.with(this).load(artUri).centerCrop().placeholder(R.drawable.ic_note).into(bgart);
                if (Build.VERSION.SDK_INT >= 31 && bgart != null) {
                    try {
                        bgart.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                                45f, 45f, android.graphics.Shader.TileMode.CLAMP));
                    } catch (Throwable ignored) { }
                }
            } else {
                art.setImageResource(R.drawable.ic_note);
            }
            loadLyrics(t);
        }
        long d = s.duration();
        long p = s.position();
        if (!dragging) {
            seek.setMax((int) Math.max(1, d));
            seek.setProgress((int) Math.max(0, p));
        }
        updateLyricLine(p);
        pos.setText(Fmt.time(p));
        dur.setText(Fmt.time(d));
        play.setImageResource(s.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        shuffle.setAlpha(s.isShuffle() ? 1f : 0.4f);
        int r = s.getRepeat();
        repeat.setImageResource(r == 2 ? R.drawable.ic_repeat_one : R.drawable.ic_repeat);
        repeat.setAlpha(r == 0 ? 0.4f : 1f);
        fav.setImageResource(Prefs.isFav(this, t.id) ? R.drawable.ic_fav_on : R.drawable.ic_fav);
    }

    private void showEq() {
        final int count = MediaPlayer.Equalizer.getPresetCount();
        final String[] names = new String[count + 1];
        names[0] = getString(R.string.eq_off);
        for (int i = 0; i < count; i++) names[i + 1] = MediaPlayer.Equalizer.getPresetName(i);
        new AlertDialog.Builder(this)
                .setTitle(R.string.equalizer)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        PlayerService s = PlayerService.get();
                        if (s != null) s.setEqPreset(which - 1);
                        Snackbar.make(findViewById(android.R.id.content),
                                names[which], Snackbar.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showSpeed() {
        final float[] rates = new float[]{0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f};
        String[] names = new String[rates.length];
        for (int i = 0; i < rates.length; i++) names[i] = rates[i] + "x";
        new AlertDialog.Builder(this)
                .setTitle(R.string.speed)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        PlayerService s = PlayerService.get();
                        if (s != null) s.setSpeed(rates[which]);
                    }
                })
                .show();
    }

    private void showSleep() {
        final String[] labels = new String[]{"إيقاف المؤقت", "15 دقيقة", "30 دقيقة", "45 دقيقة", "60 دقيقة"};
        final int[] mins = new int[]{0, 15, 30, 45, 60};
        new AlertDialog.Builder(this)
                .setTitle(R.string.sleep_timer)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        PlayerService s = PlayerService.get();
                        if (s != null) s.setSleepTimer(mins[which]);
                    }
                })
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
