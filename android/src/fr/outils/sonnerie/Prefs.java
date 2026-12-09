package fr.outils.sonnerie;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;

/** Réglages persistants : sujet ntfy secret, serveur, dernier message reçu. */
final class Prefs {
    static final String DEFAULT_SERVER = "https://ntfy.sh";
    private static final String FILE = "sonnerie";
    /** Sans 0/O, 1/I/L, 5/S : lisible à voix haute et sans confusion. */
    private static final String ALPHABET = "ABCDEFGHJKMNPQRTUVWXYZ2346789";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** Code de cet appareil : 6 caractères, tiré une fois pour toutes. */
    static String code(Context c) {
        String t = sp(c).getString("code", null);
        if (t == null) {
            SecureRandom r = new SecureRandom();
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 6; i++) b.append(ALPHABET.charAt(r.nextInt(ALPHABET.length())));
            t = b.toString();
            sp(c).edit().putString("code", t).apply();
        }
        return t;
    }

    /** "k7m 2qx" -> "K7M2QX" ; null si le format est invalide. */
    static String normalize(String raw) {
        String s = raw.toUpperCase().replaceAll("[^A-Z0-9]", "");
        return s.length() == 6 ? s : null;
    }

    /** "K7M2QX" -> "K7M-2QX" */
    static String pretty(String code) {
        return code.substring(0, 3) + "-" + code.substring(3);
    }

    /** Sujet ntfy associé à un code. */
    static String topicFor(String code) {
        return "rmt-" + code.toLowerCase();
    }

    static String topic(Context c) {
        return topicFor(code(c));
    }

    /** Appareils enregistrés que ce téléphone peut faire sonner : [{"name":..,"code":..}] */
    static org.json.JSONArray devices(Context c) {
        try { return new org.json.JSONArray(sp(c).getString("devices", "[]")); }
        catch (Exception e) { return new org.json.JSONArray(); }
    }

    static void setDevices(Context c, org.json.JSONArray a) {
        sp(c).edit().putString("devices", a.toString()).apply();
    }

    static String server(Context c) {
        return sp(c).getString("server", DEFAULT_SERVER);
    }

    static boolean enabled(Context c) {
        return sp(c).getBoolean("enabled", false);
    }

    static void setEnabled(Context c, boolean on) {
        sp(c).edit().putBoolean("enabled", on).apply();
    }

    static String lastId(Context c) {
        return sp(c).getString("lastId-" + topic(c), null);
    }

    static void setLastId(Context c, String id) {
        sp(c).edit().putString("lastId-" + topic(c), id).apply();
    }

    static String status(Context c) {
        return sp(c).getString("status", "Arrêté");
    }

    static void setStatus(Context c, String s) {
        sp(c).edit().putString("status", s).apply();
    }
}
