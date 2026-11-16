-- Reprise Finance du facilité de caisse AWB T4 2025, agios 16.
-- Facturé 85 784,02 DH ; calculé communiqué par Finance 88 965,61 DH.
-- Aucun détail journalier 2025 n'est inventé. La transaction 63 et le
-- rapprochement 2 restent inchangés, y compris débit, TVA et dates.
-- Les révisions historiques Envers sont conservées, sans nouvelle révision SQL
-- (décision de reprise documentée dans V21/V22).
-- Contrôle : SELECT id,type_agios,periodicite,periode_numero,annee,
-- montant_calcule,montant_facture FROM agios WHERE id=16;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=16) THEN
        RETURN;
    END IF;

    PERFORM id FROM agios WHERE id=16 FOR UPDATE;
    PERFORM id FROM transaction WHERE transaction_source='AGIOS' AND referent=16 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=63 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        WHERE a.id=16 AND a.banque_id=1 AND a.status='PAYE' AND a.montant=85784.02
          AND a.date_operation='2026-01-07' AND a.date_valeur='2026-01-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_calcule IS NULL AND a.montant_facture IS NULL
          AND t.banque_id=1 AND t.rapprochement_id=2 AND t.debit=85784.02 AND t.credit=0
          AND t.tva_deductible=0 AND t.date_operations=a.date_operation
          AND t.date_valeur=a.date_valeur AND r.banque_id=1 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
    ) THEN
        RAISE EXCEPTION 'V34 : état source agios 16 ou transaction 63 divergent, reprise annulée';
    END IF;

    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL',
        periode_numero=4, annee=2025, montant_calcule=88965.61, montant_facture=85784.02
    WHERE id=16;
END $$;
