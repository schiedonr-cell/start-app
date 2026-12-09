package nl.ruben.start;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;

public class StartWeekWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(context));
        if (ids.length > 0) mgr.notifyAppWidgetViewDataChanged(ids, R.id.ww_grid);
    }

    static void updateAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, StartWeekWidget.class));
        for (int id : ids) mgr.updateAppWidget(id, build(context));
        if (ids.length > 0) mgr.notifyAppWidgetViewDataChanged(ids, R.id.ww_grid);
    }

    static RemoteViews build(Context c) {
        SharedPreferences sp = c.getSharedPreferences(StartNativePlugin.PREFS, Context.MODE_PRIVATE);
        int bg = StartWidget.color(sp, "w_bg", "#0B0B0B") | 0xFF000000;
        int alpha = Math.max(0, Math.min(100, sp.getInt("w_alpha", 55)));
        int text = StartWidget.color(sp, "w_text", "#E6D3A8");
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_week);
        v.setInt(R.id.ww_bg, "setColorFilter", bg);
        v.setInt(R.id.ww_bg, "setImageAlpha", Math.round(alpha * 2.55f));
        v.setTextColor(R.id.ww_empty, text);
        Intent svc = new Intent(c, StartWeekService.class);
        v.setRemoteAdapter(R.id.ww_grid, svc);
        v.setEmptyView(R.id.ww_grid, R.id.ww_empty);
        Intent tpl = new Intent(Intent.ACTION_VIEW, Uri.parse("start://week"));
        tpl.setClass(c, MainActivity.class);
        tpl.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        v.setPendingIntentTemplate(R.id.ww_grid, PendingIntent.getActivity(c, 21, tpl, flags));
        v.setOnClickPendingIntent(R.id.ww_empty, StartWidget.link(c, "week", 22));
        return v;
    }
}
