-- Reprise Finance : agios 55 et 56 CIH, préfinancement du T2 2026 (calcul 16) — un principal par type et par période.
-- Agios 56 (100 524,48 DH, débité le 30/06/2026, rapprochement 43, transaction 3665) = agios principal :
--   facturé 100 524,48 DH, calculé 100 918,09 DH (HT 91 743,47 + TVA 9 174,62). Le détail journalier du calcul 16 lui est rattaché,
--   puis la période calculée 16 (clôturée) est supprimée.
-- Agios 55 (1 502,81 DH, débité le même jour, transaction 3664) = complément de l'agios 56 (décision HMAYDA 20/11/2026).
--   Facturé du groupe : 102 027,29 DH, écart +1 109,20 DH (Réclamation), calculé à la lecture, conservé.
-- La TVA des deux transactions (0,00) est conservée telle quelle.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios préfinancement CIH – T2 2026';
    obs CONSTANT TEXT := 'Agios du préfinancement CIH du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 30/06/2026';
    lib_c CONSTANT TEXT := 'Complément agios préfinancement CIH – T2 2026';
    obs_c CONSTANT TEXT := 'Complément d''agios du préfinancement CIH du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débité le 30/06/2026 sur le même relevé que l''agios principal';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=56) OR NOT EXISTS (SELECT 1 FROM agios WHERE id=55) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (55, 56) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (3664, 3665) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=16 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN agios c ON c.id=55
        JOIN transaction t ON t.id=3665 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN transaction tc ON tc.id=3664 AND tc.transaction_source='AGIOS' AND tc.referent=c.id
        JOIN rapprochement r ON r.id=43
        JOIN agios_trimestriel p ON p.id=16
        WHERE a.id=56 AND a.banque_id=8 AND a.status='PAYE' AND a.montant=100524.48
          AND a.date_operation='2026-06-30' AND a.date_valeur='2026-06-30'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND c.banque_id=8 AND c.status='PAYE' AND c.montant=1502.81
          AND c.date_operation='2026-06-30' AND c.date_valeur='2026-06-30'
          AND c.type_agios IS NULL AND c.periodicite IS NULL AND c.periode_numero IS NULL
          AND c.annee IS NULL AND c.montant_facture IS NULL AND c.montant_calcule IS NULL AND c.agios_principal_id IS NULL
          AND t.banque_id=8 AND t.rapprochement_id=43 AND t.debit=100524.48 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-06-30' AND t.date_valeur='2026-06-30'
          AND tc.banque_id=8 AND tc.rapprochement_id=43 AND tc.debit=1502.81 AND tc.credit=0 AND tc.tva_deductible=0
          AND tc.date_operations='2026-06-30' AND tc.date_valeur='2026-06-30'
          AND r.banque_id=8 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (55, 56))=2
          AND p.banque_id=8 AND p.type_agios='PREFINANCEMENT' AND p.annee=2026 AND p.trimestre=2
          AND p.statut='CLOTURE' AND p.date_debut='2026-04-01' AND p.date_fin='2026-06-30' AND p.total_agios_ttc=100918.09
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V62 : agios 55 et 56, transactions 3664 et 3665 ou calcul 16 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=16;
    UPDATE agios_journalier SET agios_id=56, trimestre_id=NULL WHERE trimestre_id=16;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=56) <> nb_lignes THEN
        RAISE EXCEPTION 'V62 : lignes journalières de l''agios 56 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=16;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3665;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=100918.09, montant_facture=100524.48, libelle=lib, observation=obs
    WHERE id=56;
    UPDATE transaction SET libelle=lib_c, observation=obs_c, updated_at=CURRENT_TIMESTAMP WHERE id=3664;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_facture=1502.81, agios_principal_id=56, libelle=lib_c, observation=obs_c
    WHERE id=55;
END $$;
