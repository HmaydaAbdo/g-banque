-- Reprise Finance : agios 113 BP (prévu) — préfinancement du T3 2026, rattaché au calcul 42.
-- Agios 113 : « COMPLEMENT / AGIOS T3 2026 », prévu 283 075,43 DH, émis le 30/09/2026, sans transaction ni date de débit (non rapproché).
-- Décision HMAYDA 21/11/2026 : c'est le préfinancement du T3 2026 de BP et son montant prévu doit être 363 017,21 DH,
-- soit le calculé du calcul 42 (01/07 au 30/09/2026, 92 jours, HT 330 015,22 + TVA 33 001,99).
-- L'agios reste PREVU, sans montant facturé : le calcul de nuit continue de le recalculer sur l'agios lui-même jusqu'au rapprochement.
-- Le détail journalier de la période 42 est rattaché à l'agios 113, puis la période calculée 42 est supprimée.
-- Le prévu est accepté à 283 075,43 (valeur d'origine) ou déjà à 363 017,21 (corrigé en production avant la migration).
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    nb_lignes INTEGER;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=113) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=113 FOR UPDATE;
    PERFORM id FROM agios_trimestriel WHERE id=42 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        JOIN agios_trimestriel p ON p.id=42
        WHERE a.id=113 AND a.banque_id=7 AND a.status='PREVU' AND a.montant IN (283075.43, 363017.21)
          AND a.date_operation IS NULL AND a.date_valeur IS NULL AND a.date_emission='2026-09-30'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL AND a.annee IS NULL
          AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL
          AND p.banque_id=7 AND p.type_agios='PREFINANCEMENT' AND p.annee=2026 AND p.trimestre=3 AND p.statut='OUVERT'
          AND p.date_debut='2026-07-01' AND p.date_fin='2026-09-30' AND p.agios_definitif_id IS NULL
          AND p.total_agios_ttc=363017.21
          AND NOT EXISTS (SELECT 1 FROM transaction t WHERE t.transaction_source='AGIOS' AND t.referent=113)
          AND NOT EXISTS (SELECT 1 FROM agios_journalier j WHERE j.agios_id=113)
    ) THEN
        RAISE EXCEPTION 'V85 : agios 113 ou calcul 42 divergent, reprise annulée';
    END IF;

    SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=42;
    UPDATE agios_journalier SET agios_id=113, trimestre_id=NULL WHERE trimestre_id=42;
    IF (SELECT count(*) FROM agios_journalier WHERE agios_id=113) <> nb_lignes THEN
        RAISE EXCEPTION 'V85 : lignes journalières de l''agios 113 non rattachées';
    END IF;
    DELETE FROM agios_trimestriel WHERE id=42;

    UPDATE agios SET type_agios='PREFINANCEMENT', periodicite='TRIMESTRIEL', periode_numero=3, annee=2026,
        montant=363017.21, montant_calcule=363017.21
    WHERE id=113;
END $$;
