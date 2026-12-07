-- V114 — Rattacher les commissions de prélèvement leasing à leur échéance
--
-- Objectif        : identifier la commission d'une échéance (et de son contrat) par un lien en base, et non plus par le
--                   numéro de contrat écrit dans son libellé ; ce numéro est retiré du libellé et de l'observation.
-- Tables          : commission, commission_aud (nouvelle colonne echeance_leasing_id).
-- Données         : - une commission LEASING dont le libellé est exactement celui généré par l'application et dont la
--                     date d'émission est la date d'une échéance du contrat est rattachée à cette échéance ;
--                   - son libellé perd le numéro de contrat ; son observation aussi, si c'est le texte généré (même avec un autre numéro de contrat, cas observé en production) ;
--                   - contrats 092212 et 092346, qui avaient une seconde série de commissions datée du 4 alors que leurs
--                     prélèvements tombent le 25 et le 27 (validé par la Finance le 07/12) : les commissions PRÉVUES de
--                     cette série (doublons, 93) sont supprimées ; les PAYÉES (5) sont rattachées à l'échéance du même
--                     contrat ayant la même date d'opération, puis nettoyées comme les autres ;
--                   - toute autre commission (saisie manuelle, date ou libellé différent) n'est pas modifiée.
--                   Les transactions déjà validées ne sont pas modifiées.
-- Contrôle (après exécution) :
--   SELECT COUNT(*) FROM commission WHERE echeance_leasing_id IS NOT NULL AND libelle LIKE '%contrat N°%';  -- 0
--   SELECT COUNT(*) FROM commission WHERE operation = 'LEASING' AND libelle LIKE '%contrat N°%';            -- non rattachées

ALTER TABLE commission ADD COLUMN echeance_leasing_id bigint;
ALTER TABLE commission_aud ADD COLUMN echeance_leasing_id bigint;
ALTER TABLE commission ADD CONSTRAINT uk_commission_echeance_leasing UNIQUE (echeance_leasing_id);
ALTER TABLE commission ADD CONSTRAINT fk_commission_echeance_leasing
    FOREIGN KEY (echeance_leasing_id) REFERENCES echeance_leasing (id);

-- Données (rejouable)
-- Une seule commission par échéance : s'il y avait plusieurs candidates, la plus ancienne (commission) et la première
-- (échéance) sont retenues.
UPDATE commission k
SET echeance_leasing_id = x.echeance_id
FROM (SELECT DISTINCT ON (e.id) e.id AS echeance_id, k2.id AS commission_id
      FROM commission k2
      JOIN contrat_leasing c ON k2.libelle = 'Commission Prelevement Leasing contrat N°' || c.numero_contrat
      JOIN echeance_leasing e ON e.contrat_leasing_id = c.id AND e.date_echeance = k2.date_emission
      WHERE k2.operation = 'LEASING'
        AND k2.echeance_leasing_id IS NULL
        AND e.numero_echeance = (SELECT MIN(e2.numero_echeance) FROM echeance_leasing e2
                                 WHERE e2.contrat_leasing_id = c.id AND e2.date_echeance = e.date_echeance)
        AND NOT EXISTS (SELECT 1 FROM commission deja WHERE deja.echeance_leasing_id = e.id)
      ORDER BY e.id, k2.id) x
WHERE k.id = x.commission_id;

-- Contrats 092212 et 092346 : suppression des doublons prévus (série non rattachée)
DELETE FROM commission
WHERE operation = 'LEASING'
  AND status = 'PREVU'
  AND echeance_leasing_id IS NULL
  AND libelle IN ('Commission Prelevement Leasing contrat N°092212', 'Commission Prelevement Leasing contrat N°092346');

-- Contrats 092212 et 092346 : commissions payées de cette série, rattachées par la date d'opération
UPDATE commission k
SET echeance_leasing_id = x.echeance_id
FROM (SELECT DISTINCT ON (e.id) e.id AS echeance_id, k2.id AS commission_id
      FROM commission k2
      JOIN contrat_leasing c ON k2.libelle = 'Commission Prelevement Leasing contrat N°' || c.numero_contrat
      JOIN echeance_leasing e ON e.contrat_leasing_id = c.id AND e.date_operation = k2.date_operation
      WHERE c.numero_contrat IN ('092212', '092346')
        AND k2.operation = 'LEASING'
        AND k2.status = 'PAYE'
        AND k2.echeance_leasing_id IS NULL
        AND NOT EXISTS (SELECT 1 FROM commission deja WHERE deja.echeance_leasing_id = e.id)
      ORDER BY e.id, k2.id) x
WHERE k.id = x.commission_id;

UPDATE commission
SET observation = CASE WHEN observation LIKE 'Commission Prelevement Leasing contrat N°%'
                       THEN 'Commission Prelevement Leasing' ELSE observation END,
    libelle     = 'Commission Prelevement Leasing'
WHERE echeance_leasing_id IS NOT NULL
  AND libelle LIKE 'Commission Prelevement Leasing contrat N°%';
