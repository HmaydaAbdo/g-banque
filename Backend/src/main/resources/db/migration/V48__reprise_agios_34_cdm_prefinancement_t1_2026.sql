-- Reprise Finance : agios 34 CDM, préfinancement du T1 2026 (calcul 79) — un principal par type et par période.
-- Agios 34 (59 562,29 DH, débité le 01/04/2026 dans le rapprochement 32, transaction 1798) :
--   facturé 59 562,29 DH, calculé 59 731,76 DH (HT 54 301,48 + TVA 5 430,28, 90 jours à 5,50 %),
--   écart −169,47 DH (Bénéfique). Calcul recontrôlé sur les lignes journalières : HT identique.
--   La TVA de la transaction (5 414,75) est conservée telle quelle.
-- Le détail journalier du calcul 79 est rattaché à l'agios 34, puis la période calculée 79 (encore ouverte) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios préfinancement CDM – T1 2026';
    obs CONSTANT TEXT := 'Agios du préfinancement CDM du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 01/04/2026';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=34) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=34 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=1798 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=79 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1798 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=32
        JOIN agios_trimestriel p ON p.id=79
        WHERE a.id=34 AND a.banque_id=4 AND a.status='PAYE' AND a.montant=59562.29
          AND a.date_operation='2026-04-01' AND a.date_valeur='2026-04-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=4 AND t.rapprochement_id=32 AND t.debit=59562.29 AND t.credit=0 AND t.tva_deductible=5414.75
          AND t.date_operations='2026-04-01' AND t.date_valeur='2026-04-01'
          AND r.banque_id=4 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=34)=1
          AND p.banque_id=4 AND p.type_agios='PREFINANCEMENT' AND p.annee=2026 AND p.trimestre=1
          AND p.statut='OUVERT' AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=59731.76
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V48 : agios 34, transaction 1798 ou calcul 79 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=79;
    UPDATE agios_journalier SET agios_id=34, trimestre_id=NULL WHERE trimestre_id=79;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=34) <> nb_lignes THEN
        RAISE EXCEPTION 'V48 : lignes journalières de l''agios 34 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=79;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=1798;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=59731.76, montant_facture=59562.29, libelle=lib, observation=obs
    WHERE id=34;
END $$;
