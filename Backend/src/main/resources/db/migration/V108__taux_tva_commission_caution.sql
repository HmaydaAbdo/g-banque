-- Objectif : taux de TVA des commissions sur cautions réglable dans « Les Cautions › Paramètres », onglet Commissions
--            (GBAN-83, décision HMAYDA du 30/11/2026). Il était écrit en dur (10 %) à deux endroits du code.
--            Valeur initiale : 10 %, modifiable par l'administrateur système (0 à 100 %), tracée.
-- Tables concernées : demande_caution_parametres (ligne unique) et son historique demande_caution_parametres_aud.
-- Impact sur les données existantes : aucune commission ni TVA déjà calculée n'est modifiée ; le taux ne s'applique
--            qu'aux commissions calculées après son enregistrement.
-- Contrôle après migration : SELECT taux_tva_commission FROM demande_caution_parametres; -- 10.00

ALTER TABLE demande_caution_parametres
    ADD COLUMN taux_tva_commission numeric(5, 2) NOT NULL DEFAULT 10.00,
    ADD CONSTRAINT ck_demande_caution_parametres_tva CHECK (taux_tva_commission BETWEEN 0 AND 100);

ALTER TABLE demande_caution_parametres ALTER COLUMN taux_tva_commission DROP DEFAULT;

ALTER TABLE demande_caution_parametres_aud ADD COLUMN taux_tva_commission numeric(5, 2);
