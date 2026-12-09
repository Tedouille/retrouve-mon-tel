package fr.outils.sonnerie;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Écran plein (même verrouillé) pendant la sonnerie. */
public class RingActivity extends Activity {
    static final String ACTION_FINISH = "fr.outils.sonnerie.FINISH_RING";

    private final BroadcastReceiver finisher = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { finish(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Ui.NIGHT);
        getWindow().setNavigationBarColor(Ui.NIGHT);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Ui.NIGHT);
        int pad = Ui.dp(this, 28);
        root.setPadding(pad, Ui.dp(this, 64), pad, Ui.dp(this, 40));

        TextView t = Ui.text(this, "Je suis là !", 34, Ui.TEXT, Ui.BLACK);
        t.setGravity(Gravity.CENTER);
        root.addView(t);
        TextView sub = Ui.text(this, "Quelqu'un fait sonner ce téléphone pour le retrouver.", 16, Ui.MUTED, null);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub, Ui.wrap(this, 8));

        BeaconView beacon = new BeaconView(this);
        root.addView(beacon, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView stop = Ui.pill(this, "Arrêter la sonnerie", true);
        stop.setTextSize(19);
        stop.setPadding(pad, Ui.dp(this, 20), pad, Ui.dp(this, 20));
        stop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Ringer.get(RingActivity.this).stop();
                finish();
            }
        });
        root.addView(stop, Ui.wrap(this, 0));
        setContentView(root);

        IntentFilter f = new IntentFilter(ACTION_FINISH);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(finisher, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(finisher, f);

        if (!Ringer.get(this).isRinging()) finish();
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(finisher); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
