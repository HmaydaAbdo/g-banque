-- Objectif : ajouter le motif « Distribution dividendes » (DISTRIBUTION_DIVIDENDES) au domaine Impôts et taxes
--            (demande HMAYDA du 30/11/2026). Le même motif sert aux charges fixes configurées.
-- Tables concernées : impot_et_taxe, impot_et_taxe_aud, charge_fixe_config, charge_fixe_config_aud.
-- Impact sur les données existantes : aucun ; les valeurs actuellement autorisées restent acceptées.
-- Contrôle après migration : les quatre contraintes doivent contenir DISTRIBUTION_DIVIDENDES.
-- SELECT conrelid::regclass, pg_get_constraintdef(oid) FROM pg_constraint
-- WHERE conname IN ('impot_et_taxe_motif_check', 'impot_et_taxe_aud_motif_check',
--                   'charge_fixe_config_motif_check', 'charge_fixe_config_aud_motif_check');

ALTER TABLE impot_et_taxe DROP CONSTRAINT impot_et_taxe_motif_check;
ALTER TABLE impot_et_taxe
    ADD CONSTRAINT impot_et_taxe_motif_check CHECK (motif IN (
        'TVA', 'IR', 'RETENUE_A_LA_SOURCE', 'PENALITE_DE_RETARD', 'DGI', 'ADII', 'IS', 'COMMUNAL',
        'TVA_COMMISSION_CAUTION', 'TAXE_PROFESSIONNELLE', 'VIGNETTE', 'AUTRE_ASSURANCE', 'DISTRIBUTION_DIVIDENDES'
    ));

ALTER TABLE impot_et_taxe_aud DROP CONSTRAINT impot_et_taxe_aud_motif_check;
ALTER TABLE impot_et_taxe_aud
    ADD CONSTRAINT impot_et_taxe_aud_motif_check CHECK (motif IN (
        'TVA', 'IR', 'RETENUE_A_LA_SOURCE', 'PENALITE_DE_RETARD', 'DGI', 'ADII', 'IS', 'COMMUNAL',
        'TVA_COMMISSION_CAUTION', 'TAXE_PROFESSIONNELLE', 'VIGNETTE', 'AUTRE_ASSURANCE', 'DISTRIBUTION_DIVIDENDES'
    ));

ALTER TABLE charge_fixe_config DROP CONSTRAINT charge_fixe_config_motif_check;
ALTER TABLE charge_fixe_config
    ADD CONSTRAINT charge_fixe_config_motif_check CHECK (motif IN (
        'TVA', 'IR', 'RETENUE_A_LA_SOURCE', 'PENALITE_DE_RETARD', 'DGI', 'ADII', 'IS', 'COMMUNAL',
        'TVA_COMMISSION_CAUTION', 'TAXE_PROFESSIONNELLE', 'VIGNETTE', 'AUTRE_ASSURANCE', 'DISTRIBUTION_DIVIDENDES'
    ));

ALTER TABLE charge_fixe_config_aud DROP CONSTRAINT charge_fixe_config_aud_motif_check;
ALTER TABLE charge_fixe_config_aud
    ADD CONSTRAINT charge_fixe_config_aud_motif_check CHECK (motif IN (
        'TVA', 'IR', 'RETENUE_A_LA_SOURCE', 'PENALITE_DE_RETARD', 'DGI', 'ADII', 'IS', 'COMMUNAL',
        'TVA_COMMISSION_CAUTION', 'TAXE_PROFESSIONNELLE', 'VIGNETTE', 'AUTRE_ASSURANCE', 'DISTRIBUTION_DIVIDENDES'
    ));
