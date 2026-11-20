-- Reprise Finance : agios 66, 67 et 68 AWB, T2 2026 — un agios par type et par période.
-- Agios 66 (71 696,44 DH, transaction 3960) = facilité de caisse : calculé 74 391,76 DH (calcul 7, clôturé, HT 67 628,89 + TVA 6 762,87),
--   écart −2 695,32 DH (Bénéfique), conservé.
-- Agios 67 (172 795,55 DH, transaction 3961) et 68 (29 541,02 DH, transaction 3962) = droit constaté, fusionnés (décision HMAYDA 20/11/2026) :
--   agios 67 conservé : facturé 202 336,57 DH, calculé 193 047,00 DH (calcul 64, encore ouvert, HT 175 497,34 + TVA 17 549,66),
--   écart +9 289,57 DH (Réclamation), conservé ;
--   transactions 3961 et 3962 fusionnées dans la transaction 3961 (débit 202 336,57 ; TVA 0,00 + 0,00 conservée) ;
--   agios 68 et transaction 3962 supprimés. Débit et TVA du rapprochement 51 inchangés ; il reste clôturé.
-- Débités le 14/07/2026, valeur 01/07, rapprochement 51. Le détail journalier de chaque calcul est rattaché à son agios,
-- puis les périodes calculées 7 et 64 sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib_fc CONSTANT TEXT := 'Agios facilité de caisse AWB – T2 2026';
    obs_fc CONSTANT TEXT := 'Agios de la facilité de caisse AWB du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 14/07/2026 (valeur 01/07/2026)';
    lib_dc CONSTANT TEXT := 'Agios droit constaté AWB – T2 2026';
    obs_dc CONSTANT TEXT := 'Agios du droit constaté AWB du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 14/07/2026 (valeur 01/07/2026) ; regroupe deux débits de la banque';
    avant NUMERIC[]; apres NUMERIC[];
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=66) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (66, 67, 68) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (3960, 3961, 3962) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (7, 64) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a66
        JOIN agios a67 ON a67.id=67
        JOIN agios a68 ON a68.id=68
        JOIN transaction t66 ON t66.id=3960 AND t66.transaction_source='AGIOS' AND t66.referent=a66.id
        JOIN transaction t67 ON t67.id=3961 AND t67.transaction_source='AGIOS' AND t67.referent=a67.id
        JOIN transaction t68 ON t68.id=3962 AND t68.transaction_source='AGIOS' AND t68.referent=a68.id
        JOIN rapprochement r ON r.id=51
        JOIN agios_trimestriel pf ON pf.id=7
        JOIN agios_trimestriel pd ON pd.id=64
        WHERE a66.id=66 AND a66.banque_id=1 AND a66.status='PAYE' AND a66.montant=71696.44
          AND a66.date_operation='2026-07-14' AND a66.date_valeur='2026-07-01'
          AND a66.type_agios IS NULL AND a66.periodicite IS NULL AND a66.periode_numero IS NULL
          AND a66.annee IS NULL AND a66.montant_facture IS NULL AND a66.montant_calcule IS NULL
          AND a67.banque_id=1 AND a67.status='PAYE' AND a67.montant=172795.55
          AND a67.date_operation='2026-07-14' AND a67.date_valeur='2026-07-01'
          AND a67.type_agios IS NULL AND a67.periodicite IS NULL AND a67.periode_numero IS NULL
          AND a67.annee IS NULL AND a67.montant_facture IS NULL AND a67.montant_calcule IS NULL
          AND a68.banque_id=1 AND a68.status='PAYE' AND a68.montant=29541.02
          AND a68.date_operation='2026-07-14' AND a68.date_valeur='2026-07-01'
          AND a68.type_agios IS NULL AND a68.periodicite IS NULL AND a68.periode_numero IS NULL
          AND a68.annee IS NULL AND a68.montant_facture IS NULL AND a68.montant_calcule IS NULL
          AND t66.banque_id=1 AND t66.rapprochement_id=51 AND t66.debit=71696.44 AND t66.credit=0 AND t66.tva_deductible=0
          AND t66.date_operations='2026-07-14' AND t66.date_valeur='2026-07-01'
          AND t67.banque_id=1 AND t67.rapprochement_id=51 AND t67.debit=172795.55 AND t67.credit=0 AND t67.tva_deductible=0
          AND t67.date_operations='2026-07-14' AND t67.date_valeur='2026-07-01'
          AND t68.banque_id=1 AND t68.rapprochement_id=51 AND t68.debit=29541.02 AND t68.credit=0 AND t68.tva_deductible=0
          AND t68.date_operations='2026-07-14' AND t68.date_valeur='2026-07-01'
          AND r.banque_id=1 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (66, 67, 68))=3
          AND pf.banque_id=1 AND pf.type_agios='FACILITE_CAISSE' AND pf.annee=2026 AND pf.trimestre=2
          AND pf.statut='CLOTURE' AND pf.date_debut='2026-04-01' AND pf.date_fin='2026-06-30' AND pf.total_agios_ttc=74391.76
          AND pf.agios_definitif_id IS NULL
          AND pd.banque_id=1 AND pd.type_agios='DROIT_CONSTATE' AND pd.annee=2026 AND pd.trimestre=2
          AND pd.statut='OUVERT' AND pd.date_debut='2026-04-01' AND pd.date_fin='2026-06-30' AND pd.total_agios_ttc=193047.00
          AND pd.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V70 : agios 66, 67 et 68, transactions 3960 à 3962 ou calculs 7 et 64 divergents, reprise annulée';
    END IF;

    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO avant
    FROM transaction WHERE rapprochement_id=51;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (7, 64);
    UPDATE agios_journalier SET agios_id=66, trimestre_id=NULL WHERE trimestre_id=7;
    UPDATE agios_journalier SET agios_id=67, trimestre_id=NULL WHERE trimestre_id=64;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (66, 67)) <> nb_lignes THEN
        RAISE EXCEPTION 'V70 : lignes journalières des agios 66 et 67 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (7, 64);

    -- Facilité de caisse.
    UPDATE transaction SET libelle=lib_fc, observation=obs_fc, updated_at=CURRENT_TIMESTAMP WHERE id=3960;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=74391.76, montant_facture=71696.44, libelle=lib_fc, observation=obs_fc
    WHERE id=66;

    -- Droit constaté : fusion de 67 et 68 dans 67.
    UPDATE transaction SET debit=202336.57, libelle=lib_dc, observation=obs_dc, updated_at=CURRENT_TIMESTAMP WHERE id=3961;
    DELETE FROM transaction WHERE id=3962;
    DELETE FROM agios WHERE id=68;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant=202336.57, montant_calcule=193047.00, montant_facture=202336.57, libelle=lib_dc, observation=obs_dc
    WHERE id=67;

    -- Le rapprochement 51 garde ses totaux de débit et de TVA ; seul le nombre de lignes change.
    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO apres
    FROM transaction WHERE rapprochement_id=51;
    IF avant IS DISTINCT FROM apres THEN
        RAISE EXCEPTION 'V70 : les totaux du rapprochement 51 ont changé (% -> %)', avant, apres;
    END IF;
END $$;
