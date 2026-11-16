-- Reprise confirmée : conserver l'agios 14 et la transaction 828 existants.
-- LCN 273 / 27521 : 618 300 DH, ligne 32 à 5,20 %, 60 jours inclusifs (25/02 au 25/04 inclus, week-ends non traités).
-- Référence TTC validée à 5 894,46 DH : HT 5 358,60 DH et TVA théorique 10 %.
-- Le taux de 10 % est une donnée de ce cas validé, pas une règle générale.
-- Aucune transaction ni aucun rapprochement n'est modifié ; pas de révision
-- Envers SQL, conformément aux décisions historiques documentées en V21/V22.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=14) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=14 FOR UPDATE;
    PERFORM id FROM lcns WHERE id=273 FOR UPDATE;
    PERFORM id FROM transaction WHERE transaction_source='AGIOS' AND referent=14 FOR UPDATE;
    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN lcns l ON l.id=273
        JOIN ligne_fonctionnelle f ON f.id=l.ligne_fonctionnelle_id
        JOIN transaction t ON t.id=828 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        WHERE a.id=14 AND a.banque_id=5 AND a.status='PAYE' AND a.montant=6096.44
          AND a.date_operation='2026-02-25' AND a.date_valeur='2026-02-25'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND l.banque_id=5 AND l.numero='27521' AND l.montant=618300 AND l.statut='REGLE'
          AND l.type='ENCAISSEMENT' AND l.nature_lcn='ESCOMPTE'
          AND l.date_valeur='2026-02-25' AND l.date_echeance='2026-04-25'
          AND f.id=32 AND f.banque_id=5 AND f.taux=5.20
          AND t.banque_id=5 AND t.rapprochement_id=13 AND t.debit=6096.44 AND t.credit=0
          AND t.tva_deductible=554.22 AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=14)=1
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='LCN_ESCOMPTE' AND x.referent=273
               AND x.id=826 AND x.banque_id=5 AND x.credit=618300 AND x.rapprochement_id=13)=1
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.lcn_id=273)
    ) THEN
        RAISE EXCEPTION 'V31 : LCN 27521, agios 14 ou transactions 826/828 divergents, reprise annulée';
    END IF;
    UPDATE agios SET type_agios='ESCOMPTE_LCN', periodicite='PAR_LCN', annee=2026,
        lcn_id=273,taux_escompte=5.20,taux_tva_calcul=10,
        montant_calcule_ht=5358.60,montant_calcule=5894.46,montant_facture=6096.44
    WHERE id=14;
END $$;
