-- Reprise Finance : agios 86 à 89 CIH, T3 2026 — un principal par type et par période.
-- Débités le 30/09/2026 dans le rapprochement 64 ; la TVA des quatre transactions (0,00) est conservée.
-- Décision HMAYDA 20/11/2026, écarts conservés :
--   agios 86 (20 081,11 DH, transaction 5889) = droit constaté : calculé 20 081,09 DH (calcul 36, HT 18 255,55 + TVA 1 825,54), écart +0,02 DH (Réclamation) ;
--   agios 89 (39 929,86 DH, transaction 5892, valeur 01/10) = facilité de caisse : calculé 39 929,76 DH (calcul 22, HT 36 299,73 + TVA 3 630,03), écart +0,10 DH (Réclamation) ;
--   agios 88 (100 524,48 DH, transaction 5891) = préfinancement principal : calculé 102 027,08 DH (calcul 43, HT 92 751,64 + TVA 9 275,44) ;
--   agios 87 (1 502,81 DH, transaction 5890) = complément de l'agios 88 ; facturé du groupe 102 027,29 DH, écart +0,21 DH (Réclamation), calculé à la lecture.
-- Le détail journalier de chaque calcul est rattaché à son agios principal, puis les périodes calculées 22, 36 et 43 (encore ouvertes) sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib_dc CONSTANT TEXT := 'Agios droit constaté CIH – T3 2026';
    obs_dc CONSTANT TEXT := 'Agios du droit constaté CIH du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 30/09/2026';
    lib_fc CONSTANT TEXT := 'Agios facilité de caisse CIH – T3 2026';
    obs_fc CONSTANT TEXT := 'Agios de la facilité de caisse CIH du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 30/09/2026 (valeur 01/10/2026)';
    lib_pf CONSTANT TEXT := 'Agios préfinancement CIH – T3 2026';
    obs_pf CONSTANT TEXT := 'Agios du préfinancement CIH du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 30/09/2026';
    lib_c CONSTANT TEXT := 'Complément agios préfinancement CIH – T3 2026';
    obs_c CONSTANT TEXT := 'Complément d''agios du préfinancement CIH du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débité le 30/09/2026 sur le même relevé que l''agios principal';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=86) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (86, 87, 88, 89) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (5889, 5890, 5891, 5892) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (22, 36, 43) ORDER BY id FOR UPDATE;

    IF (
        SELECT count(*) FROM agios a
        JOIN transaction t ON t.transaction_source='AGIOS' AND t.referent=a.id
        WHERE a.banque_id=8 AND a.status='PAYE' AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL
          AND t.banque_id=8 AND t.rapprochement_id=64 AND t.credit=0 AND t.tva_deductible=0 AND t.debit=a.montant
          AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND a.date_operation='2026-09-30'
          AND ((a.id=86 AND t.id=5889 AND a.montant=20081.11 AND a.date_valeur='2026-09-30')
            OR (a.id=87 AND t.id=5890 AND a.montant=1502.81  AND a.date_valeur='2026-09-30')
            OR (a.id=88 AND t.id=5891 AND a.montant=100524.48 AND a.date_valeur='2026-09-30')
            OR (a.id=89 AND t.id=5892 AND a.montant=39929.86 AND a.date_valeur='2026-10-01'))
    ) <> 4
    OR NOT EXISTS (SELECT 1 FROM rapprochement r WHERE r.id=64 AND r.banque_id=8 AND r.statut='CLOTURE_DEFINITIVE')
    OR (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (86, 87, 88, 89))<>4
    OR (
        SELECT count(*) FROM agios_trimestriel p
        WHERE p.banque_id=8 AND p.annee=2026 AND p.trimestre=3 AND p.statut='OUVERT'
          AND p.date_debut='2026-07-01' AND p.date_fin='2026-09-30' AND p.agios_definitif_id IS NULL
          AND ((p.id=22 AND p.type_agios='FACILITE_CAISSE' AND p.total_agios_ttc=39929.76)
            OR (p.id=36 AND p.type_agios='DROIT_CONSTATE'  AND p.total_agios_ttc=20081.09)
            OR (p.id=43 AND p.type_agios='PREFINANCEMENT'  AND p.total_agios_ttc=102027.08))
    ) <> 3 THEN
        RAISE EXCEPTION 'V75 : agios 86 à 89, transactions 5889 à 5892 ou calculs 22, 36 et 43 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (22, 36, 43);
    UPDATE agios_journalier SET agios_id=89, trimestre_id=NULL WHERE trimestre_id=22;
    UPDATE agios_journalier SET agios_id=86, trimestre_id=NULL WHERE trimestre_id=36;
    UPDATE agios_journalier SET agios_id=88, trimestre_id=NULL WHERE trimestre_id=43;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (86, 88, 89)) <> nb_lignes THEN
        RAISE EXCEPTION 'V75 : lignes journalières des agios 86, 88 et 89 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (22, 36, 43);

    -- Droit constaté.
    UPDATE transaction SET libelle=lib_dc, observation=obs_dc, updated_at=CURRENT_TIMESTAMP WHERE id=5889;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=20081.09, montant_facture=20081.11, libelle=lib_dc, observation=obs_dc
    WHERE id=86;
    -- Facilité de caisse.
    UPDATE transaction SET libelle=lib_fc, observation=obs_fc, updated_at=CURRENT_TIMESTAMP WHERE id=5892;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=39929.76, montant_facture=39929.86, libelle=lib_fc, observation=obs_fc
    WHERE id=89;
    -- Préfinancement : principal 88, complément 87.
    UPDATE transaction SET libelle=lib_pf, observation=obs_pf, updated_at=CURRENT_TIMESTAMP WHERE id=5891;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=102027.08, montant_facture=100524.48, libelle=lib_pf, observation=obs_pf
    WHERE id=88;
    UPDATE transaction SET libelle=lib_c, observation=obs_c, updated_at=CURRENT_TIMESTAMP WHERE id=5890;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_facture=1502.81, agios_principal_id=88, libelle=lib_c, observation=obs_c
    WHERE id=87;
END $$;
