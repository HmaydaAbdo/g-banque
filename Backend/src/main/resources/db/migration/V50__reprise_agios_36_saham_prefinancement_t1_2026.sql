-- Reprise Finance : agios 36 SAHAM, préfinancement du T1 2026 (calcul 80) — un principal par type et par période.
-- Agios 36 (63 448,83 DH, débité le 31/03/2026 (valeur 01/04) dans le rapprochement 28, transaction 1876) :
--   facturé 63 448,83 DH, calculé 63 449,10 DH (HT 57 681,00 + TVA 5 768,10, 90 jours à 4,70 %),
--   écart −0,27 DH (Bénéfique), dû à l'arrondi journalier du moteur (sans arrondi le HT vaut 57 680,75, celui de la banque).
--   La TVA de la transaction (5 768,08) est conservée telle quelle.
-- Le détail journalier du calcul 80 est rattaché à l'agios 36, puis la période calculée 80 (encore ouverte) est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Agios préfinancement SAHAM – T1 2026';
    obs CONSTANT TEXT := 'Agios du préfinancement SAHAM du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 31/03/2026 (valeur 01/04/2026)';
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=36) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=36 FOR UPDATE;
    PERFORM id FROM transaction WHERE id=1876 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=80 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1876 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=28
        JOIN agios_trimestriel p ON p.id=80
        WHERE a.id=36 AND a.banque_id=5 AND a.status='PAYE' AND a.montant=63448.83
          AND a.date_operation='2026-03-31' AND a.date_valeur='2026-04-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_facture IS NULL AND a.montant_calcule IS NULL
          AND t.banque_id=5 AND t.rapprochement_id=28 AND t.debit=63448.83 AND t.credit=0 AND t.tva_deductible=5768.08
          AND t.date_operations='2026-03-31' AND t.date_valeur='2026-04-01'
          AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=36)=1
          AND p.banque_id=5 AND p.type_agios='PREFINANCEMENT' AND p.annee=2026 AND p.trimestre=1
          AND p.statut='OUVERT' AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31' AND p.total_agios_ttc=63449.10
          AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V50 : agios 36, transaction 1876 ou calcul 80 divergents, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=80;
    UPDATE agios_journalier SET agios_id=36, trimestre_id=NULL WHERE trimestre_id=80;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=36) <> nb_lignes THEN
        RAISE EXCEPTION 'V50 : lignes journalières de l''agios 36 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=80;

    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=1876;
    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=63449.10, montant_facture=63448.83, libelle=lib, observation=obs
    WHERE id=36;
END $$;
