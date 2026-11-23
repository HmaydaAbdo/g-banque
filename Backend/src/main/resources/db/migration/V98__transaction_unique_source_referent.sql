-- V98 — GBAN-42 : une opération n'a jamais deux transactions de rapprochement
--
-- Objectif        : le lien opération ↔ transaction est porté par le couple (transaction_source, referent) ; rien n'empêchait
--                   deux transactions de pointer sur la même opération (double validation simultanée). Un index unique le
--                   garantit désormais dans la base.
-- Tables          : transaction (index uniquement).
-- Impact données  : aucune donnée modifiée. Copie du 23/11/2026 : aucun doublon (source, référent), aucun référent nul.
-- Garde-fous      : la migration s'arrête avec un message explicite si des doublons existent déjà, au lieu de laisser la
--                   création de l'index échouer sans explication ; rien n'est supprimé ni corrigé automatiquement.
-- Accord          : HMAYDA, 23/11/2026 (garde centrale à la suppression + index unique).
--
-- Contrôle (après exécution) :
--   SELECT indexname FROM pg_indexes WHERE indexname = 'ux_transaction_source_referent';   -- 1 ligne

DO $$
DECLARE
    doublons integer;
BEGIN
    SELECT count(*) INTO doublons FROM (
        SELECT 1 FROM transaction GROUP BY transaction_source, referent HAVING count(*) > 1
    ) d;
    IF doublons > 0 THEN
        RAISE EXCEPTION 'V98 : % couple(s) (source, référent) portent plusieurs transactions, index unique non créé — à corriger d''abord', doublons;
    END IF;
END $$;

CREATE UNIQUE INDEX ux_transaction_source_referent ON transaction (transaction_source, referent);
