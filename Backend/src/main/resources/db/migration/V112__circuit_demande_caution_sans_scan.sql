-- V112 — Circuit des demandes de caution sans papier (GBAN-75, GBAN-76, GBAN-77 ; décisions HMAYDA des 25/11 et
--        03/12/2026).
--
-- Objectif        : plus aucun scan. Marchés saisit la demande, la Direction technique (DT) la valide ou la refuse
--                   dans G-Banque, puis la Direction financière (DAF) choisit la banque et la valide ou la refuse.
--                   Après la DAF, l'état dépend du mode de dépôt : physique → « À récupérer par secrétariat »,
--                   électronique → « À déposer sur le portail ». Un refus (motif obligatoire) est définitif.
--                   Le « dossier de signature » disparaît : le PDF interne se génère à la demande, à tout état, pour
--                   une demande ou une sélection, sans rien enregistrer. Le courrier à la banque se rattache à la
--                   seule demande. Nouveau type « Caution diverse », liée à un fournisseur (saisi en texte libre),
--                   sans marché ni appel d'offres, donc sans montant de marché.
--                   Comptes du circuit : agent Marchés (MEMBER), DT (DIRECTOR Marchés), DAF (DIRECTOR Finance).
-- Tables          : demande_caution (+ _aud), envoi_email_banque, dossier_signature (+ _aud, supprimées),
--                   users, user_department_role.
-- Impact données  : états renommés (A_SIGNER_DT → A_VALIDER_DT, A_SIGNER_DAF → A_VALIDER_DAF) ; une demande
--                   « À récupérer par secrétariat » à dépôt électronique passe à « À déposer sur le portail » ; les
--                   validations déjà acquises reprennent l'auteur et la date du scan déposé. Les scans sont supprimés
--                   avec leur dossier. Comptes insérés seulement s'ils n'existent pas ; leur rôle seulement si le
--                   département existe. Pas de révision Envers SQL (décision V21/V22).
--
-- Contrôle (après exécution) :
--   SELECT statut, mode_depot, count(*) FROM demande_caution GROUP BY 1, 2;
--   SELECT u.username, d.name, r.role_in_dept FROM users u JOIN user_department_role r ON r.user_id = u.id
--     JOIN department d ON d.id = r.department_id WHERE u.username IN ('agent.marches', 'dt.marches', 'daf.finance');

-- ── Traces de validation et de refus ───────────────────────────────────────
ALTER TABLE demande_caution
    ADD COLUMN validation_dt_par  VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN validation_dt_le   TIMESTAMP WITH TIME ZONE,
    ADD COLUMN validation_daf_par VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN validation_daf_le  TIMESTAMP WITH TIME ZONE,
    ADD COLUMN refus_par          VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN refus_le           TIMESTAMP WITH TIME ZONE,
    ADD COLUMN motif_refus        VARCHAR(500) COLLATE ci_ai,
    ADD COLUMN fournisseur        VARCHAR(255) COLLATE ci_ai;

ALTER TABLE demande_caution_aud
    ADD COLUMN validation_dt_par  VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN validation_dt_le   TIMESTAMP WITH TIME ZONE,
    ADD COLUMN validation_daf_par VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN validation_daf_le  TIMESTAMP WITH TIME ZONE,
    ADD COLUMN refus_par          VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN refus_le           TIMESTAMP WITH TIME ZONE,
    ADD COLUMN motif_refus        VARCHAR(500) COLLATE ci_ai,
    ADD COLUMN fournisseur        VARCHAR(255) COLLATE ci_ai;

-- Validations déjà acquises : l'auteur et la date du scan déposé tiennent lieu de validation.
UPDATE demande_caution d
SET validation_dt_par = s.scan_dt_depose_par, validation_dt_le = s.scan_dt_depose_le
FROM dossier_signature s
WHERE d.dossier_id = s.id AND s.scan_dt_depose_le IS NOT NULL;

UPDATE demande_caution d
SET validation_daf_par = s.scan_signe_depose_par, validation_daf_le = s.scan_signe_depose_le
FROM dossier_signature s
WHERE d.dossier_id = s.id AND s.scan_signe_depose_le IS NOT NULL;

