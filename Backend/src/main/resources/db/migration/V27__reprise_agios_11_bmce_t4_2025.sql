-- Reprise Finance du préfinancement BMCE T4 2025, agios 11.
-- Facturé 71 010,26 DH ; calculé communiqué par Finance 25 778,42 DH.
-- Aucun détail journalier 2025 n'est inventé. La transaction 497 et le
-- rapprochement 7 restent inchangés, y compris débit, TVA et dates.
-- Les révisions historiques Envers sont conservées, sans nouvelle révision SQL
-- (décision de reprise documentée dans V21/V22).
-- Contrôle : SELECT id,type_agios,periodicite,periode_numero,annee,
-- montant_calcule,montant_facture FROM agios WHERE id=11;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=11) THEN
        RETURN;
    END IF;

    PERFORM id FROM agios WHERE id=11 FOR UPDATE;
    PERFORM id FROM transaction WHERE transaction_source='AGIOS' AND referent=11 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=497 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        WHERE a.id=11 AND a.banque_id=2 AND a.status='PAYE' AND a.montant=71010.26
          AND a.date_operation='2026-01-13' AND a.date_valeur='2026-01-13'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_calcule IS NULL AND a.montant_facture IS NULL
          AND t.banque_id=2 AND t.rapprochement_id=7 AND t.debit=71010.26 AND t.credit=0
          AND t.tva_deductible=6455.48 AND t.date_operations=a.date_operation
          AND t.date_valeur=a.date_valeur AND r.banque_id=2 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
    ) THEN
        RAISE EXCEPTION 'V27 : état source agios 11 ou transaction 497 divergent, reprise annulée';
    END IF;

    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL',
        periode_numero=4, annee=2025, montant_calcule=25778.42, montant_facture=71010.26
    WHERE id=11;
END $$;
