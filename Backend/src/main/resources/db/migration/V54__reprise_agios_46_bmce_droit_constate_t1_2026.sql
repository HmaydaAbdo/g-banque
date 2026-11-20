-- Reprise Finance : agios 46 BMCE, droit constaté du T1 2026 (calcul 65) — un principal par type et par période.
-- Agios 46 (1711.64 DH, débité le 10/04/2026, valeur 01/04, rapprochement 30, transaction 2065) :
--   facturé 1711.64 DH, calculé 33425.14 DH (HT 30386.39 + TVA 3038.75), écart −31 713,50 DH (Bénéfique), conservé (décision HMAYDA 20/11/2026).
--   La TVA de la transaction (155.60) est conservée telle quelle.
-- Le détail journalier du calcul 65 est rattaché à l'agios 46, puis la période calculée 65 (encore ouverte) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios droit constaté BMCE – T1 2026';
    obs CONSTANT TEXT := 'Agios du droit constaté BMCE du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 10/04/2026 (valeur 01/04/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=46) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=46 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=2065 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=65 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=2065 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=30
        JOIN agios_trimestriel p ON p.id=65
        WHERE a.id=46 AND a.banque_id=2 AND a.status='PAYE' AND a.montant=1711.64
          AND a.date_operation='2026-04-10' AND a.date_valeur='2026-04-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=2 AND t.rapprochement_id=30 AND t.debit=1711.64 AND t.credit=0 AND t.tva_deductible=155.60
          AND t.date_operations='2026-04-10' AND t.date_valeur='2026-04-01'
          AND r.banque_id=2 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=46)=1
          AND p.banque_id=2 AND p.type_agios='DROIT_CONSTATE' AND p.annee=2026 AND p.trimestre=1
          AND p.statut='OUVERT' AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=33425.14
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V54 : agios 46, transaction 2065 ou calcul 65 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=65;
    UPDATE agios_journalier SET agios_id=46, trimestre_id=NULL WHERE trimestre_id=65;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=46) <> nb_lignes THEN
        RAISE EXCEPTION 'V54 : lignes journalières de l''agios 46 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=65;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=2065;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=33425.14, montant_facture=1711.64, libelle=lib, observation=obs
    WHERE id=46;
END $$;
