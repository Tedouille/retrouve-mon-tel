package fr.outils.sonnerie;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

public class MainActivity extends Activity {
    private TextView statusDot;
    private TextView statusText;
    private Switch listenSwitch;
    private TextView testBtn;
    private LinearLayout setupBox;
    private LinearLayout deviceList;
    /** Codes des appareils qu'on est en train de faire sonner (pour afficher « Arrêter »). */
    private final Set<String> ringingRemote = new HashSet<String>();
    private final Handler h = new Handler();
    private final Runnable refresher = new Runnable() {
        @Override public void run() { refreshStatus(); h.postDelayed(this, 1500); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Ui.NIGHT);
        getWindow().setNavigationBarColor(Ui.NIGHT);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        col.setPadding(pad, Ui.dp(this, 28), pad, Ui.dp(this, 40));

        col.addView(Ui.text(this, "Retrouve mon tel", 28, Ui.TEXT, Ui.BLACK));

        col.addView(buildOwnCard(), Ui.wrap(this, 20));

        setupBox = new LinearLayout(this);
        setupBox.setOrientation(LinearLayout.VERTICAL);
        col.addView(setupBox, Ui.wrap(this, 12));

        col.addView(Ui.text(this, "Faire sonner un appareil", 20, Ui.TEXT, Ui.MEDIUM), Ui.wrap(this, 28));
        col.addView(Ui.text(this, "Ajoute le téléphone d'un proche avec son code pour le faire sonner d'ici.",
                14, Ui.MUTED, null), Ui.wrap(this, 4));
        deviceList = new LinearLayout(this);
        deviceList.setOrientation(LinearLayout.VERTICAL);
        col.addView(deviceList, Ui.wrap(this, 8));

        TextView add = Ui.pill(this, "+ Ajouter un appareil", false);
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { addDeviceDialog(); }
        });
        col.addView(add, Ui.wrap(this, 12));

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.NIGHT);
        sv.setFillViewport(true);
        sv.addView(col);
        setContentView(sv);

        // Premier lancement : on active l'écoute d'office.
        if (!getPreferences(MODE_PRIVATE).getBoolean("init", false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("init", true).apply();
            Prefs.setEnabled(this, true);
        }
        if (Build.VERSION.SDK_INT >= 33 && !notifGranted()) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        if (Prefs.enabled(this)) ListenerService.start(this);
        renderDevices();
    }

    private View buildOwnCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "Le code de ce téléphone", 14, Ui.MUTED, null));

        TextView code = Ui.text(this, Prefs.pretty(Prefs.code(this)), 46, Ui.BEAM, Ui.BLACK);
        code.setLetterSpacing(0.06f);
        code.setTextIsSelectable(true);
        card.addView(code, Ui.wrap(this, 2));

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusDot = Ui.text(this, "●", 14, Ui.MUTED, null);
        statusText = Ui.text(this, "", 15, Ui.TEXT, null);
        statusRow.addView(statusDot);
        LinearLayout.LayoutParams stl = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        stl.leftMargin = Ui.dp(this, 8);
        statusRow.addView(statusText, stl);
        listenSwitch = new Switch(this);
        int[][] states = {{android.R.attr.state_checked}, {}};
        listenSwitch.setThumbTintList(new ColorStateList(states, new int[]{Ui.BEAM, Ui.MUTED}));
        listenSwitch.setTrackTintList(new ColorStateList(states, new int[]{0x88FFC93C, Ui.LINE}));
        listenSwitch.setContentDescription("Écoute active");
        statusRow.addView(listenSwitch);
        card.addView(statusRow, Ui.wrap(this, 10));
        listenSwitch.setChecked(Prefs.enabled(this));
        listenSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean on) {
                Prefs.setEnabled(MainActivity.this, on);
                if (on) ListenerService.start(MainActivity.this);
                else ListenerService.stopService(MainActivity.this);
                refreshStatus();
            }
        });

        LinearLayout row = new LinearLayout(this);
        TextView share = Ui.pill(this, "Partager le code", true);
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                        "Code de mon téléphone pour « Retrouve mon tel » : " + Prefs.pretty(Prefs.code(MainActivity.this)));
                startActivity(Intent.createChooser(i, "Partager le code"));
            }
        });
        testBtn = Ui.pill(this, "Tester", false);
        testBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Ringer r = Ringer.get(MainActivity.this);
                if (r.isRinging()) r.stop(); else r.start();
                h.postDelayed(new Runnable() { @Override public void run() { refreshStatus(); } }, 300);
            }
        });
        row.addView(share, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tl.leftMargin = Ui.dp(this, 10);
        row.addView(testBtn, tl);
        card.addView(row, Ui.wrap(this, 18));
        return card;
    }

    @Override protected void onResume() { super.onResume(); h.post(refresher); }
    @Override protected void onPause() { h.removeCallbacks(refresher); super.onPause(); }

    private boolean notifGranted() {
        return Build.VERSION.SDK_INT < 33
                || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
    }

    private void refreshStatus() {
        boolean on = Prefs.enabled(this);
        String s = Prefs.status(this);
        if (listenSwitch.isChecked() != on) listenSwitch.setChecked(on);
        if (!on) {
            statusText.setText("Écoute coupée : ne sonnera pas");
            statusDot.setTextColor(Ui.MUTED);
        } else if (s.startsWith("Connecté")) {
            statusText.setText("Prêt à sonner");
            statusDot.setTextColor(Ui.OK);
        } else {
            statusText.setText("Connexion en cours…");
            statusDot.setTextColor(Ui.ALERT);
        }
        Ui.restyle(testBtn, false, Ringer.get(this).isRinging() ? "Arrêter" : "Tester");
        refreshSetup();
    }

    /** Liste « À régler » : n'apparaît que s'il manque une autorisation. */
    private void refreshSetup() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        setupBox.removeAllViews();
        if (!notifGranted()) addSetupItem("Autoriser les notifications", "Sans elles, Android coupe l'app.",
                new Runnable() { @Override public void run() {
                    if (Build.VERSION.SDK_INT >= 33)
                        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
                    openSettings(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                } });
        if (!pm.isIgnoringBatteryOptimizations(getPackageName())) addSetupItem("Ne pas limiter la batterie",
                "Sinon le téléphone ne répond plus quand il est en veille.",
                new Runnable() { @Override public void run() {
                    openSettings(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + getPackageName())));
                } });
        if (!nm.isNotificationPolicyAccessGranted()) addSetupItem("Passer outre « Ne pas déranger »",
                "Conseillé : la sonnerie traverse aussi ce mode.",
                new Runnable() { @Override public void run() {
                    openSettings(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                } });
        if (setupBox.getChildCount() > 0) {
            setupBox.addView(Ui.text(this, "À régler une fois", 14, Ui.MUTED, null), 0);
        }
    }

    private void addSetupItem(String title, String why, final Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setBackground(Ui.round(this, Ui.NIGHT, 18, Ui.BEAM));
        int p = Ui.dp(this, 16);
        item.setPadding(p, Ui.dp(this, 12), p, Ui.dp(this, 12));
        item.addView(Ui.text(this, title, 16, Ui.TEXT, Ui.MEDIUM));
        item.addView(Ui.text(this, why, 13, Ui.MUTED, null));
        item.setClickable(true);
        item.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        setupBox.addView(item, Ui.wrap(this, 8));
    }

    private void openSettings(Intent i) {
        try { startActivity(i); } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) {}
        }
    }

    // ---------- Appareils distants ----------

    private void renderDevices() {
        deviceList.removeAllViews();
        final JSONArray a = Prefs.devices(this);
        for (int i = 0; i < a.length(); i++) {
            JSONObject d = a.optJSONObject(i);
            if (d != null) deviceList.addView(deviceRow(d.optString("name"), d.optString("code"), i), Ui.wrap(this, 10));
        }
    }

    private View deviceRow(final String name, final String code, final int index) {
        LinearLayout row = Ui.card(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(Ui.text(this, name, 17, Ui.TEXT, Ui.MEDIUM));
        labels.addView(Ui.text(this, Prefs.pretty(code), 14, Ui.MUTED, null));
        row.addView(labels, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final boolean ringing = ringingRemote.contains(code);
        final TextView btn = Ui.pill(this, ringing ? "Arrêter" : "Sonner", !ringing);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final boolean stop = ringingRemote.contains(code);
                btn.setEnabled(false);
                btn.setAlpha(0.6f);
                Remote.send(Prefs.server(MainActivity.this), code, stop ? "stop" : "ring", new Remote.Callback() {
                    @Override public void done(boolean ok) {
                        if (ok) {
                            if (stop) ringingRemote.remove(code); else ringingRemote.add(code);
                            Toast.makeText(MainActivity.this, stop ? "Sonnerie arrêtée" : "Ça sonne chez " + name,
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(MainActivity.this, "Envoi impossible : vérifie la connexion internet",
                                    Toast.LENGTH_LONG).show();
                        }
                        renderDevices();
                    }
                });
            }
        });
        row.addView(btn);

        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Retirer « " + name + " » ?")
                        .setPositiveButton("Retirer", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                JSONArray a = Prefs.devices(MainActivity.this);
                                JSONArray n = new JSONArray();
                                for (int i = 0; i < a.length(); i++) if (i != index) n.put(a.opt(i));
                                Prefs.setDevices(MainActivity.this, n);
                                renderDevices();
                            }
                        })
                        .setNegativeButton("Annuler", null)
                        .show();
                return true;
            }
        });
        return row;
    }

    private void addDeviceDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 22);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        final EditText name = new EditText(this);
        name.setHint("Nom (ex. Téléphone de Léa)");
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        final EditText code = new EditText(this);
        code.setHint("Code à 6 caractères");
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        code.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        box.addView(name);
        box.addView(code);

        final AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Ajouter un appareil")
                .setView(box)
                .setPositiveButton("Ajouter", null)
                .setNegativeButton("Annuler", null)
                .create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface di) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String c = Prefs.normalize(code.getText().toString());
                        if (c == null) { code.setError("Le code fait 6 caractères, par exemple K7M-2QX"); return; }
                        String n = name.getText().toString().trim();
                        if (n.isEmpty()) n = Prefs.pretty(c);
                        try {
                            JSONArray a = Prefs.devices(MainActivity.this);
                            a.put(new JSONObject().put("name", n).put("code", c));
                            Prefs.setDevices(MainActivity.this, a);
                        } catch (Exception ignored) {}
                        renderDevices();
                        dlg.dismiss();
                    }
                });
            }
        });
        dlg.show();
    }
}
