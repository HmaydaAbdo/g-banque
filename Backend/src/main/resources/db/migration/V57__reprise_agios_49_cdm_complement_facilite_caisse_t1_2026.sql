-- Reprise Finance : agios 49 CDM = complément de l'agios 48 (facilité de caisse CDM T1 2026).
-- Agios 49 (5,34 DH, débité le 01/04/2026, transaction 2191, rapprochement 32) : débit supplémentaire de la banque sur le même
-- relevé « agios et frais au 31/03/2026 » que l'agios 48 (même libellé). Décision HMAYDA 20/11/2026 : complément, rattaché à
-- l'agios principal 48 qui seul porte le calculé (20 174,18). Facturé du groupe : 19 946,62 DH, écart −227,56 DH (Bénéfique),
-- calculé à la lecture. Sa propre transaction (TVA 0,49) est conservée telle quelle.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Complément agios facilité de caisse CDM – T1 2026';
    obs CONSTANT TEXT := 'Complément d''agios de la facilité de caisse CDM du 1er trimestre 2026 (du 01/01 au 31/03/2026), débité le 01/04/2026 sur le même relevé que l''agios principal';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=49) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (48, 49) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (2190, 2191) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios p
        JOIN agios c ON c.id=49
        JOIN transaction t ON t.id=2191 AND t.transaction_source='AGIOS' AND t.referent=c.id
        JOIN rapprochement r ON r.id=32
        WHERE p.id=48 AND p.type_agios='FACILITE_CAISSE' AND p.periode_numero=1 AND p.annee=2026 AND p.banque_id=4
          AND p.montant_calcule=20174.18 AND p.montant_facture=19941.28 AND p.agios_principal_id IS NULL
          AND c.banque_id=4 AND c.status='PAYE' AND c.montant=5.34 AND c.type_agios IS NULL
          AND c.date_operation='2026-04-01' AND c.date_valeur='2026-04-01'
          AND t.banque_id=4 AND t.rapprochement_id=32 AND t.debit=5.34 AND t.credit=0 AND t.tva_deductible=0.49
          AND r.banque_id=4 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=49)=1
    ) THEN
        RAISE EXCEPTION 'V57 : agios 48, agios 49 ou transaction 2191 divergents, rattachement annulé';
    END IF;

    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_facture=5.34, agios_principal_id=48, libelle=lib, observation=obs
    WHERE id=49;
    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=2191;
END $$;
