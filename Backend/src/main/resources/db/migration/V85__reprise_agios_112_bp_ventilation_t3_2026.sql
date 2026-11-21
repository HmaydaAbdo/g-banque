-- Reprise Finance : agios 112 BP, « intérêts débiteurs » du T3 2026 — un agios par type et par période, plus la commission sur caution.
-- Le débit unique de la banque (149 954,40 DH, 02/10/2026, valeur 30/09, rapprochement 70, transaction 6143) est ventilé
-- (décision HMAYDA 21/11/2026, montants calculés conservés, le reste est la commission sur caution) :
--   facilité de caisse     3 636,65 (calcul 21, calculé 3 664,18, écart −27,53 ; agios 112 conservé avec la transaction 6143) ;
--   droit constaté        68 848,81 (calcul 35, calculé 72 073,35, écart −3 224,54 ; nouvel agios) ;
--   commission sur caution 77 468,94 (nouvelle commission manuelle, sans caution individuelle).
-- Le préfinancement du T3 de BP est l'agios prévu 113 (V83) : il n'est pas concerné.
-- TVA : la transaction 6143 porte une TVA de 0,00, conservée ; les totaux du rapprochement 70 (débit, TVA) restent inchangés.
-- Le détail journalier de chaque calcul est rattaché à son agios, puis les périodes calculées 21 et 35 sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    obs_com CONSTANT TEXT := 'Commission sur caution du 3ème trimestre 2026 : reste du débit bancaire du 02/10/2026 après les agios ; ventilation de l''agios 112.';
    id_dc BIGINT; id_com BIGINT;
    avant NUMERIC[]; apres NUMERIC[];
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=112) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=112 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=6143 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (21, 35) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=6143 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=70
        WHERE a.id=112 AND a.banque_id=7 AND a.status='PAYE' AND a.montant=149954.40
          AND a.date_emission='2026-10-02' AND a.date_operation='2026-10-02' AND a.date_valeur='2026-09-30'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL
          AND t.banque_id=7 AND t.rapprochement_id=70 AND t.debit=149954.40 AND t.credit=0 AND t.tva_deductible=0
          AND r.banque_id=7 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=112)=1
    ) OR (
        SELECT count(*) FROM agios_trimestriel p
        WHERE p.banque_id=7 AND p.annee=2026 AND p.trimestre=3 AND p.agios_definitif_id IS NULL AND p.statut='OUVERT'
          AND p.date_debut='2026-07-01' AND p.date_fin='2026-09-30'
          AND ((p.id=21 AND p.type_agios='FACILITE_CAISSE' AND p.total_agios_ttc=3664.18)
            OR (p.id=35 AND p.type_agios='DROIT_CONSTATE'  AND p.total_agios_ttc=72073.35))
    ) <> 2 THEN
        RAISE EXCEPTION 'V85 : agios 112, transaction 6143 ou calculs 21 et 35 divergents, reprise annulée';
    END IF;

    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO avant
    FROM transaction WHERE rapprochement_id=70;

    -- Facilité de caisse : agios 112 et transaction 6143 conservés.
    UPDATE agios SET montant=3636.65, type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=3664.18, montant_facture=3636.65,
        libelle='Agios facilité de caisse BP – T3 2026',
        observation='Agios de la facilité de caisse BP du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 02/10/2026 (valeur 30/09/2026) ; ventilation du débit « intérêts débiteurs »'
    WHERE id=112;
    UPDATE transaction SET debit=3636.65, libelle='Agios facilité de caisse BP – T3 2026',
        observation='Agios de la facilité de caisse BP du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 02/10/2026 (valeur 30/09/2026) ; ventilation du débit « intérêts débiteurs »',
        updated_at=CURRENT_TIMESTAMP WHERE id=6143;

    -- Droit constaté.
    INSERT INTO agios (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,
                       type_agios,periodicite,periode_numero,annee,montant_facture,montant_calcule)
    VALUES (7,68848.81,'2026-10-02','2026-10-02','2026-09-30','Agios droit constaté BP – T3 2026',
            'Agios du droit constaté BP du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 02/10/2026 (valeur 30/09/2026) ; ventilation du débit « intérêts débiteurs »',
            'PAYE','DROIT_CONSTATE','TRIMESTRIEL',3,2026,68848.81,72073.35) RETURNING id INTO id_dc;
    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    SELECT 7,70,'AGIOS',id_dc,68848.81,0,0,0,'2026-10-02','2026-10-02','2026-09-30',libelle,observation,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
    FROM agios WHERE id=id_dc;

    -- Commission sur caution (reliquat du débit).
    INSERT INTO commission (banque_id,montant,date_emission,date_operation,date_valeur,libelle,observation,status,operation)
    VALUES (7,77468.94,'2026-10-02','2026-10-02','2026-09-30','COMMISSION SUR CAUTION T3 2026',obs_com,'PAYE','CAUTION')
    RETURNING id INTO id_com;
    INSERT INTO transaction (banque_id,rapprochement_id,transaction_source,referent,debit,credit,tva_deductible,tva_collectee,
                             date_emission,date_operations,date_valeur,libelle,observation,created_at,updated_at)
    VALUES (7,70,'COMMISSION',id_com,77468.94,0,0,0,'2026-10-02','2026-10-02','2026-09-30',
            'COMMISSION SUR CAUTION T3 2026',obs_com,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP);

    -- Détail journalier : un calcul par agios, puis suppression des périodes calculées.
    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (21, 35);
    UPDATE agios_journalier SET agios_id=112,   trimestre_id=NULL WHERE trimestre_id=21;
    UPDATE agios_journalier SET agios_id=id_dc, trimestre_id=NULL WHERE trimestre_id=35;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (112, id_dc)) <> nb_lignes THEN
        RAISE EXCEPTION 'V85 : lignes journalières des agios 112 et du droit constaté non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (21, 35);

    -- Le rapprochement 70 garde ses totaux de débit et de TVA ; seul le nombre de lignes change.
    SELECT ARRAY[sum(debit), sum(credit), sum(tva_deductible), sum(tva_collectee)] INTO apres
    FROM transaction WHERE rapprochement_id=70;
    IF avant IS DISTINCT FROM apres THEN
        RAISE EXCEPTION 'V85 : les totaux du rapprochement 70 ont changé (% -> %)', avant, apres;
    END IF;
END $$;
