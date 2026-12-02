package nl.zittingsplanner.app;

import org.json.JSONArray;
import org.json.JSONObject;

/** De stadia van een zitting, in volgorde. */
final class Stages {
    private Stages() {}

    /** Appointeren: klaar zodra de zaken zijn ingevuld. */
    static final int APPOINT = 0;
    /** Per zaak een naamveld. */
    static final int NAMES = 1;
    /** Eén naamveld voor de hele zitting. */
    static final int ONE_NAME = 2;
    /** Per zaak een vinkje, alle zaken. */
    static final int ALL = 3;
    /** Per zaak een vinkje, alleen inhoudelijke zaken (vonnissen). */
    static final int VONNIS = 4;
    /** Per zaak een vinkje, alleen proforma-zaken. */
    static final int PROFORMA = 5;
    /** Eén vinkje (korte lijst bij PR / Kanton). */
    static final int SINGLE = 6;

    static final class Stage {
        final String id, title;
        final int type;
        Stage(String id, String title, int type) { this.id = id; this.title = title; this.type = type; }
    }

    static final Stage[] LIST = {
            new Stage("appointeren", "Appointeren", APPOINT),
            new Stage("verdelen", "Verdelen", NAMES),
            new Stage("wensen", "Wensen uitgevraagd?", PROFORMA),
            new Stage("griffier", "Voorbereid door griffier", ALL),
            new Stage("zelfvoorbereid", "Zelf voorbereid", ALL),
            new Stage("behandeld", "Behandeld op zitting", ALL),
            new Stage("uitspraak", "Wie doet uitspraak", ONE_NAME),
            new Stage("vonnis", "Vonnis gemaakt door griffier", VONNIS),
            new Stage("pv", "PV gemaakt door griffier", PROFORMA),
            new Stage("jongste", "Nagekeken door jongste", VONNIS),
            new Stage("oudste", "Nagekeken door oudste", VONNIS),
            new Stage("zelfnagekeken", "Zelf nagekeken", ALL),
            new Stage("definitief", "Definitief gemaakt", ALL),
            new Stage("uitgesproken", "Uitgesproken", VONNIS),
            new Stage("gepubliceerd", "Gepubliceerd", VONNIS),
    };

    /** Korte afvinklijst voor PR, PR gedetineerd en Kanton. */
    static final Stage[] SIMPLE = {
            new Stage("appointering", "Appointering ontvangen", SINGLE),
            new Stage("checknotitie", "Griffier check notitie", SINGLE),
            new Stage("grvoorbereid", "Griffier voorbereid", SINGLE),
            new Stage("zelfvoorbereid", "Zelf voorbereid", SINGLE),
            new Stage("amvontvangen", "AMV's ontvangen", SINGLE),
            new Stage("pvontvangen", "PV's ontvangen", SINGLE),
            new Stage("amvnagekeken", "AMV's nagekeken", SINGLE),
            new Stage("pvnagekeken", "PV's nagekeken", SINGLE),
            new Stage("getekend", "Getekend", SINGLE),
            new Stage("ingeleverd", "Ingeleverd", SINGLE),
    };

    static boolean isSimple(JSONObject z) {
        return !z.optString("soort").trim().isEmpty();
    }

    static Stage[] list(JSONObject z) {
        return isSimple(z) ? SIMPLE : LIST;
    }

    static boolean applies(Stage s, JSONObject zaak) {
        if (s.type == VONNIS) return zaak.optBoolean("inh");
        if (s.type == PROFORMA) return !zaak.optBoolean("inh");
        return true;
    }

    static String key(Stage s, int zaakIndex) {
        return s.id + ":" + zaakIndex;
    }

    /** {klaar, totaal} voor één stadium. */
    static int[] count(Stage s, JSONObject z) {
        JSONArray zaken = z.optJSONArray("zaken");
        JSONObject checks = z.optJSONObject("checks");
        if (zaken == null) zaken = new JSONArray();
        if (checks == null) checks = new JSONObject();
        int done = 0, total = 0;
        switch (s.type) {
            case SINGLE:
                total = 1;
                if (checks.optBoolean(s.id)) done = 1;
                break;
            case APPOINT:
                total = 1;
                if (zaken.length() > 0) done = 1;
                break;
            case ONE_NAME:
                // Uitspraak alleen als er minstens één inhoudelijke zaak is
                boolean anyInh = false;
                for (int i = 0; i < zaken.length(); i++) if (zaken.optJSONObject(i).optBoolean("inh")) anyInh = true;
                if (!anyInh) break;
                total = 1;
                if (!z.optString("uitspraak").trim().isEmpty()) done = 1;
                break;
            case NAMES:
                for (int i = 0; i < zaken.length(); i++) {
                    total++;
                    if (!zaken.optJSONObject(i).optString("naam").trim().isEmpty()) done++;
                }
                break;
            default:
                for (int i = 0; i < zaken.length(); i++) {
                    if (!applies(s, zaken.optJSONObject(i))) continue;
                    total++;
                    if (checks.optBoolean(key(s, i))) done++;
                }
        }
        return new int[]{done, total};
    }

    /** {klaar, totaal} voor de hele zitting. */
    static int[] countAll(JSONObject z) {
        int d = 0, t = 0;
        for (Stage s : list(z)) {
            int[] c = count(s, z);
            d += c[0];
            t += c[1];
        }
        return new int[]{d, t};
    }

    /** Eerste stadium dat nog niet af is, of null als alles klaar is. */
    static Stage next(JSONObject z) {
        for (Stage s : list(z)) {
            int[] c = count(s, z);
            if (c[1] > 0 && c[0] < c[1]) return s;
        }
        return null;
    }
}
