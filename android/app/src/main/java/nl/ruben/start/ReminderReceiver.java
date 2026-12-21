package nl.ruben.start;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.json.JSONArray;
import org.json.JSONObject;

public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL = "start_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        if ("timer".equals(intent.getStringExtra("type"))) {
            try {
                Intent si = new Intent(context, TimerAlarmService.class);
                si.putExtra("title", intent.getStringExtra("title"));
                si.putExtra("text", intent.getStringExtra("text"));
                androidx.core.content.ContextCompat.startForegroundService(context, si);
            } catch (Exception e) {
                showTimer(context, intent.getStringExtra("title"), intent.getStringExtra("text"));
            }
            return;
        }
        if ("follow".equals(intent.getStringExtra("type"))) {
            int fn = intent.getIntExtra("fn", 1);
            long since = intent.getLongExtra("since", 0);
            SharedPreferences sp = context.getSharedPreferences(StartNativePlugin.PREFS, Context.MODE_PRIVATE);
            if (sp.getLong("last_act", 0) > since) return;
            java.util.Calendar c = java.util.Calendar.getInstance();
            int mins = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
            if (mins < 540 || mins > 1290) return;
            try {
                Intent si = new Intent(context, TimerAlarmService.class);
                si.putExtra("title", "Coach");
                si.putExtra("text", fn == 1 ? "Je hebt het alarm weggedrukt. Wat is één klein ding dat je nu kunt doen?" : "Even terugkomen: kies één ding van 2 minuten. Ik help je kiezen.");
                si.putExtra("mode", "coach");
                si.putExtra("fn", fn);
                si.putExtra("nid", 9400 + fn);
                androidx.core.content.ContextCompat.startForegroundService(context, si);
            } catch (Exception e) {
                showNotification(context, 9400 + fn, "Coach", "Je hebt het alarm weggedrukt. Wat is één klein ding dat je nu kunt doen?", "coach");
            }
            return;
        }
        if ("coachalarm".equals(intent.getStringExtra("type"))) {
            try {
                Intent si = new Intent(context, TimerAlarmService.class);
                si.putExtra("title", intent.getStringExtra("title"));
                si.putExtra("text", intent.getStringExtra("text"));
                si.putExtra("mode", "coach");
                si.putExtra("nid", 9100 + (intent.getIntExtra("id", 1) & 0xff));
                androidx.core.content.ContextCompat.startForegroundService(context, si);
            } catch (Exception e) {
                showNotification(context, intent.getIntExtra("id", 1), intent.getStringExtra("title"), intent.getStringExtra("text"), "coach");
            }
            return;
        }
        if ("later".equals(intent.getStringExtra("type"))) {
            showNotification(context, LATER_ID, "Even rusten?", intent.getStringExtra("text"));
            return;
        }
        String title = intent.getStringExtra("title");
        String text = intent.getStringExtra("text");
        int id = intent.getIntExtra("id", 1);
        if ("nudge".equals(intent.getStringExtra("type"))) {
            title = "Start";
            text = composeNudge(context, intent);
        }
        showNotification(context, id, title == null ? "Start" : title, text == null ? "" : text, intent.getStringExtra("target"));
    }

    static final String TCHANNEL = "start_timer3";
    static final int TIMER_ID = 9001;
    static final int LATER_ID = 9002;

    static void followUp(Context context, int fn) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Intent in = new Intent(context, ReminderReceiver.class);
        in.putExtra("type", "follow");
        in.putExtra("fn", fn);
        in.putExtra("since", System.currentTimeMillis());
        PendingIntent pi = PendingIntent.getBroadcast(context, 9200, in, flags);
        long at = System.currentTimeMillis() + 15 * 60000L;
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.set(AlarmManager.RTC_WAKEUP, at, pi);
        } catch (SecurityException e) {
            am.set(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    static void remindLater(Context context, long at, String text) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Intent in = new Intent(context, ReminderReceiver.class);
        in.putExtra("type", "later");
        in.putExtra("text", text);
        PendingIntent pi = PendingIntent.getBroadcast(context, LATER_ID, in, flags);
        if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else am.set(AlarmManager.RTC_WAKEUP, at, pi);
    }

    static void cancelLater(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getBroadcast(context, LATER_ID, new Intent(context, ReminderReceiver.class), flags);
        am.cancel(pi);
        NotificationManagerCompat.from(context).cancel(LATER_ID);
    }

    static PendingIntent openIntent(Context context, String target, int code) {
        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse("start://" + target));
        open.setClass(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getActivity(context, code, open, flags);
    }

    /** Melding met geluid als de focus-timer afloopt. */
    static void showTimer(Context context, String title, String text) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        Uri snd = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM);
        if (snd == null) snd = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(TCHANNEL, "Focus-timer", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Melding als je focus-tijd om is");
            android.media.AudioAttributes aa = new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            ch.setSound(snd, aa);
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 600, 300, 600, 300, 600});
            nm.createNotificationChannel(ch);
        }
        String tx = text == null ? "" : text;
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, TCHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title == null ? "Start" : title)
            .setContentText(tx)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(tx))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(snd)
            .setVibrate(new long[]{0, 600, 300, 600, 300, 600})
            .setAutoCancel(true)
            .addAction(0, "Focus", openIntent(context, "focus", TIMER_ID + 1))
            .addAction(0, "Even rusten", openIntent(context, "rust", TIMER_ID + 2));
        try {
            NotificationManagerCompat.from(context).notify(TIMER_ID, b.build());
        } catch (SecurityException e) {
            // geen toestemming voor meldingen
        }
    }

    static final String RCHANNEL = "start_timer_run";

    /** Loopt-melding met aftellende tijd, zichtbaar op het vergrendelscherm terwijl de timer loopt. */
    static void showRunning(Context context, long at, String name) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(RCHANNEL, "Timer loopt", NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("Laat zien hoe lang je timer nog loopt");
                ch.setSound(null, null);
                ch.enableVibration(false);
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                nm.createNotificationChannel(ch);
            }
            String nm2 = (name == null || name.trim().isEmpty()) ? "Timer" : name;
            NotificationCompat.Builder b = new NotificationCompat.Builder(context, RCHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(nm2)
                .setContentText("Timer loopt")
                .setWhen(at)
                .setShowWhen(false)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openIntent(context, "focus", TIMER_ID + 3));
            if (Build.VERSION.SDK_INT >= 24) {
                android.widget.RemoteViews rv = new android.widget.RemoteViews(context.getPackageName(), R.layout.notif_timer);
                rv.setTextViewText(R.id.nt_title, nm2);
                long base = android.os.SystemClock.elapsedRealtime() + (at - System.currentTimeMillis());
                rv.setChronometerCountDown(R.id.nt_chr, true);
                rv.setChronometer(R.id.nt_chr, base, "Nog %s", true);
                b.setCustomContentView(rv);
                b.setCustomBigContentView(rv);
                b.setStyle(new NotificationCompat.DecoratedCustomViewStyle());
            } else {
                b.setUsesChronometer(true);
                b.setChronometerCountDown(true);
                b.setShowWhen(true);
            }
            NotificationManagerCompat.from(context).notify(TIMER_ID, b.build());
        } catch (Exception e) {
            // zonder melding blijft de wekker gewoon werken
        }
    }

    static void startTimer(Context context, long at, String title, String text) {
        startTimer(context, at, title, text, null);
    }

    static void startTimer(Context context, long at, String title, String text, String name) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Intent in = new Intent(context, ReminderReceiver.class);
        in.putExtra("type", "timer");
        in.putExtra("title", title);
        in.putExtra("text", text);
        PendingIntent pi = PendingIntent.getBroadcast(context, TIMER_ID, in, flags);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.set(AlarmManager.RTC_WAKEUP, at, pi);
        }
        showRunning(context, at, name);
    }

    static void cancelTimer(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Intent in = new Intent(context, ReminderReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(context, TIMER_ID, in, flags);
        am.cancel(pi);
        context.stopService(new Intent(context, TimerAlarmService.class));
        NotificationManagerCompat.from(context).cancel(TIMER_ID);
    }

    static void showNotification(Context context, int id, String title, String text) {
        showNotification(context, id, title, text, null);
    }

    static void showNotification(Context context, int id, String title, String text, String target) {
        boolean coach = "coach".equals(target);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Herinneringen", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Herinneringen voor je geplande blokken");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(coach ? "start://coach" : "geld".equals(target) ? "start://geld" : "start://dag"));
        open.setClass(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getActivity(context, id, open, flags);
        Intent now = new Intent(Intent.ACTION_VIEW, Uri.parse("start://focus"));
        now.setClass(context, MainActivity.class);
        now.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pn = PendingIntent.getActivity(context, id + 7000, now, flags);
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi);
        if (coach) {
            b.addAction(0, "Praat met coach", pi);
        } else {
            b.addAction(0, "Focus", pn);
            b.addAction(0, "Open Start", pi);
        }
        try {
            NotificationManagerCompat.from(context).notify(id, b.build());
        } catch (SecurityException e) {
            // geen toestemming voor meldingen
        }
    }

    static String composeNudge(Context context, Intent intent) {
        int slot = intent.getIntExtra("slot", 0);
        boolean heavy = intent.getIntExtra("heavy", 0) == 1;
        int total = intent.getIntExtra("total", 0);
        String k = intent.getStringExtra("k");
        java.util.List<String[]> open = new java.util.ArrayList<>();
        try {
            SharedPreferences sp = context.getSharedPreferences(StartNativePlugin.PREFS, Context.MODE_PRIVATE);
            JSONArray done = new JSONArray(sp.getString("widget_done", "[]"));
            JSONArray cands = new JSONArray(intent.getStringExtra("cands"));
            for (int i = 0; i < cands.length(); i++) {
                JSONObject c = cands.getJSONObject(i);
                boolean isDone = false;
                for (int j = 0; j < done.length(); j++) {
                    JSONObject d = done.getJSONObject(j);
                    if (c.optString("id").equals(d.optString("id")) && (k == null || k.equals(d.optString("k")))) isDone = true;
                }
                if (!isDone) open.add(new String[]{c.optString("n"), String.valueOf(c.optInt("m", -1))});
            }
        } catch (Exception e) {
            // negeren
        }
        java.util.Random rnd = new java.util.Random();
        if (total == 0) {
            String[] g = {
                "H\u00E9 Ruben, een vriendelijk hoi. Zin in \u00E9\u00E9n klein dingetje? Tik op Wat nu? voor een idee \u2728",
                "Hoi Ruben! Er staat niets dringends open. Als je zin hebt, is Wat nu? een zacht begin \uD83C\uDF31"
            };
            return g[rnd.nextInt(g.length)];
        }
        if (open.isEmpty()) {
            String[] g = {
                "H\u00E9 Ruben, alles wat je voor vandaag gepland had is gedaan. Wat knap, geniet van je rust \uD83C\uDF1F",
                "Ruben, je lijstje voor vandaag is leeg. Lekker bezig geweest! Neem gerust rust \uD83D\uDC9B",
                "Alles afgevinkt voor vandaag. Goed gedaan, Ruben \uD83C\uDF1F"
            };
            return g[rnd.nextInt(g.length)];
        }
        String n1 = open.get(0)[0];
        int m1 = Integer.parseInt(open.get(0)[1]);
        String names = n1;
        if (!heavy && open.size() > 1) names = n1 + " en " + open.get(1)[0];
        String hint = m1 >= 0 ? String.format(java.util.Locale.US, "%02d:%02d", m1 / 60, m1 % 60) : null;
        String[] t;
        if (heavy) {
            t = new String[]{
                "Rustig aan vandaag, Ruben. Als je wilt, alleen " + n1 + ". Of gewoon lekker niks, ook goed \uD83D\uDC9B",
                "Het is een zware dag, dus het mag klein blijven. Misschien alleen " + n1 + "? Anders is rust ook prima \uD83C\uDF31"
            };
        } else if (slot >= 2) {
            t = new String[]{
                "Na het avondeten is er misschien nog ruimte voor \u00E9\u00E9n ding: " + names + ". Alleen als het je past \uD83C\uDF19",
                "H\u00E9 Ruben, een vriendelijk duwtje: " + names + " staat nog open. Een kwartiertje is al mooi \uD83C\uDF19",
                "Rustig avondmoment? " + n1 + " wacht nog op je. Begin gerust met \u00E9\u00E9n minuut \u2728"
            };
        } else if (hint != null) {
            t = new String[]{
                "H\u00E9 Ruben, " + n1 + " staat om " + hint + " gepland. Misschien een mooi moment om te beginnen? \uD83D\uDCAA",
                "Een zacht duwtje: " + n1 + " (gepland om " + hint + "). \u00C9\u00E9n kleine stap is genoeg om te starten \uD83C\uDF31",
                "Hoi Ruben! Om " + hint + " staat " + n1 + " op de planning. Pak het lekker rustig op \u2600\uFE0F"
            };
        } else {
            t = new String[]{
                "H\u00E9 Ruben, " + names + " staat nog op je lijstje. Misschien een mooi moment om er even een kwartiertje in te steken? \uD83D\uDCAA",
                "Een zacht duwtje: " + names + " wacht nog op je. \u00C9\u00E9n kleine stap is genoeg om te beginnen \uD83C\uDF31",
                "Hoi Ruben! " + names + " staat nog open. Jij bepaalt het tempo \u2600\uFE0F"
            };
        }
        return t[rnd.nextInt(t.length)];
    }

    /** Plant alle herinneringen opnieuw en bewaart de lijst voor na een herstart. */
    static void schedule(Context context, JSONArray items) {
        SharedPreferences sp = context.getSharedPreferences(StartNativePlugin.PREFS, Context.MODE_PRIVATE);
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        try {
            // Oude annuleren
            String prev = sp.getString("rem_items", "[]");
            JSONArray old = new JSONArray(prev);
            for (int i = 0; i < old.length(); i++) {
                int id = old.getJSONObject(i).getInt("id");
                Intent in = new Intent(context, ReminderReceiver.class);
                PendingIntent pi = PendingIntent.getBroadcast(context, id, in, flags);
                am.cancel(pi);
            }
            // Nieuwe plannen
            long now = System.currentTimeMillis();
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.getJSONObject(i);
                long at = o.getLong("at");
                if (at <= now) continue;
                int id = o.getInt("id");
                Intent in = new Intent(context, ReminderReceiver.class);
                in.putExtra("id", id);
                in.putExtra("title", o.optString("title"));
                in.putExtra("text", o.optString("text"));
                if ("timer".equals(o.optString("type"))) in.putExtra("type", "timer");
                if ("coachalarm".equals(o.optString("type"))) in.putExtra("type", "coachalarm");
                if (o.has("target")) in.putExtra("target", o.optString("target"));
                if ("nudge".equals(o.optString("type"))) {
                    in.putExtra("type", "nudge");
                    in.putExtra("slot", o.optInt("slot", 0));
                    in.putExtra("heavy", o.optInt("heavy", 0));
                    in.putExtra("total", o.optInt("total", 0));
                    in.putExtra("k", o.optString("k", ""));
                    JSONArray cc = o.optJSONArray("cands");
                    in.putExtra("cands", cc == null ? "[]" : cc.toString());
                }
                PendingIntent pi = PendingIntent.getBroadcast(context, id, in, flags);
                boolean exact = "coachalarm".equals(o.optString("type"));
                try {
                    if (exact && Build.VERSION.SDK_INT >= 23 && (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())) {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                    } else if (Build.VERSION.SDK_INT >= 23) {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                    } else {
                        am.set(AlarmManager.RTC_WAKEUP, at, pi);
                    }
                } catch (SecurityException e) {
                    am.set(AlarmManager.RTC_WAKEUP, at, pi);
                }
            }
            sp.edit().putString("rem_items", items.toString()).apply();
        } catch (Exception e) {
            // negeren
        }
    }
}
