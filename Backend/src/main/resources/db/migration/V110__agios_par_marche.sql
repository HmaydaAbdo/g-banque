-- V110 — GBAN-92 : un agios par banque, marché et période pour le préfinancement (trimestriel), les droits constatés et
-- le factoring.
--
-- Objectif        : l'agios porte désormais le marché (marche_id) pour ces trois types, calculés marché par marché.
--                   Le calcul de nuit crée et recalcule un agios par marché. Les agios déjà payés restent tels quels
--                   (sans marché, avec leur facturé et leur transaction) ; les agios à payer sont divisés par marché
--                   (décision HMAYDA du 03/12/2026).
-- Tables          : agios et agios_aud (une colonne neuve) ; agios (index, contrainte ck_agios_marche, index unique
--                   partiel d'un seul agios principal par banque, type, période et marché) ; agios_journalier (ligne
--                   rattachée à l'agios de son marché).
-- Impact données  : chaque agios PREVU « propre » de ces trois types (sans facturé, sans complément, sans transaction,
--                   dont tout le détail porte un marché) est remplacé par un agios PREVU par marché ayant au moins un
--                   jour d'encours ou un montant : même banque, type, périodicité, période, année et date d'émission ;
--                   calculé = somme TTC du détail du marché ; libellé « AGIOS / DROITS CONSTATÉS T4 2026 – HZ/18/2025 » ;
--                   l'observation garde la trace de l'agios d'origine. Les lignes journalières d'un marché sans encours
--                   ni montant sur la période sont supprimées (le calcul de nuit ne crée pas d'agios pour elles).
--                   Un agios PREVU non propre n'est pas touché (signalé par un NOTICE). Pas de révision Envers SQL
--                   (décision V21/V22).
--
-- Contrôle (après exécution) :
--   SELECT count(*) FROM agios WHERE status = 'PREVU' AND marche_id IS NULL AND agios_principal_id IS NULL
--     AND type_agios IN ('PREFINANCEMENT', 'DROIT_CONSTATE', 'FACTORING') AND periodicite IN ('TRIMESTRIEL', 'MENSUEL');
--     -- 0 sauf agios non propres signalés
--   SELECT count(*) FROM agios_journalier j JOIN agios a ON a.id = j.agios_id
--    WHERE a.marche_id IS NOT NULL AND j.marche_id IS DISTINCT FROM a.marche_id;   -- 0
ALTER TABLE agios ADD COLUMN marche_id bigint REFERENCES marches(id);
ALTER TABLE agios_aud ADD COLUMN marche_id bigint;
CREATE INDEX idx_agios_marche_id ON agios(marche_id);

-- Seuls les trois types calculés par marché, en période trimestrielle ou mensuelle, portent un marché.
ALTER TABLE agios ADD CONSTRAINT ck_agios_marche CHECK (
    marche_id IS NULL
    OR (type_agios IN ('PREFINANCEMENT', 'DROIT_CONSTATE', 'FACTORING') AND periodicite IN ('TRIMESTRIEL', 'MENSUEL'))
);

-- Un seul agios principal par banque, type, période et marché (le calcul de nuit le cherche avant de le créer).
CREATE UNIQUE INDEX uk_agios_periode_marche ON agios(banque_id, type_agios, annee, periode_numero, marche_id)
    WHERE marche_id IS NOT NULL AND agios_principal_id IS NULL;

DO $$
DECLARE
    src      record;
    m        record;
    nouvel   bigint;
    periode  text;
    nb_div   int := 0;
    nb_crees int := 0;
    nb_ign   int := 0;
BEGIN
    FOR src IN
        SELECT a.* FROM agios a
         WHERE a.status = 'PREVU'
           AND a.type_agios IN ('PREFINANCEMENT', 'DROIT_CONSTATE', 'FACTORING')
           AND a.periodicite IN ('TRIMESTRIEL', 'MENSUEL')
           AND a.marche_id IS NULL
           AND a.agios_principal_id IS NULL
         ORDER BY a.id
    LOOP
        IF src.montant_facture IS NOT NULL
           OR EXISTS (SELECT 1 FROM agios c WHERE c.agios_principal_id = src.id)
           OR EXISTS (SELECT 1 FROM transaction t WHERE t.transaction_source = 'AGIOS' AND t.referent = src.id)
           OR EXISTS (SELECT 1 FROM agios_journalier j WHERE j.agios_id = src.id AND j.marche_id IS NULL) THEN
            nb_ign := nb_ign + 1;
            RAISE NOTICE 'V110 : agios % (% %/%) non divisé : facturé, complément, transaction ou détail sans marché',
                src.id, src.type_agios, src.periode_numero, src.annee;
            CONTINUE;
        END IF;

        periode := CASE WHEN src.periodicite = 'MENSUEL'
                        THEN lpad(src.periode_numero::text, 2, '0') || '/' || src.annee
                        ELSE 'T' || src.periode_numero || ' ' || src.annee END;

        FOR m IN
            SELECT j.marche_id, mc.numero,
                   COALESCE(sum(j.agios_ttc), 0)              AS ttc,
                   count(*) FILTER (WHERE j.base_calcul > 0)  AS jours
              FROM agios_journalier j
              JOIN marches mc ON mc.id = j.marche_id
             WHERE j.agios_id = src.id
             GROUP BY j.marche_id, mc.numero
             ORDER BY mc.numero
        LOOP
            IF m.jours = 0 AND m.ttc = 0 THEN
                DELETE FROM agios_journalier WHERE agios_id = src.id AND marche_id = m.marche_id;
                CONTINUE;
            END IF;

            INSERT INTO agios (type_agios, periodicite, periode_numero, annee, montant_calcule, banque_id, date_emission,
                               libelle, observation, status, marche_id)
            VALUES (src.type_agios, src.periodicite, src.periode_numero, src.annee, m.ttc, src.banque_id, src.date_emission,
                    left('AGIOS / ' || CASE src.type_agios
                                           WHEN 'PREFINANCEMENT' THEN 'PRÉFINANCEMENT'
                                           WHEN 'DROIT_CONSTATE' THEN 'DROITS CONSTATÉS'
                                           ELSE 'FACTORING' END
                         || ' ' || periode || ' – ' || m.numero, 150),
                    left('Division par marché de l''agios n° ' || src.id || ' « ' || src.libelle || ' »', 500),
                    'PREVU', m.marche_id)
            RETURNING id INTO nouvel;

            UPDATE agios_journalier SET agios_id = nouvel WHERE agios_id = src.id AND marche_id = m.marche_id;
            nb_crees := nb_crees + 1;
        END LOOP;

        DELETE FROM agios WHERE id = src.id;
        nb_div := nb_div + 1;
    END LOOP;

    RAISE NOTICE 'V110 : % agios divisés en % agios de marché, % non divisés', nb_div, nb_crees, nb_ign;
END $$;
