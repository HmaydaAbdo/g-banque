-- Reprise Finance : agios 45 BMCE, préfinancement du T1 2026 (calcul 76) — un principal par type et par période.
-- Agios 45 (90812.24 DH, débité le 10/04/2026, valeur 01/04, rapprochement 30, transaction 2066) :
--   facturé 90812.24 DH, calculé 47348.10 DH (HT 43043.40 + TVA 4304.70), écart +43 464,14 DH (Réclamation), conservé (décision HMAYDA 20/11/2026).
--   La TVA de la transaction (8255.66) est conservée telle quelle.
-- Le détail journalier du calcul 76 est rattaché à l'agios 45, puis la période calculée 76 (encore ouverte) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios préfinancement BMCE – T1 2026';
    obs CONSTANT TEXT := 'Agios du préfinancement BMCE du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 10/04/2026 (valeur 01/04/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=45) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=45 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=2066 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=76 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=2066 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=30
        JOIN agios_trimestriel p ON p.id=76
        WHERE a.id=45 AND a.banque_id=2 AND a.status='PAYE' AND a.montant=90812.24
          AND a.date_operation='2026-04-10' AND a.date_valeur='2026-04-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=2 AND t.rapprochement_id=30 AND t.debit=90812.24 AND t.credit=0 AND t.tva_deductible=8255.66
          AND t.date_operations='2026-04-10' AND t.date_valeur='2026-04-01'
          AND r.banque_id=2 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=45)=1
          AND p.banque_id=2 AND p.type_agios='PREFINANCEMENT' AND p.annee=2026 AND p.trimestre=1
          AND p.statut='OUVERT' AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=47348.10
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V53 : agios 45, transaction 2066 ou calcul 76 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=76;
    UPDATE agios_journalier SET agios_id=45, trimestre_id=NULL WHERE trimestre_id=76;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=45) <> nb_lignes THEN
        RAISE EXCEPTION 'V53 : lignes journalières de l''agios 45 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=76;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=2066;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=47348.10, montant_facture=90812.24, libelle=lib, observation=obs
    WHERE id=45;
END $$;
