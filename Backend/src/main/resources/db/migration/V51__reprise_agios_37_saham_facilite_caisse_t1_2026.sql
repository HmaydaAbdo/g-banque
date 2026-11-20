-- Reprise Finance : agios 37 SAHAM, facilité de caisse du T1 2026 (calcul 4) — un principal par type et par période.
-- Agios 37 (18 046,36 DH, débité le 31/03/2026 (valeur 01/04) dans le rapprochement 28, transaction 1877) :
--   facturé 18 046,36 DH, calculé 18 047,48 DH (HT 16 406,72 + TVA 1 640,76), écart −1,12 DH (Bénéfique).
--   La TVA de la transaction (1 640,58) est conservée telle quelle.
-- Le détail journalier du calcul 4 est rattaché à l'agios 37, puis la période calculée 4 (clôturée) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios facilité de caisse SAHAM – T1 2026';
    obs CONSTANT TEXT := 'Agios de la facilité de caisse SAHAM du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 31/03/2026 (valeur 01/04/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=37) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=37 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=1877 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=4 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1877 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=28
        JOIN agios_trimestriel p ON p.id=4
        WHERE a.id=37 AND a.banque_id=5 AND a.status='PAYE' AND a.montant=18046.36
          AND a.date_operation='2026-03-31' AND a.date_valeur='2026-04-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=5 AND t.rapprochement_id=28 AND t.debit=18046.36 AND t.credit=0 AND t.tva_deductible=1640.58
          AND t.date_operations='2026-03-31' AND t.date_valeur='2026-04-01'
          AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=37)=1
          AND p.banque_id=5 AND p.type_agios='FACILITE_CAISSE' AND p.annee=2026 AND p.trimestre=1
          AND p.statut='CLOTURE' AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=18047.48
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V51 : agios 37, transaction 1877 ou calcul 4 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=4;
    UPDATE agios_journalier SET agios_id=37, trimestre_id=NULL WHERE trimestre_id=4;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=37) <> nb_lignes THEN
        RAISE EXCEPTION 'V51 : lignes journalières de l''agios 37 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=4;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=1877;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=18047.48, montant_facture=18046.36, libelle=lib, observation=obs
    WHERE id=37;
END $$;
