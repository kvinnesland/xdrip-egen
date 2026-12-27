package com.eveningoutpost.dexdrip.egen;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.eveningoutpost.dexdrip.Home;
import com.eveningoutpost.dexdrip.PhoneKeypadInputActivity;
import com.eveningoutpost.dexdrip.models.JoH;
import com.eveningoutpost.dexdrip.utilitymodels.Intents;

/**
 * Egen startskjerm. Et tillegg ved siden av den vanlige: varsler, sensor og beregninger er urørt,
 * og registrering skjer i appens eget tastatur.
 */
public class EgenStartActivity extends Activity {

    private static final int BAKGRUNN = Color.rgb(7, 9, 13);
    private static final int DEMPET = Color.rgb(170, 178, 192);

    private TextView verdi, under, aktivt, varsel, innenfor;
    private EgenGrafView graf;
    private final Button[] valg = new Button[4];
    private final int[] timeValg = {3, 6, 12, 24};
    private int timer = 3;

    private final BroadcastReceiver nytt = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            oppdater();
        }
    };

    @Override
    protected void onCreate(Bundle tilstand) {
        super.onCreate(tilstand);
        final LinearLayout rot = kolonne();
        rot.setBackgroundColor(BAKGRUNN);
        rot.setPadding(dp(16), dp(16), dp(16), dp(16));
        rot.setFitsSystemWindows(true);

        final LinearLayout topp = rad();
        final LinearLayout venstre = kolonne();
        verdi = tekst(80, Color.WHITE);
        under = tekst(14, DEMPET);
        venstre.addView(verdi);
        venstre.addView(under);
        topp.addView(venstre, new LinearLayout.LayoutParams(0, -2, 1));
        aktivt = tekst(16, Color.rgb(125, 211, 252));
        aktivt.setGravity(Gravity.END);
        topp.addView(aktivt);
        rot.addView(topp);

        varsel = tekst(15, Color.rgb(59, 38, 0));
        varsel.setBackground(boks(Color.rgb(253, 230, 138)));
        varsel.setPadding(dp(14), dp(10), dp(14), dp(10));
        rot.addView(varsel);

        graf = new EgenGrafView(this);
        rot.addView(graf, new LinearLayout.LayoutParams(-1, 0, 1));

        final LinearLayout knapper = rad();
        for (int i = 0; i < valg.length; i++) {
            final int t = timeValg[i];
            valg[i] = knapp(t + " t", v -> {
                timer = t;
                oppdater();
            });
            knapper.addView(valg[i], new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        rot.addView(knapper);

        innenfor = tekst(15, Color.WHITE);
        innenfor.setPadding(0, dp(8), 0, dp(8));
        rot.addView(innenfor);

        final Button registrer = knapp("+ Registrer", v -> startActivity(new Intent(this, PhoneKeypadInputActivity.class)));
        registrer.setBackground(boks(Color.rgb(125, 211, 252)));
        registrer.setTextColor(Color.rgb(6, 32, 51));
        rot.addView(registrer, new LinearLayout.LayoutParams(-1, dp(56)));

        rot.addView(knapp("Åpne vanlig skjerm", v -> startActivity(new Intent(this, Home.class))),
                new LinearLayout.LayoutParams(-1, dp(48)));
        setContentView(rot);
    }

    @Override
    protected void onResume() {
        super.onResume();
        final IntentFilter filter = new IntentFilter(Intent.ACTION_TIME_TICK);
        filter.addAction(Intents.ACTION_NEW_BG_ESTIMATE_NO_DATA);
        registerReceiver(nytt, filter);
        oppdater();
    }

    @Override
    protected void onPause() {
        unregisterReceiver(nytt);
        super.onPause();
    }

    private void oppdater() {
        for (int i = 0; i < valg.length; i++) {
            final boolean paa = timeValg[i] == timer;
            valg[i].setBackground(boks(paa ? Color.WHITE : BAKGRUNN));
            valg[i].setTextColor(paa ? BAKGRUNN : DEMPET);
        }

        final EgenData d = EgenData.hent(this, timer);
        final StringBuilder v = new StringBuilder();
        if (d.glukose == null) {
            verdi.setText("---");
            under.setText("Ingen målinger");
            v.append("Ingen data. Mål med fingerstikk. ");
        } else {
            final boolean gammel = d.glukose.isStale();
            verdi.setText(d.glukose.unitized);
            verdi.setTextColor(gammel ? Color.rgb(139, 147, 161) : Color.WHITE);
            under.setText((d.mgdl ? "mg/dL" : "mmol/L") + " · " + d.glukose.minutesAgo(true)
                    + (gammel ? "" : " · " + d.glukose.delta_arrow + " " + d.glukose.unitized_delta));
            if (gammel) v.append("Gammel måling. Mål med fingerstikk. ");
            else if (d.glukose.unitized_value <= d.lav) v.append("Lavt blodsukker. ");
        }
        if (d.prognoseLav) v.append("Prognosen viser lavt.");
        varsel.setText(v.toString().trim());
        varsel.setVisibility(v.length() > 0 ? View.VISIBLE : View.GONE);

        aktivt.setText("Aktivt insulin\n(doser lagt inn her)\n" + (d.aktivtInsulin == null ? "ukjent" : JoH.qs(d.aktivtInsulin, 2) + " E"));
        innenfor.setText(d.prosentInnenfor < 0 ? "Ingen målinger siste 24 t"
                : "Innenfor dine grenser siste 24 t: " + d.prosentInnenfor + " %");
        graf.vis(d, timer);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private LinearLayout kolonne() {
        final LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout rad() {
        return new LinearLayout(this);
    }

    private TextView tekst(int sp, int farge) {
        final TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(farge);
        return t;
    }

    private Button knapp(String navn, View.OnClickListener trykk) {
        final Button b = new Button(this);
        b.setText(navn);
        b.setAllCaps(false);
        b.setTextColor(DEMPET);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(trykk);
        return b;
    }

    private GradientDrawable boks(int farge) {
        final GradientDrawable g = new GradientDrawable();
        g.setColor(farge);
        g.setCornerRadius(dp(18));
        return g;
    }
}
