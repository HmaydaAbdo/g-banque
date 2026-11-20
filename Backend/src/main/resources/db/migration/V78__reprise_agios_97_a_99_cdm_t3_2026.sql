-- Reprise Finance : agios 97 à 99 CDM, T3 2026 — un principal par type et par période.
-- Débités le 01/10/2026 (valeur 01/10/2026) dans le rapprochement 68 ; la TVA des trois transactions (0,00) est conservée.
-- Décision HMAYDA 20/11/2026, écarts conservés :
--   agios 97 (25 353,69 DH, transaction 6047) = préfinancement : calculé 25 787,49 DH (calcul 40, HT 23 443,26 + TVA 2 344,23), écart −433,80 DH (Bénéfique) ;
--   agios 98 (26 831,15 DH, transaction 6048) = facilité de caisse : calculé 27 502,57 DH (calcul 19, HT 25 002,35 + TVA 2 500,22), écart −671,42 DH (Bénéfique) ;
--   agios 99 (64 839,40 DH, transaction 6049) = droit constaté : calculé 66 875,80 DH (calcul 33, HT 60 796,09 + TVA 6 079,71), écart −2 036,40 DH (Bénéfique).
-- Le détail journalier de chaque calcul est rattaché à son agios, puis les périodes calculées 19, 33 et 40 (encore ouvertes) sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib_pf CONSTANT TEXT := 'Agios préfinancement CDM – T3 2026';
    obs_pf CONSTANT TEXT := 'Agios du préfinancement CDM du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 01/10/2026';
    lib_fc CONSTANT TEXT := 'Agios facilité de caisse CDM – T3 2026';
    obs_fc CONSTANT TEXT := 'Agios de la facilité de caisse CDM du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 01/10/2026';
    lib_dc CONSTANT TEXT := 'Agios droit constaté CDM – T3 2026';
    obs_dc CONSTANT TEXT := 'Agios du droit constaté CDM du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 01/10/2026';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=97) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (97, 98, 99) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (6047, 6048, 6049) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (19, 33, 40) ORDER BY id FOR UPDATE;

    IF (
        SELECT count(*) FROM agios a
        JOIN transaction t ON t.transaction_source='AGIOS' AND t.referent=a.id
        WHERE a.banque_id=4 AND a.status='PAYE' AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL
          AND t.banque_id=4 AND t.rapprochement_id=68 AND t.credit=0 AND t.tva_deductible=0 AND t.debit=a.montant
          AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND a.date_operation='2026-10-01' AND a.date_valeur='2026-10-01'
          AND ((a.id=97 AND t.id=6047 AND a.montant=25353.69)
            OR (a.id=98 AND t.id=6048 AND a.montant=26831.15)
            OR (a.id=99 AND t.id=6049 AND a.montant=64839.40))
    ) <> 3
    OR NOT EXISTS (SELECT 1 FROM rapprochement r WHERE r.id=68 AND r.banque_id=4 AND r.statut='CLOTURE_DEFINITIVE')
    OR (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (97, 98, 99))<>3
    OR (
        SELECT count(*) FROM agios_trimestriel p
        WHERE p.banque_id=4 AND p.annee=2026 AND p.trimestre=3 AND p.statut='OUVERT'
          AND p.date_debut='2026-07-01' AND p.date_fin='2026-09-30' AND p.agios_definitif_id IS NULL
          AND ((p.id=19 AND p.type_agios='FACILITE_CAISSE' AND p.total_agios_ttc=27502.57)
            OR (p.id=33 AND p.type_agios='DROIT_CONSTATE'  AND p.total_agios_ttc=66875.80)
            OR (p.id=40 AND p.type_agios='PREFINANCEMENT'  AND p.total_agios_ttc=25787.49))
    ) <> 3 THEN
        RAISE EXCEPTION 'V78 : agios 97 à 99, transactions 6047 à 6049 ou calculs 19, 33 et 40 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (19, 33, 40);
    UPDATE agios_journalier SET agios_id=98, trimestre_id=NULL WHERE trimestre_id=19;
    UPDATE agios_journalier SET agios_id=99, trimestre_id=NULL WHERE trimestre_id=33;
    UPDATE agios_journalier SET agios_id=97, trimestre_id=NULL WHERE trimestre_id=40;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (97, 98, 99)) <> nb_lignes THEN
        RAISE EXCEPTION 'V78 : lignes journalières des agios 97 à 99 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (19, 33, 40);

    UPDATE transaction SET libelle=lib_pf, observation=obs_pf, updated_at=CURRENT_TIMESTAMP WHERE id=6047;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=25787.49, montant_facture=25353.69, libelle=lib_pf, observation=obs_pf
    WHERE id=97;
    UPDATE transaction SET libelle=lib_fc, observation=obs_fc, updated_at=CURRENT_TIMESTAMP WHERE id=6048;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=27502.57, montant_facture=26831.15, libelle=lib_fc, observation=obs_fc
    WHERE id=98;
    UPDATE transaction SET libelle=lib_dc, observation=obs_dc, updated_at=CURRENT_TIMESTAMP WHERE id=6049;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=66875.80, montant_facture=64839.40, libelle=lib_dc, observation=obs_dc
    WHERE id=99;
END $$;
