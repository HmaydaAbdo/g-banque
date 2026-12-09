-- V117 — Demande de caution remplie à la main puis scannée (GBAN-96 ; décisions HMAYDA du 09/12/2026).
--
-- Objectif        : certaines banques (CIH pour commencer) refusent les demandes préremplies. Leur formulaire vierge
--                   (modèle standard du référentiel, inchangé) est imprimé, rempli à la main, signé, scanné puis joint à
--                   la demande ; le courrier à la banque envoie ce scan à la place du modèle vierge.
--                   Le réglage est porté par la banque (aucune règle codée sur le nom) ; il ne concerne que les demandes
--                   à modèle standard. Une demande à modèle spécifique n'est pas concernée.
-- Tables          : banque (+ _aud), demande_caution (+ _aud).
-- Impact données  : la banque nommée « CIH » est réglée « demande remplie à la main » ; aucune autre banque ne change.
--                   Les demandes existantes n'ont pas de scan. Une demande CIH déjà validée dont le courrier n'est pas
--                   encore parti devra recevoir son scan avant l'envoi ; un courrier déjà envoyé n'est pas touché.
--                   Le fichier du formulaire vierge CIH n'est pas chargé ici : il s'ajoute dans « Modèles standards ».
--                   Pas de révision Envers SQL (décision V21/V22).
--
-- Contrôle (après exécution) :
--   SELECT nom, demande_manuscrite FROM banque ORDER BY nom;
--   SELECT count(*) FROM demande_caution WHERE demande_signee_contenu IS NOT NULL;

ALTER TABLE banque ADD COLUMN demande_manuscrite boolean NOT NULL DEFAULT false;
ALTER TABLE banque_aud ADD COLUMN demande_manuscrite boolean;

UPDATE banque SET demande_manuscrite = true WHERE nom = 'CIH';

ALTER TABLE demande_caution
    ADD COLUMN demande_signee_nom_fichier  VARCHAR(255) COLLATE ci_ai,
    ADD COLUMN demande_signee_type_contenu VARCHAR(150) COLLATE ci_ai,
    ADD COLUMN demande_signee_contenu      BYTEA,
    ADD COLUMN demande_signee_par          VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN demande_signee_departement  VARCHAR(50)  COLLATE ci_ai,
    ADD COLUMN demande_signee_le           TIMESTAMP WITH TIME ZONE;

ALTER TABLE demande_caution_aud
    ADD COLUMN demande_signee_nom_fichier  VARCHAR(255) COLLATE ci_ai,
    ADD COLUMN demande_signee_type_contenu VARCHAR(150) COLLATE ci_ai,
    ADD COLUMN demande_signee_par          VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN demande_signee_departement  VARCHAR(50)  COLLATE ci_ai,
    ADD COLUMN demande_signee_le           TIMESTAMP WITH TIME ZONE;

-- Un scan est toujours complet : fichier, auteur, département et date, ou rien.
ALTER TABLE demande_caution ADD CONSTRAINT ck_demande_caution_demande_signee
    CHECK ((demande_signee_contenu IS NULL
            AND demande_signee_nom_fichier IS NULL AND demande_signee_type_contenu IS NULL
            AND demande_signee_par IS NULL AND demande_signee_departement IS NULL AND demande_signee_le IS NULL)
        OR (demande_signee_contenu IS NOT NULL
            AND demande_signee_nom_fichier IS NOT NULL AND demande_signee_type_contenu IS NOT NULL
            AND demande_signee_par IS NOT NULL AND demande_signee_departement IS NOT NULL AND demande_signee_le IS NOT NULL));
