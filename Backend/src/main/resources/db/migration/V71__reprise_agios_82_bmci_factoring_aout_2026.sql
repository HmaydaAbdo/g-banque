-- Reprise Finance : agios 82 BMCI, factoring du mois d'août 2026 (calcul 75) — un principal par type et par période.
-- Agios 82 (272 441,80 DH, débité le 02/09/2026, valeur 01/09, rapprochement 62, transaction 5245) :
--   facturé 272 441,80 DH, calculé 273 581,04 DH (HT 248 710,11 + TVA 24 870,93), écart −1 139,24 DH (Bénéfique),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (0,00) est conservée telle quelle.
-- Le détail journalier du calcul 75 est rattaché à l'agios 82, puis la période calculée 75 (encore ouverte) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios factoring BMCI – août 2026';
    obs CONSTANT TEXT := 'Agios du factoring BMCI du mois d''août 2026 (du 01/08 au 31/08/2026), débités le 02/09/2026 (valeur 01/09/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=82) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=82 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=5245 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=75 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=5245 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=62
        JOIN agios_trimestriel p ON p.id=75
        WHERE a.id=82 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=272441.80
          AND a.date_operation='2026-09-02' AND a.date_valeur='2026-09-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=62 AND t.debit=272441.80 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-09-02' AND t.date_valeur='2026-09-01'
          AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=82)=1
          AND p.banque_id=3 AND p.type_agios='FACTORING' AND p.annee=2026 AND p.trimestre=8
          AND p.statut='OUVERT' AND p.date_debut='2026-08-01' AND p.date_fin='2026-08-31' AND p.total_agios_ttc=273581.04
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V71 : agios 82, transaction 5245 ou calcul 75 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=75;
    UPDATE agios_journalier SET agios_id=82, trimestre_id=NULL WHERE trimestre_id=75;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=82) <> nb_lignes THEN
        RAISE EXCEPTION 'V71 : lignes journalières de l''agios 82 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=75;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=5245;
    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL', periode_numero=8, annee=2026,
        montant_calcule=273581.04, montant_facture=272441.80, libelle=lib, observation=obs
    WHERE id=82;
END $$;
