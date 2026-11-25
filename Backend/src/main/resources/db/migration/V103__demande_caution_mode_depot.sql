-- Objectif : chaque demande de caution indique son mode de dépôt à la banque (GBAN-73, décision HMAYDA du 25/11/2026) :
--            ELECTRONIQUE (dépôt par Marchés sur le portail des marchés publics) ou PHYSIQUE (dépôt par le coursier).
--            Le mode de dépôt et la ville d'exécution sont obligatoires en base comme dans l'application
--            (décision HMAYDA du 25/11/2026 : tout est tracé, aucune donnée facultative par défaut).
-- Tables concernées : demande_caution et son historique demande_caution_aud (colonnes de l'historique facultatives,
--            comme toute colonne d'audit).
-- Impact sur les données existantes : aucun. Le module Demandes de caution démarre sans données (confirmé par HMAYDA
--            le 25/11/2026) ; si une ligne existait, la migration échouerait au lieu d'inventer une valeur.
-- Diagnostic avant migration : SELECT COUNT(*) FROM demande_caution; -- doit retourner 0
-- Contrôle après migration : SELECT COUNT(*) FROM demande_caution WHERE mode_depot IS NULL OR ville_execution IS NULL; -- 0

ALTER TABLE demande_caution
    ADD COLUMN mode_depot VARCHAR(50) NOT NULL,
    ADD CONSTRAINT ck_demande_caution_mode_depot CHECK (mode_depot IN ('ELECTRONIQUE', 'PHYSIQUE')),
    ALTER COLUMN ville_execution SET NOT NULL;

ALTER TABLE demande_caution_aud
    ADD COLUMN mode_depot VARCHAR(50);
