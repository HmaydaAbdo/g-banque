-- Reprise Finance : agios 120 BMCI (prévu), factoring d'octobre 2026 — premier agios prévu repris.
-- Agios 120 : prévu 291 790,35 DH, émis le 02/11/2026, sans transaction ni date de débit (non rapproché).
-- Décision HMAYDA 21/11/2026 : c'est le factoring d'octobre 2026 de BMCI, rattaché au calcul 56
-- (01/10 au 31/10/2026, 31 jours, HT 264 335,14 + TVA 26 433,60 = 290 768,74 DH à ce jour).
-- L'agios reste PREVU, sans montant facturé : le calcul de nuit continue de le recalculer chaque jour sur l'agios lui-même
-- (décision du 16/11/2026) jusqu'au rapprochement, qui fixera le facturé et fera apparaître l'écart.
-- Le détail journalier de la période 56 est rattaché à l'agios 120, puis la période calculée 56 est supprimée.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=120) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=120 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=56 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN agios_trimestriel p ON p.id=56
        WHERE a.id=120 AND a.banque_id=3 AND a.status='PREVU' AND a.montant=291790.35
          AND a.date_operation IS NULL AND a.date_valeur IS NULL
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL AND a.annee IS NULL
          AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL
          AND p.banque_id=3 AND p.type_agios='FACTORING' AND p.annee=2026 AND p.trimestre=10 AND p.statut='OUVERT'
          AND p.date_debut='2026-10-01' AND p.date_fin='2026-10-31' AND p.agios_definitif_id IS NULL
          AND p.total_agios_ttc=290768.74
          AND NOT EXISTS (SELECT 1 FROM transaction t WHERE t.transaction_source='AGIOS' AND t.referent=120)
          AND NOT EXISTS (SELECT 1 FROM agios_journalier j WHERE j.agios_id=120)
    ) THEN
        RAISE EXCEPTION 'V81 : agios 120 ou calcul 56 divergent, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=56;
    UPDATE agios_journalier SET agios_id=120, trimestre_id=NULL WHERE trimestre_id=56;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=120) <> nb_lignes THEN
        RAISE EXCEPTION 'V81 : lignes journalières de l''agios 120 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=56;

    UPDATE agios SET type_agios='FACTORING', periodicite='MENSUEL', periode_numero=10, annee=2026,
        montant_calcule=290768.74
    WHERE id=120;
END $$;
