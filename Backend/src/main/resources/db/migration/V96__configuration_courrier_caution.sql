-- Configuration administrable du courrier de demande de caution : adresses mises en copie de chaque courrier
-- (secrétariat, agent Finance, agent Marchés). Ligne unique (id = 1), remplace la variable serveur
-- COURRIER_CAUTIONS_COPIES introduite par la livraison précédente.
-- Audit : la table est auditée (courrier_caution_config_aud) ; la ligne initiale est créée par cette migration, sans écriture dans _aud.

CREATE TABLE courrier_caution_config (
    id                bigint                   NOT NULL PRIMARY KEY,
    copies            varchar(1000),
    date_modification timestamp(6) with time zone NOT NULL
);

CREATE TABLE courrier_caution_config_aud (
    id                bigint   NOT NULL,
    rev               integer  NOT NULL REFERENCES audit_revision_entity,
    revtype           smallint,
    copies            varchar(1000),
    date_modification timestamp(6) with time zone,
    PRIMARY KEY (rev, id)
);

INSERT INTO courrier_caution_config (id, copies, date_modification) VALUES (1, NULL, now());
