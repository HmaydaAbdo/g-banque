-- GBAN-85 : le département Marchés doit s'appeler exactement « MARCHES ».
-- L'autorité d'un membre est construite à partir du nom enregistré (DEPT_<nom>:<rôle>) et le module Caution attend
-- DEPT_MARCHES:MEMBER / DEPT_MARCHES:DIRECTOR. Créé par l'écran sous le nom « Marchés », le département donnait
-- DEPT_Marchés:MEMBER : ses membres n'avaient accès à aucun écran ni service Caution.
-- La colonne est en collation ci_ai (insensible à la casse et aux accents) : la condition retrouve « Marchés »,
-- « marches » ou « MARCHES ». Sans département Marchés (base vierge), la migration ne fait rien.
UPDATE department SET name = 'MARCHES' WHERE name = 'MARCHES' AND name COLLATE "C" <> 'MARCHES';
