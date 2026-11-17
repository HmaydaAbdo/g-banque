-- Reprise Finance : agios 24 CIH, droits constatés du T1 2026 (calcul 68) — un agios par type et par période.
-- Agios 24 (9 987,66 DH, débité le 31/03/2026 dans le rapprochement 22, transaction 1592) :
--   facturé 9 987,66 DH, calculé 10 701,15 DH, écart −713,49 DH (Bénéfique).
--   Règle de calcul inchangée (décision HMAYDA 17/11/2026) : jours de déblocage et de remboursement inclus ;
--   la banque a facturé 14 jours au lieu des 15 calculés, l'écart est assumé.
-- Le détail journalier du calcul 68 est rattaché à l'agios 24, puis la période calculée 68 est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios droits constatés CIH – T1 2026';
    obs CONSTANT TEXT := 'Agios des droits constatés CIH du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 31/03/2026';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=24) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=24 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=1592 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=68 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1592 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=22
        JOIN agios_trimestriel p ON p.id=68
        WHERE a.id=24 AND a.banque_id=8 AND a.status='PAYE' AND a.montant=9987.66
          AND a.date_operation='2026-03-31' AND a.date_valeur='2026-03-31'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=8 AND t.rapprochement_id=22 AND t.debit=9987.66 AND t.credit=0 AND t.tva_deductible=907.97
          AND t.date_operations='2026-03-31' AND t.date_valeur='2026-03-31'
          AND r.banque_id=8 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=24)=1
          AND p.banque_id=8 AND p.type_agios='DROIT_CONSTATE' AND p.annee=2026 AND p.trimestre=1
          AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=10701.15
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V41 : agios 24, transaction 1592 ou calcul 68 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=68;
    UPDATE agios_journalier SET agios_id=24, trimestre_id=NULL WHERE trimestre_id=68;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=24) <> nb_lignes THEN
        RAISE EXCEPTION 'V41 : lignes journalières de l''agios 24 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=68;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=1592;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=10701.15, montant_facture=9987.66, libelle=lib, observation=obs
    WHERE id=24;
END $$;
