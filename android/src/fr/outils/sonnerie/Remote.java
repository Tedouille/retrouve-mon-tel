package fr.outils.sonnerie;

import android.os.Handler;
import android.os.Looper;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Envoie « ring » ou « stop » à un appareil (publication ntfy). */
final class Remote {
    interface Callback { void done(boolean ok); }

    private Remote() {}

    static void send(final String server, final String code, final String msg, final Callback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = false;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(server + "/" + Prefs.topicFor(code)).openConnection();
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(10000);
                    c.setDoOutput(true);
                    c.setRequestMethod("POST");
                    OutputStream o = c.getOutputStream();
                    o.write(msg.getBytes("UTF-8"));
                    o.close();
                    ok = c.getResponseCode() == 200;
                    c.disconnect();
                } catch (Exception ignored) {}
                final boolean res = ok;
                if (cb != null) main.post(new Runnable() { @Override public void run() { cb.done(res); } });
            }
        }).start();
    }
}
