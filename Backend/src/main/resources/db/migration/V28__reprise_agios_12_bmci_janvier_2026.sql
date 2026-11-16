-- Reprise Finance : agios 12 BMCI, factoring janvier 2026 (calcul 69).
-- Calculé 157 127,70 DH, facturé 150 330,11 DH.
-- La transaction 574, le rapprochement 11 et les calculs existants restent
-- inchangés ; leur transfert vers l'objet unifié sera réalisé ultérieurement.
-- Les révisions Envers historiques restent intactes, sans nouvelle révision SQL
-- conformément aux décisions documentées en V21/V22.
-- Contrôle : SELECT id,type_agios,periodicite,periode_numero,annee,
-- montant_calcule,montant_facture FROM agios WHERE id=12;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=12) THEN
        RETURN;
    END IF;

    PERFORM id FROM agios WHERE id=12 FOR UPDATE;
    PERFORM id FROM transaction WHERE transaction_source='AGIOS' AND referent=12 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=69 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=574 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        JOIN agios_trimestriel p ON p.id=69
        WHERE a.id=12 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=150330.11
          AND a.date_operation='2026-02-03' AND a.date_valeur='2026-02-02'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_calcule IS NULL AND a.montant_facture IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=11 AND t.debit=150330.11 AND t.credit=0
          AND t.tva_deductible=13666.37 AND t.date_operations=a.date_operation
          AND t.date_valeur=a.date_valeur AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
          AND p.banque_id=3 AND p.type_agios='FACTORING' AND p.annee=2026 AND p.trimestre=1
          AND p.date_debut='2026-01-01' AND p.date_fin='2026-01-31'
          AND p.total_agios_ttc=157127.70 AND p.nb_jours_calcules=31
    ) THEN
        RAISE EXCEPTION 'V28 : état source agios 12, transaction 574 ou calcul 69 divergent, reprise annulée';
    END IF;

    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL',
        periode_numero=1, annee=2026, montant_calcule=157127.70, montant_facture=150330.11
    WHERE id=12;
END $$;
