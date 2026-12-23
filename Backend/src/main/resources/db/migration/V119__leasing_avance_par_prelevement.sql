-- V119 — Avance d'un contrat de leasing réglée par un prélèvement
--
-- Objectif        : l'avance (échéance n°1) pouvait être réglée par un chèque, une LCN ou un virement (V16) ; elle peut
--                   l'être aussi par un prélèvement déjà saisi. Le statut du prélèvement (PREVU / PAYE) est traduit en
--                   ENCOURS / REGLE dans v_echeance_leasing_moyen, comme les autres moyens de paiement ; un prélèvement
--                   ne s'annule pas.
-- Tables          : echeance_leasing (contrainte sur moyen_paiement_type élargie) ; vue v_echeance_leasing_moyen.
-- Impact données  : aucun — aucune ligne modifiée, les avances existantes restent valides.
-- Audit           : aucun changement (echeance_leasing_aud.moyen_paiement_type n'a pas de contrainte).
--
-- Contrôle (après exécution) :
--   SELECT moyen_paiement_type, count(*) FROM echeance_leasing GROUP BY 1;   -- inchangé
--   SELECT count(*) FROM v_echeance_leasing_moyen;                          -- inchangé

ALTER TABLE echeance_leasing
    DROP CONSTRAINT ck_echeance_leasing_moyen_paiement_type,
    ADD CONSTRAINT ck_echeance_leasing_moyen_paiement_type
        CHECK (moyen_paiement_type IN ('CHEQUE', 'LCN', 'VIREMENT', 'PRELEVEMENT'));

-- Remplacée sans être supprimée : v_recapitulatif_encours en dépend (d'où le type varchar(255) conservé).
CREATE OR REPLACE VIEW v_echeance_leasing_moyen AS
SELECT el.id AS echeance_id,
       m.statut AS statut_moyen
FROM echeance_leasing el
JOIN (SELECT 'CHEQUE'      AS type, id, statut FROM cheques
      UNION ALL
      SELECT 'LCN'         AS type, id, statut FROM lcns
      UNION ALL
      SELECT 'VIREMENT'    AS type, id, statut FROM virements
      UNION ALL
      SELECT 'PRELEVEMENT' AS type, id,
             CAST(CASE status WHEN 'PAYE' THEN 'REGLE' ELSE 'ENCOURS' END AS varchar(255)) AS statut
      FROM prelevement) m
  ON m.type = el.moyen_paiement_type AND m.id = el.moyen_paiement_id;
