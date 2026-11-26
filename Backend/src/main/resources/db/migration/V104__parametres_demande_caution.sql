-- Objectif : paramètres du domaine Caution réglables depuis l'application (GBAN-80, décision HMAYDA du 26/11/2026).
--            Premier paramètre : délai, en jours ouvrés, entre la date souhaitée de réception d'une caution et la date
--            d'ouverture de l'appel d'offres. La date souhaitée proposée vaut ouverture − ce délai (samedis et dimanches
--            exclus). Valeur initiale : 3 jours ouvrés, modifiable par l'administrateur système (bornes 1 à 30).
-- Tables concernées : demande_caution_parametres (ligne unique, id = 1) et son historique demande_caution_parametres_aud
--            (colonnes de l'historique facultatives, comme toute colonne d'audit). La ligne initiale est créée ici, sans
--            écriture dans _aud (même principe que V96 pour le courrier).
-- Impact sur les données existantes : aucun (nouvelle table). Les dates souhaitées déjà saisies ne sont pas modifiées.
-- Contrôle après migration : SELECT id, delai_jours_ouvres FROM demande_caution_parametres; -- 1 | 3

CREATE TABLE demande_caution_parametres (
    id                 bigint                      NOT NULL PRIMARY KEY,
    delai_jours_ouvres integer                     NOT NULL,
    date_modification  timestamp(6) with time zone NOT NULL,
    CONSTRAINT ck_demande_caution_parametres_singleton CHECK (id = 1),
    CONSTRAINT ck_demande_caution_parametres_delai CHECK (delai_jours_ouvres BETWEEN 1 AND 30)
);

CREATE TABLE demande_caution_parametres_aud (
    id                 bigint   NOT NULL,
    rev                integer  NOT NULL REFERENCES audit_revision_entity,
    revtype            smallint,
    delai_jours_ouvres integer,
    date_modification  timestamp(6) with time zone,
    PRIMARY KEY (rev, id)
);

INSERT INTO demande_caution_parametres (id, delai_jours_ouvres, date_modification) VALUES (1, 3, now());
