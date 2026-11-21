-- Reprise Finance : agios 121 AWB (prévu) — cumul de trois LCN escomptées le 04/11/2026, ventilé en un agios prévu par LCN.
-- Agios 121 : prévu 15 995,71 DH, émis le 04/11/2026, sans transaction ni date de débit (non rapproché).
-- Décision HMAYDA 21/11/2026 : c'est le cumul des LCN 1222444 (n° stocké 12222444, id 516), 1222445 (id 517) et 1222446 (id 518),
-- escomptées sur la ligne 7 à 5,75 %, jours inclusifs, base 360, TVA théorique 10 % :
--   LCN 12222444 : 591 290,04 DH du 04/11 au 26/12/2026 (53 jours) -> HT 5 005,43 + TVA 500,54 = calculé 5 505,97 DH
--   LCN 1222445  : 579 102,40 DH du 04/11 au 25/12/2026 (52 jours) -> HT 4 809,77 + TVA 480,98 = calculé 5 290,75 DH
--   LCN 1222446  : 629 600,27 DH du 04/11 au 20/12/2026 (47 jours) -> HT 4 726,37 + TVA 472,64 = calculé 5 199,01 DH
-- Calculé total 15 995,73 DH pour un prévu de 15 995,71 DH (écart prévisionnel −0,02 DH).
-- Modèle de l'application pour une LCN rapprochée (AgiosEscompteLcnService) : un agios PREVU par LCN, de type ESCOMPTE_LCN, avec le taux,
-- le HT calculé et un montant prévu égal à ce HT ; facturé, calculé TTC et taux de TVA restent vides jusqu'au rapprochement.
-- L'agios 121 est conservé pour la LCN 516 ; deux nouveaux agios prévus sont créés pour les LCN 517 et 518.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib1 CONSTANT TEXT := 'Agios escompte LCN n° 12222444 – AWB';
    lib2 CONSTANT TEXT := 'Agios escompte LCN n° 1222445 – AWB';
    lib3 CONSTANT TEXT := 'Agios escompte LCN n° 1222446 – AWB';
    obs1 CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 12222444 (591 290,04 DH, du 04/11/2026 au 26/12/2026)';
    obs2 CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 1222445 (579 102,40 DH, du 04/11/2026 au 25/12/2026)';
    obs3 CONSTANT TEXT := 'Agios de l''escompte de la LCN n° 1222446 (629 600,27 DH, du 04/11/2026 au 20/12/2026)';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=121) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=121 FOR UPDATE;
    PERFORM id FROM lcns WHERE id IN (516, 517, 518) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN lcns l1 ON l1.id=516 JOIN lcns l2 ON l2.id=517 JOIN lcns l3 ON l3.id=518
        JOIN ligne_fonctionnelle f ON f.id=7
        WHERE a.id=121 AND a.banque_id=1 AND a.status='PREVU' AND a.montant=15995.71
          AND a.date_operation IS NULL AND a.date_valeur IS NULL AND a.date_emission='2026-11-04'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL AND a.annee IS NULL
          AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL AND a.lcn_id IS NULL
          AND l1.banque_id=1 AND l1.numero='12222444' AND l1.montant=591290.04 AND l1.nature_lcn='ESCOMPTE'
          AND l1.date_valeur='2026-11-04' AND l1.date_echeance='2026-12-26' AND l1.ligne_fonctionnelle_id=7
          AND l2.banque_id=1 AND l2.numero='1222445' AND l2.montant=579102.40 AND l2.nature_lcn='ESCOMPTE'
          AND l2.date_valeur='2026-11-04' AND l2.date_echeance='2026-12-25' AND l2.ligne_fonctionnelle_id=7
          AND l3.banque_id=1 AND l3.numero='1222446' AND l3.montant=629600.27 AND l3.nature_lcn='ESCOMPTE'
          AND l3.date_valeur='2026-11-04' AND l3.date_echeance='2026-12-20' AND l3.ligne_fonctionnelle_id=7
          AND f.banque_id=1 AND f.taux=5.75
          AND NOT EXISTS (SELECT 1 FROM transaction t WHERE t.transaction_source='AGIOS' AND t.referent=121)
          AND NOT EXISTS (SELECT 1 FROM agios_journalier j WHERE j.agios_id=121)
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.lcn_id IN (516, 517, 518))
    ) THEN
        RAISE EXCEPTION 'V82 : agios 121 ou LCN 1222444/1222445/1222446 divergents, reprise annulée';
    END IF;

    UPDATE agios SET type_agios='ESCOMPTE_LCN', periodicite='PAR_LCN', annee=2026, lcn_id=516,
        taux_annuel=5.75, montant_calcule_ht=5005.43, montant=5005.43, libelle=lib1, observation=obs1
    WHERE id=121;

    INSERT INTO agios (banque_id,montant,date_emission,libelle,observation,status,
                       type_agios,periodicite,annee,lcn_id,taux_annuel,montant_calcule_ht)
    SELECT banque_id,4809.77,date_emission,lib2,obs2,'PREVU','ESCOMPTE_LCN','PAR_LCN',2026,517,5.75,4809.77
    FROM agios WHERE id=121;
    INSERT INTO agios (banque_id,montant,date_emission,libelle,observation,status,
                       type_agios,periodicite,annee,lcn_id,taux_annuel,montant_calcule_ht)
    SELECT banque_id,4726.37,date_emission,lib3,obs3,'PREVU','ESCOMPTE_LCN','PAR_LCN',2026,518,5.75,4726.37
    FROM agios WHERE id=121;
END $$;
