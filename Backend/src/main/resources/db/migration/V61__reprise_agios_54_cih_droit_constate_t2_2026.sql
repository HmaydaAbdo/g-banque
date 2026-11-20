-- Reprise Finance : agios 54 CIH, droit constaté du T2 2026 (calcul 27) — un principal par type et par période.
-- Agios 54 (65 602,80 DH, débité le 30/06/2026, rapprochement 43, transaction 3663) :
--   facturé 65 602,80 DH, calculé 66 286,35 DH (HT 60 259,91 + TVA 6 026,44), écart −683,55 DH (Bénéfique),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (0,00) est conservée telle quelle.
-- Le détail journalier du calcul 27 est rattaché à l'agios 54, puis la période calculée 27 (clôturée) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios droit constaté CIH – T2 2026';
    obs CONSTANT TEXT := 'Agios du droit constaté CIH du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 30/06/2026';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=54) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=54 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3663 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=27 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3663 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=43
        JOIN agios_trimestriel p ON p.id=27
        WHERE a.id=54 AND a.banque_id=8 AND a.status='PAYE' AND a.montant=65602.80
          AND a.date_operation='2026-06-30' AND a.date_valeur='2026-06-30'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=8 AND t.rapprochement_id=43 AND t.debit=65602.80 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-06-30' AND t.date_valeur='2026-06-30'
          AND r.banque_id=8 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=54)=1
          AND p.banque_id=8 AND p.type_agios='DROIT_CONSTATE' AND p.annee=2026 AND p.trimestre=2
          AND p.statut='CLOTURE' AND p.date_debut='2026-04-01' AND p.date_fin='2026-06-30' AND p.total_agios_ttc=66286.35
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V61 : agios 54, transaction 3663 ou calcul 27 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=27;
    UPDATE agios_journalier SET agios_id=54, trimestre_id=NULL WHERE trimestre_id=27;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=54) <> nb_lignes THEN
        RAISE EXCEPTION 'V61 : lignes journalières de l''agios 54 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=27;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3663;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=66286.35, montant_facture=65602.80, libelle=lib, observation=obs
    WHERE id=54;
END $$;
