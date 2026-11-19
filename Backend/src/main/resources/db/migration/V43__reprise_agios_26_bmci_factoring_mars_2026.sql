-- Reprise Finance : agios 26 BMCI, factoring de mars 2026 (calcul 29) — un agios par type et par période.
-- Agios 26 (208 449,22 DH, débité le 02/04/2026 dans le rapprochement 31, transaction 1752) :
--   facturé 208 449,22 DH, calculé 215 202,37 DH (HT 195 638,51 + TVA 19 563,86, taux 5,50 %),
--   écart −6 753,15 DH (Bénéfique). Calcul recontrôlé à la main sur les opérations payées (HT identique, TVA ±0,01).
--   Les dates enregistrées par l'application sont conservées (décision HMAYDA).
-- Le détail journalier du calcul 29 est rattaché à l'agios 26, puis la période calculée 29 est supprimée.
-- Les libellés des agios 12 et 15 (factoring de janvier et février 2026) sont alignés sur le même format.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios factoring BMCI – mars 2026';
    obs CONSTANT TEXT := 'Agios du factoring BMCI du mois de mars 2026 (du 01/03 au 31/03/2026), débités le 02/04/2026';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=26) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (12, 15, 26) FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (574, 988, 1752) FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=29 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1752 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=31
        JOIN agios_trimestriel p ON p.id=29
        WHERE a.id=26 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=208449.22
          AND a.date_operation='2026-04-02' AND a.date_valeur='2026-04-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=31 AND t.debit=208449.22 AND t.credit=0 AND t.tva_deductible=18949.93
          AND t.date_operations='2026-04-02' AND t.date_valeur='2026-04-01'
          AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=26)=1
          AND p.banque_id=3 AND p.type_agios='FACTORING' AND p.annee=2026 AND p.trimestre=3
          AND p.date_debut='2026-03-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=215202.37
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V43 : agios 26, transaction 1752 ou calcul 29 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=29;
    UPDATE agios_journalier SET agios_id=26, trimestre_id=NULL WHERE trimestre_id=29;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=26) <> nb_lignes THEN
        RAISE EXCEPTION 'V43 : lignes journalières de l''agios 26 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=29;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=1752;
    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL', periode_numero=3, annee=2026,
        montant_calcule=215202.37, montant_facture=208449.22, libelle=lib, observation=obs
    WHERE id=26;

    -- Alignement des libellés des agios 12 (janvier) et 15 (février), si déjà repris.
    UPDATE agios SET libelle='Agios factoring BMCI – janvier 2026',
        observation='Agios du factoring BMCI du mois de janvier 2026 (du 01/01 au 31/01/2026), débités le 03/02/2026'
    WHERE id=12 AND type_agios='FACTORING' AND periode_numero=1 AND annee=2026;
    UPDATE transaction SET libelle='Agios factoring BMCI – janvier 2026',
        observation='Agios du factoring BMCI du mois de janvier 2026 (du 01/01 au 31/01/2026), débités le 03/02/2026',
        updated_at=CURRENT_TIMESTAMP
    WHERE id=574 AND transaction_source='AGIOS' AND referent=12;
    UPDATE agios SET libelle='Agios factoring BMCI – février 2026',
        observation='Agios du factoring BMCI du mois de février 2026 (du 01/02 au 28/02/2026), débités le 03/03/2026'
    WHERE id=15 AND type_agios='FACTORING' AND periode_numero=2 AND annee=2026;
    UPDATE transaction SET libelle='Agios factoring BMCI – février 2026',
        observation='Agios du factoring BMCI du mois de février 2026 (du 01/02 au 28/02/2026), débités le 03/03/2026',
        updated_at=CURRENT_TIMESTAMP
    WHERE id=988 AND transaction_source='AGIOS' AND referent=15;
END $$;
