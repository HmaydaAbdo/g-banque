-- Reprise Finance : agios 20 CDM, escompte de la LCN BA9164194 (LCN 289, 653 700 DH, ligne 13 à 5,50 %).
-- Date de valeur 18/03/2026 et échéance 19/04/2026 incluses : 33 jours.
-- HT 3 295,74 + TVA théorique 10 % 329,57 = calculé 3 625,31 DH ; facturé 3 845,03 DH ; écart +219,72 DH (Réclamation).
-- La transaction 2212 et le rapprochement 32 restent inchangés (montant, TVA, dates).
-- Libellé et observation au format des agios d'escompte (V36/V37). Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios escompte LCN n° BA9164194 – CDM';
    obs CONSTANT TEXT := 'Agios de l''escompte de la LCN n° BA9164194 (653 700 DH, du 18/03 au 19/04/2026)';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=20) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=20 FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (1709,2212) FOR UPDATE;
    PERFORM id FROM lcns WHERE id=289 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=2212 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        JOIN lcns l ON l.id=289
        JOIN ligne_fonctionnelle f ON f.id=l.ligne_fonctionnelle_id
        WHERE a.id=20 AND a.banque_id=4 AND a.status='PAYE' AND a.montant=3845.03
          AND a.date_operation='2026-03-17' AND a.date_valeur='2026-03-17'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=4 AND t.rapprochement_id=32 AND t.debit=3845.03 AND t.credit=0
          AND t.tva_deductible=349.55 AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND r.banque_id=4 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
          AND l.banque_id=4 AND l.numero='BA9164194' AND l.montant=653700 AND l.nature_lcn='ESCOMPTE'
          AND l.date_valeur='2026-03-18' AND l.date_echeance='2026-04-19'
          AND f.id=13 AND f.banque_id=4 AND f.taux=5.50
          AND (SELECT count(*) FROM transaction x WHERE x.id=1709 AND x.transaction_source='LCN_ESCOMPTE'
               AND x.referent=289 AND x.credit=653700 AND x.rapprochement_id=24)=1
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.lcn_id=289)
    ) THEN
        RAISE EXCEPTION 'V38 : agios 20, transaction 2212 ou LCN BA9164194 divergents, reprise annulée';
    END IF;

    UPDATE agios SET type_agios='ESCOMPTE_LCN', periodicite='PAR_LCN', annee=2026, lcn_id=289,
        taux_escompte=5.50, taux_tva_calcul=10, montant_calcule_ht=3295.74, montant_calcule=3625.31,
        montant_facture=3845.03, libelle=lib, observation=obs
    WHERE id=20;
    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=2212;
END $$;
