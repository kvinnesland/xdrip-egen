package com.eveningoutpost.dexdrip.egen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.eveningoutpost.dexdrip.models.JoH;
import com.eveningoutpost.dexdrip.utilitymodels.Constants;

/** Blodsukker og prognose øverst, insulinvirkning i egen stripe under, felles tidsakse. */
class EgenGrafView extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private EgenData data;
    private int timer = 3;

    EgenGrafView(Context context) {
        super(context);
    }

    void vis(EgenData data, int timer) {
        this.data = data;
        this.timer = timer;
        invalidate();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (data == null) return;
        final float w = getWidth(), h = getHeight();
        final float topp = dp(16), bunnGlukose = h * 0.62f;
        final float topIns = h * 0.68f, bunnIns = h - dp(22);

        final long start = data.naa - timer * Constants.HOUR_IN_MS;
        long slutt = data.naa + Constants.HOUR_IN_MS;
        for (EgenData.Punkt q : data.prognose) slutt = Math.max(slutt, q.tid);
        slutt = Math.min(slutt, data.naa + timer * Constants.HOUR_IN_MS);
        final float perMs = w / (float) (slutt - start);

        final double enhet = data.mgdl ? 18 : 1;
        double maks = 14 * enhet;
        final double min = 2 * enhet;
        for (EgenData.Punkt q : data.malinger) maks = Math.max(maks, q.verdi);
        final float perVerdi = (float) ((bunnGlukose - topp) / (maks - min));

        // målområde
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb(30, 52, 211, 153));
        c.drawRect(0, y(data.hoy, bunnGlukose, min, maks, perVerdi), w, y(data.lav, bunnGlukose, min, maks, perVerdi), p);
        p.setTextSize(dp(11));
        p.setColor(Color.rgb(170, 178, 192));
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText(tall(data.hoy), w - dp(6), y(data.hoy, bunnGlukose, min, maks, perVerdi) - dp(3), p);
        c.drawText(tall(data.lav), w - dp(6), y(data.lav, bunnGlukose, min, maks, perVerdi) + dp(13), p);

        // målinger: punkter, så hull i signalet synes
        p.setColor(Color.rgb(248, 250, 252));
        for (EgenData.Punkt q : data.malinger) {
            c.drawCircle((q.tid - start) * perMs, y(q.verdi, bunnGlukose, min, maks, perVerdi), dp(timer > 6 ? 1.5f : 3), p);
        }

        // prognose
        p.setColor(Color.rgb(251, 191, 36));
        for (EgenData.Punkt q : data.prognose) {
            if (q.tid > slutt) break;
            c.drawCircle((q.tid - start) * perMs, y(q.verdi, bunnGlukose, min, maks, perVerdi), dp(2), p);
        }

        // insulinvirkning
        double topVirkning = 0;
        for (EgenData.Punkt q : data.virkning) topVirkning = Math.max(topVirkning, q.verdi);
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(Color.rgb(170, 178, 192));
        c.drawText("Insulinvirkning", dp(8), topIns, p);
        if (topVirkning > 0) {
            final Path linje = new Path();
            float forste = -1, siste = 0;
            for (EgenData.Punkt q : data.virkning) {
                if (q.tid > slutt) break;
                final float x = (q.tid - start) * perMs;
                final float yy = bunnIns - (float) (q.verdi / topVirkning) * (bunnIns - topIns - dp(8));
                if (forste < 0) {
                    forste = x;
                    linje.moveTo(x, yy);
                } else {
                    linje.lineTo(x, yy);
                }
                siste = x;
            }
            if (forste >= 0) {
                final Path flate = new Path(linje);
                flate.lineTo(siste, bunnIns);
                flate.lineTo(forste, bunnIns);
                flate.close();
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.argb(55, 56, 189, 248));
                c.drawPath(flate, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2.5f));
                p.setColor(Color.rgb(56, 189, 248));
                c.drawPath(linje, p);
                p.setStyle(Paint.Style.FILL);
            }
        }

        // doser
        p.setTextAlign(Paint.Align.CENTER);
        for (EgenData.Punkt q : data.doser) {
            final float x = (q.tid - start) * perMs;
            p.setColor(Color.rgb(43, 74, 122));
            c.drawCircle(x, bunnIns, dp(11), p);
            p.setColor(Color.WHITE);
            c.drawText(JoH.qs(q.verdi, 1) + "E", x, bunnIns + dp(4), p);
        }

        // nå
        final float xNaa = (data.naa - start) * perMs;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1));
        p.setColor(Color.rgb(100, 116, 139));
        p.setPathEffect(new DashPathEffect(new float[]{dp(3), dp(5)}, 0));
        c.drawLine(xNaa, topp, xNaa, bunnIns, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(170, 178, 192));
        c.drawText("nå", xNaa, dp(12), p);

        // klokkeslett
        final long steg = (timer <= 6 ? 1 : timer <= 12 ? 3 : 6) * Constants.HOUR_IN_MS;
        final java.util.Calendar kl = java.util.Calendar.getInstance();
        kl.setTimeInMillis(start);
        kl.set(java.util.Calendar.MINUTE, 0);
        kl.set(java.util.Calendar.SECOND, 0);
        for (long t = kl.getTimeInMillis() + Constants.HOUR_IN_MS; t < slutt; t += steg) {
            kl.setTimeInMillis(t);
            c.drawText(String.format("%02d", kl.get(java.util.Calendar.HOUR_OF_DAY)), (t - start) * perMs, h - dp(2), p);
        }
    }

    private float y(double verdi, float bunn, double min, double maks, float perVerdi) {
        return bunn - (float) (Math.max(min, Math.min(maks, verdi)) - min) * perVerdi;
    }

    private String tall(double v) {
        return JoH.qs(v, data.mgdl ? 0 : 1);
    }
}
