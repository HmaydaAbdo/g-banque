-- Reprise Finance : agios 60 et 61 SAHAM, T2 2026 — un principal par type et par période.
-- Agios 60 (33 773,54 DH, transaction 3740) = facilité de caisse : calculé 33 773,58 DH (calcul 10, clôturé, HT 30 703,15 + TVA 3 070,43), écart −0,04 DH (Bénéfique).
-- Agios 61 (64 153,82 DH, transaction 3741) = préfinancement : calculé 64 154,09 DH (calcul 81, encore ouvert, HT 58 321,90 + TVA 5 832,19), écart −0,27 DH (Bénéfique).
-- Écarts conservés (décision HMAYDA 20/11/2026). Débités le 30/06/2026, valeur 01/07, rapprochement 50 ; la TVA des deux transactions (0,00) est conservée.
-- Le détail journalier de chaque calcul est rattaché à son agios, puis les périodes calculées 10 et 81 sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib_fc CONSTANT TEXT := 'Agios facilité de caisse SAHAM – T2 2026';
    obs_fc CONSTANT TEXT := 'Agios de la facilité de caisse SAHAM du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 30/06/2026 (valeur 01/07/2026)';
    lib_pf CONSTANT TEXT := 'Agios préfinancement SAHAM – T2 2026';
    obs_pf CONSTANT TEXT := 'Agios du préfinancement SAHAM du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 30/06/2026 (valeur 01/07/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=60) OR NOT EXISTS (SELECT 1 FROM agios WHERE id=61) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (60, 61) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (3740, 3741) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (10, 81) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN agios b ON b.id=61
        JOIN transaction ta ON ta.id=3740 AND ta.transaction_source='AGIOS' AND ta.referent=a.id
        JOIN transaction tb ON tb.id=3741 AND tb.transaction_source='AGIOS' AND tb.referent=b.id
        JOIN rapprochement r ON r.id=50
        JOIN agios_trimestriel pa ON pa.id=10
        JOIN agios_trimestriel pb ON pb.id=81
        WHERE a.id=60 AND a.banque_id=5 AND a.status='PAYE' AND a.montant=33773.54
          AND a.date_operation='2026-06-30' AND a.date_valeur='2026-07-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND b.banque_id=5 AND b.status='PAYE' AND b.montant=64153.82
          AND b.date_operation='2026-06-30' AND b.date_valeur='2026-07-01'
          AND b.type_agios IS NULL AND b.periodicite IS NULL AND b.periode_numero IS NULL
          AND b.annee IS NULL AND b.montant_facture IS NULL AND b.montant_calcule IS NULL
          AND ta.banque_id=5 AND ta.rapprochement_id=50 AND ta.debit=33773.54 AND ta.credit=0 AND ta.tva_deductible=0
          AND ta.date_operations='2026-06-30' AND ta.date_valeur='2026-07-01'
          AND tb.banque_id=5 AND tb.rapprochement_id=50 AND tb.debit=64153.82 AND tb.credit=0 AND tb.tva_deductible=0
          AND tb.date_operations='2026-06-30' AND tb.date_valeur='2026-07-01'
          AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (60, 61))=2
          AND pa.banque_id=5 AND pa.type_agios='FACILITE_CAISSE' AND pa.annee=2026 AND pa.trimestre=2
          AND pa.statut='CLOTURE' AND pa.date_debut='2026-04-01' AND pa.date_fin='2026-06-30' AND pa.total_agios_ttc=33773.58
          AND pa.agios_definitif_id IS NULL
          AND pb.banque_id=5 AND pb.type_agios='PREFINANCEMENT' AND pb.annee=2026 AND pb.trimestre=2
          AND pb.statut='OUVERT' AND pb.date_debut='2026-04-01' AND pb.date_fin='2026-06-30' AND pb.total_agios_ttc=64154.09
          AND pb.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V66 : agios 60 et 61, transactions 3740 et 3741 ou calculs 10 et 81 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (10, 81);
    UPDATE agios_journalier SET agios_id=60, trimestre_id=NULL WHERE trimestre_id=10;
    UPDATE agios_journalier SET agios_id=61, trimestre_id=NULL WHERE trimestre_id=81;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (60, 61)) <> nb_lignes THEN
        RAISE EXCEPTION 'V66 : lignes journalières des agios 60 et 61 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (10, 81);

    UPDATE transaction SET libelle=lib_fc, observation=obs_fc, updated_at=CURRENT_TIMESTAMP WHERE id=3740;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=33773.58, montant_facture=33773.54, libelle=lib_fc, observation=obs_fc
    WHERE id=60;
    UPDATE transaction SET libelle=lib_pf, observation=obs_pf, updated_at=CURRENT_TIMESTAMP WHERE id=3741;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=64154.09, montant_facture=64153.82, libelle=lib_pf, observation=obs_pf
    WHERE id=61;
END $$;
