-- Reprise Finance : agios 63 CIH, facilité de caisse du T2 2026 (calcul 12) — un principal par type et par période.
-- Agios 63 (48 094,26 DH, débité le 30/06/2026, valeur 01/07, rapprochement 43, transaction 3819) :
--   facturé 48 094,26 DH, calculé 48 094,36 DH (HT 43 722,14 + TVA 4 372,22, 69 jours de débit), écart −0,10 DH (Bénéfique),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (0,00) est conservée telle quelle.
-- Le détail journalier du calcul 12 est rattaché à l'agios 63, puis la période calculée 12 (clôturée) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios facilité de caisse CIH – T2 2026';
    obs CONSTANT TEXT := 'Agios de la facilité de caisse CIH du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 30/06/2026 (valeur 01/07/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=63) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=63 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3819 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=12 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3819 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=43
        JOIN agios_trimestriel p ON p.id=12
        WHERE a.id=63 AND a.banque_id=8 AND a.status='PAYE' AND a.montant=48094.26
          AND a.date_operation='2026-06-30' AND a.date_valeur='2026-07-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=8 AND t.rapprochement_id=43 AND t.debit=48094.26 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-06-30' AND t.date_valeur='2026-07-01'
          AND r.banque_id=8 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=63)=1
          AND p.banque_id=8 AND p.type_agios='FACILITE_CAISSE' AND p.annee=2026 AND p.trimestre=2
          AND p.statut='CLOTURE' AND p.date_debut='2026-04-01' AND p.date_fin='2026-06-30' AND p.total_agios_ttc=48094.36
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V68 : agios 63, transaction 3819 ou calcul 12 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=12;
    UPDATE agios_journalier SET agios_id=63, trimestre_id=NULL WHERE trimestre_id=12;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=63) <> nb_lignes THEN
        RAISE EXCEPTION 'V68 : lignes journalières de l''agios 63 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=12;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3819;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=48094.36, montant_facture=48094.26, libelle=lib, observation=obs
    WHERE id=63;
END $$;
