package com.mohamed.mashghali;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

public class SearchActivity extends AppCompatActivity {

    private final ArrayList<Track> results = new ArrayList<>();
    private TrackAdapter adapter;
    private TextView empty;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);
        Toolbar tb = findViewById(R.id.toolbar);
        setSupportActionBar(tb);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("");
        }
        EditText et = findViewById(R.id.query);
        empty = findViewById(R.id.empty);
        RecyclerView rv = findViewById(R.id.rv);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TrackAdapter(results, new TrackAdapter.Listener() {
            @Override
            public void onClick(int pos) {
                Util.openTrack(SearchActivity.this, results, pos);
            }

            @Override
            public void onLongClick(int pos) {
                Util.showTrackMenu(SearchActivity.this, results, pos);
            }
        });
        rv.setAdapter(adapter);
        et.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                search(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });
        et.requestFocus();
    }

    private void search(String q) {
        results.clear();
        String s = q == null ? "" : q.trim().toLowerCase();
        if (s.length() > 0) {
            for (Track t : MediaRepo.songs) {
                if (match(t, s)) results.add(t);
            }
            for (Track t : MediaRepo.videos) {
                if (match(t, s)) results.add(t);
            }
        }
        adapter.notifyDataSetChanged();
        empty.setVisibility(results.isEmpty() ? View.VISIBLE : View.GONE);
        empty.setText(R.string.no_results);
    }

    private boolean match(Track t, String s) {
        return (t.title != null && t.title.toLowerCase().contains(s))
                || (t.artist != null && t.artist.toLowerCase().contains(s))
                || (t.album != null && t.album.toLowerCase().contains(s));
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
