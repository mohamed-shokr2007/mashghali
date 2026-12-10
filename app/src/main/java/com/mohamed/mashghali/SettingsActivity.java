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
            getSupportActionBar().setTitle(R.string.settings);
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

        row(R.id.set_about, getString(R.string.about), getString(R.string.app_name) + " 1.5");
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
