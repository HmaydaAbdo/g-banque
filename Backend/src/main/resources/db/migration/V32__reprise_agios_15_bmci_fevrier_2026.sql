-- Reprise Finance : agios 15 BMCI, factoring février 2026 (calcul 70).
-- Calculé 143 408,06 DH, facturé 144 590,56 DH.
-- La transaction 988, le rapprochement 18 et les calculs existants restent
-- inchangés ; leur transfert vers l'objet unifié sera réalisé ultérieurement.
-- Les révisions Envers historiques restent intactes, sans nouvelle révision SQL
-- conformément aux décisions documentées en V21/V22.
-- Contrôle : SELECT id,type_agios,periodicite,periode_numero,annee,
-- montant_calcule,montant_facture FROM agios WHERE id=15;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=15) THEN
        RETURN;
    END IF;

    PERFORM id FROM agios WHERE id=15 FOR UPDATE;
    PERFORM id FROM transaction WHERE transaction_source='AGIOS' AND referent=15 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=70 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=988 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        JOIN agios_trimestriel p ON p.id=70
        WHERE a.id=15 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=144590.56
          AND a.date_operation='2026-03-03' AND a.date_valeur='2026-03-02'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_calcule IS NULL AND a.montant_facture IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=18 AND t.debit=144590.56 AND t.credit=0
          AND t.tva_deductible=13144.60 AND t.date_operations=a.date_operation
          AND t.date_valeur=a.date_valeur AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
          AND p.banque_id=3 AND p.type_agios='FACTORING' AND p.annee=2026 AND p.trimestre=2
          AND p.date_debut='2026-02-01' AND p.date_fin='2026-02-28'
          AND p.total_agios_ttc=143408.06 AND p.nb_jours_calcules=28
    ) THEN
        RAISE EXCEPTION 'V32 : état source agios 15, transaction 988 ou calcul 70 divergent, reprise annulée';
    END IF;

    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL',
        periode_numero=2, annee=2026, montant_calcule=143408.06, montant_facture=144590.56
    WHERE id=15;
END $$;
