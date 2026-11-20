-- Reprise Finance : agios 47 CDM, droit constaté du T2 2026 (calcul 23) — un principal par type et par période.
-- Agios 47 (7 863,65 DH, débité le 02/07/2026, valeur 01/07, rapprochement 49, transaction 3679) :
--   facturé 7 863,65 DH, calculé 5 242,44 DH (HT 4 765,86 + TVA 476,58, 6 jours à 5,75 %), écart +2 621,21 DH (Réclamation),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (0,00) est conservée telle quelle.
-- Le détail journalier du calcul 23 est rattaché à l'agios 47, puis la période calculée 23 (clôturée) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios droit constaté CDM – T2 2026';
    obs CONSTANT TEXT := 'Agios du droit constaté CDM du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 02/07/2026 (valeur 01/07/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=47) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=47 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3679 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=23 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3679 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=49
        JOIN agios_trimestriel p ON p.id=23
        WHERE a.id=47 AND a.banque_id=4 AND a.status='PAYE' AND a.montant=7863.65
          AND a.date_operation='2026-07-02' AND a.date_valeur='2026-07-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=4 AND t.rapprochement_id=49 AND t.debit=7863.65 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-07-02' AND t.date_valeur='2026-07-01'
          AND r.banque_id=4 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=47)=1
          AND p.banque_id=4 AND p.type_agios='DROIT_CONSTATE' AND p.annee=2026 AND p.trimestre=2
          AND p.statut='CLOTURE' AND p.date_debut='2026-04-01' AND p.date_fin='2026-06-30' AND p.total_agios_ttc=5242.44
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V55 : agios 47, transaction 3679 ou calcul 23 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=23;
    UPDATE agios_journalier SET agios_id=47, trimestre_id=NULL WHERE trimestre_id=23;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=47) <> nb_lignes THEN
        RAISE EXCEPTION 'V55 : lignes journalières de l''agios 47 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=23;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3679;
    UPDATE agios SET type_agios='DROIT_CONSTATE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=5242.44, montant_facture=7863.65, libelle=lib, observation=obs
    WHERE id=47;
END $$;