-- ── États ─────────────────────────────────────────────────────────────────
ALTER TABLE demande_caution DROP CONSTRAINT demande_caution_statut_check;
UPDATE demande_caution SET statut = 'A_VALIDER_DT' WHERE statut = 'A_SIGNER_DT';
UPDATE demande_caution SET statut = 'A_VALIDER_DAF' WHERE statut = 'A_SIGNER_DAF';
UPDATE demande_caution SET statut = 'A_DEPOSER_PORTAIL'
WHERE statut = 'A_RECUPERER_SECRETARIAT' AND mode_depot = 'ELECTRONIQUE';
ALTER TABLE demande_caution ADD CONSTRAINT demande_caution_statut_check
    CHECK (statut IN ('A_VALIDER_DT', 'A_VALIDER_DAF', 'A_RECUPERER_SECRETARIAT', 'A_DEPOSER_PORTAIL', 'REFUSEE'));
ALTER TABLE demande_caution ADD CONSTRAINT ck_demande_caution_refus
    CHECK ((statut = 'REFUSEE') = (refus_le IS NOT NULL AND motif_refus IS NOT NULL));

-- ── Caution diverse (fournisseur) ─────────────────────────────────────────
ALTER TABLE demande_caution DROP CONSTRAINT demande_caution_type_caution_check;
ALTER TABLE demande_caution ADD CONSTRAINT demande_caution_type_caution_check
    CHECK (type_caution IN ('DEFINITIVE', 'PROVISOIRE', 'AVANCE', 'RETENUE_GARANTIE', 'DIVERSE'));
ALTER TABLE demande_caution DROP CONSTRAINT demande_caution_contexte_check;
ALTER TABLE demande_caution ADD CONSTRAINT demande_caution_contexte_check
    CHECK (contexte IN ('APPEL_OFFRES', 'MARCHE_ACQUIS', 'FOURNISSEUR'));
ALTER TABLE demande_caution ALTER COLUMN montant_marche DROP NOT NULL;
ALTER TABLE demande_caution ADD CONSTRAINT ck_demande_caution_fournisseur
    CHECK ((contexte = 'FOURNISSEUR' AND fournisseur IS NOT NULL AND montant_marche IS NULL)
        OR (contexte <> 'FOURNISSEUR' AND fournisseur IS NULL AND montant_marche IS NOT NULL));

-- ── Fin du dossier de signature ───────────────────────────────────────────
ALTER TABLE envoi_email_banque DROP COLUMN dossier_id;
ALTER TABLE demande_caution DROP COLUMN dossier_id;
ALTER TABLE demande_caution_aud DROP COLUMN dossier_id;
DROP TABLE dossier_signature_aud;
DROP TABLE dossier_signature;

-- ── Comptes du circuit (GBAN-75) : identifiants communiqués hors Git ────────
INSERT INTO users (username, password, enabled, is_system_admin) VALUES
    ('agent.marches', '$2a$10$IZbS8H5Un9633.9KjWFvpudnwT.bGQx0WyZ.ta5NvzU9VlJMJoj6W', true, false),
    ('dt.marches',    '$2a$10$fnz6wpzaB4NFPjQIpvUE9ur8zYRWDu/37rPmLkDFCKDknvuEgo2Tm', true, false),
    ('daf.finance',   '$2a$10$m600XjyxphUwgun2zToGAu667YQUd44k96nUWaMIFNOaQiIpMyhjy', true, false)
ON CONFLICT (username) DO NOTHING;

INSERT INTO user_department_role (user_id, department_id, role_in_dept)
SELECT u.id, d.id, c.role
FROM (VALUES ('agent.marches', 'MARCHES', 'MEMBER'),
             ('dt.marches',    'MARCHES', 'DIRECTOR'),
             ('daf.finance',   'Finance', 'DIRECTOR')) AS c (username, departement, role)
JOIN users u ON u.username = c.username
JOIN department d ON d.name = c.departement
ON CONFLICT (user_id, department_id) DO NOTHING;
