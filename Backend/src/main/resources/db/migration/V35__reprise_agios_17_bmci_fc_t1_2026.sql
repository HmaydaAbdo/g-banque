-- Reprise Finance : agios 17 BMCI, facilité de caisse du 1er trimestre 2026 (calcul 2).
-- Calculé 11 670,07 DH, facturé 11 670,08 DH, écart +0,01 DH (arrondi de TVA).
-- Le détail journalier du calcul 2 est rattaché à l'agios, puis la période calculée 2 est supprimée.
-- Libellé et observation de l'agios et de sa transaction 1719 sont rendus explicites (nature, banque, période) ;
-- montants, dates, TVA et rapprochement 31 restent inchangés. Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    nb_lignes INTEGER;
    nouveau_libelle CONSTANT TEXT := 'Agios facilité de caisse BMCI – T1 2026';
    nouvelle_observation CONSTANT TEXT := 'Agios de la facilité de caisse BMCI du 1er trimestre 2026 (du 01/01 au 31/03/2026), débités le 31/03/2026';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=17) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=17 FOR UPDATE;
    PERFORM id FROM transaction WHERE transaction_source='AGIOS' AND referent=17 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=2 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN transaction t ON t.id=1719 AND t.transaction_source='AGIOS' AND t.referent=a.id
        JOIN rapprochement r ON r.id=t.rapprochement_id
        JOIN agios_trimestriel p ON p.id=2
        WHERE a.id=17 AND a.banque_id=3 AND a.status='PAYE' AND a.montant=11670.08
          AND a.date_operation='2026-03-31' AND a.date_valeur='2026-04-01'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL
          AND a.annee IS NULL AND a.montant_calcule IS NULL AND a.montant_facture IS NULL
          AND t.banque_id=3 AND t.rapprochement_id=31 AND t.debit=11670.08 AND t.credit=0
          AND t.tva_deductible=1060.92 AND t.date_operations=a.date_operation
          AND t.date_valeur=a.date_valeur AND r.banque_id=3 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=a.id)=1
          AND p.banque_id=3 AND p.type_agios='FACILITE_CAISSE' AND p.annee=2026 AND p.trimestre=1
          AND p.date_debut='2026-01-01' AND p.date_fin='2026-03-31'
          AND p.total_agios_ttc=11670.07 AND p.agios_definitif_id IS NULL
    ) THEN
        RAISE EXCEPTION 'V35 : état source agios 17, transaction 1719 ou calcul 2 divergent, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=2;
    UPDATE agios_journalier SET agios_id=17, trimestre_id=NULL WHERE trimestre_id=2;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=17) <> nb_lignes THEN
        RAISE EXCEPTION 'V35 : lignes journalières de l''agios 17 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=2;

    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_calcule=11670.07, montant_facture=11670.08,
        libelle=nouveau_libelle, observation=nouvelle_observation
    WHERE id=17;
    UPDATE transaction SET libelle=nouveau_libelle, observation=nouvelle_observation WHERE id=1719;
END $$;
