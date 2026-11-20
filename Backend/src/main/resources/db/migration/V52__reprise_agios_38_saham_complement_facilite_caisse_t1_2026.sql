-- Reprise Finance : agios 38 SAHAM = complément de l'agios 37 (facilité de caisse SAHAM T1 2026).
-- Agios 38 (6,41 DH, débité le 31/03/2026, valeur 01/04, transaction 1878, rapprochement 28) : débit supplémentaire de la
-- banque sur le même relevé « intérêts du 1er trimestre » que l'agios 37 (même libellé). Décision HMAYDA 20/11/2026 :
-- complément, rattaché à l'agios principal 37 qui seul porte le calculé (18 047,48). Facturé du groupe : 18 052,77 DH,
-- écart +5,29 DH (Réclamation), calculé à la lecture. Sa propre transaction (TVA 0,58) est conservée telle quelle.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    lib CONSTANT TEXT := 'Complément agios facilité de caisse SAHAM – T1 2026';
    obs CONSTANT TEXT := 'Complément d''agios de la facilité de caisse SAHAM du 1er trimestre 2026 (du 01/01 au 31/03/2026), débité le 31/03/2026 (valeur 01/04/2026) sur le même relevé que l''agios principal';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=38) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (37, 38) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (1877, 1878) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios p
        JOIN agios c ON c.id=38
        JOIN transaction t ON t.id=1878 AND t.transaction_source='AGIOS' AND t.referent=c.id
        JOIN rapprochement r ON r.id=28
        WHERE p.id=37 AND p.type_agios='FACILITE_CAISSE' AND p.periode_numero=1 AND p.annee=2026 AND p.banque_id=5
          AND p.montant_calcule=18047.48 AND p.montant_facture=18046.36 AND p.agios_principal_id IS NULL
          AND c.banque_id=5 AND c.status='PAYE' AND c.montant=6.41 AND c.type_agios IS NULL
          AND c.date_operation='2026-03-31' AND c.date_valeur='2026-04-01'
          AND t.banque_id=5 AND t.rapprochement_id=28 AND t.debit=6.41 AND t.credit=0 AND t.tva_deductible=0.58
          AND r.banque_id=5 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=38)=1
    ) THEN
        RAISE EXCEPTION 'V52 : agios 37, agios 38 ou transaction 1878 divergents, rattachement annulé';
    END IF;

    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_facture=6.41, agios_principal_id=37, libelle=lib, observation=obs
    WHERE id=38;
    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=1878;
END $$;
