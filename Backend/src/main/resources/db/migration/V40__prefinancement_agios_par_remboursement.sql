-- Agios de préfinancement facturés par remboursement (règle Finance, BMCI) :
--  * la banque porte un mode de facturation (TRIMESTRIEL par défaut, PAR_REMBOURSEMENT pour BMCI) ;
--  * un agios individuel est rattaché à chaque remboursement (prefinancement_id) ; son taux annuel (taux_annuel,
--    ex-taux_escompte, partagé avec l'escompte LCN) sert à son calcul : montant remboursé × taux × jours / 36000,
--    jours = date du remboursement (incluse) − date de la dernière opération payée du marché (exclue) ;
--  * reprise des agios 10, 22 et 109 (marché Guercif-Nador) : tous du 1er trimestre 2026 par date de remboursement ;
--  * le calcul trimestriel de BMCI (périodes 31, 58, 77 et leur détail journalier) est supprimé.
-- Pas de révision Envers SQL (décision V21/V22).
ALTER TABLE banque ADD COLUMN mode_agios_prefinancement varchar(30) NOT NULL DEFAULT 'TRIMESTRIEL';
ALTER TABLE banque ADD CONSTRAINT ck_banque_mode_agios_prefinancement
    CHECK (mode_agios_prefinancement IN ('TRIMESTRIEL','PAR_REMBOURSEMENT'));
ALTER TABLE banque_aud ADD COLUMN mode_agios_prefinancement varchar(30);

ALTER TABLE agios RENAME COLUMN taux_escompte TO taux_annuel;
ALTER TABLE agios_aud RENAME COLUMN taux_escompte TO taux_annuel;
ALTER TABLE agios ADD COLUMN prefinancement_id bigint REFERENCES prefinancement(id);
ALTER TABLE agios_aud ADD COLUMN prefinancement_id bigint;
CREATE UNIQUE INDEX uk_agios_prefinancement_id ON agios(prefinancement_id) WHERE prefinancement_id IS NOT NULL;

ALTER TABLE agios DROP CONSTRAINT ck_agios_reprise_complete;
ALTER TABLE agios ADD CONSTRAINT ck_agios_reprise_complete CHECK ((
    (type_agios IS NULL AND periodicite IS NULL AND periode_numero IS NULL AND annee IS NULL
        AND montant_calcule IS NULL AND montant_facture IS NULL AND lcn_id IS NULL AND prefinancement_id IS NULL
        AND taux_annuel IS NULL AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL)
    OR
    (type_agios IN ('FACILITE_CAISSE','PREFINANCEMENT','DROIT_CONSTATE','FACTORING')
        AND periodicite IS NOT NULL AND periode_numero IS NOT NULL AND annee IS NOT NULL
        AND montant_calcule IS NOT NULL AND lcn_id IS NULL AND prefinancement_id IS NULL AND taux_annuel IS NULL
        AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL
        AND ((type_agios='FACTORING' AND periodicite='MENSUEL' AND periode_numero BETWEEN 1 AND 12)
            OR (type_agios IN ('FACILITE_CAISSE','PREFINANCEMENT','DROIT_CONSTATE')
                AND periodicite='TRIMESTRIEL' AND periode_numero BETWEEN 1 AND 4)))
    OR
    (type_agios='ESCOMPTE_LCN' AND periodicite='PAR_LCN' AND periode_numero IS NULL
        AND annee IS NOT NULL AND lcn_id IS NOT NULL AND prefinancement_id IS NULL AND taux_annuel IS NOT NULL
        AND taux_annuel>=0 AND montant_calcule_ht IS NOT NULL
        AND ((montant_facture IS NULL AND montant_calcule IS NULL AND taux_tva_calcul IS NULL)
            OR (montant_facture IS NOT NULL AND montant_calcule IS NOT NULL
                AND taux_tva_calcul BETWEEN 0 AND 100)))
    OR
    (type_agios='PREFINANCEMENT' AND periodicite='PAR_REMBOURSEMENT' AND periode_numero IS NULL
        AND annee IS NOT NULL AND prefinancement_id IS NOT NULL AND lcn_id IS NULL AND taux_annuel IS NOT NULL
        AND taux_annuel>=0 AND montant_calcule_ht IS NOT NULL
        AND ((montant_facture IS NULL AND montant_calcule IS NULL AND taux_tva_calcul IS NULL)
            OR (montant_facture IS NOT NULL AND montant_calcule IS NOT NULL
                AND taux_tva_calcul BETWEEN 0 AND 100)))
) IS TRUE);

DO $$
DECLARE
    r RECORD;
    depart DATE;
    jours INTEGER;
    ht NUMERIC(19,2);
    tva NUMERIC(19,2);
    taux CONSTANT NUMERIC := 5.5;
    nom_banque TEXT;
    nom_marche TEXT;
    libelle_agios TEXT;
    observation_agios TEXT;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id IN (10,22,109)) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (10,22,109) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE transaction_source='AGIOS' AND referent IN (10,22,109) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (31,58,77) ORDER BY id FOR UPDATE;

    -- État source attendu : trois agios BMCI du marché Guercif-Nador, une transaction chacun, rapprochements clôturés.
    IF (SELECT count(*) FROM agios a
            JOIN transaction t ON t.transaction_source='AGIOS' AND t.referent=a.id AND t.banque_id=3
            JOIN rapprochement rp ON rp.id=t.rapprochement_id AND rp.banque_id=3 AND rp.statut='CLOTURE_DEFINITIVE'
        WHERE a.banque_id=3 AND a.status='PAYE' AND t.credit=0 AND t.debit=a.montant
          AND ((a.id=10 AND t.id=468 AND a.montant=39469.20 AND a.type_agios='PREFINANCEMENT'
                  AND a.periodicite='TRIMESTRIEL' AND a.periode_numero=4 AND a.annee=2025
                  AND a.montant_calcule=39469.20 AND a.montant_facture=39469.20)
            OR (a.id=109 AND t.id=6084 AND a.montant=13376.45 AND a.type_agios IS NULL)
            OR (a.id=22 AND t.id=1306 AND a.montant=8950.86 AND a.type_agios IS NULL))) <> 3
       OR (SELECT count(*) FROM transaction WHERE transaction_source='AGIOS' AND referent IN (10,22,109)) <> 3 THEN
        RAISE EXCEPTION 'V40 : état source des agios 10, 22 ou 109 divergent, reprise annulée';
    END IF;

    IF (SELECT count(*) FROM agios_trimestriel WHERE banque_id=3 AND type_agios='PREFINANCEMENT') <> 3
       OR (SELECT count(*) FROM agios_trimestriel WHERE id IN (31,58,77) AND banque_id=3 AND type_agios='PREFINANCEMENT'
              AND statut='OUVERT' AND agios_definitif_id IS NULL) <> 3
       OR EXISTS (SELECT 1 FROM agios_journalier WHERE agios_id IS NOT NULL AND banque_id=3 AND type_agios='PREFINANCEMENT') THEN
        RAISE EXCEPTION 'V40 : calculs trimestriels du préfinancement BMCI inattendus, reprise annulée';
    END IF;

    SELECT nom INTO nom_banque FROM banque WHERE id=3;

    -- (agios, remboursement, jours attendus, intérêts HT attendus) : le calcul doit retomber sur ces valeurs.
    FOR r IN SELECT * FROM (VALUES
            (10, 31, 41, 34212.21, 468),
            (109, 34, 20, 12160.39, 6084),
            (22, 36, 26, 8137.15, 1306)) AS v(agios_id, prefi_id, jours_attendus, ht_attendu, transaction_id) ORDER BY 1
    LOOP
        SELECT m.nom INTO nom_marche
        FROM prefinancement p JOIN marches m ON m.id=p.marche_id
        WHERE p.id=r.prefi_id AND p.type='REMBOURSEMENT' AND p.status='PAYE' AND m.id=2 AND m.banque_id=3;
        IF nom_marche IS NULL THEN
            RAISE EXCEPTION 'V40 : remboursement % introuvable ou hors marché Guercif-Nador, reprise annulée', r.prefi_id;
        END IF;
        SELECT max(x.date_valeur) INTO depart
        FROM prefinancement x, prefinancement p
        WHERE p.id=r.prefi_id AND x.marche_id=p.marche_id AND x.status='PAYE' AND x.date_valeur < p.date_valeur;
        SELECT p.date_valeur - depart, round(p.montant * taux * (p.date_valeur - depart) / 36000, 2)
          INTO jours, ht FROM prefinancement p WHERE p.id=r.prefi_id;
        IF jours <> r.jours_attendus OR ht <> r.ht_attendu THEN
            RAISE EXCEPTION 'V40 : calcul du remboursement % divergent (% jours, % HT), reprise annulée', r.prefi_id, jours, ht;
        END IF;
        tva := round(ht * 10 / 100, 2);

        SELECT 'Agios préfinancement ' || nom_banque || ' – remboursement du ' || to_char(p.date_valeur, 'DD/MM/YYYY') || ' – ' || nom_marche,
               'Agios du remboursement de préfinancement du ' || to_char(p.date_valeur, 'DD/MM/YYYY')
                   || ' (' || replace(to_char(p.montant, 'FM999999999990.00'), '.', ',') || ' DH, marché ' || m.numero || ' – ' || m.nom
                   || ', ' || jours || ' jours du ' || to_char(depart + 1, 'DD/MM/YYYY') || ' au ' || to_char(p.date_valeur, 'DD/MM/YYYY') || ')'
          INTO libelle_agios, observation_agios
        FROM prefinancement p JOIN marches m ON m.id=p.marche_id WHERE p.id=r.prefi_id;

        UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='PAR_REMBOURSEMENT', periode_numero=NULL, annee=2026,
            prefinancement_id=r.prefi_id, taux_annuel=taux, taux_tva_calcul=10, montant_calcule_ht=ht,
            montant_calcule=ht + tva, montant_facture=montant,
            libelle=libelle_agios, observation=observation_agios
        WHERE id=r.agios_id;
        UPDATE transaction SET libelle=libelle_agios, observation=observation_agios WHERE id=r.transaction_id;
    END LOOP;

    DELETE FROM agios_journalier WHERE trimestre_id IN (31,58,77);
    DELETE FROM agios_trimestriel WHERE id IN (31,58,77);
    UPDATE banque SET mode_agios_prefinancement='PAR_REMBOURSEMENT' WHERE id=3;
END $$;
