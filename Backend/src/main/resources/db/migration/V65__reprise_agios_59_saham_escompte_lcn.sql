-- Reprise Finance : agios 59 SAHAM, escompte de la LCN 3274985 (LCN 384, 500 000 DH, 112 jours inclusifs du 02/07 au 21/10/2026, ligne 60 à 5,20 %).
-- HT 8 088,89 + TVA théorique 10 % 808,89 = calculé 8 897,78 DH ; facturé 8 903,28 DH ; écart +5,50 DH (Réclamation),
-- conservé (décision HMAYDA 20/11/2026). La transaction 3739 et le rapprochement 50 restent inchangés (montant, TVA 0,00, dates).
-- Le libellé « AWB » de la banque est remplacé par le format habituel des agios d'escompte : la LCN est bien chez SAHAM BANK.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios escompte LCN n° 3274985 – SAHAM BANK';
    obs CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 3274985 (500 000 DH, du 02/07 au 21/10/2026)';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=59) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=59 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3739 FOR UPDATE;
    PERFORM id FROM lcns WHERE id=384 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3739 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        JOIN lcns l ON l.id=384
        JOIN ligne_fonctionnelle f ON f.id=l.ligne_fonctionnelle_id
        WHERE a.id=59 AND a.banque_id=5 AND a.status='PAYE' AND a.montant=8903.28
          AND a.date_operation='2026-07-02' AND a.date_valeur='2026-07-02'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=5 AND t.rapprochement_id=50 AND t.debit=8903.28 AND t.credit=0
          AND t.tva_deductible=0 AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
          AND l.banque_id=5 AND l.numero='3274985' AND l.montant=500000 AND l.nature_lcn='ESCOMPTE'
          AND l.date_valeur='2026-07-02' AND l.date_echeance='2026-10-21'
          AND f.id=60 AND f.banque_id=5 AND f.taux=5.20
          AND (SELECT count(*) FROM transaction x WHERE x.id=3758 AND x.transaction_source='LCN_ESCOMPTE'
               AND x.referent=384 AND x.credit=500000 AND x.rapprochement_id=50)=1
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.lcn_id=384)
    ) THEN
        RAISE EXCEPTION 'V65 : agios 59, transaction 3739 ou LCN 3274985 divergents, reprise annulée';
    END IF;

    UPDATE agios SET type_agios='ESCOMPTE_LCN', periodicite='PAR_LCN', annee=2026, lcn_id=384,
        taux_annuel=5.20, taux_tva_calcul=10, montant_calcule_ht=8088.89, montant_calcule=8897.78,
        montant_facture=8903.28, libelle=lib, observation=obs
    WHERE id=59;
    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3739;
END $$;
