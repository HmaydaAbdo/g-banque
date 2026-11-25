-- V102 — GBAN-70 : Crédit spot, étape 4 — les agios des remboursements de crédit spot.
--
-- Objectif        : un agios individuel est rattaché à chaque remboursement payé d'un crédit spot
--                   (remboursement_credit_spot_id), de type CREDIT_SPOT et de périodicité PAR_REMBOURSEMENT. Son calcul
--                   (montant remboursé réparti sur les déblocages payés dans l'ordre de leurs dates de valeur, au taux du
--                   crédit) est fait par l'application ; la contrainte de cohérence des agios accepte ce nouveau type,
--                   et ses compléments.
-- Tables          : agios et agios_aud (une colonne neuve) ; agios (index unique partiel et contrainte
--                   ck_agios_reprise_complete remplacée à l'identique, plus la branche CREDIT_SPOT).
-- Impact données  : aucun — aucune ligne existante n'est lue ni modifiée ; aucun agios n'est créé pour les
--                   remboursements déjà payés (décision HMAYDA : les laisser tels quels). Pas de révision Envers SQL
--                   (décision V21/V22).
--
-- Contrôle (après exécution) :
--   SELECT count(*) FROM agios WHERE remboursement_credit_spot_id IS NOT NULL;   -- 0
--   SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = 'ck_agios_reprise_complete';   -- contient CREDIT_SPOT
ALTER TABLE agios ADD COLUMN remboursement_credit_spot_id bigint REFERENCES remboursement_credit_spot(id);
ALTER TABLE agios_aud ADD COLUMN remboursement_credit_spot_id bigint;
CREATE UNIQUE INDEX uk_agios_remboursement_credit_spot_id ON agios(remboursement_credit_spot_id)
    WHERE remboursement_credit_spot_id IS NOT NULL;

DO $$
BEGIN
    ALTER TABLE agios DROP CONSTRAINT IF EXISTS ck_agios_reprise_complete;

    ALTER TABLE agios ADD CONSTRAINT ck_agios_reprise_complete CHECK ((
        agios_principal_id IS NULL AND (
            (type_agios IS NULL AND periodicite IS NULL AND periode_numero IS NULL AND annee IS NULL
                AND montant_calcule IS NULL AND montant_facture IS NOT NULL AND lcn_id IS NULL AND prefinancement_id IS NULL
                AND remboursement_credit_spot_id IS NULL
                AND taux_annuel IS NULL AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL)
            OR (type_agios IN ('FACILITE_CAISSE', 'PREFINANCEMENT', 'DROIT_CONSTATE', 'FACTORING')
                AND periodicite IS NOT NULL AND periode_numero IS NOT NULL AND annee IS NOT NULL AND montant_calcule IS NOT NULL
                AND lcn_id IS NULL AND prefinancement_id IS NULL AND remboursement_credit_spot_id IS NULL
                AND taux_annuel IS NULL AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL
                AND ((type_agios = 'FACTORING' AND periodicite = 'MENSUEL' AND periode_numero BETWEEN 1 AND 12)
                     OR (type_agios IN ('FACILITE_CAISSE', 'PREFINANCEMENT', 'DROIT_CONSTATE')
                         AND periodicite = 'TRIMESTRIEL' AND periode_numero BETWEEN 1 AND 4)))
            OR (type_agios = 'ESCOMPTE_LCN' AND periodicite = 'PAR_LCN' AND periode_numero IS NULL AND annee IS NOT NULL
                AND lcn_id IS NOT NULL AND prefinancement_id IS NULL AND remboursement_credit_spot_id IS NULL
                AND taux_annuel IS NOT NULL AND taux_annuel >= 0
                AND montant_calcule_ht IS NOT NULL AND montant_calcule IS NOT NULL
                AND taux_tva_calcul IS NOT NULL AND taux_tva_calcul BETWEEN 0 AND 100)
            OR (type_agios = 'PREFINANCEMENT' AND periodicite = 'PAR_REMBOURSEMENT' AND periode_numero IS NULL
                AND annee IS NOT NULL AND prefinancement_id IS NOT NULL AND lcn_id IS NULL
                AND remboursement_credit_spot_id IS NULL
                AND taux_annuel IS NOT NULL AND taux_annuel >= 0
                AND montant_calcule_ht IS NOT NULL AND montant_calcule IS NOT NULL
                AND taux_tva_calcul IS NOT NULL AND taux_tva_calcul BETWEEN 0 AND 100)
            OR (type_agios = 'CREDIT_SPOT' AND periodicite = 'PAR_REMBOURSEMENT' AND periode_numero IS NULL
                AND annee IS NOT NULL AND remboursement_credit_spot_id IS NOT NULL
                AND lcn_id IS NULL AND prefinancement_id IS NULL
                AND taux_annuel IS NOT NULL AND taux_annuel >= 0
                AND montant_calcule_ht IS NOT NULL AND montant_calcule IS NOT NULL
                AND taux_tva_calcul IS NOT NULL AND taux_tva_calcul BETWEEN 0 AND 100)
        )
    ) OR (
        agios_principal_id IS NOT NULL AND annee IS NOT NULL
        AND montant_calcule IS NULL AND montant_facture IS NOT NULL AND lcn_id IS NULL AND prefinancement_id IS NULL
        AND remboursement_credit_spot_id IS NULL
        AND taux_annuel IS NULL AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL
        AND ((type_agios IN ('FACILITE_CAISSE', 'PREFINANCEMENT', 'DROIT_CONSTATE')
                AND periodicite = 'TRIMESTRIEL' AND periode_numero BETWEEN 1 AND 4)
             OR (type_agios = 'FACTORING' AND periodicite = 'MENSUEL' AND periode_numero BETWEEN 1 AND 12)
             OR (type_agios = 'ESCOMPTE_LCN' AND periodicite = 'PAR_LCN' AND periode_numero IS NULL)
             OR (type_agios IN ('PREFINANCEMENT', 'CREDIT_SPOT') AND periodicite = 'PAR_REMBOURSEMENT'
                 AND periode_numero IS NULL))
    ) IS TRUE);
END $$;
