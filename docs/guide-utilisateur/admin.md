# Guide utilisateur — Administrateur système

> Ce guide couvre les fonctionnalités accessibles au profil **Administrateur système** (`SYSTEM_ADMIN`).
> Un administrateur système a accès à l'intégralité de G-Banque, mais son rôle principal est la gestion des accès.

---

## Se connecter

1. Ouvrir G-Banque dans le navigateur.
2. Saisir votre **identifiant** et votre **mot de passe**.
3. Cliquer sur **Se connecter**.

Après connexion, vous êtes redirigé vers le tableau de bord Finance (en tant qu'administrateur, vous avez accès à tous les modules).

> **Compte verrouillé ?** Après 5 tentatives échouées consécutives, l'accès est bloqué 15 minutes. Aucune action n'est nécessaire — le décompte est automatique.

> **Durée de la session.** Une fois connecté, vous restez connecté jusqu'à **8 heures** (une journée de travail), même si vous rechargez la page ou ouvrez G-Banque dans un autre onglet. Au-delà, le message **« Session expirée — Votre session a expiré, veuillez vous reconnecter. »** s'affiche et vous êtes renvoyé vers la page de connexion : reconnectez-vous pour continuer. Le même message apparaît si votre compte a été désactivé entre-temps.

---

## Consulter mes notifications

*Accès : icône cloche dans la barre de navigation, en haut de l'écran — disponible pour tout utilisateur connecté*

Une pastille rouge sur la cloche indique le nombre de notifications non lues. Cliquer sur la cloche
ouvre la liste de vos notifications (échéances à venir sur les lignes fonctionnelles, contrats de
leasing ou crédits moyen terme, et autres informations diffusées par G-Banque).

### Marquer une notification comme lue

Cliquer sur une notification dans la liste, puis confirmer. Le compteur de notifications non lues se
met à jour.

### Déclencher une notification publique (réservé administrateur système)

Fonctionnalité exposée uniquement via l'API (aucun écran dédié à ce jour) : permet de diffuser une
notification à tous les utilisateurs, en dehors des déclenchements automatiques (échéances).

---

## Gérer les départements

*Accès : sidebar → Administration → Départements*

### Créer un département

1. Cliquer sur **Nouveau**.
2. Saisir le **nom** du département (convention : majuscules sans espace, ex. `FINANCE`, `TRESORERIE`).
3. Saisir une **description** (optionnelle).
4. Valider.

> **Important** : le nom du département pilote les droits d'accès dans toute l'application. Une fois créé et utilisé, renommer un département sans mettre à jour les appartenances peut bloquer des collaborateurs.
>
> Deux noms sont attendus tels quels par l'application : **`Finance`** et **`MARCHES`** (en majuscules, sans accent). Un département nommé autrement, par exemple « Marchés », ne donne aucun accès au module Cautions à ses membres. Ne les renommez pas.

### Modifier un département

1. Cliquer sur l'icône **Modifier** sur la ligne du département.
2. Changer le nom ou la description.
3. Valider.

### Supprimer un département

1. Cliquer sur l'icône **Supprimer**.
2. Confirmer la suppression.

> **Suppression impossible** si des collaborateurs appartiennent encore à ce département. Retirez d'abord leurs appartenances depuis la gestion des utilisateurs.

### Rechercher un département

Utiliser le champ de recherche en haut de la liste — filtre instantané sur le nom et la description.

---

## Gérer les utilisateurs

*Accès : sidebar → Administration → Utilisateurs*

### Créer un compte collaborateur

1. Cliquer sur **Nouveau**.
2. Saisir l'**identifiant** (unique) et le **mot de passe** (minimum 8 caractères).
3. Valider — le compte est créé actif, sans droits de département par défaut.
4. Aller sur la fiche du collaborateur pour lui attribuer ses droits.

### Attribuer des droits à un collaborateur

1. Cliquer sur **Gérer** sur la ligne du collaborateur (ou naviguer vers sa fiche).
2. Dans la section **Appartenance aux départements**, sélectionner un département et un rôle (`MEMBRE` ou `DIRECTEUR`).
3. Cliquer sur **Assigner**.

> Un collaborateur peut appartenir à plusieurs départements avec des rôles différents. Répéter l'opération autant de fois que nécessaire.

Pour ouvrir le module **Cautions** (demandes de caution, liste des cautions, modèles standards) à l'équipe Marchés, vérifiez que le département `MARCHES` existe, puis attribuez le rôle **MEMBER** ou **DIRECTOR** aux collaborateurs concernés : les deux rôles donnent le même accès. Les commissions et la TVA sur cautions restent réservées à Finance. L'administrateur système conserve son accès transversal et est le seul à pouvoir supprimer définitivement une demande, un modèle standard ou une caution (bouton **Supprimer** dans chaque liste, avec confirmation).

### Modifier le rôle d'un collaborateur dans un département

Réassigner le collaborateur au même département avec le nouveau rôle — l'ancien rôle est automatiquement remplacé (pas de doublon).

### Retirer un collaborateur d'un département

Sur la fiche du collaborateur, dans le tableau des appartenances, cliquer sur **Supprimer** sur la ligne du département concerné.

### Activer / désactiver un compte

Sur la liste des utilisateurs, utiliser le **toggle actif/inactif** directement sur la ligne. Effet immédiat : un compte désactivé ne peut plus se connecter.

### Accorder / retirer le statut Administrateur système

Sur la liste des utilisateurs, utiliser le **toggle Admin système** directement sur la ligne.

> Un administrateur système (`SYSTEM_ADMIN`) accède à tous les modules sans appartenir à aucun département.

### Changer le mot de passe d'un collaborateur

1. Ouvrir la fiche du collaborateur (bouton **Gérer**).
2. Dans la section **Changer le mot de passe**, saisir le nouveau mot de passe (minimum 8 caractères).
3. Valider.

### Supprimer un compte

Sur la liste, utiliser le bouton de suppression. Toutes les appartenances aux départements sont supprimées automatiquement.

> Préférer la **désactivation** à la suppression pour conserver l'historique d'audit du collaborateur.

### Rechercher un utilisateur

Utiliser le champ de recherche par **identifiant** (debounce 300 ms — la liste se met à jour automatiquement pendant la saisie).

---


### Comptes du circuit des demandes de caution

Trois comptes sont créés automatiquement à la mise en service du circuit sans papier des demandes de
caution (décembre 2026) : **agent.marches** (membre du département Marchés), **dt.marches** (directeur du
département Marchés : il valide ou refuse les demandes pour la **Direction technique**) et
**daf.finance** (directeur du département Finance : il choisit les banques et valide ou refuse pour la
**Direction financière**). Leurs mots de passe vous sont remis hors de l'application : communiquez
chacun à son seul titulaire, puis changez-le si besoin (voir « Changer le mot de passe d'un
collaborateur »). Si un compte du même identifiant existait déjà, il n'a pas été modifié. Tout autre
directeur Marchés ou Finance a les mêmes droits de validation ; l'administrateur système aussi.
## Gérer les règles de commission

*Accès : sidebar → Administration → Règles de commission*

Cette page permet de configurer les montants de commission appliqués automatiquement lors de la génération des opérations bancaires (leasing, virements, etc.). Les règles sont stockées en base de données et s'appliquent sans redémarrage de l'application.

### Comprendre les conditions

Chaque règle est caractérisée par une **condition** qui détermine quand elle s'applique :

| Condition | Libellé | Comportement |
|---|---|---|
| `DEFAULT` | Par défaut | S'applique si aucune règle `SI_MATCH` ou `SI_NON_MATCH` n'existe pour cette banque |
| `SI_MATCH` | Si organisme correspond | S'applique quand l'organisme de l'opération correspond exactement au champ **Organisme** de la règle |
| `SI_NON_MATCH` | Si organisme ne correspond pas | S'applique quand la banque a une règle `SI_MATCH` mais que l'organisme de l'opération ne correspond à aucune |

**Algorithme de résolution (par ordre de priorité) :**
1. Chercher une règle `SI_MATCH` pour la banque et l'organisme exact → montant si trouvé.
2. Si une règle `SI_MATCH` existe pour la banque mais l'organisme ne correspond pas → appliquer `SI_NON_MATCH`.
3. Sinon → appliquer `DEFAULT`.
4. Si aucune règle n'existe pour la banque → aucune commission générée.

### Créer une règle

1. Cliquer sur **Nouvelle règle**.
2. Renseigner les champs :
   - **Banque** : nom exact de la banque (ex. `CIH`, `BMCI`, `SAHAM BANK`). La comparaison est insensible à la casse.
   - **Organisme** : à renseigner uniquement pour les conditions `SI_MATCH` / `SI_NON_MATCH`. Laisser vide pour `DEFAULT`.
   - **Type de transaction** : sélectionner dans la liste (`LEASING`, `Virement`, etc.).
   - **Condition** : `Par défaut`, `Si organisme correspond` ou `Si organisme ne correspond pas`.
   - **Montant (MAD)** : montant fixe en dirhams, jusqu'à 4 décimales.
3. Cliquer sur **Créer**.

### Modifier une règle

Cliquer sur l'icône **crayon** sur la ligne concernée, modifier les valeurs, puis **Enregistrer**.

### Appliquer les règles aux échéances leasing existantes

Une règle créée ou modifiée ne s'applique d'elle-même qu'aux contrats de leasing saisis ensuite. Pour que les échéances **déjà prévues** reçoivent aussi leur commission :

1. Cliquer sur **Appliquer aux échéances leasing existantes** (en haut de la page).
2. Confirmer. Un message indique le nombre de commissions créées, le nombre d'échéances qui avaient déjà leur commission et le nombre de contrats sans règle applicable.

Les échéances **payées** ne sont jamais modifiées, l'avance d'un contrat est exclue, et l'action peut être relancée à volonté : une échéance qui a déjà sa commission n'en reçoit pas une seconde. Les banques sans règle leasing ne reçoivent aucune commission.

### Supprimer une règle

Cliquer sur l'icône **corbeille** et confirmer. La suppression est immédiate et irréversible — si une commission est en cours de génération, la règle supprimée ne s'applique plus aux nouvelles opérations.

### Filtrer, trier et parcourir la liste

- **Recherche libre** : filtre sur la banque ou l'organisme (recherche instantanée pendant la saisie).
- **Filtres** : banque, type de transaction, condition — combinables entre eux et avec la recherche libre. Le bouton **Réinitialiser** (icône croix) efface tous les filtres.
- **Tri** : cliquer sur l'en-tête d'une colonne triable (Banque, Référence, Type transaction, Condition, Montant) pour trier par cette colonne ; recliquer pour inverser l'ordre.
- **Pagination** : 15 lignes par page par défaut, réglable à 25 ou 50 via le sélecteur en bas de la liste. Le nombre total de règles correspondant aux filtres appliqués est affiché en bas de la liste.

### Règles configurées (état au 14/07/2026)

| Banque | Organisme | Type | Condition | Montant |
|---|---|---|---|---|
| CIH | — | Leasing | Par défaut | 11,00 MAD |
| SAHAM BANK | — | Leasing | Par défaut | 11,00 MAD |
| BMCI | BMCI LEASING | Leasing | Si organisme correspond | 16,50 MAD |
| BMCI | — | Leasing | Si organisme ne correspond pas | 55,00 MAD |
| BMCI | BMCI | Virement | Si organisme correspond | 27,50 MAD |
| BMCI | — | Virement | Si organisme ne correspond pas | 33,00 MAD |
| CDM | — | Virement | Par défaut | 22,00 MAD |
| BP | — | LCN de décaissement | Par défaut | 11,00 MAD |
| BMCI | — | Mise à disposition | Par défaut | 33,00 MAD |

> Ces valeurs peuvent être modifiées à tout moment par l'administrateur sans redémarrer l'application — consulter `docs/modules/README.md#chap24` (Module Commission) pour la version la plus à jour.

---

## Rouvrir une caution clôturée par erreur

*Accès : Cautions → liste des cautions (réservé à l'administrateur système)*

1. Repérer la caution **inactive** et cliquer sur l'icône **Rouvrir (annuler la main levée)**.
2. Indiquer le **motif** de la réouverture (obligatoire, 500 caractères au plus).
3. Cliquer sur **Confirmer la réouverture**.

La caution redevient active et sa date de main levée est effacée. La commission de clôture est supprimée si elle n'est pas encore réglée. Si elle est **déjà payée**, elle est conservée et un message d'avertissement l'indique : la régularisation est à traiter avec Finance. Si la caution a été prise et clôturée le même mois, le prorata d'entrée supprimé lors de la clôture n'est pas recréé.

---

## Paramètres des cautions

*Accès : sidebar → Les Cautions → Paramètres*

Cette page réunit les réglages du domaine Caution en **quatre onglets** : **Délai et jours fériés**, **Commissions**, **Courrier aux banques** et **Modèles standards**. Le premier s'ouvre par défaut ; cliquer sur un onglet (ou utiliser les flèches gauche et droite du clavier quand un onglet est sélectionné) pour en changer. L'onglet choisi reste dans l'adresse de la page, qui peut être enregistrée en favori.

Les équipes Finance et Marchés voient la page ; les valeurs qu'elles ne peuvent pas modifier s'affichent en lecture seule avec la mention « Lecture seule : modifiable par l'administrateur système ». Chaque modification est tracée.

Anciennes entrées : « Administration → Commissions cautions » et « Les Cautions → Modèles standards » n'existent plus dans le menu ; leurs anciennes adresses ouvrent directement l'onglet **Commissions** ou **Modèles standards**. Les adresses e-mail d'une banque ne se saisissent plus dans la fiche de la banque (Comptes bancaires) mais dans l'onglet **Courrier aux banques**.

Pendant le chargement, chaque section affiche une zone grisée ; si une section ne peut pas être chargée, un message l'indique avec un bouton **Réessayer**.

### Onglet « Délai et jours fériés »

#### Délai avant l'ouverture

Ce délai fixe la **date souhaitée proposée** pour chaque nouvelle demande de caution provisoire : date d'ouverture de l'appel d'offres moins ce nombre de **jours ouvrés** (samedis, dimanches et jours fériés exclus). Il vaut 3 au départ.

1. Saisir le nombre dans **Nombre de jours ouvrés** (nombre entier de 1 à 30).
2. Cliquer sur **Enregistrer**. Le message « Délai enregistré : N jours ouvrés. » confirme l'enregistrement. Une valeur hors de 1 à 30 affiche « Saisissez un nombre entier de 1 à 30. » et rien n'est enregistré.

Le nouveau délai vaut pour les dates proposées ensuite (formulaire, import Excel, exemple du fichier modèle) ; les dates souhaitées déjà enregistrées ne changent pas. Si le délai ne peut plus être tenu pour une demande, l'application propose le prochain jour ouvré et la signale comme urgente.

#### Jours non ouvrés

Les samedis, dimanches et jours fériés ne comptent pas comme jours ouvrés : ils sont sautés pour la date souhaitée proposée, le compte à rebours et l'urgence.

**Enregistrement automatique chaque année.** Les jours non ouvrés de l'année en cours et de l'année suivante sont enregistrés automatiquement **chaque 1er janvier** ; vous n'avez rien à faire. Si l'application était arrêtée ce jour-là, l'enregistrement se fait à son redémarrage.

En haut de la section, les boutons **année en cours** et **année suivante** choisissent l'année affichée. Sous la description, une ligne indique quand l'année a été enregistrée et ce qu'elle compte, par exemple « 2026 enregistrée le 01/01/2026 à 00:05 : 104 samedis et dimanches, 18 jours fériés. » (ou « … n'est pas encore enregistrée : jours fériés calculés, enregistrés le 1er janvier. »). Une étiquette orange rappelle le nombre de dates de fêtes religieuses encore estimées (par exemple « 7 dates à confirmer »).

Le tableau liste les jours fériés de l'année : date, fête, type (Civile, Religieuse ou Ajouté) et statut :
- **Automatique** : fête civile à date fixe, connue d'office ;
- **Estimée** : fête religieuse dont la date est calculée d'après le calendrier hégirien ;
- **Confirmée** : fête religieuse dont vous avez confirmé ou corrigé la date ;
- **Ajouté** : jour que vous avez ajouté.

Un jour férié qui tombe un samedi ou un dimanche a sa date grisée avec une icône **i** : au survol, « Samedi ou dimanche : déjà non ouvré, le jour férié n'est pas reporté. » Un jour où tombent deux fêtes (par exemple le 14 août 2027) n'occupe qu'une ligne. Si l'année n'a aucun jour férié, le tableau affiche « Aucun jour férié en … » ; s'il ne peut pas être chargé, « Les jours fériés n'ont pas pu être chargés. » avec **Réessayer**.

**Confirmer ou corriger une fête religieuse**
1. Sur la ligne d'une fête **Estimée** ou **Confirmée**, cliquer sur l'icône **crayon** (« Confirmer ou corriger »). La fenêtre rappelle la date estimée.
2. Choisir le **Premier jour annoncé** par le ministère des Habous (icône calendrier, ou saisie au format jj/mm/aa). Pour une fête de plusieurs jours, le dernier jour s'affiche sous le champ.
3. Cliquer sur **Enregistrer**. La ligne porte alors le statut **Confirmée** ; une date confirmée reste modifiable de la même façon.

**Ajouter un jour férié** (pont, jour décrété)
1. Cliquer sur **Ajouter un jour férié**.
2. Choisir la **Date** (sinon « Choisissez la date dans le calendrier. ») et saisir le **Libellé** (obligatoire, 120 caractères au plus ; sinon « Saisissez un libellé (120 caractères au plus). »).
3. Cliquer sur **Enregistrer**. Une date déjà ajoutée est refusée.

**Retirer un jour ajouté** : cliquer sur l'icône **corbeille** de sa ligne. La fenêtre rappelle le jour et son effet : il « redeviendra un jour ouvré », ou, s'il tombe un samedi ou un dimanche, il « ne sera plus férié ; il reste non ouvré ». Cliquer sur **Retirer**. Seuls les jours ajoutés se retirent ; une fête se désactive dans « Fêtes de chaque année ».

#### Fêtes de chaque année

Liste des 15 fêtes : nom, type, date de repère (« 30 juillet », « 1er Chawwal »), nombre de **Jours** et **Appliquée** (Oui ou Non).
1. Cliquer sur l'icône **crayon** de la fête.
2. Cocher ou décocher **Appliquer cette fête chaque année** et, pour une fête religieuse, régler le **Nombre de jours** (de 1 à 5 ; une fête civile dure toujours un jour).
3. Cliquer sur **Enregistrer** (le bouton reste grisé tant que rien n'a changé ou si le nombre de jours sort de 1 à 5). Le réglage vaut immédiatement, pour toutes les années.

#### Recalcul automatique des demandes « À valider DT »

Toute modification des jours fériés (confirmation, ajout, retrait, réglage d'une fête) est **enregistrée aussitôt et recalcule automatiquement** la date souhaitée de **toutes les demandes « À valider DT » dont l'ouverture est après aujourd'hui**, y compris les dates saisies à la main ; le compte à rebours et l'urgence suivent. Il n'y a pas d'aperçu à valider.

Après l'enregistrement :
- si des dates changent, la fenêtre **Dates souhaitées recalculées** liste les demandes concernées (demande, ouverture, ancienne et nouvelle date souhaitée) ; cliquer sur **Fermer** ;
- sinon, le message « Jours non ouvrés enregistrés : aucune date souhaitée ne change. » s'affiche.

Les demandes déjà validées ou refusées par la DT (« À valider DAF » et les états suivants) ne sont pas recalculées : elles gardent la date avec laquelle la DT les a validées.

### Onglet « Commissions »

#### Taux de TVA des commissions

Taux appliqué à la TVA de chaque commission sur caution (banques qui facturent une TVA). Il vaut 10 % au départ.
1. Saisir le **Taux** (de 0 à 100 %, deux décimales au plus ; sinon « Saisissez un taux de 0 à 100 %, deux décimales au plus. »).
2. Cliquer sur **Enregistrer**. Un message « Taux de TVA enregistré : … % » confirme l'enregistrement.

Le taux vaut pour les commissions calculées ensuite ; les commissions et TVA déjà calculées gardent leur taux.

#### Règles par banque

Pour chaque banque, les deux valeurs du calcul des commissions sur cautions (voir `docs/modules/README.md`, chapitre Module Caution) :
- **Montant minimum (MAD)** : si le calcul au prorata des jours donne moins, c'est ce montant qui est facturé ;
- **Diviseur du prorata** : base du calcul au prorata des jours (valeur bancaire habituelle : 36 000).

> **Une banque dont les commissions sont calculées doit avoir sa règle** : sans elle, le calcul de
> ses commissions s'arrête avec un message explicite.

- **Ajouter une règle** : cliquer sur **Ajouter une règle**, choisir la **Banque** (seules les banques sans règle sont proposées ; le bouton n'apparaît plus quand toutes en ont une), saisir le **Montant minimum (MAD)** et le **Diviseur du prorata journalier**, puis **Enregistrer**. Le message « Règle de commission enregistrée. » confirme.
- **Modifier** : icône **crayon** de la ligne, modifier les valeurs, puis **Enregistrer**.
- **Supprimer** : icône **corbeille** de la ligne, puis confirmer **Supprimer la règle**. Le message rappelle que, tant qu'une nouvelle règle n'est pas ajoutée, le calcul des commissions de cette banque s'arrêtera avec un message explicite.

Quand aucune règle n'existe, le tableau affiche « Ajoutez une règle par banque pour générer les commissions sur cautions. »

### Onglet « Courrier aux banques »

#### Adresses en copie

Les **adresses mises en copie de chaque courrier** envoyé à une banque pour une demande de caution (secrétariat, agent Finance, agent Marchés).
1. Saisir les adresses dans **Adresses mises en copie**, séparées par une virgule ou un point-virgule. Le champ peut rester vide (aucune copie systématique).
2. Cliquer sur **Enregistrer**. Le message « Adresses en copie enregistrées. » confirme ; une adresse mal écrite affiche « Adresses invalides : séparez-les par une virgule ou un point-virgule. »

#### Adresses des banques

Le tableau liste chaque banque avec ses **Adresses e-mail** (« — » si aucune) : ce sont les destinataires proposés lors de l'envoi du courrier d'une demande de caution.
1. Cliquer sur l'icône **crayon** (« Modifier les adresses ») de la banque.
2. Saisir les adresses, séparées par une virgule ou un point-virgule (500 caractères au plus) ; laisser vide pour n'en garder aucune.
3. Cliquer sur **Enregistrer**. Le message « Adresses de … enregistrées. » confirme ; une adresse mal écrite affiche « Adresses invalides : séparez-les par une virgule ou un point-virgule (500 caractères au plus). »

Ces adresses (copies et destinataires) préremplissent la fenêtre d'envoi du courrier et restent modifiables à chaque envoi.

#### Demande remplie à la main

La colonne **Demande remplie à la main** indique les banques qui refusent les demandes préremplies (activé pour CIH). Seul l'administrateur système la modifie, avec l'interrupteur de la ligne : le message « … : demande remplie à la main exigée. » (ou « non exigée ») confirme. Pour ces banques, les demandes au modèle standard sont à imprimer vierges, remplir à la main et joindre en scan avant l'envoi du courrier ; pensez à enregistrer le formulaire vierge de la banque dans **Modèles standards**.

### Onglet « Modèles standards »

Le référentiel des modèles de caution fournis par les banques (un modèle par banque) : banque, fichier et date d'enregistrement. Il se gère comme décrit pour Finance (voir `finance.md`, « Modèles standards ») ; l'administrateur système est le seul à pouvoir **supprimer** un modèle (icône **corbeille**, après confirmation, définitif). Quand aucun modèle n'existe, le tableau affiche « Aucun modèle standard enregistré ».

---

## Configuration leasing

*Accès : sidebar → Administration → Configuration leasing*

Cette page permet de modifier les paramètres du module Leasing :

- **Valeur résiduelle (%)** : taux appliqué au montant d'achat TTC pour calculer la valeur résiduelle d'un contrat de leasing (valeur initiale : 1%). S'applique à tous les nouveaux contrats et à toute régénération d'échéances.
- **Taux de TVA (%)** : taux utilisé pour ventiler chaque échéance entre montant HT et TVA (valeur initiale : 20%). S'applique à tous les nouveaux contrats et à toute régénération d'échéances.
- **Seuil d'alerte court terme (jours)** : fenêtre utilisée pour la métrique de suivi "échéances leasing à venir à court terme" (valeur initiale : 7 jours).
- **Seuil d'alerte long terme (jours)** : fenêtre utilisée pour la métrique de suivi "échéances leasing à venir à long terme" (valeur initiale : 30 jours).

### Modifier la configuration

1. Saisir les nouvelles valeurs (pourcentage pour la valeur résiduelle et le taux de TVA, nombre de jours pour les seuils d'alerte).
2. Cliquer sur **Enregistrer**.

La date de dernière modification est affichée en bas du formulaire. Le changement de valeur résiduelle et de taux de TVA s'applique immédiatement aux contrats créés ou modifiés après l'enregistrement — les contrats déjà signés ne sont pas recalculés. Le changement des seuils d'alerte s'applique immédiatement aux métriques de suivi.

---

## Configuration CMT

*Accès : sidebar → Administration → Configuration CMT*

Cette page permet de modifier les seuils utilisés par les métriques de suivi des crédits à moyen terme :

- **Seuil d'alerte court terme (jours)** : fenêtre utilisée pour la métrique de suivi "échéances CMT à venir à court terme" (valeur initiale : 7 jours).
- **Seuil d'alerte long terme (jours)** : fenêtre utilisée pour la métrique de suivi "échéances CMT à venir à long terme" (valeur initiale : 30 jours).

### Modifier la configuration

1. Saisir les nouvelles valeurs en nombre de jours.
2. Cliquer sur **Enregistrer**.

La date de dernière modification est affichée en bas du formulaire. Le changement s'applique immédiatement aux métriques de suivi.

---

## Configuration Lignes Fonctionnelles

*Accès : sidebar → Administration → Configuration Lignes Fonctionnelles*

Cette page permet de modifier les seuils utilisés par le batch hebdomadaire de suivi des expirations
de lignes fonctionnelles (générales et spécifiques) :

- **Seuil d'alerte (mois)** : nombre de mois restants avant expiration en-deçà duquel une notification
  d'ALERTE (action immédiate requise) est générée (valeur initiale : 1 mois).
- **Seuil d'avertissement (mois)** : nombre de mois restants avant expiration en-deçà duquel une
  notification d'AVERTISSEMENT (planifier le renouvellement) est générée (valeur initiale : 3 mois).

### Modifier la configuration

1. Saisir les nouvelles valeurs en nombre de mois.
2. Cliquer sur **Enregistrer**.

La date de dernière modification est affichée en bas du formulaire. Le changement s'applique
immédiatement à la prochaine exécution du batch (chaque dimanche à 12h).

---

## Configuration des frais d'arrêté de compte

*Accès : sidebar → Administration → Frais d'arrêté de compte*

À chaque fin de trimestre (dernier jour, 20h00), G-Banque crée un frais bancaire pour chaque type d'agios trimestriel existant d'une banque (facilité de caisse, droit constaté, préfinancement). Cette page fixe le **montant de ce frais pour chaque banque**. Une seule configuration est possible par banque ; AWB est configurée à 110,00 DH.

- **Nouvelle configuration** : bouton en haut à droite ; choisissez une banque (seules les banques sans configuration sont proposées) et saisissez le montant (supérieur à 0). Cliquez sur « Créer ».
- **Modifier** : icône crayon ; seul le montant se change (la banque est figée). Le nouveau montant s'applique aux générations suivantes, pas aux frais déjà créés.
- **Supprimer** : icône corbeille, avec confirmation ; plus aucun frais d'arrêté de compte n'est alors généré pour cette banque.

**Rattrapage** : si la génération automatique n'a pas pu s'exécuter (application arrêtée le dernier jour du trimestre), choisissez le trimestre dans la zone « Rattrapage » (seuls les trimestres terminés sont proposés) et cliquez sur « Générer les frais du trimestre », puis confirmez. Un message indique le nombre de frais créés et déjà présents ; relancer ne crée jamais de doublon. Si des frais d'arrêté de compte ont déjà été saisis à la main pour la banque et ce trimestre (anciens trimestres), rien n'est généré pour cette banque.

Un seul frais par type d'agios, même quand la banque a plusieurs agios de ce type (un par marché, ou une fusion). Un type sans agios sur le trimestre, ou dont l'agios est à zéro, ne produit pas de frais ; le factoring et l'escompte LCN ne sont jamais concernés. Les frais créés apparaissent dans la liste des frais bancaires (« Frais arrêté de compte AWB – Facilité de caisse – T4 2026 », À payer) et se gèrent comme n'importe quel frais bancaire.

---

## Configuration Charges fixes bancaires

*Accès : sidebar → Administration → Charges fixes bancaires*

Cette page permet de gérer la liste des charges fixes bancaires récurrentes — frais bancaires,
impôts/taxes et prélèvements connus à l'avance — générées automatiquement chaque mois pour
chaque banque (voir `docs/modules/README.md#chap21`, Module Frais bancaires, section "Génération
automatique mensuelle").
La banque de chaque charge est affichée dans une colonne triable, au même titre que les autres
colonnes de la liste.

À la première mise en service de cette page (16/07/2026), la table a été pré-remplie avec les
charges historiques auparavant codées en dur dans l'application — aucune saisie initiale n'est
nécessaire, seules les évolutions futures (nouveau frais, changement de montant, etc.) doivent être
saisies ici.

Pour chaque charge, les informations suivantes sont modifiables :

- **Banque** : banque à laquelle la charge est rattachée.
- **Libellé** : nom de la charge tel qu'il apparaîtra (avant ajout éventuel de la période).
- **Type** : Frais bancaire, Impôt / Taxe ou Prélèvement — détermine dans quel module la
  charge sera créée chaque mois.
- **Motif** : uniquement pour le type Impôt / Taxe (ex. TVA, IR) — obligatoire dans ce cas.
- **Montant**.
- **Émission** : jour fixe du mois, dernier jour du mois, ou dernier jour du trimestre.
- **Ajouter automatiquement la période au libellé généré** : si coché, la période (mois ou
  trimestre) est ajoutée automatiquement au libellé au moment de la génération (ex. « IAM 06/2026 »).
- **Afficher le mois précédent** : uniquement si la période est ajoutée au libellé — utilisé pour les
  charges "M-1" (ex. TVA, IR déclarés le mois suivant).

### Créer une charge fixe

1. Cliquer sur **Nouvelle charge fixe**.
2. Renseigner la banque, le libellé, le type, le montant et le mode d'émission.
3. Cliquer sur **Créer**.

### Modifier une charge fixe

1. Cliquer sur l'icône crayon de la ligne concernée.
2. Modifier les champs souhaités.
3. Cliquer sur **Enregistrer**.

### Supprimer une charge fixe

1. Cliquer sur l'icône corbeille de la ligne concernée.
2. Confirmer la suppression.

La suppression n'arrête que la génération automatique future de cette charge — elle n'affecte aucun
frais bancaire, impôt/taxe ou prélèvement déjà généré les mois précédents.

Le changement (création, modification, suppression) s'applique à la prochaine génération automatique
mensuelle (dernier jour du mois, à 07h00) — il n'affecte pas le mois en cours si la génération a déjà
eu lieu.

### Filtrer, trier et parcourir la liste

- **Recherche libre** : filtre sur le libellé ou la banque.
- **Filtres** : banque, type de charge — combinables entre eux et avec la recherche libre. Le bouton
  **Réinitialiser** (icône croix) efface tous les filtres.
- **Tri** : cliquer sur l'en-tête d'une colonne triable (Banque, Libellé, Type, Émission, Montant)
  pour trier par cette colonne ; recliquer pour inverser l'ordre.
- **Pagination** : 15 lignes par page par défaut, réglable à 25 ou 50 via le sélecteur en bas de la
  liste. Le nombre total de charges correspondant aux filtres appliqués est affiché en bas de la
  liste.

### Rattraper une génération mensuelle manquante

*Accès : bouton **Rattraper un mois manquant** sur cette page — administrateur système uniquement.*

1. Choisir l'année et le mois du cycle d'émission manquant. Le système affiche la date prévue et
   les périodes/libellés calculés à partir de la configuration actuelle.
2. Examiner l'aperçu : les écritures déjà présentes ne sont pas sélectionnables; les collisions entre
   configurations sont signalées et bloquées. Les charges trimestrielles ne figurent pas dans ce
   rattrapage.
3. Sélectionner les lignes manquantes puis cliquer sur **Générer la sélection**.
4. Le résultat distingue les lignes créées des lignes déjà présentes. Si une configuration a changé
   depuis l'aperçu, recharger celui-ci avant de relancer.

Pour un mois historique, les montants et règles de période proviennent de la configuration actuelle;
les anciennes versions ne sont pas reconstituées. L'exécution est désactivée tant que l'échéance
automatique du cycle sélectionné n'est pas passée.

---

## Modifier une échéance de leasing ou de CMT

*Accès : tableau d'amortissement d'un contrat de leasing ou d'un crédit CMT, ou États des encours →
Récapitulatifs — réservé à l'administrateur système*

Une échéance encore au statut **Prévu** peut être corrigée à la main (date d'échéance, montant, dates
d'opération et de valeur, observation, libellé). Une échéance déjà **Payée** ne peut plus être modifiée.

1. Ouvrir l'échéance à modifier de l'une des deux façons suivantes :
   - **depuis le tableau d'amortissement** du contrat ou du crédit : cliquer sur le bouton crayon de la
     colonne Actions de la ligne (le bouton n'est proposé que pour une échéance au statut Prévu) ;
   - **depuis États des encours → Récapitulatifs** : ouvrir la carte **Leasing** ou **Crédit Moyen
     Terme**, puis cliquer sur le bouton bleu **Éditer** de la ligne.
2. Une page dédiée s'ouvre (et non plus une fenêtre posée sur le tableau) avec les champs de
   l'échéance, pré-remplis. Si l'échéance n'est plus au statut Prévu, la page l'indique et ne propose
   pas de formulaire.
3. Modifier les champs voulus, puis cliquer sur **Enregistrer**, ou sur **Annuler** pour abandonner.
4. Dans les deux cas, vous revenez automatiquement à l'écran d'où vous veniez (tableau d'amortissement
   ou récapitulatif — ce dernier dans le même état : même type ouvert, mêmes filtres, même page).

> Les autres profils (membre ou directeur Finance) ne voient pas cette action : pour eux, le bouton
> **Éditer** des échéances de leasing et de CMT est grisé dans le récapitulatif.

---

## Consulter le journal d'audit

La reprise historique des agios T4 2025 conserve l'historique du journal sans y ajouter de nouvelles entrées. Les ventilations et les reprises des agios BMCE et BMCI sont consultables avec les droits habituels dans les écrans concernés ; les transactions et clôtures sont conservées. L'absence d'une nouvelle entrée du journal ne signifie pas que la reprise n'a pas eu lieu. Les détails de consultation figurent dans le guide Finance.

Les agios d'escompte sont créés et recalculés à partir des LCN rapprochées. Leurs modifications suivent les règles décrites dans le guide Finance ; les annulations restent interdites dans un rapprochement définitivement clôturé.

*Accès : sidebar → Paramètres → Les Journaux du portail — réservé à l'administrateur système*

### Consulter les entrées du journal

La liste affiche chaque opération sensible (création, modification, suppression) réalisée sur les
données de G-Banque : date et heure, utilisateur, type d'opération, notion métier concernée. Elle est
filtrable par utilisateur, type d'opération, notion métier et période.

### Consulter le détail d'une entrée

Cliquez sur la ligne de l'entrée dans la liste : une fenêtre s'ouvre et affiche, champ par champ, la
valeur avant et la valeur après pour l'opération sélectionnée.

Le détail n'est pas chargé avec la liste, il est calculé au moment où vous ouvrez la fenêtre : un
court temps de chargement est donc normal.

Ce que vous y verrez :

- **uniquement les champs qui ont changé** — un champ resté identique n'apparaît pas ;
- pour une **création**, la colonne « Ancienne Valeur » est vide (tiret) sur tous les champs ;
- pour une **suppression**, c'est la colonne « Nouvelle Valeur » qui est vide ;
- lorsque le champ modifié renvoie à une autre notion (banque, marché, caution…), la valeur
  s'affiche sous la forme **« identifiant — libellé »**, par exemple « 7 — BMCE ». L'identifiant
  est toujours présent : il reste exact même si la notion a été renommée ou supprimée depuis.
  Certaines notions n'ont pas de libellé (le rapprochement, par exemple) et n'affichent que leur
  identifiant ;
- les valeurs longues sont tronquées à l'écran : survolez la valeur pour l'afficher en entier.

Si la fenêtre indique « Aucun détail de log trouvé », c'est que l'opération n'a modifié aucun champ
suivi. Si elle indique « Impossible de charger le détail de ce log », le détail n'a pas pu être
reconstruit — signalez-le à l'équipe technique.

### Supprimer une entrée du journal

Bouton corbeille depuis la liste. Cette suppression n'est, à ce jour, pas elle-même tracée dans le
journal.

---

## Se déconnecter

Cliquez sur l'icône de déconnexion de la barre supérieure puis confirmez **Oui, Déconnexion** : la session est fermée immédiatement (elle ne peut plus être réutilisée, même depuis un autre onglet) et vous revenez à la page de connexion.

Sans déconnexion, la session se ferme d'elle-même au bout de **8 heures**, avec le message « Session expirée ».

> **Effet de vos modifications de droits.** Quand vous modifiez les départements, les rôles ou le statut administrateur d'un collaborateur, ou que vous désactivez son compte, le changement s'applique à sa session en cours **dans les 15 minutes**, sans qu'il ait à se reconnecter.
