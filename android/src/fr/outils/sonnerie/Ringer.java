package fr.outils.sonnerie;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * Joue la sonnerie sur le flux ALARME : ce flux n'est pas coupé par le mode silencieux
 * ni par le mode vibreur. Le volume alarme est poussé au maximum puis restauré.
 * Si l'accès « Ne pas déranger » est accordé, le filtre NPD est levé pendant la sonnerie.
 */
final class Ringer {
    static final String CHANNEL_RING = "ring";
    static final int NOTIF_RING = 2;
    private static final long MAX_DURATION_MS = 3 * 60 * 1000L;

    private static Ringer instance;

    static synchronized Ringer get(Context c) {
        if (instance == null) instance = new Ringer(c.getApplicationContext());
        return instance;
    }

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private PowerManager.WakeLock wakeLock;
    private int savedAlarmVolume = -1;
    private int savedFilter = -1;
    private final Runnable autoStop = new Runnable() {
        @Override public void run() { stop(); }
    };

    private Ringer(Context c) {
        ctx = c;
    }

    synchronized boolean isRinging() {
        return player != null;
    }

    /** Démarre la sonnerie (sans effet si elle sonne déjà). Appelable depuis n'importe quel thread. */
    void start() {
        main.post(new Runnable() {
            @Override public void run() { startOnMain(); }
        });
    }

    void stop() {
        main.post(new Runnable() {
            @Override public void run() { stopOnMain(); }
        });
    }

    private synchronized void startOnMain() {
        if (player != null) return;

        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sonnerie:ring");
        wakeLock.acquire(MAX_DURATION_MS + 10000);

        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);

        // Lever « Ne pas déranger » si on en a le droit (sinon le flux alarme passe déjà dans la plupart des réglages NPD).
        if (nm.isNotificationPolicyAccessGranted()) {
            int f = nm.getCurrentInterruptionFilter();
            if (f != NotificationManager.INTERRUPTION_FILTER_ALL) {
                savedFilter = f;
                try { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL); } catch (Exception ignored) {}
            }
        }

        savedAlarmVolume = am.getStreamVolume(AudioManager.STREAM_ALARM);
        try {
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
        } catch (Exception ignored) {}

        player = new MediaPlayer();
        try {
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            player.setDataSource(ctx, soundUri());
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Exception e) {
            // Dernier recours : tonalité système.
            try {
                player.reset();
                player.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM).build());
                player.setDataSource(ctx, Uri.parse("android.resource://android/raw/fallbackring"));
                player.setLooping(true);
                player.prepare();
                player.start();
            } catch (Exception ignored) {}
        }

        Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null && v.hasVibrator()) {
            v.vibrate(VibrationEffect.createWaveform(new long[]{0, 800, 400}, 0),
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        }

        showNotification();
        main.postDelayed(autoStop, MAX_DURATION_MS);
    }

    private synchronized void stopOnMain() {
        main.removeCallbacks(autoStop);
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            player.release();
            player = null;
        }
        Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null) v.cancel();

        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        if (savedAlarmVolume >= 0) {
            try { am.setStreamVolume(AudioManager.STREAM_ALARM, savedAlarmVolume, 0); } catch (Exception ignored) {}
            savedAlarmVolume = -1;
        }
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (savedFilter >= 0 && nm.isNotificationPolicyAccessGranted()) {
            try { nm.setInterruptionFilter(savedFilter); } catch (Exception ignored) {}
        }
        savedFilter = -1;
        nm.cancel(NOTIF_RING);
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        wakeLock = null;
        ctx.sendBroadcast(new Intent(RingActivity.ACTION_FINISH).setPackage(ctx.getPackageName()));
    }

    private Uri soundUri() {
        Uri u = RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_ALARM);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        return u;
    }

    static void createChannel(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CHANNEL_RING, "Sonnerie", NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null); // le son est joué par le MediaPlayer
        ch.setBypassDnd(true);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    private void showNotification() {
        createChannel(ctx);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent stopPi = PendingIntent.getBroadcast(ctx, 0,
                new Intent(ctx, StopReceiver.class), flags);
        PendingIntent fullPi = PendingIntent.getActivity(ctx, 1,
                new Intent(ctx, RingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags);

        Notification n = new Notification.Builder(ctx, CHANNEL_RING)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Je suis là !")
                .setContentText("Quelqu'un vous cherche. Touchez pour arrêter.")
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setContentIntent(fullPi)
                .setFullScreenIntent(fullPi, true)
                .setDeleteIntent(stopPi)
                .addAction(new Notification.Action.Builder(null, "Arrêter", stopPi).build())
                .build();
        ((NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE)).notify(NOTIF_RING, n);
    }
}
