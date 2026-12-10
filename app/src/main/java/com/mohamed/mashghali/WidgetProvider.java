package com.mohamed.mashghali;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;

public class WidgetProvider extends AppWidgetProvider {

    public static final String ACTION_REFRESH = "com.mohamed.mashghali.WIDGET_REFRESH";

    @Override public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(c));
    }

    @Override public void onReceive(Context c, Intent intent) {
        super.onReceive(c, intent);
        String a = intent == null ? null : intent.getAction();
        if (a == null) return;
        if (ACTION_REFRESH.equals(a)) {
            refresh(c);
            return;
        }
        if (a.startsWith("com.mohamed.mashghali.WIDGET_")) {
            PlayerService.ensureStarted(c);
            Intent svc = new Intent(c, PlayerService.class);
            svc.setAction(a.replace("WIDGET_", ""));
            c.startService(svc);
            refresh(c);
        }
    }

    public static void refresh(Context c) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(c);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(c, WidgetProvider.class));
            if (ids == null || ids.length == 0) return;
            for (int id : ids) mgr.updateAppWidget(id, build(c));
        } catch (Throwable ignored) { }
    }

    private static RemoteViews build(Context c) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_player);
        PlayerService s = PlayerService.get();
        Track t = s == null ? null : s.current();
        if (t == null) {
            rv.setTextViewText(R.id.w_title, c.getString(R.string.app_name));
            rv.setTextViewText(R.id.w_sub, c.getString(R.string.widget_idle));
        } else {
            rv.setTextViewText(R.id.w_title, t.title);
            String sub = t.sub();
            rv.setTextViewText(R.id.w_sub, sub == null || sub.isEmpty() ? c.getString(R.string.app_name) : sub);
            if (t.albumId > 0) {
                rv.setImageViewUri(R.id.w_art, Uri.parse("content://media/external/audio/albumart/" + t.albumId));
            }
        }
        boolean playing = s != null && s.isPlaying();
        rv.setImageViewResource(R.id.w_play, playing ? R.drawable.ic_pause : R.drawable.ic_play);

        rv.setOnClickPendingIntent(R.id.w_play, pi(c, "WIDGET_TOGGLE"));
        rv.setOnClickPendingIntent(R.id.w_next, pi(c, "WIDGET_NEXT"));
        rv.setOnClickPendingIntent(R.id.w_prev, pi(c, "WIDGET_PREV"));
        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        rv.setOnClickPendingIntent(R.id.w_art, PendingIntent.getActivity(c, 10, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return rv;
    }

    private static PendingIntent pi(Context c, String action) {
        Intent i = new Intent(c, WidgetProvider.class);
        i.setAction("com.mohamed.mashghali." + action);
        return PendingIntent.getBroadcast(c, action.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
