-- Reprise Finance : agios 18 AWB, remise à l'escompte du 10/03/2026 (rapprochement 16).
-- Un seul débit de 6 644,93 DH couvre deux LCN escomptées : 9637783 (LCN 281) et 9637779 (LCN 282).
-- Il est ventilé en un agios par LCN, selon le modèle validé : l'agios 18 et la transaction 1118 sont conservés
-- pour la LCN 9637783 ; un nouvel agios et une nouvelle transaction sont créés pour la LCN 9637779.
-- Ligne d'escompte 7 à 5,75 %, jours inclusifs, base 360, TVA 10 % :
--   LCN 9637783 : 480 900 DH sur 50 jours  -> HT 3 840,52 + TVA 384,05 = 4 224,57 DH
--   LCN 9637779 : 430 500,20 DH sur 32 jours -> HT 2 200,33 + TVA 220,03 = 2 420,36 DH
-- Total 6 644,93 DH (TVA 604,08) : montant et TVA du débit initial conservés, écart 0,00 pour chaque agios.
-- Le rapprochement 16 reste clôturé, ses totaux débit et TVA inchangés. Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    nouvel_agios BIGINT;
    t_unique CONSTANT TEXT := 'Agios escompte LCN n° 9637783 – AWB';
    t_nouveau CONSTANT TEXT := 'Agios escompte LCN n° 9637779 – AWB';
    o_unique CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 9637783 (480 900 DH, du 10/03 au 28/04/2026) ; débit AWB du 10/03/2026 ventilé avec la LCN 9637779';
    o_nouveau CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 9637779 (430 500,20 DH, du 10/03 au 10/04/2026) ; débit AWB du 10/03/2026 ventilé avec la LCN 9637783';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=18) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=18 FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (1115,1116,1118) FOR UPDATE;
    PERFORM id FROM lcns WHERE id IN (281,282) FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1118 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        JOIN lcns l1 ON l1.id=281 JOIN lcns l2 ON l2.id=282
        JOIN ligne_fonctionnelle f ON f.id=7
        WHERE a.id=18 AND a.banque_id=1 AND a.status='PAYE' AND a.montant=6644.93
          AND a.date_operation='2026-03-10' AND a.date_valeur='2026-03-10'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=1 AND t.rapprochement_id=16 AND t.debit=6644.93 AND t.credit=0
          AND t.tva_deductible=604.08 AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND r.banque_id=1 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
          AND l1.banque_id=1 AND l1.numero='9637783' AND l1.montant=480900 AND l1.nature_lcn='ESCOMPTE'
          AND l1.date_valeur='2026-03-10' AND l1.date_echeance='2026-04-28' AND l1.ligne_fonctionnelle_id=7
          AND l2.banque_id=1 AND l2.numero='9637779' AND l2.montant=430500.20 AND l2.nature_lcn='ESCOMPTE'
          AND l2.date_valeur='2026-03-10' AND l2.date_echeance='2026-04-10' AND l2.ligne_fonctionnelle_id=7
          AND f.banque_id=1 AND f.taux=5.75
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='LCN_ESCOMPTE'
               AND ((x.id=1115 AND x.referent=281 AND x.credit=480900) OR (x.id=1116 AND x.referent=282 AND x.credit=430500.20))
               AND x.rapprochement_id=16)=2
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.lcn_id IN (281,282))
    ) THEN
        RAISE EXCEPTION 'V36 : agios 18, transaction 1118 ou LCN 9637783/9637779 divergents, reprise annulée';
    END IF;

    UPDATE agios SET type_agios='ESCOMPTE_LCN', periodicite='PAR_LCN', annee=2026, lcn_id=281,
        taux_escompte=5.75, taux_tva_calcul=10, montant_calcule_ht=3840.52, montant_calcule=4224.57,
        montant_facture=4224.57, montant=4224.57, libelle=t_unique, observation=o_unique
    WHERE id=18;
    UPDATE transaction SET debit=4224.57, tva_deductible=384.05, libelle=t_unique, observation=o_unique,
        updated_at=CURRENT_TIMESTAMP WHERE id=1118;

    INSERT INTO agios (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,
                       type_agios,periodicite,annee,lcn_id,taux_escompte,taux_tva_calcul,
                       montant_calcule_ht,montant_calcule,montant_facture)
    SELECT banque_id,2420.36,date_emission,date_operation,date_valeur,t_nouveau,o_nouveau,'PAYE',
           'ESCOMPTE_LCN','PAR_LCN',2026,282,5.75,10,2200.33,2420.36,2420.36
    FROM agios WHERE id=18
    RETURNING id INTO nouvel_agios;

    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    SELECT banque_id,rapprochement_id,'AGIOS',nouvel_agios,2420.36,0,220.03,0,
           date_emission,date_operations,date_valeur,t_nouveau,o_nouveau,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
    FROM transaction WHERE id=1118;
END $$;
