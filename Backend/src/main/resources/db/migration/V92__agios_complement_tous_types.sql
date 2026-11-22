-- GBAN-25 : un complément d'agios peut désormais compléter n'importe quel agios calculé (décision HMAYDA du 22/11/2026).
-- Jusqu'ici la contrainte ne l'acceptait que sur les agios périodiques trimestriels (facilité de caisse, préfinancement,
-- droits constatés). Elle l'accepte aussi sur le factoring (mensuel), l'escompte de LCN (par LCN) et le préfinancement
-- facturé par remboursement. Un complément reprend le type, la périodicité, la période et l'année de son principal ;
-- il ne porte jamais de calculé, ni de lien vers la LCN ou le remboursement (seul son facturé compte). Aucune ligne
-- existante n'est modifiée. Pas de révision Envers SQL (décision V21/V22).
DO $$
BEGIN
    ALTER TABLE agios DROP CONSTRAINT IF EXISTS ck_agios_reprise_complete;

    ALTER TABLE agios ADD CONSTRAINT ck_agios_reprise_complete CHECK ((
        agios_principal_id IS NULL AND (
            (type_agios IS NULL AND periodicite IS NULL AND periode_numero IS NULL AND annee IS NULL
                AND montant_calcule IS NULL AND montant_facture IS NOT NULL AND lcn_id IS NULL AND prefinancement_id IS NULL
                AND taux_annuel IS NULL AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL)
            OR (type_agios IN ('FACILITE_CAISSE', 'PREFINANCEMENT', 'DROIT_CONSTATE', 'FACTORING')
                AND periodicite IS NOT NULL AND periode_numero IS NOT NULL AND annee IS NOT NULL AND montant_calcule IS NOT NULL
                AND lcn_id IS NULL AND prefinancement_id IS NULL AND taux_annuel IS NULL AND taux_tva_calcul IS NULL
                AND montant_calcule_ht IS NULL
                AND ((type_agios = 'FACTORING' AND periodicite = 'MENSUEL' AND periode_numero BETWEEN 1 AND 12)
                     OR (type_agios IN ('FACILITE_CAISSE', 'PREFINANCEMENT', 'DROIT_CONSTATE')
                         AND periodicite = 'TRIMESTRIEL' AND periode_numero BETWEEN 1 AND 4)))
            OR (type_agios = 'ESCOMPTE_LCN' AND periodicite = 'PAR_LCN' AND periode_numero IS NULL AND annee IS NOT NULL
                AND lcn_id IS NOT NULL AND prefinancement_id IS NULL AND taux_annuel IS NOT NULL AND taux_annuel >= 0
                AND montant_calcule_ht IS NOT NULL AND montant_calcule IS NOT NULL
                AND taux_tva_calcul IS NOT NULL AND taux_tva_calcul BETWEEN 0 AND 100)
            OR (type_agios = 'PREFINANCEMENT' AND periodicite = 'PAR_REMBOURSEMENT' AND periode_numero IS NULL
                AND annee IS NOT NULL AND prefinancement_id IS NOT NULL AND lcn_id IS NULL
                AND taux_annuel IS NOT NULL AND taux_annuel >= 0
                AND montant_calcule_ht IS NOT NULL AND montant_calcule IS NOT NULL
                AND taux_tva_calcul IS NOT NULL AND taux_tva_calcul BETWEEN 0 AND 100)
        )
    ) OR (
        agios_principal_id IS NOT NULL AND annee IS NOT NULL
        AND montant_calcule IS NULL AND montant_facture IS NOT NULL AND lcn_id IS NULL AND prefinancement_id IS NULL
        AND taux_annuel IS NULL AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL
        AND ((type_agios IN ('FACILITE_CAISSE', 'PREFINANCEMENT', 'DROIT_CONSTATE')
                AND periodicite = 'TRIMESTRIEL' AND periode_numero BETWEEN 1 AND 4)
             OR (type_agios = 'FACTORING' AND periodicite = 'MENSUEL' AND periode_numero BETWEEN 1 AND 12)
             OR (type_agios = 'ESCOMPTE_LCN' AND periodicite = 'PAR_LCN' AND periode_numero IS NULL)
             OR (type_agios = 'PREFINANCEMENT' AND periodicite = 'PAR_REMBOURSEMENT' AND periode_numero IS NULL))
    ) IS TRUE);
END $$;
