-- Reprise Finance : agios 50 BMCI, factoring du mois d'avril 2026 (calcul 71) — un principal par type et par période.
-- Agios 50 (237 600,20 DH, débité le 05/05/2026, valeur 04/05, rapprochement 37, transaction 2443) :
--   facturé 237 600,20 DH, calculé 237 600,21 DH (HT 216 000,18 + TVA 21 600,03), écart −0,01 DH (Bénéfique),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (21 600,02) est conservée telle quelle.
-- Le détail journalier du calcul 71 est rattaché à l'agios 50, puis la période calculée 71 (encore ouverte) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios factoring BMCI – avril 2026';
    obs CONSTANT TEXT := 'Agios du factoring BMCI du mois d''avril 2026 (du 01/04 au 30/04/2026), débités le 05/05/2026 (valeur 04/05/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=50) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=50 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=2443 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=71 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=2443 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=37
        JOIN agios_trimestriel p ON p.id=71
        WHERE a.id=50 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=237600.20
          AND a.date_operation='2026-05-05' AND a.date_valeur='2026-05-04'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=37 AND t.debit=237600.20 AND t.credit=0 AND t.tva_deductible=21600.02
          AND t.date_operations='2026-05-05' AND t.date_valeur='2026-05-04'
          AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=50)=1
          AND p.banque_id=3 AND p.type_agios='FACTORING' AND p.annee=2026 AND p.trimestre=4
          AND p.statut='OUVERT' AND p.date_debut='2026-04-01' AND p.date_fin='2026-04-30' AND p.total_agios_ttc=237600.21
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V58 : agios 50, transaction 2443 ou calcul 71 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=71;
    UPDATE agios_journalier SET agios_id=50, trimestre_id=NULL WHERE trimestre_id=71;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=50) <> nb_lignes THEN
        RAISE EXCEPTION 'V58 : lignes journalières de l''agios 50 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=71;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=2443;
    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL', periode_numero=4, annee=2026,
        montant_calcule=237600.21, montant_facture=237600.20, libelle=lib, observation=obs
    WHERE id=50;
END $$;
