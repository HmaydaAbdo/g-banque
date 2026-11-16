-- Reprise Finance : agios 21 CIH, préfinancement du T1 2026 (calcul 83) — un agios par type et par période.
-- Les agios 21 (98 339,16 DH) et 23 (3 442,48 DH), débités le 30/03/2026 dans le rapprochement 22, sont fusionnés :
--   agios 21 conservé : facturé 101 781,64 DH, calculé 101 123,98 DH, écart +657,66 DH (Réclamation) ;
--   transactions 1591 et 1590 fusionnées dans la transaction 1591 (débit 101 781,64 ; TVA 9 252,87 = 8 939,92 + 312,95) ;
--   agios 23 et transaction 1590 supprimés. Débit et TVA du rapprochement 22 inchangés ; il reste clôturé.
-- Le détail journalier du calcul 83 (tous marchés) est rattaché à l'agios 21, puis la période calculée 83 est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios préfinancement CIH – T1 2026';
    obs CONSTANT TEXT := 'Agios du préfinancement CIH du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 30/03/2026 ; regroupe les débits des marchés Boulmane / Barrage et Stade Marrakech';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=21) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (21,23) FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (1590,1591) FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=83 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a21
        JOIN agios a23 ON a23.id=23
        JOIN transaction t21 ON t21.id=1591 AND t21.transaction_source='AGIOS' AND t21.referent=a21.id
        JOIN transaction t23 ON t23.id=1590 AND t23.transaction_source='AGIOS' AND t23.referent=a23.id
        JOIN rapprochement r ON r.id=22
        JOIN agios_trimestriel p ON p.id=83
        WHERE a21.id=21 AND a21.banque_id=8 AND a21.status='PAYE' AND a21.montant=98339.16
          AND a21.date_operation='2026-03-30' AND a21.date_valeur='2026-03-30'
          AND a21.type_agios IS NULL AND a21.periodicite IS NULL AND a21.periode_numero IS NULL
          AND a21.annee IS NULL AND a21.montant_facture IS NULL AND a21.montant_calcule IS NULL
          AND a23.banque_id=8 AND a23.status='PAYE' AND a23.montant=3442.48
          AND a23.date_operation='2026-03-30' AND a23.date_valeur='2026-03-30'
          AND a23.type_agios IS NULL AND a23.montant_facture IS NULL AND a23.montant_calcule IS NULL
          AND t21.banque_id=8 AND t21.rapprochement_id=22 AND t21.debit=98339.16 AND t21.credit=0 AND t21.tva_deductible=8939.92
          AND t21.date_operations='2026-03-30' AND t21.date_valeur='2026-03-30'
          AND t23.banque_id=8 AND t23.rapprochement_id=22 AND t23.debit=3442.48 AND t23.credit=0 AND t23.tva_deductible=312.95
          AND t23.date_operations='2026-03-30' AND t23.date_valeur='2026-03-30'
          AND r.banque_id=8 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (21,23))=2
          AND p.banque_id=8 AND p.type_agios='PREFINANCEMENT' AND p.annee=2026 AND p.trimestre=1
          AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=101123.98
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V39 : agios 21/23, transactions 1590/1591 ou calcul 83 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=83;
    UPDATE agios_journalier SET agios_id=21, trimestre_id=NULL WHERE trimestre_id=83;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=21) <> nb_lignes THEN
        RAISE EXCEPTION 'V39 : lignes journalières de l''agios 21 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=83;

    UPDATE transaction SET debit=101781.64, tva_deductible=9252.87, libelle=lib, observation=obs,
        updated_at=CURRENT_TIMESTAMP WHERE id=1591;
    DELETE FROM transaction WHERE id=1590;
    DELETE FROM agios WHERE id=23;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant=101781.64, montant_calcule=101123.98, montant_facture=101781.64, libelle=lib, observation=obs
    WHERE id=21;
END $$;
