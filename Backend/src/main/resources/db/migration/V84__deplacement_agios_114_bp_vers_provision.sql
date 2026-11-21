-- Reprise Finance : agios 114 BP (prévu, T2 2026) — déplacé de la liste des agios vers le module Provision.
-- Agios 114 : « COMPLEMENT / AGIOS T2 2026 », prévu 79 579,50 DH, émis le 30/06/2026, sans transaction ni date de débit.
-- Décision HMAYDA 21/11/2026 : c'est un agios de préfinancement que BP n'a pas débité ; il sort de la liste des agios
-- et devient une provision (décaissement, prévue) au cas où la banque le débiterait ultérieurement.
-- La provision reprend le libellé, la date d'émission et le montant de l'agios ; motif AGIOS, sens DECAISSEMENT, statut PREVU.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=114) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id=114 FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios a
        WHERE a.id=114 AND a.banque_id=7 AND a.status='PREVU' AND a.montant=79579.50
          AND a.date_emission='2026-06-30' AND a.date_operation IS NULL AND a.date_valeur IS NULL
          AND a.libelle='COMPLEMENT / AGIOS T2 2026'
          AND a.type_agios IS NULL AND a.periodicite IS NULL AND a.periode_numero IS NULL AND a.annee IS NULL
          AND a.montant_facture IS NULL AND a.montant_calcule IS NULL AND a.agios_principal_id IS NULL AND a.lcn_id IS NULL
          AND NOT EXISTS (SELECT 1 FROM transaction t WHERE t.transaction_source='AGIOS' AND t.referent=114)
          AND NOT EXISTS (SELECT 1 FROM agios_journalier j WHERE j.agios_id=114)
          AND NOT EXISTS (SELECT 1 FROM agios x WHERE x.agios_principal_id=114)
    ) THEN
        RAISE EXCEPTION 'V84 : agios 114 divergent, déplacement vers les provisions annulé';
    END IF;

    INSERT INTO provision (banque_id,montant,date_emission,sens,motif,status,libelle,observation)
    VALUES (7,79579.50,'2026-06-30','DECAISSEMENT','AGIOS','PREVU','COMPLEMENT / AGIOS T2 2026',
            'Agios de préfinancement du 2ème trimestre 2026 non débités par la banque, repris depuis la liste des agios (ancien agios 114), à valider si BP les débite');
    DELETE FROM agios WHERE id=114;
END $$;
