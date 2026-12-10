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

public class TrackAdapter extends RecyclerView.Adapter<TrackAdapter.VH> {

    public interface Listener {
        void onClick(int pos);
        void onLongClick(int pos);
    }

    private final List<Track> items;
    private final Listener listener;

    public TrackAdapter(List<Track> items, Listener listener) {
        this.items = items == null ? new ArrayList<Track>() : items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_track, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, final int position) {
        final Track t = items.get(position);
        h.title.setText(TextUtils.isEmpty(t.title) ? "?" : t.title);
        h.sub.setText(t.sub());
        h.dur.setText(Fmt.time(t.duration));
        h.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onClick(position);
            }
        });
        h.itemView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (listener != null) listener.onLongClick(position);
                return true;
            }
        });
        if (t.video) {
            Glide.with(h.art).load(Uri.parse(t.uriString)).centerCrop()
                    .placeholder(R.drawable.ic_movie).into(h.art);
        } else if (t.albumId > 0) {
            Uri art = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), t.albumId);
            Glide.with(h.art).load(art).centerCrop().placeholder(R.drawable.ic_note).into(h.art);
        } else {
            h.art.setImageResource(R.drawable.ic_note);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView art;
        TextView title, sub, dur;

        VH(View v) {
            super(v);
            art = v.findViewById(R.id.art);
            title = v.findViewById(R.id.title);
            sub = v.findViewById(R.id.sub);
            dur = v.findViewById(R.id.dur);
        }
    }
}
