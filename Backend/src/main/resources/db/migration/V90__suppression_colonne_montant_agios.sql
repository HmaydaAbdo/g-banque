-- GBAN-46 : suppression de la colonne agios.montant. Un agios n'a plus que deux montants : le calculé (TTC, il alimente les
-- prévisions et s'arrête au rapprochement) et le facturé (saisi au rapprochement) ; l'écart se déduit (facturé − calculé).
-- Décision HMAYDA 21/11/2026. Détails :
--   - un agios prévu est valorisé par son calculé, un agios payé par son facturé ; la valeur de `montant` d'un agios prévu
--     (ex. 291 790,35 de l'agios 120) n'est pas conservée : le calculé fait foi ;
--   - une saisie manuelle (agios sans type) porte son montant dans le facturé : les saisies existantes sont reprises de
--     leur montant et la contrainte l'autorise désormais ;
--   - la charge fixe n°15 (« AGIOS UTILISATION LIGNE ASMN FACTORING », montant fixe) disparaît avec le type AGIOS des charges
--     fixes : le factoring est calculé chaque nuit ;
--   - la vue v_recapitulatif_encours est supprimée le temps du changement, puis recréée par sa migration répétable
--     (valeur = facturé s'il existe, sinon calculé).
-- Pas de révision Envers SQL (décision V21/V22) ; la colonne montant de agios_aud reste, elle conserve l'historique.
DO $$
BEGIN
    DROP VIEW IF EXISTS v_recapitulatif_encours;
    ALTER TABLE agios DROP CONSTRAINT IF EXISTS ck_agios_reprise_complete;

    -- Saisies manuelles existantes (sans type, ni calculé, ni facturé) : leur montant devient leur facturé.
    UPDATE agios SET montant_facture = montant WHERE montant_facture IS NULL AND montant_calcule IS NULL;

    IF EXISTS (SELECT 1 FROM agios WHERE status = 'PAYE' AND montant_facture IS NULL) THEN
        RAISE EXCEPTION 'V90 : un agios payé n''a pas de facturé, migration annulée';
    END IF;
    IF EXISTS (SELECT 1 FROM agios WHERE status = 'PAYE' AND montant IS DISTINCT FROM montant_facture) THEN
        RAISE EXCEPTION 'V90 : le montant d''un agios payé diffère de son facturé, migration annulée';
    END IF;

    DELETE FROM charge_fixe_config
     WHERE id = 15 AND type = 'AGIOS' AND libelle = 'AGIOS UTILISATION LIGNE ASMN FACTORING';
    IF EXISTS (SELECT 1 FROM charge_fixe_config WHERE type = 'AGIOS') THEN
        RAISE EXCEPTION 'V90 : une charge fixe de type AGIOS subsiste, migration annulée';
    END IF;
    ALTER TABLE charge_fixe_config DROP CONSTRAINT IF EXISTS charge_fixe_config_type_check;
    ALTER TABLE charge_fixe_config ADD CONSTRAINT charge_fixe_config_type_check
        CHECK (type IN ('FRAIS_BANCAIRE', 'IMPOT_TAXE', 'PRELEVEMENT'));

    ALTER TABLE agios DROP COLUMN montant;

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
        agios_principal_id IS NOT NULL AND type_agios IN ('FACILITE_CAISSE', 'PREFINANCEMENT', 'DROIT_CONSTATE')
        AND periodicite = 'TRIMESTRIEL' AND periode_numero BETWEEN 1 AND 4 AND annee IS NOT NULL
        AND montant_calcule IS NULL AND montant_facture IS NOT NULL AND lcn_id IS NULL AND prefinancement_id IS NULL
        AND taux_annuel IS NULL AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL
    ) IS TRUE);
END $$;
