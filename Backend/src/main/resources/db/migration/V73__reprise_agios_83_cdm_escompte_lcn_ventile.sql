-- Reprise Finance : agios 83 CDM, remise à l'escompte du 28/09/2026 (rapprochement 63).
-- Un seul débit de 9 060,83 DH couvre deux LCN escomptées : 1222397 (LCN 487) et 1222396 (LCN 488).
-- Il est ventilé en un agios par LCN, selon le modèle validé (V36) : l'agios 83 et la transaction 5674 sont conservés
-- pour la LCN 1222397 ; un nouvel agios et une nouvelle transaction sont créés pour la LCN 1222396.
-- Ligne d'escompte 13 à 5,50 %, jours inclusifs, base 360, TVA théorique 10 % :
--   LCN 1222397 : 368 600,80 DH du 28/09 au 10/12/2026 (74 jours) -> HT 4 167,24 + TVA 416,72 = calculé 4 583,96 DH
--   LCN 1222396 : 375 200,40 DH du 28/09 au 05/12/2026 (69 jours) -> HT 3 955,24 + TVA 395,52 = calculé 4 350,76 DH
-- Calculé total 8 934,72 DH, facturé 9 060,83 DH, écart +126,11 DH (Réclamation). Décision HMAYDA 20/11/2026 : l'écart est
-- réparti par moitié entre les deux LCN, le centime restant allant à la première :
--   LCN 1222397 : facturé 4 647,02 DH (écart +63,06) ; LCN 1222396 : facturé 4 413,81 DH (écart +63,05).
-- La TVA de la transaction d'origine (0,00) est conservée sur les deux. Le rapprochement 63 reste clôturé, débit et TVA inchangés.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    nouvel_agios BIGINT;
    avant NUMERIC[]; apres NUMERIC[];
    t_unique CONSTANT TEXT := 'Agios escompte LCN n° 1222397 – CDM';
    t_nouveau CONSTANT TEXT := 'Agios escompte LCN n° 1222396 – CDM';
    o_unique CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 1222397 (368 600,80 DH, du 28/09 au 10/12/2026) ; débit CDM du 28/09/2026 ventilé avec la LCN 1222396';
    o_nouveau CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 1222396 (375 200,40 DH, du 28/09 au 05/12/2026) ; débit CDM du 28/09/2026 ventilé avec la LCN 1222397';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=83) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=83 FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (5664, 5665, 5674) ORDER BY id FOR UPDATE;
    PERFORM id FROM lcns WHERE id IN (487, 488) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=5674 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        JOIN lcns l1 ON l1.id=487 JOIN lcns l2 ON l2.id=488
        JOIN ligne_fonctionnelle f ON f.id=13
        WHERE a.id=83 AND a.banque_id=4 AND a.status='PAYE' AND a.montant=9060.83
          AND a.date_operation='2026-09-28' AND a.date_valeur='2026-09-25'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=4 AND t.rapprochement_id=63 AND t.debit=9060.83 AND t.credit=0
          AND t.tva_deductible=0 AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND r.banque_id=4 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
          AND l1.banque_id=4 AND l1.numero='1222397' AND l1.montant=368600.80 AND l1.nature_lcn='ESCOMPTE'
          AND l1.date_valeur='2026-09-28' AND l1.date_echeance='2026-12-10' AND l1.ligne_fonctionnelle_id=13
          AND l2.banque_id=4 AND l2.numero='1222396' AND l2.montant=375200.40 AND l2.nature_lcn='ESCOMPTE'
          AND l2.date_valeur='2026-09-28' AND l2.date_echeance='2026-12-05' AND l2.ligne_fonctionnelle_id=13
          AND f.banque_id=4 AND f.taux=5.50
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='LCN_ESCOMPTE'
               AND ((x.id=5664 AND x.referent=487 AND x.credit=368600.80) OR (x.id=5665 AND x.referent=488 AND x.credit=375200.40))
               AND x.rapprochement_id=63)=2
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.lcn_id IN (487, 488))
    ) THEN
        RAISE EXCEPTION 'V73 : agios 83, transaction 5674 ou LCN 1222397/1222396 divergents, reprise annulée';
    END IF;

    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO avant
    FROM transaction WHERE rapprochement_id=63;

    UPDATE agios SET type_agios='ESCOMPTE_LCN', periodicite='PAR_LCN', annee=2026, lcn_id=487,
        taux_annuel=5.50, taux_tva_calcul=10, montant_calcule_ht=4167.24, montant_calcule=4583.96,
        montant_facture=4647.02, montant=4647.02, libelle=t_unique, observation=o_unique
    WHERE id=83;
    UPDATE transaction SET debit=4647.02, libelle=t_unique, observation=o_unique,
        updated_at=CURRENT_TIMESTAMP WHERE id=5674;

    INSERT INTO agios (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,
                       type_agios,periodicite,annee,lcn_id,taux_annuel,taux_tva_calcul,
                       montant_calcule_ht,montant_calcule,montant_facture)
    SELECT banque_id,4413.81,date_emission,date_operation,date_valeur,t_nouveau,o_nouveau,'PAYE',
           'ESCOMPTE_LCN','PAR_LCN',2026,488,5.50,10,3955.24,4350.76,4413.81
    FROM agios WHERE id=83
    RETURNING id INTO nouvel_agios;

    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    SELECT banque_id,rapprochement_id,'AGIOS',nouvel_agios,4413.81,0,0,0,
           date_emission,date_operations,date_valeur,t_nouveau,o_nouveau,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
    FROM transaction WHERE id=5674;

    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO apres
    FROM transaction WHERE rapprochement_id=63;
    IF avant IS DISTINCT FROM apres THEN
        RAISE EXCEPTION 'V73 : les totaux du rapprochement 63 ont changé (% -> %)', avant, apres;
    END IF;
END $$;
