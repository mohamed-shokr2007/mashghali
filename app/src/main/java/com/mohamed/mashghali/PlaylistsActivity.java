package com.mohamed.mashghali;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class PlaylistsActivity extends AppCompatActivity {

    private ListView lv;
    private final List<String> names = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_playlists);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.playlists);
        }
        lv = findViewById(R.id.pl_list);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names);
        lv.setAdapter(adapter);
        findViewById(R.id.pl_new).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { createDialog(); }
        });
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                open(names.get(position));
            }
        });
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> parent, View view, final int position, long id) {
                final String name = names.get(position);
                new AlertDialog.Builder(PlaylistsActivity.this)
                        .setTitle(name)
                        .setItems(new String[]{getString(R.string.pl_delete)}, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                Prefs.deletePlaylist(PlaylistsActivity.this, name);
                                reload();
                            }
                        }).show();
                return true;
            }
        });
    }

    @Override protected void onResume() { super.onResume(); reload(); }

    private void reload() {
        names.clear();
        names.addAll(Prefs.playlists(this));
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void createDialog() {
        final EditText et = new EditText(this);
        et.setHint(R.string.pl_name_hint);
        new AlertDialog.Builder(this).setTitle(R.string.pl_new)
                .setView(et)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String n = et.getText().toString().trim();
                        if (n.length() == 0) return;
                        Prefs.createPlaylist(PlaylistsActivity.this, n);
                        reload();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void open(String name) {
        if (!MediaRepo.loaded) MediaRepo.scan(this);
        HashMap<Long, Track> map = new HashMap<>();
        for (Track t : MediaRepo.songs) map.put(t.id, t);
        ArrayList<Track> list = new ArrayList<>();
        for (Long id : Prefs.playlistTracks(this, name)) {
            Track t = map.get(id);
            if (t != null) list.add(t);
        }
        if (list.isEmpty()) {
            android.widget.Toast.makeText(this, R.string.pl_empty, android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        Holder.title = name;
        Holder.tracks = list;
        startActivity(new android.content.Intent(this, TrackListActivity.class));
    }

    @Override public boolean onSupportNavigateUp() { finish(); return true; }
}
