-- Détail journalier rattaché à l'agios (module unique Agios list).
-- Un agios repris (type, périodicité, période, année renseignés) porte lui-même son calculé :
-- ses lignes journalières pointent vers lui (agios_id) et plus vers une période calculée.
-- Reprise des agios 12 (calcul 69, factoring janvier 2026) et 15 (calcul 70, factoring février 2026) :
-- leurs lignes journalières sont rattachées à l'agios, puis les périodes calculées 69 et 70 sont supprimées.
-- Les lignes journalières, leurs montants et les transactions ne sont pas modifiés.
ALTER TABLE agios_journalier ADD COLUMN agios_id BIGINT;
ALTER TABLE agios_journalier ADD CONSTRAINT fk_agios_journalier_agios FOREIGN KEY (agios_id) REFERENCES agios(id);
CREATE INDEX idx_agios_jour_agios_id ON agios_journalier(agios_id);
ALTER TABLE agios_journalier ADD CONSTRAINT ck_agios_journalier_un_seul_parent CHECK (agios_id IS NULL OR trimestre_id IS NULL);

DO $$
DECLARE
    reprise RECORD;
    nb_lignes INTEGER;
BEGIN
    FOR reprise IN SELECT * FROM (VALUES (12, 69, 150330.11), (15, 70, 144590.56)) AS v(agios_id, periode_id, facture) LOOP
        IF NOT EXISTS (SELECT 1 FROM agios WHERE id=reprise.agios_id) THEN CONTINUE; END IF;
        PERFORM id FROM agios WHERE id=reprise.agios_id FOR UPDATE;
        PERFORM id FROM agios_trimestriel WHERE id=reprise.periode_id FOR UPDATE;
        IF NOT EXISTS (
            SELECT 1 FROM agios a JOIN agios_trimestriel p ON p.id=reprise.periode_id
            WHERE a.id=reprise.agios_id AND a.type_agios='FACTORING' AND a.periodicite='MENSUEL'
              AND a.montant_facture=reprise.facture AND a.banque_id=p.banque_id
              AND p.type_agios='FACTORING' AND p.annee=a.annee AND p.trimestre=a.periode_numero
              AND p.statut='OUVERT' AND p.agios_definitif_id IS NULL
        ) THEN
            RAISE EXCEPTION 'V33 : agios % ou calcul % divergent, rattachement annulé', reprise.agios_id, reprise.periode_id;
        END IF;
        SELECT count(*) INTO nb_lignes FROM agios_journalier WHERE trimestre_id=reprise.periode_id;
        UPDATE agios_journalier SET agios_id=reprise.agios_id, trimestre_id=NULL WHERE trimestre_id=reprise.periode_id;
        IF (SELECT count(*) FROM agios_journalier WHERE agios_id=reprise.agios_id) <> nb_lignes THEN
            RAISE EXCEPTION 'V33 : lignes journalières de l''agios % non rattachées', reprise.agios_id;
        END IF;
        DELETE FROM agios_trimestriel WHERE id=reprise.periode_id;
    END LOOP;
END $$;
