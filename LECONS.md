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

## 5. Un écran se prouve dans le navigateur, états vides compris (24/11/2026)

Les tests unitaires et le build ne suffisent pas pour un écran : il se vérifie dans le navigateur, sur de vraies données, dans
tous ses états (chargement, vide, rempli, erreur), en largeur de bureau et étroite, en thème clair et sombre
(`conventions/Frontend.md`, « Vérification visuelle d'un écran »).

*Pourquoi :* la vérification de l'écran Crédit spot a révélé que le message de liste vide ne s'affichait pas : le gabarit
`emptyMessage` (copié de la liste des agios) n'existe pas dans PrimeNG 17, il faut `emptymessage`. Le même défaut était présent
dans 37 écrans du portail. Un motif copié est vérifié avant d'être reproduit, et un défaut trouvé se corrige **partout**, pas
seulement dans la page en cours, puis se consigne ici.

## 6. Ménager la machine pendant les vérifications lourdes (24/11/2026)

Ne pas lancer en même temps la suite backend complète (Testcontainers), les serveurs de développement et un build Angular : la
mémoire et le disque saturent et les serveurs plantent (« out of memory », « disque plein »). Enchaîner : suite backend d'abord,
puis serveurs et vérification visuelle. Avant une longue séquence, vérifier l'espace disque libre ; ne supprimer que ses propres
fichiers temporaires, et prévenir HMAYDA avant de supprimer quoi que ce soit pour faire de la place.

*Pourquoi :* une vérification visuelle a été bloquée par un disque C: à 5 Mo libres et des serveurs tués par manque de mémoire. Le coupable était le cache de compilation `Frontend/.angular` (16 Go, régénérable, jamais versionné) : le surveiller (`du`/taille du dossier) après de nombreux builds, tests et serveurs, et proposer son nettoyage à HMAYDA avant que le disque ne sature.

## 7. Le thème sombre et la largeur étroite se vérifient sur chaque composant flottant (30/11/2026)

La vérification visuelle des exports (panneau « Exporter ») a révélé deux défauts communs à toutes les listes : le panneau
flottant PrimeNG (`p-overlayPanel`) et le sélecteur à boutons (`p-selectButton`) restaient blancs en thème sombre, avec un
texte clair illisible ; l'en-tête des listes (`.portail-section`) ne passait pas à la ligne et poussait les boutons d'action
hors de l'écran en largeur étroite. Les deux sont corrigés une fois dans `styles.scss`, pour tous les écrans. Un composant
PrimeNG absent du bloc `[data-theme="dark"]` de `styles.scss` doit y être ajouté dès sa première utilisation.

*Pourquoi :* les panneaux « Exporter » des cautions et du leasing avaient le même défaut sans que personne ne l'ait vu.

Complément (01/12/2026) : la barre de filtres commune (`.pg-filters`, `flex-shrink: 0`) ne rétrécissait pas quand elle est
posée en ligne à côté du bouton « Réinitialiser » : la carte s'élargissait et la page défilait horizontalement (Décomptes,
Préfinancements, Factoring…). Corrigé une fois dans `styles.scss` (`min-width: 0`, `max-width: 100%`, rétrécissement autorisé
dans un conteneur `md:flex-row`). De même, un bloc `overflow: hidden` dans une page en colonne flexible doit garder
`flex-shrink: 0`, sinon il se rétrécit à la hauteur de l'écran et coupe son contenu (liste des Marchés).

## 8. Un document exporté se juge ouvert, sur de vraies données (02/12/2026)

Les exports avaient passé leurs tests (bonnes lignes, bons totaux) et ont pourtant été jugés « chaotiques » : couleurs
de fond partout, styles différents d'un document à l'autre, « Page 1 sur 3 » sur 2 pages, total seul en haut d'une page,
dossier de 68 pages dont la moitié presque vides. Un test sur le texte ne voit rien de tout cela.

**Règle** : un export (PDF ou Excel) n'est terminé qu'après avoir été **ouvert et regardé**, page par page, sur les
données réelles (rendu en image du PDF ; en-tête figée, filtres, dates et montants réels de l'Excel), y compris une fin
de page. Toute mise en forme passe par la charte commune (`conventions/design-patterns.md`, « Exports PDF et Excel ») :
pas de style propre à un module.

## 9. Un identifiant de test se vérifie libre avant d'être choisi (03/12/2026)

Les tests d'intégration partagent une seule base : deux tests qui insèrent la même banque (même `id`) se cassent
mutuellement, selon l'ordre d'exécution. C'est arrivé trois fois (GBAN-33, GBAN-43, GBAN-92 : `900301` repris par le test
des agios par marché alors qu'il appartenait aux frais d'arrêté de compte).

**Règle** : avant de choisir une plage d'identifiants pour un nouveau test, la chercher dans `Backend/src/test`
(`grep -rn "9741"`) et prendre une plage sans aucune occurrence.

Complément (03/12/2026, GBAN-94) : un test qui insère des lignes en suspendant les clés étrangères
(`session_replication_role = replica`) ne doit laisser **aucune référence pendante** (ex. un `marche_id` vers un marché qui
n'existe pas) : les tests suivants lisent toute la base (exports de toutes les listes) et tombent en erreur 500. Créer les
lignes référencées, et nettoyer en fin de test (`finally`) ce qui a été inséré hors transaction. La CI a révélé le défaut
que la suite locale, exécutée dans un autre ordre, ne montrait pas.

Complément (23/12/2026, GBAN-100) : un test ne suppose jamais la base vide. Il supprime les lignes filles avant leurs
parents (les courriers `envoi_email_banque` avant `demande_caution`) et cherche **son** enregistrement par identifiant,
jamais « le premier » d'une liste. Un échec qui dépend de l'ordre des classes se corrige dès qu'il est vu : une CI verte
par chance ne prouve pas qu'il est sans effet. Contrôle : `mvn test -Dsurefire.runOrder=alphabetical`, puis
`reversealphabetical`.

## 10. Un serveur redémarré se vérifie sur son port, pas sur la commande d'arrêt (03/12/2026)

Arrêter un backend lancé par `mvnw spring-boot:run` (serveur d'aperçu, Ctrl+C) peut laisser le processus `java` en vie
sur son port : le « redémarrage » échoue (port occupé) ou, pire, l'écran continue de parler à l'ancien code. C'est arrivé
pendant GBAN-93 : le filtre marché semblait ignoré par le serveur, qui tournait en fait sur la version d'avant le filtre.

**Règle** : après un arrêt, vérifier que le port est libre (`Get-NetTCPConnection -LocalPort <port> -State Listen`) et
tuer le processus `java` restant s'il est le sien ; après un redémarrage, contrôler qu'une nouveauté du serveur répond
avant de juger l'écran.
