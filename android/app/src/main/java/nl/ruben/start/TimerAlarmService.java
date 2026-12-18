package nl.ruben.start;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import androidx.core.app.NotificationCompat;

/** Speelt een echt wekkergeluid af als de focus-timer afloopt (alarmvolume, ook op stil). */
public class TimerAlarmService extends Service {
    static final String ACTION_STOP = "nl.ruben.start.STOP_ALARM";
    static final String CHANNEL = "start_timer4";
    static final int MAX_MS = 30000;

    private MediaPlayer player;
    private PowerManager.WakeLock wake;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String title = "Start";
    private String text = "";
    private boolean finished = false;
    private boolean started = false;
    private boolean coach = false;
    private int fn = 0;
    private int nid = ReminderReceiver.TIMER_ID;
    private int maxMs = MAX_MS;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            if (started) {
                finish(true);
            } else {
                try {
                    ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).cancel(intent.getIntExtra("nid", ReminderReceiver.TIMER_ID));
                } catch (Exception e) {
                    // niets
                }
                stopSelf();
            }
            return START_NOT_STICKY;
        }
        started = true;
        if (intent != null) {
            coach = "coach".equals(intent.getStringExtra("mode"));
            nid = intent.getIntExtra("nid", ReminderReceiver.TIMER_ID);
            fn = intent.getIntExtra("fn", 0);
            if (coach) maxMs = 20000;
            if (intent.getStringExtra("title") != null) title = intent.getStringExtra("title");
            if (intent.getStringExtra("text") != null) text = intent.getStringExtra("text");
        }
        Notification n = build(true);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(nid, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(nid, n);
            }
        } catch (Exception e) {
            ReminderReceiver.showTimer(this, title, text);
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "start:timer");
            wake.acquire(maxMs + 5000);
        } catch (Exception e) {
            // doorgaan zonder wakelock
        }
        play();
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                finish(false);
            }
        }, maxMs);
        return START_NOT_STICKY;
    }

    private void play() {
        try {
            Uri snd = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (snd == null) snd = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            player.setDataSource(this, snd);
            player.setLooping(true);
            player.setVolume(1f, 1f);
            player.prepare();
            player.start();
        } catch (Exception e) {
            // geen geluid mogelijk; de melding trilt nog wel
        }
    }

    private Notification build(boolean ongoing) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(coach ? "start_coach_al" : CHANNEL, coach ? "Coach-alarm" : "Focus-timer", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription(coach ? "Alarm als de coach even met je wil kijken" : "Melding als je focus-tijd om is");
            ch.setSound(null, null);
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 600, 300, 600, 300, 600});
            nm.createNotificationChannel(ch);
        }
        Intent stop = new Intent(this, TimerAlarmService.class);
        stop.setAction(ACTION_STOP);
        stop.putExtra("nid", nid);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent ps = PendingIntent.getService(this, nid + 9, stop, fl);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, coach ? "start_coach_al" : CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOnlyAlertOnce(!ongoing)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setDeleteIntent(ps);
        if (ongoing) b.addAction(0, "Stop geluid", ps);
        if (coach) {
            PendingIntent pc = ReminderReceiver.openIntent(this, "coach", nid + 1);
            b.setContentIntent(pc);
            b.addAction(0, "Praat met coach", pc);
        } else {
            b.addAction(0, "Focus", ReminderReceiver.openIntent(this, "focus", ReminderReceiver.TIMER_ID + 1));
            b.addAction(0, "Even rusten", ReminderReceiver.openIntent(this, "rust", ReminderReceiver.TIMER_ID + 2));
        }
        return b.build();
    }

    private void finish(boolean userStopped) {
        if (finished) return;
        finished = true;
        if (coach && fn < 2) ReminderReceiver.followUp(this, fn + 1);
        handler.removeCallbacksAndMessages(null);
        try {
            if (player != null) {
                player.stop();
                player.release();
            }
        } catch (Exception e) {
            // al gestopt
        }
        player = null;
        try {
            if (wake != null && wake.isHeld()) wake.release();
        } catch (Exception e) {
            // niets
        }
        if (Build.VERSION.SDK_INT >= 24) stopForeground(Service.STOP_FOREGROUND_DETACH);
        else stopForeground(false);
        // melding laten staan, maar nu gewoon wegveegbaar en zonder geluid
        try {
            ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).notify(nid, build(false));
        } catch (Exception e) {
            // niets
        }
        stopSelf();
    }

    @Override
    public void onDestroy() {
        try {
            if (player != null) {
                player.release();
                player = null;
            }
        } catch (Exception e) {
            // niets
        }
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
