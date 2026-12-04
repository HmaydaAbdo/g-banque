-- V113 — Observation des agios de marché et des fusions : type, marché(s) et période, sans numéro d'agios.
--
-- Objectif        : l'observation « Division par marché de l'agios n° 113 « … » » écrite par V110, l'observation
--                   « Fusion des agios n° 1, 2 » des fusions et l'observation recopiée du libellé par le calcul de nuit
--                   deviennent « Droits Constatés – Marché HZ/18/2025 – T4 2026 » ou, pour une fusion,
--                   « Factoring – Marchés M-1, M-2 – 11/2026 » (décision HMAYDA du 04/12/2026). Même forme que celle
--                   que l'application écrit désormais (ObservationAgiosMarche).
-- Tables          : agios (colonne observation).
-- Impact données  : seules les observations générées automatiquement des agios à payer sont réécrites (un agios payé
--                   garde l'observation recopiée dans sa transaction) ; une observation saisie à la main
--                   est conservée. Montants, statuts, dates et rattachements inchangés. Pas de révision Envers SQL
--                   (décision V21/V22).
--
-- Contrôle (après exécution) :
--   SELECT count(*) FROM agios WHERE status = 'PREVU' AND (observation LIKE 'Division par marché de l''agios n° %'
--      OR (groupe AND observation LIKE 'Fusion des agios n° %'));   -- 0
WITH libelles(type_agios, libelle) AS (
    VALUES ('PREFINANCEMENT', 'Préfinancement'), ('DROIT_CONSTATE', 'Droits Constatés'), ('FACTORING', 'Factoring')
),
cibles AS (
    -- Agios de marché : son marché.
    SELECT a.id, a.type_agios, a.periodicite, a.periode_numero, a.annee, m.numero AS marches, 1 AS nb
      FROM agios a
      JOIN marches m ON m.id = a.marche_id
     WHERE a.status = 'PREVU'
       AND (a.observation LIKE 'Division par marché de l''agios n° %' OR a.observation = a.libelle)
    UNION ALL
    -- Fusion : les marchés de ses agios, par numéro.
    SELECT g.id, g.type_agios, g.periodicite, g.periode_numero, g.annee,
           string_agg(m.numero, ', ' ORDER BY m.numero, a.id), count(*)
      FROM agios g
      JOIN agios a ON a.agios_groupe_id = g.id
      JOIN marches m ON m.id = a.marche_id
     WHERE g.groupe AND g.status = 'PREVU' AND g.observation LIKE 'Fusion des agios n° %'
     GROUP BY g.id, g.type_agios, g.periodicite, g.periode_numero, g.annee
)
UPDATE agios a
   SET observation = left(l.libelle || ' – ' || CASE WHEN c.nb > 1 THEN 'Marchés ' ELSE 'Marché ' END || c.marches
                          || ' – ' || CASE WHEN c.periodicite = 'MENSUEL'
                                           THEN lpad(c.periode_numero::text, 2, '0') || '/' || c.annee
                                           ELSE 'T' || c.periode_numero || ' ' || c.annee END, 500)
  FROM cibles c
  JOIN libelles l ON l.type_agios = c.type_agios
 WHERE a.id = c.id;
