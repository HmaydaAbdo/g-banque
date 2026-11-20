-- Reprise Finance : agios 48 CDM, facilité de caisse du T1 2026 (calcul 3) — un principal par type et par période.
-- Agios 48 (19 941,28 DH, débité le 01/04/2026, rapprochement 32, transaction 2190) :
--   facturé 19 941,28 DH, calculé 20 174,18 DH (HT 18 340,17 + TVA 1 834,01, 90 jours à 5,75 %), écart −232,90 DH (Bénéfique),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (1 812,84) est conservée telle quelle.
-- Le détail journalier du calcul 3 est rattaché à l'agios 48, puis la période calculée 3 (clôturée) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios facilité de caisse CDM – T1 2026';
    obs CONSTANT TEXT := 'Agios de la facilité de caisse CDM du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 01/04/2026';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=48) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=48 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=2190 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=3 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=2190 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=32
        JOIN agios_trimestriel p ON p.id=3
        WHERE a.id=48 AND a.banque_id=4 AND a.status='PAYE' AND a.montant=19941.28
          AND a.date_operation='2026-04-01' AND a.date_valeur='2026-04-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=4 AND t.rapprochement_id=32 AND t.debit=19941.28 AND t.credit=0 AND t.tva_deductible=1812.84
          AND t.date_operations='2026-04-01' AND t.date_valeur='2026-04-01'
          AND r.banque_id=4 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=48)=1
          AND p.banque_id=4 AND p.type_agios='FACILITE_CAISSE' AND p.annee=2026 AND p.trimestre=1
          AND p.statut='CLOTURE' AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=20174.18
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V56 : agios 48, transaction 2190 ou calcul 3 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=3;
    UPDATE agios_journalier SET agios_id=48, trimestre_id=NULL WHERE trimestre_id=3;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=48) <> nb_lignes THEN
        RAISE EXCEPTION 'V56 : lignes journalières de l''agios 48 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=3;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=2190;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=20174.18, montant_facture=19941.28, libelle=lib, observation=obs
    WHERE id=48;
END $$;
