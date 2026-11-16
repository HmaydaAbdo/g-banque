-- Reprise Finance : agios 19 SAHAM, escompte de la LCN 9164197 (LCN 279, 500 000 DH, 15 jours inclusifs, ligne 32 à 5,20 %).
-- HT 1 083,33 + TVA théorique 10 % 108,33 = calculé 1 191,66 DH ; facturé 1 197,16 DH ; écart +5,50 DH (Réclamation).
-- La transaction 1152 et le rapprochement 19 restent inchangés (montant, TVA, dates).
-- Libellés et observations des agios d'escompte SAHAM 13, 14 et 19 et de leurs transactions 827, 828 et 1152 :
-- numéro de LCN, banque, montant et période, au même format que l'agios 18 (V36). Aucun montant n'est modifié.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib19 CONSTANT TEXT := 'Agios escompte LCN n° 9164197 – SAHAM BANK';
    obs19 CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 9164197 (500 000 DH, du 10/03 au 24/03/2026)';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=19) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (13,14,19) FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (827,828,1152) FOR UPDATE;
    PERFORM id FROM lcns WHERE id=279 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1152 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        JOIN lcns l ON l.id=279
        JOIN ligne_fonctionnelle f ON f.id=l.ligne_fonctionnelle_id
        WHERE a.id=19 AND a.banque_id=5 AND a.status='PAYE' AND a.montant=1197.16
          AND a.date_operation='2026-03-10' AND a.date_valeur='2026-03-10'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=5 AND t.rapprochement_id=19 AND t.debit=1197.16 AND t.credit=0
          AND t.tva_deductible=108.83 AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
          AND l.banque_id=5 AND l.numero='9164197' AND l.montant=500000 AND l.nature_lcn='ESCOMPTE'
          AND l.date_valeur='2026-03-10' AND l.date_echeance='2026-03-24'
          AND f.id=32 AND f.banque_id=5 AND f.taux=5.20
          AND (SELECT count(*) FROM transaction x WHERE x.id=1345 AND x.transaction_source='LCN_ESCOMPTE'
               AND x.referent=279 AND x.credit=500000 AND x.rapprochement_id=19)=1
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.lcn_id=279)
          AND (SELECT count(*) FROM agios x WHERE x.id IN (13,14) AND x.type_agios='ESCOMPTE_LCN' AND x.lcn_id IN (272,273))=2
          AND (SELECT count(*) FROM transaction x WHERE (x.id=827 AND x.referent=13) OR (x.id=828 AND x.referent=14))=2
    ) THEN
        RAISE EXCEPTION 'V37 : agios 19, transaction 1152 ou LCN 9164197 divergents, reprise annulée';
    END IF;

    UPDATE agios SET type_agios='ESCOMPTE_LCN', periodicite='PAR_LCN', annee=2026, lcn_id=279,
        taux_escompte=5.20, taux_tva_calcul=10, montant_calcule_ht=1083.33, montant_calcule=1191.66,
        montant_facture=1197.16, libelle=lib19, observation=obs19
    WHERE id=19;
    UPDATE transaction SET libelle=lib19, observation=obs19, updated_at=CURRENT_TIMESTAMP WHERE id=1152;

    UPDATE agios SET libelle='Agios escompte LCN n° 27520 – SAHAM BANK',
        observation='Agios de l''escompte de la LCN n° 27520 (640 200 DH, du 25/02 au 20/04/2026)' WHERE id=13;
    UPDATE transaction SET libelle='Agios escompte LCN n° 27520 – SAHAM BANK',
        observation='Agios de l''escompte de la LCN n° 27520 (640 200 DH, du 25/02 au 20/04/2026)', updated_at=CURRENT_TIMESTAMP WHERE id=827;
    UPDATE agios SET libelle='Agios escompte LCN n° 27521 – SAHAM BANK',
        observation='Agios de l''escompte de la LCN n° 27521 (618 300 DH, du 25/02 au 25/04/2026)' WHERE id=14;
    UPDATE transaction SET libelle='Agios escompte LCN n° 27521 – SAHAM BANK',
        observation='Agios de l''escompte de la LCN n° 27521 (618 300 DH, du 25/02 au 25/04/2026)', updated_at=CURRENT_TIMESTAMP WHERE id=828;
END $$;
