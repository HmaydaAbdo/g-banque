-- GBAN-47 : suppression du moteur de périodes calculées des agios (décision HMAYDA du 22/11/2026, l'écran
-- « Calcul des agios » disparaît). Depuis V88 (périodes ouvertes devenues agios prévus) et GBAN-19, le calcul de nuit
-- ne crée plus jamais de période : chaque période est portée par un agios de la liste des agios, qui porte son détail
-- journalier (agios_journalier.agios_id). La table des périodes et le lien du détail journalier vers elle n'ont plus
-- de raison d'être.
-- Garde-fous : la migration refuse de s'appliquer si une période existe encore ou si un détail journalier y est encore
-- rattaché, au lieu de perdre des données. Pas de révision Envers SQL (décision V21/V22).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM agios_trimestriel) THEN
        RAISE EXCEPTION 'V93 : agios_trimestriel contient encore des périodes, suppression annulée';
    END IF;
    IF EXISTS (SELECT 1 FROM agios_journalier WHERE trimestre_id IS NOT NULL) THEN
        RAISE EXCEPTION 'V93 : des lignes de détail journalier sont encore rattachées à une période, suppression annulée';
    END IF;

    -- La colonne emporte avec elle son index et sa clé étrangère vers agios_trimestriel.
    ALTER TABLE agios_journalier DROP COLUMN trimestre_id;
    DROP TABLE agios_trimestriel_aud;
    DROP TABLE agios_trimestriel;
END $$;
