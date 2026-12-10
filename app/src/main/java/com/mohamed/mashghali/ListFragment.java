package com.mohamed.mashghali;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class ListFragment extends Fragment {

    public static final int MODE_SONGS = 0;
    public static final int MODE_VIDEOS = 1;
    public static final int MODE_ALBUMS = 2;
    public static final int MODE_ARTISTS = 3;
    public static final int MODE_FOLDERS = 4;

    private static final String ARG = "mode";
    private int mode = MODE_SONGS;
    private RecyclerView rv;
    private TextView empty;

    public static ListFragment newInstance(int mode) {
        ListFragment f = new ListFragment();
        Bundle b = new Bundle();
        b.putInt(ARG, mode);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);
        if (getArguments() != null) mode = getArguments().getInt(ARG, MODE_SONGS);
        rv = v.findViewById(R.id.rv);
        empty = v.findViewById(R.id.empty);
        bind();
    }

    private void bind() {
        if (mode == MODE_SONGS || mode == MODE_VIDEOS) {
            ArrayList<Track> data = mode == MODE_SONGS ? MediaRepo.songs : MediaRepo.videos;
            rv.setLayoutManager(new LinearLayoutManager(getContext()));
            rv.setAdapter(new TrackAdapter(data, new TrackAdapter.Listener() {
                @Override
                public void onClick(int pos) {
                    openFrom(pos);
                }

                @Override
                public void onLongClick(int pos) {
                    Util.showTrackMenu(requireContext(), current(), pos);
                }
            }));
            empty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
            empty.setText(mode == MODE_SONGS ? R.string.no_songs : R.string.no_videos);
        } else {
            final ArrayList<TileAdapter.Tile> tiles = buildTiles();
            rv.setLayoutManager(new GridLayoutManager(getContext(), 2));
            rv.setAdapter(new TileAdapter(tiles, new TileAdapter.Listener() {
                @Override
                public void onClick(int pos) {
                    TileAdapter.Tile t = tiles.get(pos);
                    Holder.title = t.title;
                    Holder.tracks = t.tracks;
                    Holder.index = 0;
                    startActivity(new android.content.Intent(getContext(), TrackListActivity.class));
                }
            }));
            empty.setVisibility(tiles.isEmpty() ? View.VISIBLE : View.GONE);
            empty.setText(R.string.no_items);
        }
    }

    private ArrayList<Track> current() {
        return mode == MODE_SONGS ? MediaRepo.songs : MediaRepo.videos;
    }

    private void openFrom(int pos) {
        Util.openTrack(requireContext(), current(), pos);
    }

    private ArrayList<TileAdapter.Tile> buildTiles() {
        ArrayList<TileAdapter.Tile> out = new ArrayList<>();
        if (mode == MODE_ALBUMS) {
            for (Map.Entry<String, ArrayList<Track>> e : MediaRepo.groupByAlbum().entrySet()) {
                ArrayList<Track> list = e.getValue();
                if (list.isEmpty()) continue;
                TileAdapter.Tile t = new TileAdapter.Tile();
                t.title = list.get(0).album;
                if (t.title == null || t.title.length() == 0) t.title = getString(R.string.unknown_album);
                t.sub = list.get(0).artist + " · " + list.size();
                t.albumId = list.get(0).albumId;
                t.tracks = list;
                out.add(t);
            }
        } else if (mode == MODE_ARTISTS) {
            for (Map.Entry<String, ArrayList<Track>> e : MediaRepo.groupByArtist().entrySet()) {
                ArrayList<Track> list = e.getValue();
                if (list.isEmpty()) continue;
                TileAdapter.Tile t = new TileAdapter.Tile();
                t.title = e.getKey();
                t.sub = list.size() + "";
                t.icon = R.drawable.ic_person;
                t.tracks = list;
                out.add(t);
            }
        } else if (mode == MODE_FOLDERS) {
            LinkedHashMap<String, ArrayList<Track>> map = MediaRepo.groupByFolder(false);
            for (Map.Entry<String, ArrayList<Track>> e : MediaRepo.groupByFolder(true).entrySet()) {
                map.put(e.getKey(), e.getValue());
            }
            for (Map.Entry<String, ArrayList<Track>> e : map.entrySet()) {
                ArrayList<Track> list = e.getValue();
                if (list.isEmpty()) continue;
                TileAdapter.Tile t = new TileAdapter.Tile();
                t.title = e.getKey();
                t.sub = list.size() + "";
                t.icon = R.drawable.ic_folder;
                t.tracks = list;
                out.add(t);
            }
        }
        return out;
    }
}
