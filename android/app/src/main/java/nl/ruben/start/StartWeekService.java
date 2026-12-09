package nl.ruben.start;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import org.json.JSONArray;
import org.json.JSONObject;

public class StartWeekService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    static class Factory implements RemoteViewsFactory {
        private final Context ctx;
        private JSONArray days = new JSONArray();
        private static final int[] LINES = {R.id.c_l1, R.id.c_l2, R.id.c_l3, R.id.c_l4, R.id.c_l5, R.id.c_l6};

        Factory(Context c) { ctx = c; }

        private void load() {
            try {
                SharedPreferences sp = ctx.getSharedPreferences(StartNativePlugin.PREFS, Context.MODE_PRIVATE);
                days = new JSONArray(sp.getString("widget_week", "[]"));
            } catch (Exception e) {
                days = new JSONArray();
            }
        }

        @Override public void onCreate() { load(); }
        @Override public void onDataSetChanged() { load(); }
        @Override public void onDestroy() {}
        @Override public int getCount() { return days.length(); }

        @Override
        public RemoteViews getViewAt(int position) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_week_cell);
            try {
                JSONObject d = days.getJSONObject(position);
                SharedPreferences sp = ctx.getSharedPreferences(StartNativePlugin.PREFS, Context.MODE_PRIVATE);
                int text = StartWidget.color(sp, "w_text", "#E6D3A8");
                int acc = StartWidget.color(sp, "w_acc", "#D9B26A");
                int soft = (text & 0x00FFFFFF) | 0xC0000000;
                boolean today = d.optBoolean("today", false);
                v.setTextViewText(R.id.c_day, d.optString("l"));
                v.setTextViewText(R.id.c_date, d.optString("d"));
                v.setTextColor(R.id.c_day, text);
                v.setTextColor(R.id.c_date, today ? 0xFF111111 : soft);
                v.setInt(R.id.c_date, "setBackgroundColor", today ? acc : 0x00000000);
                v.setInt(R.id.c_bar, "setBackgroundColor", today ? acc : soft);
                JSONArray r = d.optJSONArray("r");
                int n = r == null ? 0 : r.length();
                int show = n > 4 ? 3 : n;
                for (int i = 0; i < 6; i++) {
                    if (i > 3) { v.setViewVisibility(LINES[i], android.view.View.GONE); continue; }
                    if (i < show) {
                        JSONObject o = r.getJSONObject(i);
                        String t = o.optString("t");
                        String nm = o.optString("n");
                        android.text.SpannableString sp2 = new android.text.SpannableString((t.length() > 0 ? t + " " : "") + nm);
                        if (t.length() > 0) sp2.setSpan(new android.text.style.ForegroundColorSpan(soft), 0, t.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        if (t.length() > 0) sp2.setSpan(new android.text.style.RelativeSizeSpan(0.85f), 0, t.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        v.setTextViewText(LINES[i], sp2);
                        v.setTextColor(LINES[i], text);
                        v.setViewVisibility(LINES[i], android.view.View.VISIBLE);
                    } else if (i == 3 && n > 4) {
                        v.setTextViewText(LINES[i], "+ " + (n - 3) + " meer");
                        v.setTextColor(LINES[i], soft);
                        v.setViewVisibility(LINES[i], android.view.View.VISIBLE);
                    } else {
                        v.setViewVisibility(LINES[i], android.view.View.GONE);
                    }
                }
                v.setOnClickFillInIntent(R.id.c_root, new Intent());
            } catch (Exception e) {
                // negeren
            }
            return v;
        }

        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int position) { return position; }
        @Override public boolean hasStableIds() { return false; }
    }
}
