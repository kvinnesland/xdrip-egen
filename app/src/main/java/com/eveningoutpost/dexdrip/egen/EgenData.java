package com.eveningoutpost.dexdrip.egen;

import android.content.Context;

import com.eveningoutpost.dexdrip.BestGlucose;
import com.eveningoutpost.dexdrip.models.BgReading;
import com.eveningoutpost.dexdrip.models.Iob;
import com.eveningoutpost.dexdrip.models.JoH;
import com.eveningoutpost.dexdrip.models.Treatments;
import com.eveningoutpost.dexdrip.utilitymodels.BgGraphBuilder;
import com.eveningoutpost.dexdrip.utilitymodels.Constants;
import com.eveningoutpost.dexdrip.utilitymodels.Pref;

import java.util.ArrayList;
import java.util.List;

import lecho.lib.hellocharts.model.PointValue;

/**
 * Henter tallene til den egne startskjermen. Ingen egne medisinske utregninger:
 * verdi, prognose og insulinvirkning kommer fra den samme koden som den vanlige skjermen bruker.
 */
class EgenData {

    static class Punkt {
        final long tid;
        final double verdi;

        Punkt(long tid, double verdi) {
            this.tid = tid;
            this.verdi = verdi;
        }
    }

    long naa;
    BestGlucose.DisplayGlucose glukose;
    boolean mgdl;
    double lav, hoy;
    final List<Punkt> malinger = new ArrayList<>();
    final List<Punkt> prognose = new ArrayList<>();
    final List<Punkt> virkning = new ArrayList<>();
    final List<Punkt> doser = new ArrayList<>();
    Double aktivtInsulin; // null = ukjent
    boolean prognoseLav;
    int prosentInnenfor = -1; // siste 24 timer

    static EgenData hent(Context context, int timer) {
        final EgenData d = new EgenData();
        d.naa = JoH.tsl();
        final long start = d.naa - timer * Constants.HOUR_IN_MS;

        final BgGraphBuilder builder = new BgGraphBuilder(context, start, d.naa + 5 * Constants.MINUTE_IN_MS, timer * 60 + 20, true);
        builder.lineData(); // fyller prognosen
        d.mgdl = builder.doMgdl;
        d.lav = builder.lowMark;
        d.hoy = builder.highMark;
        d.glukose = BestGlucose.getDisplayGlucose();

        for (PointValue p : builder.egenPrognose()) {
            final long tid = (long) p.getX() * BgGraphBuilder.FUZZER;
            if (tid > d.naa) {
                d.prognose.add(new Punkt(tid, p.getY()));
                if (p.getY() <= d.lav) d.prognoseLav = true;
            }
        }
        if (BgGraphBuilder.low_occurs_at > d.naa) d.prognoseLav = true;

        final List<BgReading> dogn = BgReading.latestForGraph(2000, d.naa - Constants.DAY_IN_MS, d.naa);
        if (dogn != null) {
            int antall = 0, innenfor = 0;
            for (BgReading r : dogn) {
                final double mg = r.getDg_mgdl();
                if (mg < 13) continue; // feilkoder fra sensor
                final double v = BgGraphBuilder.unitized(mg, d.mgdl);
                antall++;
                if (v >= d.lav && v <= d.hoy) innenfor++;
                if (r.timestamp >= start) d.malinger.add(new Punkt(r.timestamp, v));
            }
            if (antall > 0) d.prosentInnenfor = Math.round(100f * innenfor / antall);
        }

        if (Pref.getBoolean("simulations_enabled", true)) {
            final List<Iob> liste = Treatments.ioBForGraph_new(start);
            if (liste != null) {
                double aktivt = 0;
                long naermest = 5 * Constants.MINUTE_IN_MS;
                for (Iob iob : liste) {
                    if (iob.timestamp >= start) d.virkning.add(new Punkt(iob.timestamp, iob.jActivity));
                    final long avstand = Math.abs(iob.timestamp - d.naa);
                    if (avstand <= naermest) {
                        naermest = avstand;
                        aktivt = iob.iob;
                    }
                }
                d.aktivtInsulin = aktivt;
            }
        }

        final List<Treatments> behandlinger = Treatments.latestForGraph(500, start, d.naa);
        if (behandlinger != null) {
            for (Treatments t : behandlinger) {
                if (t.insulin > 0) d.doser.add(new Punkt(t.timestamp, t.insulin));
            }
        }
        return d;
    }
}
