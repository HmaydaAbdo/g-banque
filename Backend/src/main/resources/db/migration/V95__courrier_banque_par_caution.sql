-- Courrier à la banque : un courrier par caution (décision HMAYDA, 23/11/2026) et adresses e-mail paramétrables.
--
-- Données : la table envoi_email_banque a été créée par V94 pour un courrier par banque ; aucun envoi réel n'a pu
-- y être enregistré avant cette livraison, elle est donc vidée avant d'exiger le lien avec la demande.
-- Audit   : banque est auditée, la colonne est ajoutée aussi à banque_aud (comme V40).

DELETE FROM envoi_email_banque;
ALTER TABLE envoi_email_banque ADD COLUMN demande_id bigint NOT NULL REFERENCES demande_caution (id);
CREATE INDEX idx_envoi_email_banque_demande ON envoi_email_banque (demande_id);

ALTER TABLE banque ADD COLUMN emails_courrier varchar(500);
ALTER TABLE banque_aud ADD COLUMN emails_courrier varchar(500);
