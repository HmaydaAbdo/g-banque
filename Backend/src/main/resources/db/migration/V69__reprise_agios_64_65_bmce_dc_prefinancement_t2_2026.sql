-- Reprise Finance : agios 64 et 65 BMCE, T2 2026 — un principal par type et par période.
-- Agios 64 (134 403,23 DH, transaction 3921) = droit constaté : calculé 187 638,43 DH (calcul 24, HT 170 580,21 + TVA 17 058,22), écart −53 235,20 DH (Bénéfique).
-- Agios 65 (47 874,22 DH, transaction 3922) = préfinancement : calculé 47 874,19 DH (calcul 13, HT 43 521,66 + TVA 4 352,53), écart +0,03 DH (Réclamation).
-- Calculés conservés et écarts conservés (décision HMAYDA 20/11/2026). Débités le 10/07/2026, valeur 01/07, rapprochement 53 ;
-- la TVA des deux transactions (0,00) est conservée.
-- Le détail journalier de chaque calcul est rattaché à son agios, puis les périodes calculées 13 et 24 sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib_dc CONSTANT TEXT := 'Agios droit constaté BMCE – T2 2026';
    obs_dc CONSTANT TEXT := 'Agios du droit constaté BMCE du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 10/07/2026 (valeur 01/07/2026)';
    lib_pf CONSTANT TEXT := 'Agios préfinancement BMCE – T2 2026';
    obs_pf CONSTANT TEXT := 'Agios du préfinancement BMCE du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 10/07/2026 (valeur 01/07/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=64) OR NOT EXISTS (SELECT 1 FROM agios WHERE id=65) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (64, 65) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (3921, 3922) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (13, 24) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN agios b ON b.id=65
        JOIN transaction ta ON ta.id=3921 AND ta.transaction_source='AGIOS' AND ta.referent=a.id
        JOIN transaction tb ON tb.id=3922 AND tb.transaction_source='AGIOS' AND tb.referent=b.id
        JOIN rapprochement r ON r.id=53
        JOIN agios_trimestriel pa ON pa.id=24
        JOIN agios_trimestriel pb ON pb.id=13
        WHERE a.id=64 AND a.banque_id=2 AND a.status='PAYE' AND a.montant=134403.23
          AND a.date_operation='2026-07-10' AND a.date_valeur='2026-07-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND b.banque_id=2 AND b.status='PAYE' AND b.montant=47874.22
          AND b.date_operation='2026-07-10' AND b.date_valeur='2026-07-01'
          AND b.type_agios IS NULL AND b.periodicite IS NULL AND b.periode_numero IS NULL
          AND b.annee IS NULL AND b.montant_facture IS NULL AND b.montant_calcule IS NULL
          AND ta.banque_id=2 AND ta.rapprochement_id=53 AND ta.debit=134403.23 AND ta.credit=0 AND ta.tva_deductible=0
          AND ta.date_operations='2026-07-10' AND ta.date_valeur='2026-07-01'
          AND tb.banque_id=2 AND tb.rapprochement_id=53 AND tb.debit=47874.22 AND tb.credit=0 AND tb.tva_deductible=0
          AND tb.date_operations='2026-07-10' AND tb.date_valeur='2026-07-01'
          AND r.banque_id=2 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (64, 65))=2
          AND pa.banque_id=2 AND pa.type_agios='DROIT_CONSTATE' AND pa.annee=2026 AND pa.trimestre=2
          AND pa.statut='CLOTURE' AND pa.date_debut='2026-04-01' AND pa.date_fin='2026-06-30' AND pa.total_agios_ttc=187638.43
          AND pa.agios_definitif_id IS NULL
          AND pb.banque_id=2 AND pb.type_agios='PREFINANCEMENT' AND pb.annee=2026 AND pb.trimestre=2
          AND pb.statut='CLOTURE' AND pb.date_debut='2026-04-01' AND pb.date_fin='2026-06-30' AND pb.total_agios_ttc=47874.19
          AND pb.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V69 : agios 64 et 65, transactions 3921 et 3922 ou calculs 13 et 24 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (13, 24);
    UPDATE agios_journalier SET agios_id=64, trimestre_id=NULL WHERE trimestre_id=24;
    UPDATE agios_journalier SET agios_id=65, trimestre_id=NULL WHERE trimestre_id=13;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (64, 65)) <> nb_lignes THEN
        RAISE EXCEPTION 'V69 : lignes journalières des agios 64 et 65 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (13, 24);

    UPDATE transaction SET libelle=lib_dc, observation=obs_dc, updated_at=CURRENT_TIMESTAMP WHERE id=3921;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=187638.43, montant_facture=134403.23, libelle=lib_dc, observation=obs_dc
    WHERE id=64;
    UPDATE transaction SET libelle=lib_pf, observation=obs_pf, updated_at=CURRENT_TIMESTAMP WHERE id=3922;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=47874.19, montant_facture=47874.22, libelle=lib_pf, observation=obs_pf
    WHERE id=65;
END $$;
