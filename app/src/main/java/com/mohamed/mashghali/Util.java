package com.mohamed.mashghali;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.File;

import androidx.appcompat.app.AlertDialog;

import java.util.List;

public class Util {

    public static final String LIB_CHANGED = "com.mohamed.mashghali.LIB_CHANGED";

    public static void showTrackMenu(final Context c, final List<Track> list, final int pos) {
        if (list == null || pos < 0 || pos >= list.size()) return;
        final Track t = list.get(pos);
        final PlayerService s = PlayerService.get();
        String[] items = new String[]{
                c.getString(R.string.menu_play_next),
                c.getString(R.string.menu_add_queue),
                Prefs.isFav(c, t.id) ? c.getString(R.string.menu_unfav) : c.getString(R.string.menu_fav),
                c.getString(R.string.menu_edit_meta),
                c.getString(R.string.add_to_playlist),
                c.getString(R.string.menu_rename),
                c.getString(R.string.menu_delete),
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
                        } else if (which == 3) {
                            editMeta(c, t);
                        } else if (which == 4) {
                            java.util.List<String> pls = Prefs.playlists(c);
                            if (pls.isEmpty()) {
                                Toast.makeText(c, R.string.add_to_playlist_none, Toast.LENGTH_LONG).show();
                                return;
                            }
                            final String[] arr = pls.toArray(new String[0]);
                            new AlertDialog.Builder(c).setTitle(R.string.add_to_playlist)
                                    .setItems(arr, new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int w) {
                                            Prefs.addToPlaylist(c, arr[w], t.id);
                                            Toast.makeText(c, R.string.done, Toast.LENGTH_SHORT).show();
                                        }
                                    }).show();
                        } else if (which == 5) {
                            renameFile(c, t);
                        } else if (which == 6) {
                            deleteFile(c, t);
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

    private static EditText field(Context c, String hint, String value) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        return e;
    }

    public static void editMeta(final Context c, final Track t) {
        int pad = (int) (16 * c.getResources().getDisplayMetrics().density);
        LinearLayout ll = new LinearLayout(c);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(pad, pad, pad, 0);
        final EditText et = field(c, c.getString(R.string.meta_title), t.title);
        final EditText ea = field(c, c.getString(R.string.meta_artist), t.artist);
        final EditText eb = field(c, c.getString(R.string.meta_album), t.album);
        ll.addView(et, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ll.addView(ea, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ll.addView(eb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(c)
                .setTitle(R.string.menu_edit_meta)
                .setView(ll)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Prefs.setMeta(c, t, "title", et.getText().toString());
                        Prefs.setMeta(c, t, "artist", ea.getText().toString());
                        Prefs.setMeta(c, t, "album", eb.getText().toString());
                        afterChange(c);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    public static boolean allFiles(Context c) {
        if (Build.VERSION.SDK_INT < 30) return true;
        return Environment.isExternalStorageManager();
    }

    private static boolean ensureAllFiles(final Context c) {
        if (allFiles(c)) return true;
        new AlertDialog.Builder(c)
                .setMessage(R.string.need_all_files)
                .setPositiveButton(R.string.open_settings, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try {
                            Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:" + c.getPackageName()));
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            c.startActivity(i);
                        } catch (Exception e) {
                            try {
                                Intent i = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                c.startActivity(i);
                            } catch (Exception e2) {
                                Toast.makeText(c, R.string.need_all_files, Toast.LENGTH_LONG).show();
                            }
                        }
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
        return false;
    }

    public static void afterChange(final Context c) {
        new Thread(new Runnable() {
            @Override public void run() {
                MediaRepo.scan(c);
                c.sendBroadcast(new Intent(LIB_CHANGED));
            }
        }).start();
    }

    public static void renameFile(final Context c, final Track t) {
        if (!ensureAllFiles(c)) return;
        final File f = new File(t.path);
        if (!f.exists()) {
            Toast.makeText(c, R.string.rename_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        String base = f.getName();
        int d = base.lastIndexOf('.');
        final String ext = d > 0 ? base.substring(d) : "";
        final EditText et = field(c, c.getString(R.string.new_name_hint), d > 0 ? base.substring(0, d) : base);
        new AlertDialog.Builder(c)
                .setTitle(R.string.menu_rename)
                .setView(et)
                .setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dlg, int w) {
                        String nn = et.getText().toString().trim();
                        if (nn.length() == 0) return;
                        if (nn.indexOf('/') >= 0 || nn.indexOf('\\') >= 0) {
                            Toast.makeText(c, R.string.rename_failed, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        File nf = new File(f.getParentFile(), nn + ext);
                        if (nf.exists()) {
                            Toast.makeText(c, R.string.name_exists, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (f.renameTo(nf)) {
                            MediaScannerConnection.scanFile(c, new String[]{nf.getAbsolutePath()}, null, null);
                            MediaScannerConnection.scanFile(c, new String[]{f.getAbsolutePath()}, null, null);
                            Toast.makeText(c, R.string.renamed, Toast.LENGTH_SHORT).show();
                            afterChange(c);
                        } else {
                            Toast.makeText(c, R.string.rename_failed, Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    public static void deleteFile(final Context c, final Track t) {
        if (!ensureAllFiles(c)) return;
        new AlertDialog.Builder(c)
                .setMessage(c.getString(R.string.delete_confirm) + "\n" + t.title)
                .setPositiveButton(R.string.menu_delete, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        final File f = new File(t.path);
                        boolean ok = f.exists() ? f.delete() : false;
                        if (ok) {
                            MediaScannerConnection.scanFile(c, new String[]{f.getAbsolutePath()}, null, null);
                            Toast.makeText(c, R.string.deleted, Toast.LENGTH_SHORT).show();
                            afterChange(c);
                        } else {
                            Toast.makeText(c, R.string.delete_failed, Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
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
