-- Reprise Finance : agios 58 BP, « intérêts débiteurs » du T2 2026 — un agios par type et par période.
-- Le débit unique de la banque (106 627,03 DH, 02/07/2026, valeur 30/06, rapprochement 52, transaction 3716) est ventilé
-- (décision HMAYDA 20/11/2026, montants calculés conservés, le reste est la commission sur caution) :
--   facilité de caisse     13 230,26 (calcul 11, calculé 14 777,59, écart −1 547,33 ; agios 58 conservé avec la transaction 3716) ;
--   préfinancement         35 723,57 (calcul 15, calculé 115 124,89, écart −79 401,32 ; nouvel agios) ;
--   droit constaté         24 556,95 (calcul 26, calculé 25 269,26, écart −712,31 ; nouvel agios) ;
--   commission sur caution 33 116,25 (nouvelle commission manuelle, sans caution individuelle).
-- TVA : la transaction 3716 porte une TVA de 0,00, conservée ; toutes les composantes sont à 0,00 et les totaux
-- du rapprochement 52 (débit, TVA) restent inchangés.
-- Le détail journalier de chaque calcul est rattaché à son agios, puis les trois périodes calculées sont supprimées.
-- L'agios 114 (complément T2, PREVU, sans transaction) n'est pas touché.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    obs_com CONSTANT TEXT := 'Commission sur caution du 2ème trimestre 2026 : reste du débit bancaire du 02/07/2026 après les agios ; ventilation de l''agios 58.';
    id_pf BIGINT; id_dc BIGINT; id_com BIGINT;
    avant NUMERIC[]; apres NUMERIC[];
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=58) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=58 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3716 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (11,15,26) FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3716 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=52
        WHERE a.id=58 AND a.banque_id=7 AND a.status='PAYE' AND a.montant=106627.03
          AND a.date_emission='2026-07-02' AND a.date_operation='2026-07-02' AND a.date_valeur='2026-06-30'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=7 AND t.rapprochement_id=52 AND t.debit=106627.03 AND t.credit=0 AND t.tva_deductible=0
          AND r.banque_id=7 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=58)=1
    ) OR (
        SELECT count(*) FROM agios_trimestriel p
        WHERE p.banque_id=7 AND p.annee=2026 AND p.trimestre=2 AND p.agios_definitif_id IS NULL AND p.statut='CLOTURE'
          AND ((p.id=11 AND p.type_agios='FACILITE_CAISSE' AND p.total_agios_ttc=14777.59)
            OR (p.id=15 AND p.type_agios='PREFINANCEMENT'  AND p.total_agios_ttc=115124.89)
            OR (p.id=26 AND p.type_agios='DROIT_CONSTATE'  AND p.total_agios_ttc=25269.26))
    ) <> 3 THEN
        RAISE EXCEPTION 'V64 : agios 58, transaction 3716 ou calculs 11, 15, 26 divergents, reprise annulée';
    END IF;

    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO avant
    FROM transaction WHERE rapprochement_id=52;

    -- Facilité de caisse : agios 58 et transaction 3716 conservés.
    UPDATE agios SET montant=13230.26, type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=14777.59, montant_facture=13230.26,
        libelle='Agios facilité de caisse BP – T2 2026',
        observation='Agios de la facilité de caisse BP du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 02/07/2026 (valeur 30/06/2026) ; ventilation du débit « intérêts débiteurs »'
    WHERE id=58;
    UPDATE transaction SET debit=13230.26, libelle='Agios facilité de caisse BP – T2 2026',
        observation='Agios de la facilité de caisse BP du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 02/07/2026 (valeur 30/06/2026) ; ventilation du débit « intérêts débiteurs »',
        updated_at=CURRENT_TIMESTAMP WHERE id=3716;

    -- Préfinancement.
    INSERT INTO agios (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,
                       type_agios,periodicite,periode_numero,annee,montant_facture,montant_calcule)
    VALUES (7,35723.57,'2026-07-02','2026-07-02','2026-06-30','Agios préfinancement BP – T2 2026',
            'Agios du préfinancement BP du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 02/07/2026 (valeur 30/06/2026) ; ventilation du débit « intérêts débiteurs »',
            'PAYE','PREFINANCEMENT','TRIMESTRIEL',2,2026,35723.57,115124.89) RETURNING id INTO id_pf;
    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    SELECT 7,52,'AGIOS',id_pf,35723.57,0,0,0,'2026-07-02','2026-07-02','2026-06-30',libelle,observation,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
    FROM agios WHERE id=id_pf;

    -- Droit constaté.
    INSERT INTO agios (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,
                       type_agios,periodicite,periode_numero,annee,montant_facture,montant_calcule)
    VALUES (7,24556.95,'2026-07-02','2026-07-02','2026-06-30','Agios droit constaté BP – T2 2026',
            'Agios du droit constaté BP du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 02/07/2026 (valeur 30/06/2026) ; ventilation du débit « intérêts débiteurs »',
            'PAYE','DROIT_CONSTATE','TRIMESTRIEL',2,2026,24556.95,25269.26) RETURNING id INTO id_dc;
    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    SELECT 7,52,'AGIOS',id_dc,24556.95,0,0,0,'2026-07-02','2026-07-02','2026-06-30',libelle,observation,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
    FROM agios WHERE id=id_dc;

    -- Commission sur caution (reliquat du débit).
    INSERT INTO commission (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,operation)
    VALUES (7,33116.25,'2026-07-02','2026-07-02','2026-06-30','COMMISSION SUR CAUTION T2 2026',obs_com,'PAYE','CAUTION')
    RETURNING id INTO id_com;
    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    VALUES (7,52,'COMMISSION',id_com,33116.25,0,0,0,'2026-07-02','2026-07-02','2026-06-30',
            'COMMISSION SUR CAUTION T2 2026',obs_com,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);

    -- Détail journalier : un calcul par agios, puis suppression des périodes calculées.
    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (11,15,26);
    UPDATE agios_journalier SET agios_id=58,    trimestre_id=NULL WHERE trimestre_id=11;
    UPDATE agios_journalier SET agios_id=id_pf, trimestre_id=NULL WHERE trimestre_id=15;
    UPDATE agios_journalier SET agios_id=id_dc, trimestre_id=NULL WHERE trimestre_id=26;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (58,id_pf,id_dc)) <> nb_lignes THEN
        RAISE EXCEPTION 'V64 : lignes journalières de l''agios 58 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (11,15,26);

    -- Le rapprochement 52 garde ses totaux de débit et de TVA ; seul le nombre de lignes change.
    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO apres
    FROM transaction WHERE rapprochement_id=52;
    IF avant IS DISTINCT FROM apres THEN
        RAISE EXCEPTION 'V64 : les totaux du rapprochement 52 ont changé (% -> %)', avant, apres;
    END IF;
END $$;
