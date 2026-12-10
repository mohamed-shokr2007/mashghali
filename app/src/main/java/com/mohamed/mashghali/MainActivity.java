package com.mohamed.mashghali;

import android.Manifest;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    private static final int REQ = 71;

    private FrameLayout container;
    private View mini;
    private ImageView miniArt;
    private TextView miniTitle, miniSub;
    private ImageButton miniPlay;
    private int mode = ListFragment.MODE_SONGS;
    private long lastTrackId = -1;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final android.content.BroadcastReceiver libChanged = new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context c, Intent i) {
            loadData();
        }
    };
    private boolean libReg = false;
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            refreshMini();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyNavInsets();
        int tm = Prefs.getTheme(this);
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(tm == 1
                ? androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                : tm == 2 ? androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                : androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        setContentView(R.layout.activity_main);
        Toolbar tb = findViewById(R.id.toolbar);
        setSupportActionBar(tb);
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(R.string.app_name);

        container = findViewById(R.id.container);
        mini = findViewById(R.id.mini);
        miniArt = findViewById(R.id.mini_art);
        miniTitle = findViewById(R.id.mini_title);
        miniSub = findViewById(R.id.mini_sub);
        miniPlay = findViewById(R.id.mini_play);

        BottomNavigationView nav = findViewById(R.id.nav);
        nav.setOnItemSelectedListener(new BottomNavigationView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                int id = item.getItemId();
                if (id == R.id.tab_albums) show(ListFragment.MODE_ALBUMS);
                else if (id == R.id.tab_artists) show(ListFragment.MODE_ARTISTS);
                else if (id == R.id.tab_videos) show(ListFragment.MODE_VIDEOS);
                else if (id == R.id.tab_folders) show(ListFragment.MODE_FOLDERS);
                else show(ListFragment.MODE_SONGS);
                return true;
            }
        });

        mini.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPlayer();
            }
        });
        miniPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PlayerService s = PlayerService.get();
                if (s != null) s.toggle();
            }
        });

        PlayerService.ensureStarted(this);
        checkPermissions();
    }

    @Override
    protected void onStart() {
        super.onStart();
        PlayerService s = PlayerService.get();
        if (s != null) s.addListener(refresh);
        h.postDelayed(refresh, 400);
        try {
            android.content.IntentFilter f = new android.content.IntentFilter(Util.LIB_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(libChanged, f, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(libChanged, f);
            libReg = true;
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    protected void onStop() {
        PlayerService s = PlayerService.get();
        if (s != null) s.removeListener(refresh);
        if (libReg) {
            try { unregisterReceiver(libChanged); } catch (Exception e) { e.printStackTrace(); }
            libReg = false;
        }
        super.onStop();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshMini();
    }

    private void checkPermissions() {
        String[] perms;
        if (Build.VERSION.SDK_INT >= 33) {
            perms = new String[]{Manifest.permission.READ_MEDIA_AUDIO,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.POST_NOTIFICATIONS};
        } else {
            perms = new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
        }
        boolean need = false;
        for (String p : perms) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                need = true;
                break;
            }
        }
        if (need) {
            ActivityCompat.requestPermissions(this, perms, REQ);
        } else {
            loadData();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ) {
            boolean ok = false;
            for (int r : grantResults) if (r == PackageManager.PERMISSION_GRANTED) ok = true;
            if (ok) {
                loadData();
            } else {
                Toast.makeText(this, R.string.need_permission, Toast.LENGTH_LONG).show();
                show(mode);
            }
        }
    }

    private void loadData() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                MediaRepo.scan(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        show(mode);
                    }
                });
            }
        }).start();
        show(mode);
    }

    private void show(int m) {
        mode = m;
        FragmentTransaction ft = getSupportFragmentManager().beginTransaction();
        ft.replace(R.id.container, ListFragment.newInstance(m));
        ft.commitAllowingStateLoss();
    }

    private void refreshMini() {
        PlayerService s = PlayerService.get();
        Track t = s == null ? null : s.current();
        if (t == null) {
            mini.setVisibility(View.GONE);
            lastTrackId = -1;
            return;
        }
        mini.setVisibility(View.VISIBLE);
        miniTitle.setText(t.title);
        miniSub.setText(t.sub());
        miniPlay.setImageResource(s.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        if (t.id != lastTrackId) {
            lastTrackId = t.id;
            if (t.video) {
                com.bumptech.glide.Glide.with(this).load(Uri.parse(t.uriString))
                        .centerCrop().placeholder(R.drawable.ic_movie).into(miniArt);
            } else if (t.albumId > 0) {
                Uri art = android.content.ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"), t.albumId);
                com.bumptech.glide.Glide.with(this).load(art)
                        .centerCrop().placeholder(R.drawable.ic_note).into(miniArt);
            } else {
                miniArt.setImageResource(R.drawable.ic_note);
            }
        }
    }

    private void openPlayer() {
        PlayerService s = PlayerService.get();
        Track t = s == null ? null : s.current();
        if (t == null) return;
        Holder.tracks = new ArrayList<>(s.getQueue());
        Holder.index = s.getIndex();
        if (t.video) startActivity(new Intent(this, VideoPlayerActivity.class));
        else startActivity(new Intent(this, NowPlayingActivity.class));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_search) {
            startActivity(new Intent(this, SearchActivity.class));
            return true;
        } else if (id == R.id.action_url) {
            openUrl();
            return true;
        } else if (id == R.id.action_fav) {
            openFavorites();
            return true;
        } else if (id == R.id.action_playlists) {
            startActivity(new Intent(this, PlaylistsActivity.class));
            return true;
        } else if (id == R.id.action_most) {
            openMostPlayed();
            return true;
        } else if (id == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        } else if (id == R.id.action_sleep) {
            sleepTimer();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void applyNavInsets() {
        final View nav = findViewById(R.id.nav);
        if (nav == null) return;
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(nav,
                new androidx.core.view.OnApplyWindowInsetsListener() {
                    @Override public androidx.core.view.WindowInsetsCompat onApplyWindowInsets(
                            View v, androidx.core.view.WindowInsetsCompat insets) {
                        int b = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars()).bottom;
                        v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), b);
                        return insets;
                    }
                });
    }

    private void openMostPlayed() {
        if (!MediaRepo.loaded) MediaRepo.scan(this);
        final java.util.ArrayList<Track> list = new java.util.ArrayList<>(MediaRepo.songs);
        java.util.Collections.sort(list, new java.util.Comparator<Track>() {
            @Override public int compare(Track a, Track b) {
                return Prefs.playCount(MainActivity.this, b.id) - Prefs.playCount(MainActivity.this, a.id);
            }
        });
        java.util.ArrayList<Track> top = new java.util.ArrayList<>();
        for (Track t : list) {
            if (Prefs.playCount(this, t.id) > 0) top.add(t);
            if (top.size() >= 100) break;
        }
        if (top.isEmpty()) {
            android.widget.Toast.makeText(this, R.string.pl_empty, android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        Holder.title = getString(R.string.most_played);
        Holder.tracks = top;
        startActivity(new Intent(this, TrackListActivity.class));
    }

    private void openUrl() {
        final EditText et = new EditText(this);
        et.setHint("https://...  أو  m3u8 / rtsp");
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        new AlertDialog.Builder(this)
                .setTitle(R.string.open_url)
                .setView(et)
                .setPositiveButton(R.string.play, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        String url = et.getText().toString().trim();
                        if (url.length() < 4) return;
                        if (!url.startsWith("http") && !url.startsWith("rtsp") && !url.startsWith("rtmp")
                                && !url.startsWith("udp") && !url.startsWith("file")) {
                            url = "https://" + url;
                        }
                        PlayerService s = PlayerService.get();
                        if (s == null) {
                            Toast.makeText(MainActivity.this, R.string.please_retry, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        s.playUri(Uri.parse(url), url, true);
                        startActivity(new Intent(MainActivity.this, VideoPlayerActivity.class));
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openFavorites() {
        ArrayList<Track> favs = new ArrayList<>();
        for (Track t : MediaRepo.songs) if (Prefs.isFav(this, t.id)) favs.add(t);
        for (Track t : MediaRepo.videos) if (Prefs.isFav(this, t.id)) favs.add(t);
        Holder.title = getString(R.string.favorites);
        Holder.tracks = favs;
        Holder.index = 0;
        startActivity(new Intent(this, TrackListActivity.class));
    }

    private void sleepTimer() {
        final String[] labels = new String[]{"إيقاف المؤقت", "15 دقيقة", "30 دقيقة", "45 دقيقة", "60 دقيقة", "90 دقيقة"};
        final int[] mins = new int[]{0, 15, 30, 45, 60, 90};
        new AlertDialog.Builder(this)
                .setTitle(R.string.sleep_timer)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        PlayerService s = PlayerService.get();
                        if (s == null) return;
                        s.setSleepTimer(mins[which]);
                        Toast.makeText(MainActivity.this,
                                mins[which] == 0 ? R.string.timer_off : R.string.timer_set,
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}
