-- V115 — Relier 4 commissions de prélèvement leasing de janvier 2026 à leur débit bancaire
--
-- Objectif        : ces commissions sont payées mais sans date d'opération ni de valeur ; leur transaction, déjà
--                   rapprochée, pointe encore vers une ancienne commission qui n'existe plus.
-- Tables          : commission (date_operation, date_valeur), transaction (referent).
-- Données         : SAHAM BANK, 11 DH chacune (validé par la Finance le 07/12) :
--                     commission  9980 (contrat 081449) : transaction  87, débit du 06/01/2026
--                     commission 10032 (contrat 081566) : transaction  88, débit du 06/01/2026
--                     commission 13105 (contrat 088061) : transaction 394, débit du 26/01/2026
--                     commission 13186 (contrat 081277) : transaction 395, débit du 26/01/2026
--                   Les montants, dates et libellés des transactions ne changent pas. Un cas dont l'état ne correspond
--                   pas exactement à ce qui est décrit (base vierge, ligne déjà corrigée) est laissé tel quel.
-- Contrôle (après exécution) :
--   SELECT COUNT(*) FROM commission WHERE id IN (9980, 10032, 13105, 13186) AND date_operation IS NULL;   -- 0
--   SELECT COUNT(*) FROM transaction WHERE transaction_source = 'COMMISSION'
--      AND referent IN (9980, 10032, 13105, 13186);                                                        -- 4

-- Données (rejouable)
WITH cas (commission_id, ancienne_commission_id, transaction_id, numero_contrat, date_debit) AS (
    VALUES (9980::bigint,  73::bigint,    87::bigint,  '081449', DATE '2026-01-06'),
           (10032::bigint, 74::bigint,    88::bigint,  '081566', DATE '2026-01-06'),
           (13105::bigint, 10884::bigint, 394::bigint, '088061', DATE '2026-01-26'),
           (13186::bigint, 9936::bigint,  395::bigint, '081277', DATE '2026-01-26')
),
verifies AS (
    SELECT cas.commission_id, cas.transaction_id, t.date_operations, t.date_valeur
    FROM cas
    JOIN commission k ON k.id = cas.commission_id AND k.operation = 'LEASING' AND k.status = 'PAYE'
        AND k.montant = 11 AND k.date_operation IS NULL
    JOIN echeance_leasing e ON e.id = k.echeance_leasing_id AND e.date_operation = cas.date_debit
    JOIN contrat_leasing c ON c.id = e.contrat_leasing_id AND c.numero_contrat = cas.numero_contrat
    JOIN transaction t ON t.id = cas.transaction_id AND t.transaction_source = 'COMMISSION'
        AND t.referent = cas.ancienne_commission_id AND t.banque_id = k.banque_id AND t.debit = 11
        AND t.date_operations = cas.date_debit
    WHERE NOT EXISTS (SELECT 1 FROM commission ancienne WHERE ancienne.id = cas.ancienne_commission_id)
      AND NOT EXISTS (SELECT 1 FROM transaction deja
                      WHERE deja.transaction_source = 'COMMISSION' AND deja.referent = cas.commission_id)
),
commissions_datees AS (
    UPDATE commission k
    SET date_operation = v.date_operations, date_valeur = v.date_valeur
    FROM verifies v
    WHERE k.id = v.commission_id
)
UPDATE transaction t
SET referent = v.commission_id
FROM verifies v
WHERE t.id = v.transaction_id;
