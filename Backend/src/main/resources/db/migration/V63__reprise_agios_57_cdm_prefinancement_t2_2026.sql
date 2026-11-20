-- Reprise Finance : agios 57 CDM, préfinancement du T2 2026 (calcul 14) — un principal par type et par période.
-- Agios 57 (47 022,83 DH, débité le 02/07/2026, valeur 01/07, rapprochement 49, transaction 3680) :
--   facturé 47 022,83 DH, calculé 47 022,84 DH (HT 42 747,96 + TVA 4 274,88), écart −0,01 DH (Bénéfique),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (0,00) est conservée telle quelle.
-- Le détail journalier du calcul 14 est rattaché à l'agios 57, puis la période calculée 14 (clôturée) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios préfinancement CDM – T2 2026';
    obs CONSTANT TEXT := 'Agios du préfinancement CDM du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 02/07/2026 (valeur 01/07/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=57) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=57 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3680 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=14 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3680 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=49
        JOIN agios_trimestriel p ON p.id=14
        WHERE a.id=57 AND a.banque_id=4 AND a.status='PAYE' AND a.montant=47022.83
          AND a.date_operation='2026-07-02' AND a.date_valeur='2026-07-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=4 AND t.rapprochement_id=49 AND t.debit=47022.83 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-07-02' AND t.date_valeur='2026-07-01'
          AND r.banque_id=4 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=57)=1
          AND p.banque_id=4 AND p.type_agios='PREFINANCEMENT' AND p.annee=2026 AND p.trimestre=2
          AND p.statut='CLOTURE' AND p.date_debut='2026-04-01' AND p.date_fin='2026-06-30' AND p.total_agios_ttc=47022.84
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V63 : agios 57, transaction 3680 ou calcul 14 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=14;
    UPDATE agios_journalier SET agios_id=57, trimestre_id=NULL WHERE trimestre_id=14;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=57) <> nb_lignes THEN
        RAISE EXCEPTION 'V63 : lignes journalières de l''agios 57 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=14;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3680;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=47022.84, montant_facture=47022.83, libelle=lib, observation=obs
    WHERE id=57;
END $$;
