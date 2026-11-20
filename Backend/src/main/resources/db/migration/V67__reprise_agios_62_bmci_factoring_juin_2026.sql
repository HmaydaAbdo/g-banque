-- Reprise Finance : agios 62 BMCI, factoring du mois de juin 2026 (calcul 73) — un principal par type et par période.
-- Agios 62 (378 124,89 DH, débité le 03/07/2026, valeur 02/07, rapprochement 47, transaction 3766) :
--   facturé 378 124,89 DH, calculé 378 124,80 DH (HT 343 749,90 + TVA 34 374,90), écart +0,09 DH (Réclamation),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (0,00) est conservée telle quelle.
-- Le détail journalier du calcul 73 est rattaché à l'agios 62, puis la période calculée 73 (encore ouverte) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios factoring BMCI – juin 2026';
    obs CONSTANT TEXT := 'Agios du factoring BMCI du mois de juin 2026 (du 01/06 au 30/06/2026), débités le 03/07/2026 (valeur 02/07/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=62) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=62 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3766 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=73 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3766 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=47
        JOIN agios_trimestriel p ON p.id=73
        WHERE a.id=62 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=378124.89
          AND a.date_operation='2026-07-03' AND a.date_valeur='2026-07-02'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=47 AND t.debit=378124.89 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-07-03' AND t.date_valeur='2026-07-02'
          AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=62)=1
          AND p.banque_id=3 AND p.type_agios='FACTORING' AND p.annee=2026 AND p.trimestre=6
          AND p.statut='OUVERT' AND p.date_debut='2026-06-01' AND p.date_fin='2026-06-30' AND p.total_agios_ttc=378124.80
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V67 : agios 62, transaction 3766 ou calcul 73 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=73;
    UPDATE agios_journalier SET agios_id=62, trimestre_id=NULL WHERE trimestre_id=73;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=62) <> nb_lignes THEN
        RAISE EXCEPTION 'V67 : lignes journalières de l''agios 62 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=73;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3766;
    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL', periode_numero=6, annee=2026,
        montant_calcule=378124.80, montant_facture=378124.89, libelle=lib, observation=obs
    WHERE id=62;
END $$;
