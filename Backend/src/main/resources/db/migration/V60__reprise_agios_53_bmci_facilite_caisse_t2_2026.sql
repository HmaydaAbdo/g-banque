-- Reprise Finance : agios 53 BMCI, facilité de caisse du T2 2026 (calcul 8) — un principal par type et par période.
-- Agios 53 (17 998,22 DH, débité le 30/06/2026, valeur 01/07, rapprochement 47, transaction 3631) :
--   facturé 17 998,22 DH, calculé 17 998,26 DH (HT 16 362,03 + TVA 1 636,23, 36 jours de débit à 5,75 %), écart −0,04 DH (Bénéfique),
--   conservé (décision HMAYDA 20/11/2026). La TVA de la transaction (0,00) est conservée telle quelle.
-- Le détail journalier du calcul 8 est rattaché à l'agios 53, puis la période calculée 8 (clôturée) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios facilité de caisse BMCI – T2 2026';
    obs CONSTANT TEXT := 'Agios de la facilité de caisse BMCI du 2ème trimestre 2026 (du 01/04 au 30/06/2026), débités le 30/06/2026 (valeur 01/07/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=53) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=53 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=3631 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=8 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=3631 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=47
        JOIN agios_trimestriel p ON p.id=8
        WHERE a.id=53 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=17998.22
          AND a.date_operation='2026-06-30' AND a.date_valeur='2026-07-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=47 AND t.debit=17998.22 AND t.credit=0 AND t.tva_deductible=0
          AND t.date_operations='2026-06-30' AND t.date_valeur='2026-07-01'
          AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=53)=1
          AND p.banque_id=3 AND p.type_agios='FACILITE_CAISSE' AND p.annee=2026 AND p.trimestre=2
          AND p.statut='CLOTURE' AND p.date_debut='2026-04-01' AND p.date_fin='2026-06-30' AND p.total_agios_ttc=17998.26
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V60 : agios 53, transaction 3631 ou calcul 8 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=8;
    UPDATE agios_journalier SET agios_id=53, trimestre_id=NULL WHERE trimestre_id=8;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=53) <> nb_lignes THEN
        RAISE EXCEPTION 'V60 : lignes journalières de l''agios 53 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=8;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=3631;
    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=2, annee=2026,
        montant_calcule=17998.26, montant_facture=17998.22, libelle=lib, observation=obs
    WHERE id=53;
END $$;
