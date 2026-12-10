package com.mohamed.mashghali;

import android.content.ContentUris;
import android.net.Uri;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

public class TileAdapter extends RecyclerView.Adapter<TileAdapter.VH> {

    public static class Tile {
        public String title = "";
        public String sub = "";
        public long albumId;
        public int icon;
        public ArrayList<Track> tracks = new ArrayList<>();
    }

    public interface Listener {
        void onClick(int pos);
    }

    private final List<Tile> items;
    private final Listener listener;

    public TileAdapter(List<Tile> items, Listener listener) {
        this.items = items == null ? new ArrayList<Tile>() : items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_tile, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, final int position) {
        final Tile t = items.get(position);
        h.title.setText(TextUtils.isEmpty(t.title) ? "?" : t.title);
        h.sub.setText(t.sub);
        if (t.albumId > 0) {
            Uri art = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), t.albumId);
            Glide.with(h.art).load(art).centerCrop().placeholder(R.drawable.ic_note).into(h.art);
        } else if (t.icon != 0) {
            h.art.setImageResource(t.icon);
        } else {
            h.art.setImageResource(R.drawable.ic_folder);
        }
        h.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onClick(position);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView art;
        TextView title, sub;

        VH(View v) {
            super(v);
            art = v.findViewById(R.id.art);
            title = v.findViewById(R.id.title);
            sub = v.findViewById(R.id.sub);
        }
    }
}
