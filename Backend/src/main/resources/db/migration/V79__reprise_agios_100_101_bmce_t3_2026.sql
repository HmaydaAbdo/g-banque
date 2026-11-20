-- Reprise Finance : agios 100 et 101 BMCE, T3 2026 — un principal par type et par période.
-- Débités le 09/10/2026 (valeur 01/10/2026) dans le rapprochement 73 ; la TVA enregistrée sur les transactions est conservée telle quelle.
-- Décision HMAYDA 20/11/2026, écarts conservés :
--   agios 100 (18 831,17 DH, transaction 6057, TVA 1 711,92) = préfinancement : calculé 20 250,92 DH (calcul 39, HT 18 409,64 + TVA 1 841,28), écart −1 419,75 DH (Bénéfique) ;
--   agios 101 (145 975,56 DH, transaction 6058, TVA 13 270,51) = droit constaté : calculé 151 261,89 DH (calcul 32, HT 137 510,60 + TVA 13 751,29), écart −5 286,33 DH (Bénéfique).
-- Le détail journalier de chaque calcul est rattaché à son agios, puis les périodes calculées 32 et 39 (encore ouvertes) sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib_pf CONSTANT TEXT := 'Agios préfinancement BMCE – T3 2026';
    obs_pf CONSTANT TEXT := 'Agios du préfinancement BMCE du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 09/10/2026 (valeur 01/10/2026)';
    lib_dc CONSTANT TEXT := 'Agios droit constaté BMCE – T3 2026';
    obs_dc CONSTANT TEXT := 'Agios du droit constaté BMCE du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 09/10/2026 (valeur 01/10/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=100) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (100, 101) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (6057, 6058) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (32, 39) ORDER BY id FOR UPDATE;

    IF (
        SELECT count(*) FROM agios a
        JOIN transaction t ON t.transaction_source='AGIOS' AND t.referent=a.id
        WHERE a.banque_id=2 AND a.status='PAYE' AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL
          AND t.banque_id=2 AND t.rapprochement_id=73 AND t.credit=0 AND t.debit=a.montant
          AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND a.date_operation='2026-10-09' AND a.date_valeur='2026-10-01'
          AND ((a.id=100 AND t.id=6057 AND a.montant=18831.17 AND t.tva_deductible=1711.92)
            OR (a.id=101 AND t.id=6058 AND a.montant=145975.56 AND t.tva_deductible=13270.51))
    ) <> 2
    OR NOT EXISTS (SELECT 1 FROM rapprochement r WHERE r.id=73 AND r.banque_id=2 AND r.statut='CLOTURE_DEFINITIVE')
    OR (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (100, 101))<>2
    OR (
        SELECT count(*) FROM agios_trimestriel p
        WHERE p.banque_id=2 AND p.annee=2026 AND p.trimestre=3 AND p.statut='OUVERT'
          AND p.date_debut='2026-07-01' AND p.date_fin='2026-09-30' AND p.agios_definitif_id IS NULL
          AND ((p.id=32 AND p.type_agios='DROIT_CONSTATE' AND p.total_agios_ttc=151261.89)
            OR (p.id=39 AND p.type_agios='PREFINANCEMENT' AND p.total_agios_ttc=20250.92))
    ) <> 2 THEN
        RAISE EXCEPTION 'V79 : agios 100 et 101, transactions 6057 et 6058 ou calculs 32 et 39 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (32, 39);
    UPDATE agios_journalier SET agios_id=101, trimestre_id=NULL WHERE trimestre_id=32;
    UPDATE agios_journalier SET agios_id=100, trimestre_id=NULL WHERE trimestre_id=39;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (100, 101)) <> nb_lignes THEN
        RAISE EXCEPTION 'V79 : lignes journalières des agios 100 et 101 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (32, 39);

    UPDATE transaction SET libelle=lib_pf, observation=obs_pf, updated_at=CURRENT_TIMESTAMP WHERE id=6057;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=20250.92, montant_facture=18831.17, libelle=lib_pf, observation=obs_pf
    WHERE id=100;
    UPDATE transaction SET libelle=lib_dc, observation=obs_dc, updated_at=CURRENT_TIMESTAMP WHERE id=6058;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=151261.89, montant_facture=145975.56, libelle=lib_dc, observation=obs_dc
    WHERE id=101;
END $$;
