-- GBAN-19 (lot LCN) : le calculé des agios individuels (escompte LCN, préfinancement par remboursement) est le TTC dès la
-- création, avec la TVA par défaut de 10 % tant que le taux réel n'est pas saisi au rapprochement.
-- Décision HMAYDA 21/11/2026 : le calculé TTC est celui qui compte (prévisions, écart = facturé − calculé).
-- 1. La contrainte ck_agios_reprise_complete exige désormais, pour un agios individuel, un calculé et un taux de TVA de calcul
--    renseignés, avec ou sans facturé (avant : tous les trois vides tant que l'agios n'était pas facturé).
-- 2. Les agios individuels prévus sans calculé reçoivent leur calculé TTC (HT + TVA 10 %) ; le montant prend la même valeur.
-- 3. Les LCN à l'escompte 275 (n° 9637778) et 276 (n° 9637781), réglées sans agios, reçoivent leur agios prévu en attente de
--    rapprochement : taux de leur ligne, jours = échéance − valeur + 1, HT = montant × taux × jours / 36000, TTC à 10 %,
--    date d'émission = date de création.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    l RECORD;
    jours INTEGER;
    ht NUMERIC(19,2);
    tva NUMERIC(19,2);
BEGIN
    IF EXISTS (SELECT 1 FROM agios WHERE (lcn_id IS NOT NULL OR prefinancement_id IS NOT NULL)
                 AND status = 'PREVU' AND (montant_facture IS NOT NULL OR taux_tva_calcul IS NOT NULL
                      OR (montant_calcule IS NOT NULL))) THEN
        RAISE EXCEPTION 'V89 : un agios individuel prévu porte déjà un calculé, un facturé ou une TVA, migration annulée';
    END IF;

    ALTER TABLE agios DROP CONSTRAINT IF EXISTS ck_agios_reprise_complete;

    UPDATE agios
       SET taux_tva_calcul = 10,
           montant_calcule = montant_calcule_ht + round(montant_calcule_ht * 10 / 100, 2),
           montant = montant_calcule_ht + round(montant_calcule_ht * 10 / 100, 2)
     WHERE (lcn_id IS NOT NULL OR prefinancement_id IS NOT NULL)
       AND status = 'PREVU' AND montant_facture IS NULL AND montant_calcule IS NULL;

    FOR l IN
        SELECT lcn.id, lcn.numero, lcn.banque_id, lcn.montant, lcn.date_valeur, lcn.date_echeance, f.taux, b.nom AS banque_nom
          FROM lcns lcn
          JOIN ligne_fonctionnelle f ON f.id = lcn.ligne_fonctionnelle_id
          JOIN banque b ON b.id = lcn.banque_id
         WHERE (lcn.id, lcn.numero) IN ((275, '9637778'), (276, '9637781'))
           AND lcn.nature_lcn = 'ESCOMPTE' AND lcn.statut = 'REGLE'
           AND lcn.date_valeur IS NOT NULL AND f.taux IS NOT NULL
           AND NOT EXISTS (SELECT 1 FROM agios a WHERE a.lcn_id = lcn.id)
         ORDER BY lcn.id
    LOOP
        jours := (l.date_echeance - l.date_valeur) + 1;
        ht := round(l.montant * l.taux * jours / 36000, 2);
        tva := round(ht * 10 / 100, 2);
        INSERT INTO agios (banque_id, status, montant, libelle, observation, type_agios, periodicite, annee, lcn_id,
                           taux_annuel, taux_tva_calcul, montant_calcule_ht, montant_calcule, date_emission)
        VALUES (l.banque_id, 'PREVU', ht + tva,
                'Agios escompte LCN n° ' || l.numero || ' – ' || l.banque_nom,
                'Agios de l''escompte de la LCN n° ' || l.numero || ' ('
                    || replace(replace(replace(to_char(l.montant, 'FM999,999,999.00'), ',', '#'), '.', ','), '#', ' ')
                    || ' DH, du ' || to_char(l.date_valeur, 'DD/MM/YYYY') || ' au ' || to_char(l.date_echeance, 'DD/MM/YYYY') || ')',
                'ESCOMPTE_LCN', 'PAR_LCN', EXTRACT(YEAR FROM l.date_valeur)::INTEGER, l.id,
                l.taux, 10, ht, ht + tva, current_date);
    END LOOP;

    ALTER TABLE agios ADD CONSTRAINT ck_agios_reprise_complete CHECK ((
        agios_principal_id IS NULL AND (
            (type_agios IS NULL AND periodicite IS NULL AND periode_numero IS NULL AND annee IS NULL
                AND montant_calcule IS NULL AND montant_facture IS NULL AND lcn_id IS NULL AND prefinancement_id IS NULL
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
