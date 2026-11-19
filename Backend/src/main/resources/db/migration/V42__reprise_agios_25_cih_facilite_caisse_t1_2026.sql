-- Reprise Finance : agios 25 CIH, facilité de caisse du T1 2026 (calcul 6) — un agios par type et par période.
-- Agios 25 (40 111,15 DH, débité le 31/03/2026 dans le rapprochement 22, transaction 1695) :
--   facturé 40 111,15 DH, calculé 40 111,19 DH (somme des 90 lignes journalières du moteur), écart −0,04 DH (Bénéfique).
-- Le détail journalier du calcul 6 est rattaché à l'agios 25 (il vit désormais dans la liste des agios),
-- puis la période calculée 6 est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios facilité de caisse CIH – T1 2026';
    obs CONSTANT TEXT := 'Agios de la facilité de caisse CIH du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 31/03/2026';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=25) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=25 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=1695 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=6 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1695 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=22
        JOIN agios_trimestriel p ON p.id=6
        WHERE a.id=25 AND a.banque_id=8 AND a.status='PAYE' AND a.montant=40111.15
          AND a.date_operation='2026-03-31' AND a.date_valeur='2026-03-31'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=8 AND t.rapprochement_id=22 AND t.debit=40111.15 AND t.credit=0 AND t.tva_deductible=3646.47
          AND t.date_operations='2026-03-31' AND t.date_valeur='2026-03-31'
          AND r.banque_id=8 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=25)=1
          AND p.banque_id=8 AND p.type_agios='FACILITE_CAISSE' AND p.annee=2026 AND p.trimestre=1
          AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=40111.19
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V42 : agios 25, transaction 1695 ou calcul 6 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=6;
    UPDATE agios_journalier SET agios_id=25, trimestre_id=NULL WHERE trimestre_id=6;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=25) <> nb_lignes THEN
        RAISE EXCEPTION 'V42 : lignes journalières de l''agios 25 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=6;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=1695;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=40111.19, montant_facture=40111.15, libelle=lib, observation=obs
    WHERE id=25;
END $$;
