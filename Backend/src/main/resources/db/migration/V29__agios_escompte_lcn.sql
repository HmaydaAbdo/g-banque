-- Données d'un agios par LCN ; montant calculé HT avant rapprochement, TTC après TVA.
-- Aucune modification des lignes existantes ; la reprise historique est séparée.
ALTER TABLE agios ADD COLUMN lcn_id bigint REFERENCES lcns(id);
ALTER TABLE agios ADD COLUMN taux_escompte numeric(10,4);
ALTER TABLE agios ADD COLUMN taux_tva_calcul numeric(10,4);
ALTER TABLE agios ADD COLUMN montant_calcule_ht numeric(19,4);
ALTER TABLE agios_aud ADD COLUMN lcn_id bigint;
ALTER TABLE agios_aud ADD COLUMN taux_escompte numeric(10,4);
ALTER TABLE agios_aud ADD COLUMN taux_tva_calcul numeric(10,4);
ALTER TABLE agios_aud ADD COLUMN montant_calcule_ht numeric(19,4);
CREATE UNIQUE INDEX uk_agios_lcn_id ON agios(lcn_id) WHERE lcn_id IS NOT NULL;

ALTER TABLE agios DROP CONSTRAINT ck_agios_reprise_complete;
ALTER TABLE agios ADD CONSTRAINT ck_agios_reprise_complete CHECK ((
    (type_agios IS NULL AND periodicite IS NULL AND periode_numero IS NULL AND annee IS NULL
        AND montant_calcule IS NULL AND montant_facture IS NULL AND lcn_id IS NULL
        AND taux_escompte IS NULL AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL)
    OR
    (type_agios IN ('FACILITE_CAISSE','PREFINANCEMENT','DROIT_CONSTATE','FACTORING')
        AND periodicite IS NOT NULL AND periode_numero IS NOT NULL AND annee IS NOT NULL
        AND montant_calcule IS NOT NULL AND lcn_id IS NULL AND taux_escompte IS NULL
        AND taux_tva_calcul IS NULL AND montant_calcule_ht IS NULL
        AND ((type_agios='FACTORING' AND periodicite='MENSUEL' AND periode_numero BETWEEN 1 AND 12)
            OR (type_agios IN ('FACILITE_CAISSE','PREFINANCEMENT','DROIT_CONSTATE')
                AND periodicite='TRIMESTRIEL' AND periode_numero BETWEEN 1 AND 4)))
    OR
    (type_agios='ESCOMPTE_LCN' AND periodicite='PAR_LCN' AND periode_numero IS NULL
        AND annee IS NOT NULL AND lcn_id IS NOT NULL AND taux_escompte IS NOT NULL
        AND taux_escompte>=0 AND montant_calcule_ht IS NOT NULL
        AND ((montant_facture IS NULL AND montant_calcule IS NULL AND taux_tva_calcul IS NULL)
            OR (montant_facture IS NOT NULL AND montant_calcule IS NOT NULL
                AND taux_tva_calcul BETWEEN 0 AND 100)))
) IS TRUE);
