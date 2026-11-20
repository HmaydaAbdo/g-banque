-- Objectif : une demande de caution porte la ville d'exécution du marché et, pour un appel d'offres,
--            la date d'ouverture (date limite d'acceptation des candidatures).
-- Tables concernées : demande_caution et son historique demande_caution_aud.
-- Impact sur les données existantes : aucun. Les deux colonnes sont facultatives en base afin de conserver les
--            demandes déjà déposées ; l'application les exige désormais à la saisie et à la modification.
-- Contrôle après migration : SELECT COUNT(*) FROM demande_caution WHERE ville_execution IS NULL;
--            (nombre de demandes antérieures à renseigner à leur prochaine modification).

ALTER TABLE demande_caution
    ADD COLUMN ville_execution VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN date_ouverture  DATE;

ALTER TABLE demande_caution_aud
    ADD COLUMN ville_execution VARCHAR(100) COLLATE ci_ai,
    ADD COLUMN date_ouverture  DATE;
