package com.mohamed.mashghali;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.List;

public class Util {

    public static void showTrackMenu(final Context c, final List<Track> list, final int pos) {
        if (list == null || pos < 0 || pos >= list.size()) return;
        final Track t = list.get(pos);
        final PlayerService s = PlayerService.get();
        String[] items = new String[]{
                c.getString(R.string.menu_play_next),
                c.getString(R.string.menu_add_queue),
                Prefs.isFav(c, t.id) ? c.getString(R.string.menu_unfav) : c.getString(R.string.menu_fav),
                c.getString(R.string.menu_details)
        };
        new AlertDialog.Builder(c)
                .setTitle(t.title)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            if (s != null) s.addNext(t);
                            Toast.makeText(c, R.string.done, Toast.LENGTH_SHORT).show();
                        } else if (which == 1) {
                            if (s != null) s.enqueue(t);
                            Toast.makeText(c, R.string.done, Toast.LENGTH_SHORT).show();
                        } else if (which == 2) {
                            Prefs.toggleFav(c, t.id);
                        } else {
                            String info = c.getString(R.string.menu_details) + "\n\n"
                                    + t.title + "\n" + t.artist + "\n" + t.album + "\n"
                                    + t.path + "\n" + t.mime + "\n" + Fmt.time(t.duration);
                            new AlertDialog.Builder(c).setMessage(info)
                                    .setPositiveButton(android.R.string.ok, null).show();
                        }
                    }
                })
                .show();
    }

    public static void openTrack(Context c, List<Track> list, int pos) {
        if (list == null || pos < 0 || pos >= list.size()) return;
        Track t = list.get(pos);
        PlayerService s = PlayerService.get();
        if (s == null) {
            PlayerService.ensureStarted(c);
            Toast.makeText(c, R.string.please_retry, Toast.LENGTH_SHORT).show();
            return;
        }
        Holder.tracks = new java.util.ArrayList<>(list);
        Holder.index = pos;
        s.playQueue(list, pos);
        if (t.video) {
            c.startActivity(new Intent(c, VideoPlayerActivity.class));
        } else {
            c.startActivity(new Intent(c, NowPlayingActivity.class));
        }
    }
}
