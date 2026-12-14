-- V118 — Créer les 20 décomptes manquants du marché GUERCIF-NADOR (avance et DP 2 à 20)
--
-- Objectif        : les encaissements 2024 et 2025 du marché 04/2023/DRETLO ne sont pas dans G-Banque ; seuls ceux de
--                   2026 (DP 21 à 31 et reliquat du DP 28) y sont.
-- Tables          : decompte (20 lignes créées).
-- Données         : état des encaissements de la Finance du 12/12/2026, règles validées le 14/12/2026 : encaissés à la
--                   BMCI, statut PAYE, date d'émission = date d'opération, date de valeur = jour ouvré suivant
--                   (week-ends et jours fériés exclus : le 05/11/2024 donne le 07/11, le 06/11 étant férié). Libellés
--                   repris tels quels (doubles espaces compris). Le fichier n'a pas de DP 1 : aucun n'est créé.
--                   Les décomptes existants ne changent pas et aucune transaction bancaire n'est créée. Si le marché ou
--                   la banque ne correspondent pas (base vierge), rien n'est fait ; un décompte du marché de même date
--                   d'opération et de même montant n'est pas recréé.
--                   Pas de révision Envers SQL (décision V21/V22).
-- Contrôle (après exécution) :
--   SELECT count(*), sum(montant) FROM decompte WHERE marche_id = 2 AND date_operation < '2026-01-01';
--                                                                                       -- 20 lignes, 248813842.24

-- Données (rejouable)
WITH encaissements (date_operation, date_valeur, libelle, montant) AS (
    VALUES (DATE '2024-05-28', DATE '2024-05-29', 'AVANCE - MARCHE GUERCIF-NADOR',      13850000.00),
           (DATE '2024-07-12', DATE '2024-07-15', 'DP N° 2 - MARCHE GUERCIF NADOR',     8477358.26),
           (DATE '2024-07-12', DATE '2024-07-15', 'DP N° 3 - MARCHE GUERCIF NADOR',     7134177.67),
           (DATE '2024-07-12', DATE '2024-07-15', 'DP N° 4 - MARCHE GUERCIF - NADOR',   9431288.09),
           (DATE '2024-09-18', DATE '2024-09-19', 'DP N°  5 GUERCIF-NADOR',             6163975.96),
           (DATE '2024-10-03', DATE '2024-10-04', 'DP N°  6 GUERCIF-NADOR',             12239649.14),
           (DATE '2024-10-15', DATE '2024-10-16', 'DP N°  7 GUERCIF-NADOR',             12317488.54),
           (DATE '2024-11-05', DATE '2024-11-07', 'DP N°  8 GUERCIF-NADOR',             11324586.00),
           (DATE '2025-01-02', DATE '2025-01-03', 'DP N°  9 GUERCIF-NADOR',             10527151.30),
           (DATE '2025-01-02', DATE '2025-01-03', 'DP N°  10 GUERCIF-NADOR',            12094575.42),
           (DATE '2025-01-10', DATE '2025-01-13', 'DP N°  11 GUERCIF-NADOR',            13564741.79),
           (DATE '2025-04-03', DATE '2025-04-04', 'DP N° 12 GUERCIF-NADOR',             14558914.83),
           (DATE '2025-04-23', DATE '2025-04-24', 'DP N°  13 GUERCIF-NADOR',            13301433.00),
           (DATE '2025-06-03', DATE '2025-06-04', 'DP N°  14 GUERCIF-NADOR',            14265463.78),
           (DATE '2025-06-06', DATE '2025-06-09', 'DP N°  15 GUERCIF-NADOR',            16536019.47),
           (DATE '2025-08-04', DATE '2025-08-05', 'DP N°  16 GUERCIF-NADOR',            16254645.72),
           (DATE '2025-08-26', DATE '2025-08-27', 'DP N°  17 GUERCIF-NADOR',            15166172.63),
           (DATE '2025-10-10', DATE '2025-10-13', 'DP N°  18 GUERCIF-NADOR',            10150976.06),
           (DATE '2025-10-22', DATE '2025-10-23', 'DP N°  19 GUERCIF-NADOR',            13717510.42),
           (DATE '2025-11-28', DATE '2025-12-01', 'DP N°  20 GUERCIF-NADOR',            17737714.16)
)
INSERT INTO decompte (marche_id, banque_encaissement_id, date_emission, date_operation, date_valeur, montant, libelle,
                      observation, status)
SELECT m.id, b.id, e.date_operation, e.date_operation, e.date_valeur, e.montant, e.libelle, 'Marche: ' || m.numero, 'PAYE'
FROM encaissements e
JOIN marches m ON m.id = 2 AND m.numero = '04/2023/DRETLO'
JOIN banque b ON b.id = 3 AND b.nom = 'BMCI'
WHERE NOT EXISTS (SELECT 1 FROM decompte d
                  WHERE d.marche_id = m.id AND d.date_operation = e.date_operation AND d.montant = e.montant)
ORDER BY e.date_operation, e.montant;
