-- Reprise Finance : agios 33 CDM, facilité de caisse du T2 2026 (calcul 9) — un principal par type et par période.
-- Agios 33 (16 782,98 DH, débité le 02/07/2026 dans le rapprochement 49, transaction 3678) :
--   facturé 16 782,98 DH, calculé 16 781,77 DH (HT 15 256,09 + TVA 1 525,68, 48 jours de débit à 5,75 %),
--   écart +1,21 DH (Réclamation). Calcul recontrôlé sur les lignes journalières : HT identique.
--   La TVA de la transaction (0,00) est conservée telle quelle (décision HMAYDA 19/11/2026).
-- Le détail journalier du calcul 9 est rattaché à l'agios 33, puis la période calculée 9 est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios facilité de caisse CDM – T2 2026';
    obs CONSTANT TEXT := 'Agios de la facilité de caisse CDM du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 02/07/2026';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=33) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=33 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3678 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=9 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3678 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=49
        JOIN agios_trimestriel p ON p.id=9
        WHERE a.id=33 AND a.banque_id=4 AND a.status='PAYE' AND a.montant=16782.98
          AND a.date_operation='2026-07-02' AND a.date_valeur='2026-07-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=4 AND t.rapprochement_id=49 AND t.debit=16782.98 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-07-02' AND t.date_valeur='2026-07-01'
          AND r.banque_id=4 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=33)=1
          AND p.banque_id=4 AND p.type_agios='FACILITE_CAISSE' AND p.annee=2026 AND p.trimestre=2
          AND p.date_debut='2026-04-01' AND p.date_fin='2026-06-30' AND p.total_agios_ttc=16781.77
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V47 : agios 33, transaction 3678 ou calcul 9 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=9;
    UPDATE agios_journalier SET agios_id=33, trimestre_id=NULL WHERE trimestre_id=9;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=33) <> nb_lignes THEN
        RAISE EXCEPTION 'V47 : lignes journalières de l''agios 33 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=9;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3678;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=16781.77, montant_facture=16782.98, libelle=lib, observation=obs
    WHERE id=33;
END $$;
