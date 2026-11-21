-- Objectif : lien exact entre une caution provisoire et l'appel d'offres d'origine, afin de signaler à
--            l'import en lot des demandes les cautions déjà liées à un même appel d'offres.
-- Tables concernées : cautions et son historique cautions_aud.
-- Impact sur les données existantes : aucun. La colonne est facultative et reste vide pour toutes les
--            cautions déjà enregistrées ; aucune ligne n'est modifiée.
-- Contrôle après migration : SELECT COUNT(*) FROM cautions WHERE numero_appel_offres IS NOT NULL; -- attendu : 0

ALTER TABLE cautions
    ADD COLUMN numero_appel_offres VARCHAR(100) COLLATE ci_ai;

ALTER TABLE cautions_aud
    ADD COLUMN numero_appel_offres VARCHAR(100) COLLATE ci_ai;

CREATE INDEX idx_caution_numero_appel_offres ON cautions (numero_appel_offres);
