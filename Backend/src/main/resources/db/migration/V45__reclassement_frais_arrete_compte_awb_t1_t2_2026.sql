-- Groupe 1 : forfaits d'arrêté de compte AWB (4 × 110,00 DH par trimestre) saisis à tort comme agios en T1 et T2 2026.
-- Ce ne sont pas des agios (aucun calcul) : ce sont des frais bancaires, comme en T4 2025 et en T3 2026.
-- Agios 29 à 32 (T1, débit du 08/04/2026, rapprochement 25) et 69 à 72 (T2, débit du 14/07/2026, rapprochement 51) :
--   pour chacun, création d'un frais bancaire identique (montant, dates, statut), repointage de la transaction
--   (source AGIOS → FRAIS_BANCAIRE, id, montants, TVA, dates et rapprochement inchangés), suppression de l'agios.
-- Les totaux débit/crédit/TVA des rapprochements 25 et 51 sont vérifiés identiques avant/après.
-- TVA historique conservée telle quelle (10,00 par ligne en T1, 0,00 en T2).
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    ligne RECORD;
    nouveau_id BIGINT;
    lib TEXT;
    obs TEXT;
    total_avant NUMERIC;
    total_apres NUMERIC;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id IN (29,30,31,32,69,70,71,72)) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (29,30,31,32,69,70,71,72) FOR UPDATE;
    PERFORM id FROM transaction WHERE transaction_source='AGIOS' AND referent IN (29,30,31,32,69,70,71,72) FOR UPDATE;

    IF (SELECT count(*) FROM agios a
        JOIN transaction t ON t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        WHERE a.id IN (29,30,31,32,69,70,71,72) AND a.banque_id=1 AND a.status='PAYE' AND a.montant=110
          AND a.type_agios IS NULL AND a.lcn_id IS NULL AND a.prefinancement_id IS NULL
          AND t.banque_id=1 AND t.debit=110 AND t.credit=0 AND r.statut='CLOTURE_DEFINITIVE'
          AND ((a.id BETWEEN 29 AND 32 AND r.id=25 AND a.date_operation='2026-04-08')
            OR (a.id BETWEEN 69 AND 72 AND r.id=51 AND a.date_operation='2026-07-14'))) <> 8
       OR (SELECT count(*) FROM transaction WHERE transaction_source='AGIOS' AND referent IN (29,30,31,32,69,70,71,72)) <> 8 THEN
        RAISE EXCEPTION 'V45 : agios 29 à 32 / 69 à 72 ou leurs transactions divergents, reclassement annulé';
    END IF;

    SELECT sum(debit) + sum(credit) + sum(tva_deductible) + sum(tva_collectee) INTO total_avant
    FROM transaction WHERE rapprochement_id IN (25,51);

    FOR ligne IN SELECT * FROM agios WHERE id IN (29,30,31,32,69,70,71,72) ORDER BY id LOOP
        IF ligne.id <= 32 THEN
            lib := 'Frais arrêté de compte AWB – T1 2026';
            obs := 'Frais d''arrêté de compte AWB du 1er trimestre 2026, débités le 08/04/2026';
        ELSE
            lib := 'Frais arrêté de compte AWB – T2 2026';
            obs := 'Frais d''arrêté de compte AWB du 2ème trimestre 2026, débités le 14/07/2026';
        END IF;

        INSERT INTO frais_bancaire(date_emission, date_operation, date_valeur, montant, banque_id, status, libelle, observation)
        VALUES (ligne.date_emission, ligne.date_operation, ligne.date_valeur, ligne.montant, ligne.banque_id, ligne.status, lib, obs)
        RETURNING id INTO nouveau_id;

        UPDATE transaction SET transaction_source='FRAIS_BANCAIRE', referent=nouveau_id,
            libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP
        WHERE transaction_source='AGIOS' AND referent=ligne.id;

        DELETE FROM agios WHERE id=ligne.id;
    END LOOP;

    SELECT sum(debit) + sum(credit) + sum(tva_deductible) + sum(tva_collectee) INTO total_apres
    FROM transaction WHERE rapprochement_id IN (25,51);
    IF total_avant <> total_apres THEN
        RAISE EXCEPTION 'V45 : totaux des rapprochements 25 et 51 modifiés, reclassement annulé';
    END IF;
END $$;
