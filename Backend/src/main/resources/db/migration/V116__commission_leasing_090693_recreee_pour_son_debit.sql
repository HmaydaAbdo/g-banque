-- V116 — Recréer la commission de prélèvement de la première échéance du contrat de leasing 090693
--
-- Objectif        : le débit de 11 DH du 05/02/2026 (transaction 535, déjà rapprochée) pointe vers la commission 13957
--                   qui n'existe plus, et l'échéance n°1 (25/01/2026, prélevée le 05/02) n'a aucune commission.
-- Tables          : commission (une ligne créée), transaction (referent).
-- Données         : commission PAYÉE de 11 DH, émise à la date de l'échéance (25/01) comme les autres commissions du
--                   contrat, avec la date d'opération et de valeur du débit (demandé par la Finance le 07/12). Le
--                   montant, les dates et le libellé de la transaction ne changent pas. Si l'état ne correspond pas
--                   exactement à ce qui est décrit (base vierge, cas déjà corrigé), rien n'est fait.
-- Contrôle (après exécution) :
--   SELECT k.* FROM commission k JOIN transaction t ON t.referent = k.id
--    WHERE t.id = 535 AND t.transaction_source = 'COMMISSION';                          -- 1 ligne, PAYE, 11 DH

-- Données (rejouable)
WITH cas (transaction_id, ancienne_commission_id, numero_contrat) AS (
    VALUES (535::bigint, 13957::bigint, '090693')
),
verifie AS (
    SELECT t.id AS transaction_id, t.banque_id, t.date_operations, t.date_valeur,
           e.id AS echeance_id, e.date_echeance
    FROM cas
    JOIN transaction t ON t.id = cas.transaction_id AND t.transaction_source = 'COMMISSION'
        AND t.referent = cas.ancienne_commission_id AND t.debit = 11
    JOIN contrat_leasing c ON c.numero_contrat = cas.numero_contrat AND c.banque_id = t.banque_id
    JOIN echeance_leasing e ON e.contrat_leasing_id = c.id AND e.numero_echeance = 1
        AND e.statut_paiement = 'PAYE' AND e.date_operation = t.date_operations
    WHERE NOT EXISTS (SELECT 1 FROM commission ancienne WHERE ancienne.id = cas.ancienne_commission_id)
      AND NOT EXISTS (SELECT 1 FROM commission deja WHERE deja.echeance_leasing_id = e.id)
),
creee AS (
    INSERT INTO commission (montant, banque_id, operation, date_emission, date_operation, date_valeur,
                            libelle, observation, status, echeance_leasing_id)
    SELECT 11, banque_id, 'LEASING', date_echeance, date_operations, date_valeur,
           'Commission Prelevement Leasing', 'Commission Prelevement Leasing', 'PAYE', echeance_id
    FROM verifie
    RETURNING id
)
UPDATE transaction t
SET referent = creee.id
FROM verifie, creee
WHERE t.id = verifie.transaction_id;
