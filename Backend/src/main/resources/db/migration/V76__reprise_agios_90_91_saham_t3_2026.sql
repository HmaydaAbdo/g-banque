-- Reprise Finance : agios 90 et 91 SAHAM, T3 2026 — un principal par type et par période.
-- Débités le 30/09/2026 (valeur 01/10/2026) dans le rapprochement 71 ; la TVA des deux transactions (0,00) est conservée.
-- Décision HMAYDA 20/11/2026, écarts conservés :
--   agios 90 (64 858,79 DH, transaction 5976) = préfinancement : calculé 64 859,08 DH (calcul 41, HT 58 962,80 + TVA 5 896,28), écart −0,29 DH (Bénéfique) ;
--   agios 91 (17 881,41 DH, transaction 5977) = facilité de caisse : calculé 17 881,44 DH (calcul 20, HT 16 255,85 + TVA 1 625,59), écart −0,03 DH (Bénéfique).
-- Le détail journalier de chaque calcul est rattaché à son agios, puis les périodes calculées 20 et 41 (encore ouvertes) sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib_pf CONSTANT TEXT := 'Agios préfinancement SAHAM – T3 2026';
    obs_pf CONSTANT TEXT := 'Agios du préfinancement SAHAM du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 30/09/2026 (valeur 01/10/2026)';
    lib_fc CONSTANT TEXT := 'Agios facilité de caisse SAHAM – T3 2026';
    obs_fc CONSTANT TEXT := 'Agios de la facilité de caisse SAHAM du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 30/09/2026 (valeur 01/10/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=90) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (90, 91) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (5976, 5977) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (20, 41) ORDER BY id FOR UPDATE;

    IF (
        SELECT count(*) FROM agios a
        JOIN transaction t ON t.transaction_source='AGIOS' AND t.referent=a.id
        WHERE a.banque_id=5 AND a.status='PAYE' AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL
          AND t.banque_id=5 AND t.rapprochement_id=71 AND t.credit=0 AND t.tva_deductible=0 AND t.debit=a.montant
          AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND a.date_operation='2026-09-30' AND a.date_valeur='2026-10-01'
          AND ((a.id=90 AND t.id=5976 AND a.montant=64858.79)
            OR (a.id=91 AND t.id=5977 AND a.montant=17881.41))
    ) <> 2
    OR NOT EXISTS (SELECT 1 FROM rapprochement r WHERE r.id=71 AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE')
    OR (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (90, 91))<>2
    OR (
        SELECT count(*) FROM agios_trimestriel p
        WHERE p.banque_id=5 AND p.annee=2026 AND p.trimestre=3 AND p.statut='OUVERT'
          AND p.date_debut='2026-07-01' AND p.date_fin='2026-09-30' AND p.agios_definitif_id IS NULL
          AND ((p.id=20 AND p.type_agios='FACILITE_CAISSE' AND p.total_agios_ttc=17881.44)
            OR (p.id=41 AND p.type_agios='PREFINANCEMENT'  AND p.total_agios_ttc=64859.08))
    ) <> 2 THEN
        RAISE EXCEPTION 'V76 : agios 90 et 91, transactions 5976 et 5977 ou calculs 20 et 41 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (20, 41);
    UPDATE agios_journalier SET agios_id=91, trimestre_id=NULL WHERE trimestre_id=20;
    UPDATE agios_journalier SET agios_id=90, trimestre_id=NULL WHERE trimestre_id=41;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (90, 91)) <> nb_lignes THEN
        RAISE EXCEPTION 'V76 : lignes journalières des agios 90 et 91 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (20, 41);

    UPDATE transaction SET libelle=lib_pf, observation=obs_pf, updated_at=CURRENT_TIMESTAMP WHERE id=5976;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=64859.08, montant_facture=64858.79, libelle=lib_pf, observation=obs_pf
    WHERE id=90;
    UPDATE transaction SET libelle=lib_fc, observation=obs_fc, updated_at=CURRENT_TIMESTAMP WHERE id=5977;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=17881.44, montant_facture=17881.41, libelle=lib_fc, observation=obs_fc
    WHERE id=91;
END $$;
