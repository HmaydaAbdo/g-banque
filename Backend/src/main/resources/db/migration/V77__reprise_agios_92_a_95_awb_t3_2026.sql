-- Reprise Finance : agios 92 à 95 AWB, T3 2026 — un agios par type et par période (fusion des débits).
-- Débités le 08/10/2026 (valeur 01/10/2026) dans le rapprochement 69 ; la TVA des quatre transactions (0,00) est conservée.
-- Décision HMAYDA 20/11/2026, écarts conservés :
--   facilité de caisse : agios 92 (71 921,51 DH, transaction 5990) et 93 (678,27 DH, transaction 5991) fusionnés dans l'agios 92 :
--     facturé 72 599,78 DH, calculé 74 394,84 DH (calcul 17, HT 67 631,70 + TVA 6 763,14), écart −1 795,06 DH (Bénéfique) ;
--     transactions 5990 et 5991 fusionnées dans la transaction 5990 (débit 72 599,78 ; TVA 0,00) ; agios 93 et transaction 5991 supprimés ;
--   droit constaté : agios 94 (112 608,34 DH, transaction 5992) et 95 (47 725,51 DH, transaction 5993) fusionnés dans l'agios 94 :
--     facturé 160 333,85 DH, calculé 160 334,08 DH (calcul 28, HT 145 758,36 + TVA 14 575,72), écart −0,23 DH (Bénéfique) ;
--     transactions 5992 et 5993 fusionnées dans la transaction 5992 (débit 160 333,85 ; TVA 0,00) ; agios 95 et transaction 5993 supprimés.
-- Débit et TVA du rapprochement 69 inchangés ; il reste clôturé. Le détail journalier de chaque calcul est rattaché à l'agios conservé,
-- puis les périodes calculées 17 et 28 (encore ouvertes) sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib_fc CONSTANT TEXT := 'Agios facilité de caisse AWB – T3 2026';
    obs_fc CONSTANT TEXT := 'Agios de la facilité de caisse AWB du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 08/10/2026 (valeur 01/10/2026) ; regroupe deux débits de la banque';
    lib_dc CONSTANT TEXT := 'Agios droit constaté AWB – T3 2026';
    obs_dc CONSTANT TEXT := 'Agios du droit constaté AWB du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 08/10/2026 (valeur 01/10/2026) ; regroupe deux débits de la banque';
    avant NUMERIC[]; apres NUMERIC[];
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=92) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (92, 93, 94, 95) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (5990, 5991, 5992, 5993) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (17, 28) ORDER BY id FOR UPDATE;

    IF (
        SELECT count(*) FROM agios a
        JOIN transaction t ON t.transaction_source='AGIOS' AND t.referent=a.id
        WHERE a.banque_id=1 AND a.status='PAYE' AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL
          AND t.banque_id=1 AND t.rapprochement_id=69 AND t.credit=0 AND t.tva_deductible=0 AND t.debit=a.montant
          AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND a.date_operation='2026-10-08' AND a.date_valeur='2026-10-01'
          AND ((a.id=92 AND t.id=5990 AND a.montant=71921.51)
            OR (a.id=93 AND t.id=5991 AND a.montant=678.27)
            OR (a.id=94 AND t.id=5992 AND a.montant=112608.34)
            OR (a.id=95 AND t.id=5993 AND a.montant=47725.51))
    ) <> 4
    OR NOT EXISTS (SELECT 1 FROM rapprochement r WHERE r.id=69 AND r.banque_id=1 AND r.statut='CLOTURE_DEFINITIVE')
    OR (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (92, 93, 94, 95))<>4
    OR (
        SELECT count(*) FROM agios_trimestriel p
        WHERE p.banque_id=1 AND p.annee=2026 AND p.trimestre=3 AND p.statut='OUVERT'
          AND p.date_debut='2026-07-01' AND p.date_fin='2026-09-30' AND p.agios_definitif_id IS NULL
          AND ((p.id=17 AND p.type_agios='FACILITE_CAISSE' AND p.total_agios_ttc=74394.84)
            OR (p.id=28 AND p.type_agios='DROIT_CONSTATE'  AND p.total_agios_ttc=160334.08))
    ) <> 2 THEN
        RAISE EXCEPTION 'V77 : agios 92 à 95, transactions 5990 à 5993 ou calculs 17 et 28 divergents, reprise annulée';
    END IF;

    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO avant
    FROM transaction WHERE rapprochement_id=69;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (17, 28);
    UPDATE agios_journalier SET agios_id=92, trimestre_id=NULL WHERE trimestre_id=17;
    UPDATE agios_journalier SET agios_id=94, trimestre_id=NULL WHERE trimestre_id=28;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (92, 94)) <> nb_lignes THEN
        RAISE EXCEPTION 'V77 : lignes journalières des agios 92 et 94 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (17, 28);

    -- Facilité de caisse : fusion de 92 et 93 dans 92.
    UPDATE transaction SET debit=72599.78, libelle=lib_fc, observation=obs_fc, updated_at=CURRENT_TIMESTAMP WHERE id=5990;
    DELETE FROM transaction WHERE id=5991;
    DELETE FROM agios WHERE id=93;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant=72599.78, montant_calcule=74394.84, montant_facture=72599.78, libelle=lib_fc, observation=obs_fc
    WHERE id=92;

    -- Droit constaté : fusion de 94 et 95 dans 94.
    UPDATE transaction SET debit=160333.85, libelle=lib_dc, observation=obs_dc, updated_at=CURRENT_TIMESTAMP WHERE id=5992;
    DELETE FROM transaction WHERE id=5993;
    DELETE FROM agios WHERE id=95;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant=160333.85, montant_calcule=160334.08, montant_facture=160333.85, libelle=lib_dc, observation=obs_dc
    WHERE id=94;

    -- Le rapprochement 69 garde ses totaux de débit et de TVA ; seul le nombre de lignes change.
    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO apres
    FROM transaction WHERE rapprochement_id=69;
    IF avant IS DISTINCT FROM apres THEN
        RAISE EXCEPTION 'V77 : les totaux du rapprochement 69 ont changé (% -> %)', avant, apres;
    END IF;
END $$;
