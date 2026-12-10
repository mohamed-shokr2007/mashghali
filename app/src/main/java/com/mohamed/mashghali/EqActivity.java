package com.mohamed.mashghali;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.videolan.libvlc.MediaPlayer;

public class EqActivity extends AppCompatActivity {

    private final float[] gains = new float[16];
    private float preamp = 0f;
    private int bands = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.equalizer);
        }
        bands = MediaPlayer.Equalizer.getBandCount();
        float[] saved = Prefs.getEqGains(this, bands);
        for (int i = 0; i < bands && i < gains.length; i++) gains[i] = saved[i];
        preamp = Prefs.getEqPreamp(this);
        buildUi();
    }

    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(getResources().getColor(R.color.bg));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        root.setPadding(pad, pad, pad, pad);
        sv.addView(root);

        TextView hint = new TextView(this);
        hint.setText(R.string.eq_hint);
        hint.setTextColor(getResources().getColor(R.color.muted));
        hint.setTextSize(12);
        root.addView(hint);

        for (int i = 0; i < bands; i++) {
            final int band = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(10), 0, 0);

            final TextView label = new TextView(this);
            label.setTextColor(getResources().getColor(R.color.text));
            label.setTextSize(12);
            label.setText(freqLabel(MediaPlayer.Equalizer.getBandFrequency(i)) + "   " + fmt(gains[i]) + " dB");
            row.addView(label);

            SeekBar sb = new SeekBar(this);
            sb.setMax(240);
            sb.setProgress((int) ((gains[i] + 12f) * 10));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                    gains[band] = progress / 10f - 12f;
                    label.setText(freqLabel(MediaPlayer.Equalizer.getBandFrequency(band)) + "   " + fmt(gains[band]) + " dB");
                    if (fromUser) apply();
                }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { save(); }
            });
            row.addView(sb);
            root.addView(row);
        }

        LinearLayout prow = new LinearLayout(this);
        prow.setOrientation(LinearLayout.VERTICAL);
        prow.setPadding(0, dp(18), 0, 0);
        final TextView plabel = new TextView(this);
        plabel.setTextColor(getResources().getColor(R.color.text));
        plabel.setTextSize(12);
        plabel.setText(getString(R.string.eq_preamp) + "   " + fmt(preamp) + " dB");
        prow.addView(plabel);
        SeekBar pb = new SeekBar(this);
        pb.setMax(240);
        pb.setProgress((int) ((preamp + 12f) * 10));
        pb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                preamp = progress / 10f - 12f;
                plabel.setText(getString(R.string.eq_preamp) + "   " + fmt(preamp) + " dB");
                if (fromUser) apply();
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { save(); }
        });
        prow.addView(pb);
        root.addView(prow);

        TextView presets = new TextView(this);
        presets.setText(R.string.eq_presets);
        presets.setTextColor(getResources().getColor(R.color.accent));
        presets.setTextSize(15);
        presets.setGravity(Gravity.CENTER);
        presets.setPadding(0, dp(22), 0, dp(10));
        presets.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickPreset(); }
        });
        root.addView(presets);

        TextView reset = new TextView(this);
        reset.setText(R.string.eq_reset);
        reset.setTextColor(getResources().getColor(R.color.muted));
        reset.setTextSize(14);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(0, dp(6), 0, dp(10));
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                for (int i = 0; i < bands; i++) gains[i] = 0f;
                preamp = 0f;
                save();
                apply();
                buildUi();
            }
        });
        root.addView(reset);

        setContentView(sv);
    }

    private void pickPreset() {
        final int count = MediaPlayer.Equalizer.getPresetCount();
        final String[] names = new String[count + 1];
        names[0] = getString(R.string.eq_off);
        for (int i = 0; i < count; i++) names[i + 1] = MediaPlayer.Equalizer.getPresetName(i);
        new AlertDialog.Builder(this).setTitle(R.string.eq_presets)
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        PlayerService s = PlayerService.get();
                        if (s != null) s.setEqPreset(w - 1);
                        if (w == 0) {
                            for (int i = 0; i < bands; i++) gains[i] = 0f;
                            preamp = 0f;
                        } else {
                            MediaPlayer.Equalizer e = MediaPlayer.Equalizer.createFromPreset(w - 1);
                            for (int i = 0; i < bands; i++) gains[i] = e.getAmp(i);
                            preamp = e.getPreAmp();
                        }
                        save();
                        buildUi();
                    }
                }).show();
    }

    private void apply() {
        PlayerService s = PlayerService.get();
        if (s != null) s.applyCustomEq(gains, preamp, bands);
    }

    private void save() {
        Prefs.setEqGains(this, gains, bands);
        Prefs.setEqPreamp(this, preamp);
    }

    private String freqLabel(float hz) {
        if (hz >= 1000) return fmt(hz / 1000f) + " kHz";
        return ((int) hz) + " Hz";
    }

    private String fmt(float v) {
        return String.format(java.util.Locale.US, "%.1f", v);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public boolean onSupportNavigateUp() { finish(); return true; }
}
