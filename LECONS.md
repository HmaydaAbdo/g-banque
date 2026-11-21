# Leçons et règles de travail

> Règles de conduite tirées du travail déjà fait sur G-Banque. Elles complètent les `conventions/` (source de vérité
> technique) et ne les remplacent pas. Chaque règle porte sa date et la raison pour laquelle elle existe.
> Ce fichier est lu au début de chaque session (voir `CLAUDE.md` et `AGENTS.md`) et s'enrichit à chaque nouvelle leçon.

---

## 1. Un ticket à la fois, terminé à 100 % (21/11/2026)

Jira (projet GBAN) est la seule liste de tâches. On ne passe jamais à un autre ticket tant que le ticket en cours n'est pas
terminé à 100 %, avec les preuves qu'il exige et tous les tests utiles (unitaires, intégration, de bout en bout, visuels).
Un besoin nouveau qui apparaît en cours de route devient son propre ticket, sauf décision contraire de HMAYDA.

*Pourquoi :* des tickets laissés à moitié ont fait perdre le fil entre les sessions.

## 2. Les preuves se font sur les images livrées, jamais sur des conteneurs locaux (21/11/2026)

Séquence obligatoire pour prouver un ticket :

1. vérifications locales du lot (compilation, tests ciblés) ;
2. commit puis push sur `main` (un lot = un commit, voir `conventions/ci-cd.md`) ;
3. attendre que la CI soit verte et que les nouvelles images Docker soient publiées ;
4. récupérer ces images (`docker compose pull`), démarrer la stack avec elles ;
5. tester les changements sur cette stack (base, écrans, tâches de nuit) et collecter les preuves, puis les poster dans Jira.

On ne prouve donc rien avec une image ou un conteneur construit localement : seule l'image que la CI a produite est celle
qui sera livrée.

*Pourquoi :* ce qui est testé doit être exactement ce qui est livré ; on avance sûrement et on évite les erreurs.

## 3. Ne jamais annoncer « vert » sans preuve complète (21/11/2026)

Un code de sortie filtré par un `grep` ou un `tail` n'est pas une preuve : une suite complète n'est dite verte que sur le
résultat réel de la commande ou sur la CI. Ce qui n'est pas prouvé est dit comme tel.

*Pourquoi :* une suite backend a été annoncée verte à tort à partir d'une sortie filtrée.

## 4. Pas de décision métier ou d'architecture seul

Une règle métier, une valeur ou un choix d'architecture manquant se demandent (voir `CLAUDE.md`, « En cas de doute ») ;
on propose l'option qui respecte le mieux les conventions et on attend la validation.
