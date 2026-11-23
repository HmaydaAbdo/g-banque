-- V97 — GBAN-43 : dates d'opération et de valeur de chaque opération rapprochée reprises de sa transaction
--
-- Objectif        : la transaction du rapprochement fait foi pour les dates (décision HMAYDA, 13/10/2026). Sur la copie du
--                   23/11/2026, 288 opérations rapprochées gardent des dates différentes de celles de leur transaction
--                   (un jour d'écart, essentiellement janvier à avril 2026). Chaque opération en reprend les deux dates.
-- Tables          : virements, commission, echeance_leasing, frais_bancaire, cheques, lcns, impot_et_taxe, factoring,
--                   prelevement, decompte, restitution, droit_constate (les autres types n'ont aucun écart).
-- Impact données  : colonnes date_operation et date_valeur uniquement ; montant, statut, libellé, banque inchangés. Aucune
--                   transaction modifiée : soldes des rapprochements inchangés.
-- Audit           : une migration n'écrit pas dans les tables *_aud (décision HMAYDA 10/10/2026, comme V3).
-- Garde-fous      : une opération n'est modifiée que si exactement une transaction de ce type pointe sur elle, si cette
--                   transaction porte les deux dates et si au moins une date diffère : rejeu sûr, sans effet sur une base
--                   vierge. Un agios n'est repris que s'il est PAYE.
--
-- Contrôle (après exécution) : aucune opération dont les dates diffèrent de sa transaction (0 ligne par table), p. ex. :
--   SELECT count(*) FROM virements a JOIN transaction t ON t.transaction_source = 'Virement' AND t.referent = a.id
--   WHERE a.date_valeur IS DISTINCT FROM t.date_valeur OR a.date_operation IS DISTINCT FROM t.date_operations;   -- 0

DO $$
DECLARE
    cible RECORD;
BEGIN
    FOR cible IN
        SELECT * FROM (VALUES
            ('virements',                 ARRAY['Virement']),
            ('virements_internationaux',  ARRAY['VIREMENT_INTERNATIONAL']),
            ('mises_a_disposition',       ARRAY['MiseADisposition']),
            ('cheques',                   ARRAY['CHEQUE']),
            ('lcns',                      ARRAY['LCN_DECAISSEMENT', 'LCN_ENCAISSEMENT', 'LCN_ESCOMPTE']),
            ('echeance_leasing',          ARRAY['LEASING']),
            ('echeance_cmt',              ARRAY['CMT']),
            ('commission',                ARRAY['COMMISSION']),
            ('frais_bancaire',            ARRAY['FRAIS_BANCAIRE']),
            ('impot_et_taxe',             ARRAY['IMPOT_TAXE']),
            ('factoring',                 ARRAY['FACTORING']),
            ('prelevement',               ARRAY['PRELEVEMENT']),
            ('decompte',                  ARRAY['DECOMPTES']),
            ('restitution',               ARRAY['RESTITUTION']),
            ('droit_constate',            ARRAY['DROIT_CONSTATE']),
            ('prefinancement',            ARRAY['PREFINANCEMENT']),
            ('operation_errone',          ARRAY['OPERATION_ERRONE']),
            ('impayee',                   ARRAY['IMPAYEE']),
            ('provision',                 ARRAY['PROVISION'])
        ) AS v(nom_table, sources)
    LOOP
        EXECUTE format($f$
            UPDATE %1$I a
            SET date_operation = t.date_operations,
                date_valeur    = t.date_valeur
            FROM transaction t
            WHERE t.transaction_source = ANY (%2$L::text[])
              AND t.referent = a.id
              AND t.date_valeur IS NOT NULL
              AND t.date_operations IS NOT NULL
              AND (a.date_operation IS DISTINCT FROM t.date_operations OR a.date_valeur IS DISTINCT FROM t.date_valeur)
              AND (SELECT count(*) FROM transaction x WHERE x.transaction_source = ANY (%2$L::text[]) AND x.referent = a.id) = 1
            $f$, cible.nom_table, cible.sources);
    END LOOP;

    UPDATE agios a
    SET date_operation = t.date_operations,
        date_valeur    = t.date_valeur
    FROM transaction t
    WHERE t.transaction_source = 'AGIOS'
      AND t.referent = a.id
      AND a.status = 'PAYE'
      AND t.date_valeur IS NOT NULL
      AND t.date_operations IS NOT NULL
      AND (a.date_operation IS DISTINCT FROM t.date_operations OR a.date_valeur IS DISTINCT FROM t.date_valeur)
      AND (SELECT count(*) FROM transaction x WHERE x.transaction_source = 'AGIOS' AND x.referent = a.id) = 1;
END $$;
