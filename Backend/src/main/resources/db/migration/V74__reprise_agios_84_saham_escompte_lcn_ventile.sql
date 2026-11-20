-- Reprise Finance : agios 84 SAHAM, remise à l'escompte du 28/09/2026 (rapprochement 61).
-- Un seul débit de 9 860,90 DH couvre deux LCN escomptées : 1222398 (LCN 485) et 1222399 (LCN 486).
-- Il est ventilé en un agios par LCN, selon le modèle validé (V36, V73) : l'agios 84 et la transaction 5687 sont conservés
-- pour la LCN 1222398 ; un nouvel agios et une nouvelle transaction sont créés pour la LCN 1222399.
-- Ligne d'escompte 60 à 5,20 %, jours inclusifs, base 360, TVA théorique 10 % :
--   LCN 1222398 : 380 204,55 DH du 28/09 au 15/12/2026 (79 jours) -> HT 4 338,56 + TVA 433,86 = calculé 4 772,42 DH
--   LCN 1222399 : 375 954,65 DH du 28/09 au 20/12/2026 (84 jours) -> HT 4 561,58 + TVA 456,16 = calculé 5 017,74 DH
-- Calculé total 9 790,16 DH, facturé 9 860,90 DH, écart +70,74 DH (Réclamation). Décision HMAYDA 20/11/2026 : l'écart est
-- réparti par moitié entre les deux LCN (35,37 DH chacune) :
--   LCN 1222398 : facturé 4 807,79 DH ; LCN 1222399 : facturé 5 053,11 DH.
-- La TVA de la transaction d'origine (0,00) est conservée sur les deux. Le rapprochement 61 reste clôturé, débit et TVA inchangés.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    nouvel_agios BIGINT;
    avant NUMERIC[]; apres NUMERIC[];
    t_unique CONSTANT TEXT := 'Agios escompte LCN n° 1222398 – SAHAM BANK';
    t_nouveau CONSTANT TEXT := 'Agios escompte LCN n° 1222399 – SAHAM BANK';
    o_unique CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 1222398 (380 204,55 DH, du 28/09 au 15/12/2026) ; débit SAHAM du 28/09/2026 ventilé avec la LCN 1222399';
    o_nouveau CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 1222399 (375 954,65 DH, du 28/09 au 20/12/2026) ; débit SAHAM du 28/09/2026 ventilé avec la LCN 1222398';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=84) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=84 FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (5684, 5685, 5687) ORDER BY id FOR UPDATE;
    PERFORM id FROM lcns WHERE id IN (485, 486) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=5687 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        JOIN lcns l1 ON l1.id=485 JOIN lcns l2 ON l2.id=486
        JOIN ligne_fonctionnelle f ON f.id=60
        WHERE a.id=84 AND a.banque_id=5 AND a.status='PAYE' AND a.montant=9860.90
          AND a.date_operation='2026-09-28' AND a.date_valeur='2026-09-28'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=5 AND t.rapprochement_id=61 AND t.debit=9860.90 AND t.credit=0
          AND t.tva_deductible=0 AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
          AND l1.banque_id=5 AND l1.numero='1222398' AND l1.montant=380204.55 AND l1.nature_lcn='ESCOMPTE'
          AND l1.date_valeur='2026-09-28' AND l1.date_echeance='2026-12-15' AND l1.ligne_fonctionnelle_id=60
          AND l2.banque_id=5 AND l2.numero='1222399' AND l2.montant=375954.65 AND l2.nature_lcn='ESCOMPTE'
          AND l2.date_valeur='2026-09-28' AND l2.date_echeance='2026-12-20' AND l2.ligne_fonctionnelle_id=60
          AND f.banque_id=5 AND f.taux=5.20
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='LCN_ESCOMPTE'
               AND ((x.id=5684 AND x.referent=485 AND x.credit=380204.55) OR (x.id=5685 AND x.referent=486 AND x.credit=375954.65))
               AND x.rapprochement_id=61)=2
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.lcn_id IN (485, 486))
    ) THEN
        RAISE EXCEPTION 'V74 : agios 84, transaction 5687 ou LCN 1222398/1222399 divergents, reprise annulée';
    END IF;

    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO avant
    FROM transaction WHERE rapprochement_id=61;

    UPDATE agios SET type_agios='ESCOMPTE_LCN', periodicite='PAR_LCN', annee=2026, lcn_id=485,
        taux_annuel=5.20, taux_tva_calcul=10, montant_calcule_ht=4338.56, montant_calcule=4772.42,
        montant_facture=4807.79, montant=4807.79, libelle=t_unique, observation=o_unique
    WHERE id=84;
    UPDATE transaction SET debit=4807.79, libelle=t_unique, observation=o_unique,
        updated_at=CURRENT_TIMESTAMP WHERE id=5687;

    INSERT INTO agios (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,
                       type_agios,periodicite,annee,lcn_id,taux_annuel,taux_tva_calcul,
                       montant_calcule_ht,montant_calcule,montant_facture)
    SELECT banque_id,5053.11,date_emission,date_operation,date_valeur,t_nouveau,o_nouveau,'PAYE',
           'ESCOMPTE_LCN','PAR_LCN',2026,486,5.20,10,4561.58,5017.74,5053.11
    FROM agios WHERE id=84
    RETURNING id INTO nouvel_agios;

    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    SELECT banque_id,rapprochement_id,'AGIOS',nouvel_agios,5053.11,0,0,0,
           date_emission,date_operations,date_valeur,t_nouveau,o_nouveau,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
    FROM transaction WHERE id=5687;

    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO apres
    FROM transaction WHERE rapprochement_id=61;
    IF avant IS DISTINCT FROM apres THEN
        RAISE EXCEPTION 'V74 : les totaux du rapprochement 61 ont changé (% -> %)', avant, apres;
    END IF;
END $$;
