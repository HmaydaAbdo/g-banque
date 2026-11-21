-- GBAN-19 (option A) : les périodes calculées encore ouvertes deviennent des agios PREVU.
-- Décision HMAYDA 21/11/2026 : chaque période ouverte sans agios devient un agios PREVU qui porte son détail journalier
-- et son calculé ; le calcul de nuit le recalcule sur l'agios lui-même jusqu'au rapprochement (principe des agios 120 et 113).
-- Pour chaque période OUVERTE (facilité de caisse, préfinancement, droits constatés, factoring) :
--   - si un agios principal existe déjà pour la même banque, le même type et la même période : la période n'est pas touchée ;
--   - si la période est vide (aucun jour avec encours, 0 DH) : elle est supprimée avec son détail (comme la migration V12) ;
--   - sinon : un agios PREVU est créé (libellé « AGIOS / <TYPE> T4 2026 » ou « AGIOS / FACTORING 11/2026 », prévu = calculé, date d'émission = date de création),
--     le détail journalier lui est rattaché et la période est supprimée.
-- Les périodes clôturées ne sont pas concernées. Les agios individuels (escompte LCN, préfinancement par remboursement)
-- n'ont pas de période et ne sont pas touchés.
-- Pas de révision Envers SQL (décision V21/V22).
DO $$
DECLARE
    p RECORD;
    nouvel_id BIGINT;
    nb_lignes INTEGER;
    nom_type TEXT;
    periode_txt TEXT;
    libelle_agios TEXT;
BEGIN
    FOR p IN
        SELECT * FROM agios_trimestriel WHERE statut = 'OUVERT' ORDER BY id FOR UPDATE
    LOOP
        IF p.type_agios NOT IN ('FACILITE_CAISSE', 'PREFINANCEMENT', 'DROIT_CONSTATE', 'FACTORING') THEN
            CONTINUE;
        END IF;
        IF p.agios_definitif_id IS NOT NULL THEN
            RAISE EXCEPTION 'V88 : la période % est ouverte mais liée à un agios définitif, migration annulée', p.id;
        END IF;
        IF EXISTS (SELECT 1 FROM agios a
                   WHERE a.banque_id = p.banque_id AND a.type_agios = p.type_agios
                     AND a.annee = p.annee AND a.periode_numero = p.trimestre AND a.agios_principal_id IS NULL) THEN
            CONTINUE;
        END IF;

        SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id = p.id;

        IF p.nb_jours_calcules = 0 AND p.total_agios_ttc = 0 THEN
            DELETE FROM agios_journalier WHERE trimestre_id = p.id;
            DELETE FROM agios_trimestriel WHERE id = p.id;
            CONTINUE;
        END IF;

        nom_type := CASE p.type_agios
            WHEN 'FACILITE_CAISSE' THEN 'FACILITÉ DE CAISSE'
            WHEN 'PREFINANCEMENT' THEN 'PRÉFINANCEMENT'
            WHEN 'DROIT_CONSTATE' THEN 'DROITS CONSTATÉS'
            ELSE 'FACTORING' END;
        periode_txt := CASE WHEN p.type_agios = 'FACTORING'
            THEN lpad(p.trimestre::text, 2, '0') || '/' || p.annee
            ELSE 'T' || p.trimestre || ' ' || p.annee END;
        libelle_agios := 'AGIOS / ' || nom_type || ' ' || periode_txt;

        INSERT INTO agios (banque_id, status, montant, libelle, observation, type_agios, periodicite,
                           periode_numero, annee, montant_calcule, date_emission)
        VALUES (p.banque_id, 'PREVU', p.total_agios_ttc, libelle_agios, libelle_agios, p.type_agios,
                CASE WHEN p.type_agios = 'FACTORING' THEN 'MENSUEL' ELSE 'TRIMESTRIEL' END,
                p.trimestre, p.annee, p.total_agios_ttc, current_date)
        RETURNING id INTO nouvel_id;

        UPDATE agios_journalier SET agios_id = nouvel_id, trimestre_id = NULL WHERE trimestre_id = p.id;
        IF (SELECT count(*) FROM agios_journalier WHERE agios_id = nouvel_id) <> nb_lignes THEN
            RAISE EXCEPTION 'V88 : lignes journalières de la période % non rattachées à l''agios %', p.id, nouvel_id;
        END IF;
        DELETE FROM agios_trimestriel WHERE id = p.id;
    END LOOP;
END $$;
