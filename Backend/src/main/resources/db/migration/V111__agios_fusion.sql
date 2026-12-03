-- V111 — GBAN-93 : fusion d'agios de marché pour les payer ensemble.
--
-- Objectif        : des agios à payer de marché (préfinancement trimestriel, droits constatés, factoring) de la même
--                   banque, du même type et de la même période se regroupent sous un agios « groupe » (sans marché),
--                   payé au rapprochement par une seule transaction, avec un seul facturé ; son calculé est la somme de
--                   ses membres. Les agios de marché restent visibles sous leur groupe ; la défusion les libère tant que
--                   le groupe n'est pas payé (décision HMAYDA du 03/12/2026, modèle « agios groupe »).
-- Tables          : agios et agios_aud (deux colonnes neuves : groupe, agios_groupe_id) ; agios (index et contrainte
--                   ck_agios_groupe).
-- Impact données  : aucun — aucune ligne existante n'est modifiée (groupe = false, agios_groupe_id NULL).
--                   Pas de révision Envers SQL (décision V21/V22).
--
-- Contrôle (après exécution) :
--   SELECT count(*) FROM agios WHERE groupe OR agios_groupe_id IS NOT NULL;   -- 0
ALTER TABLE agios ADD COLUMN groupe boolean NOT NULL DEFAULT false;
ALTER TABLE agios ADD COLUMN agios_groupe_id bigint REFERENCES agios(id);
ALTER TABLE agios_aud ADD COLUMN groupe boolean;
ALTER TABLE agios_aud ADD COLUMN agios_groupe_id bigint;
CREATE INDEX idx_agios_groupe_id ON agios(agios_groupe_id);

-- Un groupe est un agios principal sans marché d'un des trois types calculés par marché ; un membre est un agios de
-- marché principal ; un groupe n'est jamais lui-même membre.
ALTER TABLE agios ADD CONSTRAINT ck_agios_groupe CHECK (
    (NOT groupe OR (marche_id IS NULL AND agios_principal_id IS NULL AND agios_groupe_id IS NULL
                    AND type_agios IN ('PREFINANCEMENT', 'DROIT_CONSTATE', 'FACTORING')
                    AND periodicite IN ('TRIMESTRIEL', 'MENSUEL')))
    AND (agios_groupe_id IS NULL OR (marche_id IS NOT NULL AND agios_principal_id IS NULL AND NOT groupe))
);
