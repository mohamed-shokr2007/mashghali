package com.mohamed.mashghali;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

public class SettingsActivity extends AppCompatActivity {

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_settings);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.app_name);
        }

        row(R.id.set_theme, getString(R.string.theme), themeLabel());
        findViewById(R.id.set_theme).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickTheme(); }
        });

        toggle(R.id.set_hw, R.string.hw_decode, Prefs.isHw(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton c, boolean on) { Prefs.setHw(SettingsActivity.this, on); }
        });
        toggle(R.id.set_bg, R.string.bg_play, Prefs.isBgPlay(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton c, boolean on) { Prefs.setBgPlay(SettingsActivity.this, on); }
        });
        toggle(R.id.set_resume, R.string.settings_resume, Prefs.isResume(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton c, boolean on) { Prefs.setResume(SettingsActivity.this, on); }
        });
        toggle(R.id.set_lyrics, R.string.settings_lyrics, Prefs.isLyrics(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton c, boolean on) { Prefs.setLyrics(SettingsActivity.this, on); }
        });
        toggle(R.id.set_restart, R.string.settings_restart, Prefs.isRestartFinished(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton c, boolean on) { Prefs.setRestartFinished(SettingsActivity.this, on); }
        });
        toggle(R.id.set_keep, R.string.keep_screen, Prefs.isKeepScreen(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton c, boolean on) { Prefs.setKeepScreen(SettingsActivity.this, on); }
        });

        row(R.id.set_speed, getString(R.string.speed), Prefs.getSpeed(this) + "x");
        findViewById(R.id.set_speed).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickSpeed(); }
        });

        row(R.id.set_boost, getString(R.string.boost), boostLabel());
        findViewById(R.id.set_boost).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickBoost(); }
        });

        toggle(R.id.set_skip_silence, R.string.skip_silence, Prefs.isSkipSilence(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton c, boolean on) {
                Prefs.setSkipSilence(SettingsActivity.this, on);
                PlayerService s = PlayerService.get();
                if (s != null) s.refreshSilence();
                syncSilenceRows();
            }
        });

        row(R.id.set_sil_thresh, getString(R.string.sil_threshold), silThresholdLabel());
        findViewById(R.id.set_sil_thresh).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickSilThreshold(); }
        });

        row(R.id.set_sil_min, getString(R.string.sil_min), silMinLabel());
        findViewById(R.id.set_sil_min).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickSilMin(); }
        });

        row(R.id.set_post, getString(R.string.post_action), postLabel());
        findViewById(R.id.set_post).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickPost(); }
        });

        row(R.id.set_about, getString(R.string.about), getString(R.string.app_name) + " 3.1");
        findViewById(R.id.set_about).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle(R.string.about)
                        .setMessage(getString(R.string.about_body))
                        .setPositiveButton(android.R.string.ok, null).show();
            }
        });
    }

    private String themeLabel() {
        int m = Prefs.getTheme(this);
        if (m == 1) return getString(R.string.theme_light);
        if (m == 2) return getString(R.string.theme_dark);
        return getString(R.string.theme_system);
    }

    private void pickTheme() {
        final String[] labels = new String[]{getString(R.string.theme_system), getString(R.string.theme_light), getString(R.string.theme_dark)};
        new AlertDialog.Builder(this).setTitle(R.string.theme)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setTheme(SettingsActivity.this, w);
                        AppCompatDelegate.setDefaultNightMode(w == 1 ? AppCompatDelegate.MODE_NIGHT_NO
                                : w == 2 ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                        recreate();
                    }
                }).show();
    }

    private void pickSpeed() {
        final float[] rates = new float[]{0.75f, 1f, 1.25f, 1.5f, 2f};
        final String[] labels = new String[]{"0.75x", "1x", "1.25x", "1.5x", "2x"};
        new AlertDialog.Builder(this).setTitle(R.string.speed)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setSpeed(SettingsActivity.this, rates[w]);
                        row(R.id.set_speed, getString(R.string.speed), rates[w] + "x");
                    }
                }).show();
    }

    private String boostLabel() {
        int b = Prefs.getBoost(this);
        return b <= 100 ? getString(R.string.boost_off) : ("+" + (b - 100) + "%");
    }

    private void pickBoost() {
        final int[] vals = new int[]{100, 125, 150, 200};
        final String[] labels = new String[]{
                getString(R.string.boost_off), "+25%", "+50%", "+100%"};
        int cur = 0;
        for (int i = 0; i < vals.length; i++) if (vals[i] == Prefs.getBoost(this)) cur = i;
        new AlertDialog.Builder(this).setTitle(R.string.boost)
                .setSingleChoiceItems(labels, cur, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setBoost(SettingsActivity.this, vals[w]);
                        PlayerService s = PlayerService.get();
                        if (s != null) s.refreshBoost();
                        row(R.id.set_boost, getString(R.string.boost), boostLabel());
                        d.dismiss();
                    }
                }).show();
    }

    private String postLabel() {
        switch (Prefs.getPostAction(this)) {
            case 1: return getString(R.string.post_stop);
            case 2: return getString(R.string.post_repeat);
            case 3: return getString(R.string.post_first);
            default: return getString(R.string.post_auto);
        }
    }

    private void pickPost() {
        final String[] labels = new String[]{
                getString(R.string.post_auto), getString(R.string.post_stop),
                getString(R.string.post_repeat), getString(R.string.post_first)};
        new AlertDialog.Builder(this).setTitle(R.string.post_action)
                .setSingleChoiceItems(labels, Prefs.getPostAction(this), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setPostAction(SettingsActivity.this, w);
                        row(R.id.set_post, getString(R.string.post_action), postLabel());
                        d.dismiss();
                    }
                }).show();
    }

    private void syncSilenceRows() {
        boolean on = Prefs.isSkipSilence(this);
        findViewById(R.id.set_sil_thresh).setAlpha(on ? 1f : 0.4f);
        findViewById(R.id.set_sil_min).setAlpha(on ? 1f : 0.4f);
        findViewById(R.id.set_sil_thresh).setEnabled(on);
        findViewById(R.id.set_sil_min).setEnabled(on);
    }

    private String silThresholdLabel() {
        int i = Prefs.getSilThreshold(this);
        if (i == 0) return getString(R.string.sil_low);
        if (i == 2) return getString(R.string.sil_high);
        return getString(R.string.sil_mid);
    }

    private void pickSilThreshold() {
        final String[] labels = new String[]{getString(R.string.sil_low), getString(R.string.sil_mid), getString(R.string.sil_high)};
        new AlertDialog.Builder(this).setTitle(R.string.sil_threshold)
                .setSingleChoiceItems(labels, Prefs.getSilThreshold(this), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setSilThreshold(SettingsActivity.this, w);
                        PlayerService s = PlayerService.get();
                        if (s != null) s.refreshSilence();
                        row(R.id.set_sil_thresh, getString(R.string.sil_threshold), silThresholdLabel());
                        d.dismiss();
                    }
                }).show();
    }

    private String silMinLabel() {
        long ms = Prefs.getSilMinMs(this);
        if (ms <= 1000) return getString(R.string.sil_1s);
        if (ms >= 3000) return getString(R.string.sil_3s);
        return getString(R.string.sil_2s);
    }

    private void pickSilMin() {
        final long[] vals = new long[]{1000L, 2000L, 3000L};
        final String[] labels = new String[]{getString(R.string.sil_1s), getString(R.string.sil_2s), getString(R.string.sil_3s)};
        int cur = 1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == Prefs.getSilMinMs(this)) cur = i;
        new AlertDialog.Builder(this).setTitle(R.string.sil_min)
                .setSingleChoiceItems(labels, cur, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setSilMinMs(SettingsActivity.this, vals[w]);
                        PlayerService s = PlayerService.get();
                        if (s != null) s.refreshSilence();
                        row(R.id.set_sil_min, getString(R.string.sil_min), silMinLabel());
                        d.dismiss();
                    }
                }).show();
    }

    private void row(int id, String title, String value) {
        LinearLayout r = findViewById(id);
        ((TextView) r.getChildAt(0)).setText(title);
        ((TextView) r.getChildAt(1)).setText(value);
    }

    private void toggle(int id, int titleRes, boolean checked, CompoundButton.OnCheckedChangeListener l) {
        LinearLayout r = findViewById(id);
        ((TextView) r.getChildAt(0)).setText(titleRes);
        Switch sw = (Switch) r.getChildAt(1);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(l);
    }

    @Override public boolean onSupportNavigateUp() { finish(); return true; }
}
