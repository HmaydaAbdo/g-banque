-- Reprise Finance : agios 27 AWB, facilité de caisse du T1 2026 (calcul 1) — un agios par type et par période.
-- Agios 27 (118 207,17 DH, débité le 08/04/2026 dans le rapprochement 25, transaction 1787) :
--   facturé 118 207,17 DH, calculé 122 647,28 DH (HT 111 497,45 + TVA 11 149,83, taux 6,90 % de la ligne),
--   écart −4 440,11 DH (Bénéfique). Le facturé correspond à un taux de 6,65 % (T2 : au centime) ; le taux de la
--   ligne n'est pas modifié ici. Les dates enregistrées par l'application sont conservées.
-- Le détail journalier du calcul 1 est rattaché à l'agios 27, puis la période calculée 1 est supprimée.
-- Les agios 28 à 32 (frais fixes du même arrêté) ne sont pas concernés.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios facilité de caisse AWB – T1 2026';
    obs CONSTANT TEXT := 'Agios de la facilité de caisse AWB du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 08/04/2026';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=27) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=27 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=1787 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=1 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1787 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=25
        JOIN agios_trimestriel p ON p.id=1
        WHERE a.id=27 AND a.banque_id=1 AND a.status='PAYE' AND a.montant=118207.17
          AND a.date_operation='2026-04-08' AND a.date_valeur='2026-04-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=1 AND t.rapprochement_id=25 AND t.debit=118207.17 AND t.credit=0 AND t.tva_deductible=10746.11
          AND t.date_operations='2026-04-08' AND t.date_valeur='2026-04-01'
          AND r.banque_id=1 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=27)=1
          AND p.banque_id=1 AND p.type_agios='FACILITE_CAISSE' AND p.annee=2026 AND p.trimestre=1
          AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=122647.28
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V44 : agios 27, transaction 1787 ou calcul 1 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=1;
    UPDATE agios_journalier SET agios_id=27, trimestre_id=NULL WHERE trimestre_id=1;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=27) <> nb_lignes THEN
        RAISE EXCEPTION 'V44 : lignes journalières de l''agios 27 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=1;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=1787;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=122647.28, montant_facture=118207.17, libelle=lib, observation=obs
    WHERE id=27;
END $$;
