-- Complément d'agios : débit supplémentaire de la banque pour un agios déjà facturé (revérification de son calcul).
-- Décision HMAYDA 19/11/2026 (option 1) : le complément est un agios à part entière (sa propre transaction, sa propre
-- validation) rattaché à l'agios principal de même type et de même période, qui seul porte le calculé.
-- Le facturé du groupe est la somme des facturés (principal + compléments) ; l'écart est calculé à la lecture.
-- Première application : agios 28 (AWB, 718,98 DH, débité le 08/04/2026, transaction 1788, rapprochement 25) =
-- complément de l'agios 27 (facilité de caisse AWB T1 2026). Facturé du groupe : 118 926,15 DH, écart −3 721,13 DH.
-- Pas de révision Envers SQL (décision V21/V22).
ALTER TABLE agios ADD COLUMN agios_principal_id BIGINT;
ALTER TABLE agios_aud ADD COLUMN agios_principal_id BIGINT;
ALTER TABLE agios ADD CONSTRAINT fk_agios_principal FOREIGN KEY (agios_principal_id) REFERENCES agios(id);
ALTER TABLE agios ADD CONSTRAINT ck_agios_principal_distinct CHECK (agios_principal_id IS NULL OR agios_principal_id <> id);
CREATE INDEX idx_agios_principal_id ON agios(agios_principal_id) WHERE agios_principal_id IS NOT NULL;

-- Contrainte de classement : une ligne normale (sans principal) suit les règles existantes ; un complément est
-- périodique (facilité de caisse, préfinancement ou droits constatés, trimestriel), sans calculé, avec facturé.
ALTER TABLE agios DROP CONSTRAINT ck_agios_reprise_complete;
ALTER TABLE agios ADD CONSTRAINT ck_agios_reprise_complete CHECK ((
    (agios_principal_id IS NULL AND (
        (type_agios IS NULL AND periodicite IS NULL AND periode_numero IS NULL AND annee IS NULL
            AND montant_calcule IS NULL AND montant_facture IS NULL AND lcn_id IS NULL AND prefinancement_id IS NULL
            AND taux_annuel IS NULL AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL)
        OR
        (type_agios IN ('FACILITE_CAISSE','PREFINANCEMENT','DROIT_CONSTATE','FACTORING')
            AND periodicite IS NOT NULL AND periode_numero IS NOT NULL AND annee IS NOT NULL
            AND montant_calcule IS NOT NULL AND lcn_id IS NULL AND prefinancement_id IS NULL AND taux_annuel IS NULL
            AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL
            AND ((type_agios='FACTORING' AND periodicite='MENSUEL' AND periode_numero BETWEEN 1 AND 12)
                OR (type_agios IN ('FACILITE_CAISSE','PREFINANCEMENT','DROIT_CONSTATE')
                    AND periodicite='TRIMESTRIEL' AND periode_numero BETWEEN 1 AND 4)))
        OR
        (type_agios='ESCOMPTE_LCN' AND periodicite='PAR_LCN' AND periode_numero IS NULL
            AND annee IS NOT NULL AND lcn_id IS NOT NULL AND prefinancement_id IS NULL AND taux_annuel IS NOT NULL
            AND taux_annuel>=0 AND montant_calcule_ht IS NOT NULL
            AND ((montant_facture IS NULL AND montant_calcule IS NULL AND taux_tva_calcul IS NULL)
                OR (montant_facture IS NOT NULL AND montant_calcule IS NOT NULL
                    AND taux_tva_calcul BETWEEN 0 AND 100)))
        OR
        (type_agios='PREFINANCEMENT' AND periodicite='PAR_REMBOURSEMENT' AND periode_numero IS NULL
            AND annee IS NOT NULL AND prefinancement_id IS NOT NULL AND lcn_id IS NULL AND taux_annuel IS NOT NULL
            AND taux_annuel>=0 AND montant_calcule_ht IS NOT NULL
            AND ((montant_facture IS NULL AND montant_calcule IS NULL AND taux_tva_calcul IS NULL)
                OR (montant_facture IS NOT NULL AND montant_calcule IS NOT NULL
                    AND taux_tva_calcul BETWEEN 0 AND 100)))))
    OR
    (agios_principal_id IS NOT NULL
        AND type_agios IN ('FACILITE_CAISSE','PREFINANCEMENT','DROIT_CONSTATE')
        AND periodicite='TRIMESTRIEL' AND periode_numero BETWEEN 1 AND 4 AND annee IS NOT NULL
        AND montant_calcule IS NULL AND montant_facture IS NOT NULL
        AND lcn_id IS NULL AND prefinancement_id IS NULL AND taux_annuel IS NULL
        AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL)
) IS TRUE);

DO $$
DECLARE
    lib CONSTANT TEXT := 'Complément agios facilité de caisse AWB – T1 2026';
    obs CONSTANT TEXT := 'Complément d''agios de la facilité de caisse AWB du 1er trimestre 2026 (du 01/01 au 31/03/2026), débité par la banque le 08/04/2026 après revérification de son calcul';
BEGIN
    IF NOT EXISTS (SELECT 1 FROM agios WHERE id=28) THEN RETURN; END IF;
    PERFORM id FROM agios WHERE id IN (27, 28) ORDER BY id FOR UPDATE;
    PERFORM id FROM transaction WHERE id IN (1787, 1788) ORDER BY id FOR UPDATE;

    IF NOT EXISTS (
        SELECT 1 FROM agios p
        JOIN agios c ON c.id=28
        JOIN transaction t ON t.id=1788 AND t.transaction_source='AGIOS' AND t.referent=c.id
        JOIN rapprochement r ON r.id=25
        WHERE p.id=27 AND p.type_agios='FACILITE_CAISSE' AND p.periode_numero=1 AND p.annee=2026 AND p.banque_id=1
          AND p.montant_calcule=122647.28 AND p.montant_facture=118207.17 AND p.agios_principal_id IS NULL
          AND c.banque_id=1 AND c.status='PAYE' AND c.montant=718.98 AND c.type_agios IS NULL
          AND c.date_operation='2026-04-08' AND c.date_valeur='2026-04-01'
          AND t.banque_id=1 AND t.rapprochement_id=25 AND t.debit=718.98 AND t.credit=0 AND t.tva_deductible=65.36
          AND r.banque_id=1 AND r.statut='CLOTURE_DEFINITIVE'
          AND (SELECT count(*) FROM transaction x WHERE x.transaction_source='AGIOS' AND x.referent=28)=1
    ) THEN
        RAISE EXCEPTION 'V46 : agios 27, agios 28 ou transaction 1788 divergents, rattachement annulé';
    END IF;

    UPDATE agios SET type_agios='FACILITE_CAISSE', periodicite='TRIMESTRIEL', periode_numero=1, annee=2026,
        montant_facture=718.98, agios_principal_id=27, libelle=lib, observation=obs
    WHERE id=28;
    UPDATE transaction SET libelle=lib, observation=obs, updated_at=CURRENT_TIMESTAMP WHERE id=1788;
END $$;
