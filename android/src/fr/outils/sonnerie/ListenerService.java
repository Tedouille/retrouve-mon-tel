package fr.outils.sonnerie;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Build;
import android.os.IBinder;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * Service de premier plan qui garde une connexion de flux ouverte vers ntfy
 * (GET {serveur}/{sujet}/json). Chaque message « ring » déclenche la sonnerie,
 * « stop » l'arrête. Reconnexion automatique avec back-off.
 */
public class ListenerService extends Service {
    static final String CHANNEL_SERVICE = "service";
    static final int NOTIF_SERVICE = 1;
    /** Un ordre plus vieux que ça (reçu après une coupure réseau) est ignoré. */
    private static final long MAX_AGE_S = 10 * 60;

    private volatile boolean running;
    private volatile HttpURLConnection current;
    private Thread worker;
    private ConnectivityManager.NetworkCallback netCb;

    static void start(Context c) {
        c.startForegroundService(new Intent(c, ListenerService.class));
    }

    static void stopService(Context c) {
        c.stopService(new Intent(c, ListenerService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CHANNEL_SERVICE, "Écoute en arrière-plan",
                NotificationManager.IMPORTANCE_MIN);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
        Ringer.createChannel(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = buildNotification("Prêt à sonner");
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_SERVICE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_SERVICE, n);
        }
        if (worker == null || !worker.isAlive()) {
            running = true;
            worker = new Thread(new Runnable() {
                @Override public void run() { loop(); }
            }, "ntfy-listener");
            worker.start();
            registerNetworkCallback();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        if (worker != null) worker.interrupt();
        HttpURLConnection c = current;
        if (c != null) c.disconnect();
        if (netCb != null) {
            try { ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(netCb); }
            catch (Exception ignored) {}
        }
        Prefs.setStatus(this, "Arrêté");
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /** Quand le réseau revient, on coupe l'éventuelle attente pour se reconnecter tout de suite. */
    private void registerNetworkCallback() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        netCb = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) {
                HttpURLConnection c = current;
                if (c != null) c.disconnect();
                Thread w = worker;
                if (w != null) w.interrupt();
            }
        };
        try { cm.registerDefaultNetworkCallback(netCb); } catch (Exception ignored) {}
    }

    private void loop() {
        long backoff = 2000;
        while (running) {
            try {
                listenOnce();
                backoff = 2000;
            } catch (Exception e) {
                setStatus("Hors ligne, nouvel essai… (" + e.getClass().getSimpleName() + ")");
            }
            if (!running) break;
            try {
                Thread.sleep(backoff);
            } catch (InterruptedException ignored) {
                // réseau revenu : on retente immédiatement
            }
            backoff = Math.min(backoff * 2, 60000);
        }
    }

    private void listenOnce() throws Exception {
        String topic = Prefs.topic(this);
        String url = Prefs.server(this) + "/" + URLEncoder.encode(topic, "UTF-8") + "/json";
        String last = Prefs.lastId(this);
        url += (last != null) ? "?since=" + URLEncoder.encode(last, "UTF-8") : "?since=" + MAX_AGE_S / 60 + "m";

        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        current = c;
        c.setConnectTimeout(15000);
        c.setReadTimeout(120000); // ntfy envoie un keepalive toutes les ~45 s
        c.setRequestProperty("User-Agent", "RetrouveMonTel/1.0");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IllegalStateException("HTTP " + code);
            setStatus("Connecté, en attente d'un ordre");
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            String line;
            while (running && (line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                handle(new JSONObject(line));
            }
        } finally {
            current = null;
            c.disconnect();
        }
    }

    private void handle(JSONObject o) {
        if (!"message".equals(o.optString("event"))) return;
        String id = o.optString("id", null);
        if (id != null) Prefs.setLastId(this, id);
        long age = System.currentTimeMillis() / 1000 - o.optLong("time", 0);
        if (age > MAX_AGE_S) return;

        String msg = o.optString("message", "").trim().toLowerCase();
        if (msg.equals("stop") || msg.equals("arret") || msg.equals("arrêt")) {
            Ringer.get(this).stop();
        } else if (msg.equals("ring") || msg.equals("sonne") || msg.equals("sonner")) {
            Ringer.get(this).start();
        }
    }

    private void setStatus(String s) {
        Prefs.setStatus(this, s);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIF_SERVICE, buildNotification(s));
    }

    private Notification buildNotification(String text) {
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_SERVICE)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Retrouve mon tel")
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
                .build();
    }
}
