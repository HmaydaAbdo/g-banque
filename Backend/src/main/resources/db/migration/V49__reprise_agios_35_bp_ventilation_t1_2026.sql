-- Reprise Finance : agios 35 BP, « intérêts débiteurs » du T1 2026 — un agios par type et par période.
-- Le débit unique de la banque (79 674,99 DH, 01/04/2026, rapprochement 27, transaction 1834) est ventilé
-- (décision HMAYDA 19/11/2026, calculé = facturé pour les trois types, le reste est la commission sur caution) :
--   facilité de caisse  11 334,08 (calcul 5, agios 35 conservé avec la transaction 1834) ;
--   droit constaté       3 119,87 (calcul 67, nouvel agios) ;
--   préfinancement      48 024,60 (calcul 82, nouvel agios) ;
--   commission sur caution 17 196,44 (nouvelle commission manuelle, sans caution individuelle).
-- TVA : extraction TTC à 10 % comme V22, arrondi HALF_UP par composante ; la commission prend le reliquat,
-- de sorte que la TVA du rapprochement 27 (7 243,18) reste inchangée, comme son débit.
-- Le détail journalier de chaque calcul est rattaché à son agios, puis les trois périodes calculées sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    tva_fc  NUMERIC := round(11334.08 - 11334.08/1.10, 2);
    tva_dc  NUMERIC := round(3119.87 - 3119.87/1.10, 2);
    tva_pf  NUMERIC := round(48024.60 - 48024.60/1.10, 2);
    tva_com NUMERIC;
    obs_com CONSTANT TEXT := 'Commission sur caution du 1er trimestre 2026 : reste du débit bancaire du 01/04/2026 après les agios ; ventilation de l''agios 35.';
    id_dc BIGINT; id_pf BIGINT; id_com BIGINT;
    avant NUMERIC[]; apres NUMERIC[];
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=35) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=35 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=1834 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (5,67,82) FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1834 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=27
        WHERE a.id=35 AND a.banque_id=7 AND a.status='PAYE' AND a.montant=79674.99
          AND a.date_emission='2026-03-31' AND a.date_operation='2026-04-01' AND a.date_valeur='2026-03-31'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=7 AND t.rapprochement_id=27 AND t.debit=79674.99 AND t.credit=0 AND t.tva_deductible=7243.18
          AND r.banque_id=7 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=35)=1
    ) OR (
        SELECT count(*) FROM agios_trimestriel p
        WHERE p.banque_id=7 AND p.annee=2026 AND p.trimestre=1 AND p.agios_definitif_id IS NULL
          AND ((p.id=5  AND p.type_agios='FACILITE_CAISSE' AND p.total_agios_ttc=11334.08)
            OR (p.id=67 AND p.type_agios='DROIT_CONSTATE'  AND p.total_agios_ttc=3119.87)
            OR (p.id=82 AND p.type_agios='PREFINANCEMENT'  AND p.total_agios_ttc=48024.60))
    ) <> 3 THEN
        RAISE EXCEPTION 'V49 : agios 35, transaction 1834 ou calculs 5, 67, 82 divergents, reprise annulée';
    END IF;

    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO avant
    FROM transaction WHERE rapprochement_id=27;

    tva_com := 7243.18 - tva_fc - tva_dc - tva_pf;

    -- Facilité de caisse : agios 35 et transaction 1834 conservés.
    UPDATE agios SET montant=11334.08, type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=11334.08, montant_facture=11334.08,
        libelle='Agios facilité de caisse BP – T1 2026',
        observation='Agios de la facilité de caisse BP du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 01/04/2026 ; ventilation du débit « intérêts débiteurs »'
    WHERE id=35;
    UPDATE transaction SET debit=11334.08, tva_deductible=tva_fc, libelle='Agios facilité de caisse BP – T1 2026',
        observation='Agios de la facilité de caisse BP du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 01/04/2026 ; ventilation du débit « intérêts débiteurs »',
        updated_at=CURRENT_TIMESTAMP WHERE id=1834;

    -- Droit constaté.
    INSERT INTO agios (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,
                       type_agios,periodicite,periode_numero,annee,montant_facture,montant_calcule)
    VALUES (7,3119.87,'2026-03-31','2026-04-01','2026-03-31','Agios droit constaté BP – T1 2026',
            'Agios du droit constaté BP du 1er trimestre 2026 (du 19/03 au 31/03/2026), débités le 01/04/2026 ; ventilation du débit « intérêts débiteurs »',
            'PAYE','DROIT_CONSTATE','TRIMESTRIEL',1,2026,3119.87,3119.87) RETURNING id INTO id_dc;
    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    SELECT 7,27,'AGIOS',id_dc,3119.87,0,tva_dc,0,'2026-03-31','2026-04-01','2026-03-31',libelle,observation,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
    FROM agios WHERE id=id_dc;

    -- Préfinancement.
    INSERT INTO agios (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,
                       type_agios,periodicite,periode_numero,annee,montant_facture,montant_calcule)
    VALUES (7,48024.60,'2026-03-31','2026-04-01','2026-03-31','Agios préfinancement BP – T1 2026',
            'Agios du préfinancement BP du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 01/04/2026 ; ventilation du débit « intérêts débiteurs »',
            'PAYE','PREFINANCEMENT','TRIMESTRIEL',1,2026,48024.60,48024.60) RETURNING id INTO id_pf;
    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    SELECT 7,27,'AGIOS',id_pf,48024.60,0,tva_pf,0,'2026-03-31','2026-04-01','2026-03-31',libelle,observation,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
    FROM agios WHERE id=id_pf;

    -- Commission sur caution (reliquat du débit).
    INSERT INTO commission (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,operation)
    VALUES (7,17196.44,'2026-03-31','2026-04-01','2026-03-31','COMMISSION SUR CAUTION T1 2026',obs_com,'PAYE','CAUTION')
    RETURNING id INTO id_com;
    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    VALUES (7,27,'COMMISSION',id_com,17196.44,0,tva_com,0,'2026-03-31','2026-04-01','2026-03-31',
            'COMMISSION SUR CAUTION T1 2026',obs_com,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);

    -- Détail journalier : un calcul par agios, puis suppression des périodes calculées.
    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (5,67,82);
    UPDATE agios_journalier SET agios_id=35,    trimestre_id=NULL WHERE trimestre_id=5;
    UPDATE agios_journalier SET agios_id=id_dc, trimestre_id=NULL WHERE trimestre_id=67;
    UPDATE agios_journalier SET agios_id=id_pf, trimestre_id=NULL WHERE trimestre_id=82;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (35,id_dc,id_pf)) <> nb_lignes THEN
        RAISE EXCEPTION 'V49 : lignes journalières de l''agios 35 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (5,67,82);

    -- Le rapprochement 27 garde ses totaux.
    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO apres
    FROM transaction WHERE rapprochement_id=27;
    IF avant IS DISTINCT FROM apres THEN
        RAISE EXCEPTION 'V49 : les totaux du rapprochement 27 ont changé (% -> %)', avant, apres;
    END IF;
END $$;
