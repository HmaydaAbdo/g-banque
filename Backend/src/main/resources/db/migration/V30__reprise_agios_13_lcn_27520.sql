-- Reprise confirmée : conserver l'agios 13 et la transaction 827 existants.
-- LCN 272 / 27520 : 640 200 DH, ligne 32 à 5,20 %, 55 jours inclusifs.
-- Référence TTC validée à 5 594,63 DH : HT 5 086,03 DH et TVA théorique 10 %.
-- Le taux de 10 % est une donnée de ce cas validé, pas une règle générale.
-- Aucune transaction ni aucun rapprochement n'est modifié ; pas de révision
-- Envers SQL, conformément aux décisions historiques documentées en V21/V22.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=13) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=13 FOR UPDATE;
    PERFORM id FROM lcns WHERE id=272 FOR UPDATE;
    PERFORM id FROM transaction WHERE transaction_source='AGIOS' AND referent=13 FOR UPDATE;
    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN lcns l ON l.id=272
        JOIN ligne_fonctionnelle f ON f.id=l.ligne_fonctionnelle_id
        JOIN transaction t ON t.id=827 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        WHERE a.id=13 AND a.banque_id=5 AND a.status='PAYE' AND a.montant=5600.13
          AND a.date_operation='2026-02-25' AND a.date_valeur='2026-02-25'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND l.banque_id=5 AND l.numero='27520' AND l.montant=640200 AND l.statut='REGLE'
          AND l.type='ENCAISSEMENT' AND l.nature_lcn='ESCOMPTE'
          AND l.date_valeur='2026-02-25' AND l.date_echeance='2026-04-20'
          AND f.id=32 AND f.banque_id=5 AND f.taux=5.20
          AND t.banque_id=5 AND t.rapprochement_id=13 AND t.debit=5600.13 AND t.credit=0
          AND t.tva_deductible=509.10 AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=13)=1
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='LCN_ESCOMPTE' AND x.referent=272
               AND x.id=825 AND x.banque_id=5 AND x.credit=640200 AND x.rapprochement_id=13)=1
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.lcn_id=272)
    ) THEN
        RAISE EXCEPTION 'V30 : LCN 27520, agios 13 ou transactions 825/827 divergents, reprise annulée';
    END IF;
    UPDATE agios SET type_agios='ESCOMPTE_LCN', periodicite='PAR_LCN', annee=2026,
        lcn_id=272,taux_escompte=5.20,taux_tva_calcul=10,
        montant_calcule_ht=5086.03,montant_calcule=5594.63,montant_facture=5600.13
    WHERE id=13;
END $$;
