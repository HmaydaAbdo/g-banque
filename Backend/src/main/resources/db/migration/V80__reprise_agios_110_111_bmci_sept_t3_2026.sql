-- Reprise Finance : agios 110 et 111 BMCI — factoring de septembre 2026 et facilité de caisse du T3 2026.
-- Débités dans le rapprochement 74 (clôture provisoire) ; la TVA des deux transactions (0,00) est conservée telle quelle.
-- Décision HMAYDA 20/11/2026, écarts conservés :
--   agios 110 (253 727,96 DH, débité le 02/10/2026, valeur 01/10, transaction 6117) = factoring de septembre : calculé 248 863,63 DH
--     (calcul 37, HT 226 239,60 + TVA 22 624,03), écart +4 864,33 DH (Réclamation) ;
--   agios 111 (23 251,29 DH, débité le 30/09/2026, valeur 01/10, transaction 6122) = facilité de caisse du T3 : calculé 23 251,33 DH
--     (calcul 18, HT 21 137,54 + TVA 2 113,79), écart −0,04 DH (Bénéfique).
-- Le détail journalier de chaque calcul est rattaché à son agios, puis les périodes calculées 18 et 37 (encore ouvertes) sont supprimées.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib_f CONSTANT TEXT := 'Agios factoring BMCI – septembre 2026';
    obs_f CONSTANT TEXT := 'Agios du factoring BMCI du mois de septembre 2026 (du 01/09 au 30/09/2026), débités le 02/10/2026 (valeur 01/10/2026)';
    lib_fc CONSTANT TEXT := 'Agios facilité de caisse BMCI – T3 2026';
    obs_fc CONSTANT TEXT := 'Agios de la facilité de caisse BMCI du 3ème trimestre 2026 (du 01/07 au 30/09/2026), débités le 30/09/2026 (valeur 01/10/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=110) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (110, 111) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (6117, 6122) ORDER BY id FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id IN (18, 37) ORDER BY id FOR UPDATE;

    IF (
        SELECT count(*) FROM agios a
        JOIN transaction t ON t.transaction_source='AGIOS' AND t.referent=a.id
        WHERE a.banque_id=3 AND a.status='PAYE' AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=74 AND t.credit=0 AND t.tva_deductible=0 AND t.debit=a.montant
          AND t.date_operations=a.date_operation AND t.date_valeur=a.date_valeur
          AND a.date_valeur='2026-10-01'
          AND ((a.id=110 AND t.id=6117 AND a.montant=253727.96 AND a.date_operation='2026-10-02')
            OR (a.id=111 AND t.id=6122 AND a.montant=23251.29 AND a.date_operation='2026-09-30'))
    ) <> 2
    OR NOT EXISTS (SELECT 1 FROM rapprochement r WHERE r.id=74 AND r.banque_id=3 AND r.statut='CLOTURE_PROVISOIRE')
    OR (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent IN (110, 111))<>2
    OR (
        SELECT count(*) FROM agios_trimestriel p
        WHERE p.banque_id=3 AND p.annee=2026 AND p.statut='OUVERT' AND p.agios_definitif_id IS NULL
          AND ((p.id=18 AND p.type_agios='FACILITE_CAISSE' AND p.trimestre=3 AND p.date_debut='2026-07-01' AND p.date_fin='2026-09-30' AND p.total_agios_ttc=23251.33)
            OR (p.id=37 AND p.type_agios='FACTORING' AND p.trimestre=9 AND p.date_debut='2026-09-01' AND p.date_fin='2026-09-30' AND p.total_agios_ttc=248863.63))
    ) <> 2 THEN
        RAISE EXCEPTION 'V80 : agios 110 et 111, transactions 6117 et 6122 ou calculs 18 et 37 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id IN (18, 37);
    UPDATE agios_journalier SET agios_id=111, trimestre_id=NULL WHERE trimestre_id=18;
    UPDATE agios_journalier SET agios_id=110, trimestre_id=NULL WHERE trimestre_id=37;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id IN (110, 111)) <> nb_lignes THEN
        RAISE EXCEPTION 'V80 : lignes journalières des agios 110 et 111 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id IN (18, 37);

    UPDATE transaction SET libelle=lib_f, observation=obs_f, updated_at=CURRENT_TIMESTAMP WHERE id=6117;
    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL', periode_numero=9, annee=2026,
        montant_calcule=248863.63, montant_facture=253727.96, libelle=lib_f, observation=obs_f
    WHERE id=110;
    UPDATE transaction SET libelle=lib_fc, observation=obs_fc, updated_at=CURRENT_TIMESTAMP WHERE id=6122;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant_calcule=23251.33, montant_facture=23251.29, libelle=lib_fc, observation=obs_fc
    WHERE id=111;
END $$;
