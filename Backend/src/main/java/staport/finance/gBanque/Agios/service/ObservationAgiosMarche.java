package staport.finance.gBanque.Agios.service;

import staport.finance.gBanque.Agios.enums.TypeAgios;

import java.util.List;

/**
 * Observation d'un agios de marché ou d'une fusion (décision HMAYDA du 04/12/2026) : type, marché(s) et période, sans
 * numéro d'agios. « Droits Constatés – Marché HZ/18/2025 – T4 2026 », « Factoring – Marchés M-1, M-2 – 11/2026 ».
 * La migration V113 applique la même forme aux agios existants.
 */
final class ObservationAgiosMarche {

    private static final int OBSERVATION_MAX = 500;

    private ObservationAgiosMarche() {}

    static String pour(TypeAgios type, String periodicite, Integer periodeNumero, Integer annee, List<String> numerosMarches) {
        String periode = "MENSUEL".equals(periodicite)
                ? String.format("%02d/%d", periodeNumero, annee)
                : "T" + periodeNumero + " " + annee;
        String debut = type.getLibelle() + " – " + (numerosMarches.size() > 1 ? "Marchés " : "Marché ");
        String fin = " – " + periode;
        String marches = String.join(", ", numerosMarches);
        int place = OBSERVATION_MAX - debut.length() - fin.length();
        // Liste de marchés trop longue : elle est raccourcie, la période reste lisible en fin d'observation.
        return debut + (marches.length() <= place ? marches : marches.substring(0, place - 1) + "…") + fin;
    }
}
