-- Reprise Finance : agios 51 BMCI, factoring du mois de mai 2026 (calcul 72) — un principal par type et par période.
-- Agios 51 (339 176,01 DH, débité le 02/06/2026, valeur 01/06, rapprochement 40, transaction 3087) :
--   facturé 339 176,01 DH, calculé 338 443,26 DH (HT 307 675,73 + TVA 30 767,53), écart +732,75 DH (Réclamation),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (0,00) est conservée telle quelle.
-- Le détail journalier du calcul 72 est rattaché à l'agios 51, puis la période calculée 72 (encore ouverte) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios factoring BMCI – mai 2026';
    obs CONSTANT TEXT := 'Agios du factoring BMCI du mois de mai 2026 (du 01/05 au 31/05/2026), débités le 02/06/2026 (valeur 01/06/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=51) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=51 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3087 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=72 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3087 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=40
        JOIN agios_trimestriel p ON p.id=72
        WHERE a.id=51 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=339176.01
          AND a.date_operation='2026-06-02' AND a.date_valeur='2026-06-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=40 AND t.debit=339176.01 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-06-02' AND t.date_valeur='2026-06-01'
          AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=51)=1
          AND p.banque_id=3 AND p.type_agios='FACTORING' AND p.annee=2026 AND p.trimestre=5
          AND p.statut='OUVERT' AND p.date_debut='2026-05-01' AND p.date_fin='2026-05-31' AND p.total_agios_ttc=338443.26
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V59 : agios 51, transaction 3087 ou calcul 72 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=72;
    UPDATE agios_journalier SET agios_id=51, trimestre_id=NULL WHERE trimestre_id=72;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=51) <> nb_lignes THEN
        RAISE EXCEPTION 'V59 : lignes journalières de l''agios 51 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=72;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3087;
    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL', periode_numero=5, annee=2026,
        montant_calcule=338443.26, montant_facture=339176.01, libelle=lib, observation=obs
    WHERE id=51;
END $$;
