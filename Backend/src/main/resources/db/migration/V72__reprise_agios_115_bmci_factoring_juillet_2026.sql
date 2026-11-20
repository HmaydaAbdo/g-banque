-- Reprise Finance : agios 115 BMCI, factoring du mois de juillet 2026 (calcul 74) — un principal par type et par période.
-- Agios 115 (309 724,83 DH, débité le 04/08/2026, valeur 03/08, rapprochement 59, transaction 4586) :
--   facturé 309 724,83 DH, calculé 311 162,96 DH (HT 282 875,42 + TVA 28 287,54), écart −1 438,13 DH (Bénéfique),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (0,00) est conservée telle quelle.
-- Le détail journalier du calcul 74 est rattaché à l'agios 115, puis la période calculée 74 (encore ouverte) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios factoring BMCI – juillet 2026';
    obs CONSTANT TEXT := 'Agios du factoring BMCI du mois de juillet 2026 (du 01/07 au 31/07/2026), débités le 04/08/2026 (valeur 03/08/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=115) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=115 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=4586 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=74 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=4586 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=59
        JOIN agios_trimestriel p ON p.id=74
        WHERE a.id=115 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=309724.83
          AND a.date_operation='2026-08-04' AND a.date_valeur='2026-08-03'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=59 AND t.debit=309724.83 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-08-04' AND t.date_valeur='2026-08-03'
          AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=115)=1
          AND p.banque_id=3 AND p.type_agios='FACTORING' AND p.annee=2026 AND p.trimestre=7
          AND p.statut='OUVERT' AND p.date_debut='2026-07-01' AND p.date_fin='2026-07-31' AND p.total_agios_ttc=311162.96
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V72 : agios 115, transaction 4586 ou calcul 74 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=74;
    UPDATE agios_journalier SET agios_id=115, trimestre_id=NULL WHERE trimestre_id=74;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=115) <> nb_lignes THEN
        RAISE EXCEPTION 'V72 : lignes journalières de l''agios 115 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=74;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=4586;
    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL', periode_numero=7, annee=2026,
        montant_calcule=311162.96, montant_facture=309724.83, libelle=lib, observation=obs
    WHERE id=115;
END $$;
