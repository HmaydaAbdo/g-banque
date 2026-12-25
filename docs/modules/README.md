# G-Banque — Spécification fonctionnelle complète

> Ce document est la spécification fonctionnelle complète de G-Banque, le système de gestion et de
> suivi des opérations bancaires internes de Staport (entreprise de bâtiment et travaux publics). Il
> s'adresse à l'équipe Finance, au chef de projet et à tout futur développeur découvrant le
> fonctionnement métier de l'application — aucun profil technique n'est requis pour le lire, et
> aucun détail technique n'y figure.
>
> Il rassemble, dans un même récit organisé en onze parties, les 31 modules fonctionnels de
> G-Banque : chaque partie amène logiquement à la suivante, du socle d'accès jusqu'aux modules
> transverses de traçabilité et de notification.
>
> Pour la note de synthèse destinée à la direction : `docs/direction/README.md`.
> Pour le détail des accès et autorisations par module : `docs/rbac/README.md`.
> Pour le guide d'utilisation pas-à-pas destiné aux utilisateurs finaux : `docs/guide-utilisateur/`.

---

## Sommaire

- **Socle d'accès**
  - [Chapitre 1 — Module Authentification](#chap1)
  - [Chapitre 2 — Module Département](#chap2)
  - [Chapitre 3 — Module Utilisateurs](#chap3)
- **Comptes bancaires**
  - [Chapitre 4 — Module Comptes bancaires](#chap4)
- **Produits financiers rattachés au compte**
  - [Chapitre 5 — Module Crédit Moyen Terme (CMT)](#chap5)
  - [Chapitre 6 — Module Lignes Fonctionnelles](#chap6)
  - [Chapitre 7 — Module Leasing](#chap7)
- **Marchés et satellites**
  - [Chapitre 8 — Module Marchés](#chap8)
  - [Chapitre 9 — Module Caution](#chap9)
  - [Chapitre 10 — Module Décomptes](#chap10)
  - [Chapitre 11 — Module Préfinancements](#chap11)
  - [Chapitre 12 — Module Factoring](#chap12)
  - [Chapitre 13 — Module Droits Constatés](#chap13)
  - [Chapitre 13 bis — Module Crédit spot](#chap13bis)
- **Moyens de paiement**
  - [Chapitre 14 — Module Chèques](#chap14)
  - [Chapitre 15 — Module LCN](#chap15)
  - [Chapitre 16 — Module Virements](#chap16)
  - [Chapitre 17 — Module Virements Internationaux](#chap17)
  - [Chapitre 18 — Module Mises à Disposition](#chap18)
  - [Chapitre 19 — Module Recap Encaissement / Recap Décaissement](#chap19)
  - [Chapitre 20 — Module Prélèvements](#chap20)
- **Transactions**
  - [Chapitre 21 — Module Transactions](#chap21)
- **Charges appliquées**
  - [Chapitre 22 — Module Frais bancaires](#chap22)
  - [Chapitre 23 — Module Agios](#chap23)
  - [Chapitre 24 — Module Impôts et Taxes](#chap24)
  - [Chapitre 25 — Module Commission](#chap25)
- **Anomalies**
  - [Chapitre 26 — Module Impayées](#chap26)
  - [Chapitre 27 — Module Opérations Erronées](#chap27)
  - [Chapitre 28 — Module Provision](#chap28)
  - [Chapitre 29 — Module Restitution](#chap29)
- **Rapprochement**
  - [Chapitre 30 — Module Rapprochement](#chap30)
- **États des encours / Récapitulatif**
  - [Chapitre 31 — Module États des encours et Récapitulatif](#chap31)
- **Transverse**
  - [Chapitre 32 — Module Logs](#chap32)
  - [Chapitre 33 — Module Notifications](#chap33)
  - [Chapitre 34 — Exports PDF et Excel (charte commune)](#chap34)

---

# Socle d'accès

---

<a id="chap1"></a>

## Chapitre 1 — Module Authentification


> Source de vérité métier pour le module Authentification.

---

### 1. Périmètre du module

Ce module est la porte d'entrée unique de G-Banque. Il répond à deux questions pour chaque collaborateur :

- **Qui êtes-vous ?** (authentification : vérification de l'identité)
- **Que pouvez-vous faire ?** (autorisation : droits accordés selon le profil)

Ce module ne gère aucune donnée métier. Il produit les droits d'accès qui conditionnent l'ensemble des autres modules.

---

### 2. Définitions métier

**Identifiant (username)** : identifiant unique de connexion attribué à chaque collaborateur. Immuable après création.

**Session** : période d'accès actif pour un collaborateur connecté. Une session commence à la connexion et dure **au maximum 8 heures** (une journée de travail) ; elle se termine plus tôt si le collaborateur se déconnecte ou si son compte est désactivé. G-Banque garde la trace de chaque session ouverte, ce qui permet d'y mettre fin réellement à la déconnexion.

**Jeton d'accès** : titre numérique de courte durée (**15 minutes**) qui accompagne chaque action du collaborateur et porte son identité et ses droits. Il est renouvelé automatiquement et sans interruption tant que la session est en cours : le collaborateur ne s'en aperçoit pas.

**Jeton de renouvellement** : second titre, propre à la session, qui sert uniquement à obtenir un nouveau jeton d'accès. Il change à chaque renouvellement. S'il est présenté une deuxième fois (signe qu'il a pu être copié), la session entière est immédiatement fermée par sécurité.

**Conservation des jetons** : les deux jetons sont conservés par le navigateur dans un espace que les pages elles-mêmes ne peuvent pas lire, et ne sont envoyés qu'à G-Banque. Ils ne sont jamais affichés ni exposés au collaborateur.

**Profil** : ensemble des droits accordés à un collaborateur. Un profil est défini par :
- son appartenance à un ou plusieurs départements, avec un rôle dans chacun (voir module Département et module Utilisateurs)
- son éventuel statut d'administrateur système (droits transversaux)

---

### 3. Système de droits d'accès

Les droits dans G-Banque sont organisés en deux niveaux.

#### Administrateur système

Accès complet à tous les modules, sans restriction de département. Ce profil est distinct des profils métier — un administrateur système ne fait pas partie d'un département.

Actions réservées à l'administrateur système : gestion des utilisateurs, gestion des départements, suppression de données critiques, corrections manuelles de statuts.

#### Profil département

Un collaborateur appartient à un ou plusieurs départements, avec un rôle dans chacun :

| Rôle | Droits |
|------|--------|
| Membre | Lecture et saisie standard dans le périmètre du département |
| Directeur | Accès complet au périmètre du département, incluant les actions sensibles (clôtures, annulations) |

Un collaborateur peut cumuler plusieurs appartenances : par exemple, Membre du département Finance et Directeur du département Paiements.

Les droits accordés par un département ne s'appliquent qu'au périmètre de ce département — un Directeur Finance n'a pas accès au module Trésorerie s'il n'y appartient pas.

#### Routes publiques

Seule la page de connexion est accessible sans authentification. Toutes les autres pages nécessitent une session en cours.

---

### 4. Cycle de vie d'une session

```
Collaborateur saisit identifiant + mot de passe
        │
        ▼
Vérification des identifiants
        │
        ├── Identifiants incorrects → message d'erreur
        │
        ├── Compte verrouillé (trop de tentatives) → message de blocage temporaire
        │
        └── Identifiants corrects → ouverture d'une session (8 heures maximum)
                │
                ▼
        Accès aux modules selon les droits du collaborateur
        (toutes les 15 minutes : renouvellement automatique et invisible du jeton d'accès,
         avec relecture des droits du collaborateur)
                │
                ├── Déconnexion volontaire → la session est fermée immédiatement
                ├── Compte désactivé → la session se ferme au renouvellement suivant (15 minutes au plus)
                └── Fin des 8 heures → message « Session expirée », retour à la page de connexion
```

---

### 5. Protection contre les tentatives de connexion abusives

Le système surveille les tentatives de connexion échouées par compte.

| Paramètre | Valeur |
|-----------|--------|
| Nombre de tentatives avant blocage | 5 tentatives échouées consécutives |
| Durée du blocage | 15 minutes |
| Comportement pendant le blocage | La tentative est rejetée avant même la vérification du mot de passe |

Après la période de blocage, le compteur est remis à zéro automatiquement.

---

### 6. Règles métier

1. Aucune page de G-Banque n'est accessible sans session en cours — sans exception.
2. Une session dure au plus 8 heures à partir de la connexion ; au-delà, le collaborateur doit se reconnecter. L'activité ne prolonge pas cette durée.
3. Un compte désactivé ne peut pas se connecter, même avec les bons identifiants.
4. Après 5 tentatives échouées sur un même compte, toute nouvelle tentative est bloquée 15 minutes.
5. Un collaborateur ne peut consulter que son propre profil de connexion — jamais celui d'un autre.
6. Le mot de passe ne circule jamais en clair, ni dans les réponses du système, ni dans les journaux d'activité.
7. Les droits d'accès sont relus à chaque renouvellement : un changement de droits (ajout ou retrait d'un département, d'un rôle, du statut d'administrateur) prend effet dans les 15 minutes, sans reconnexion. La désactivation d'un compte ferme sa session dans le même délai.
8. La déconnexion ferme la session côté G-Banque : le titre de renouvellement de cette session devient inutilisable, même s'il avait été copié.
9. Un titre de renouvellement présenté une seconde fois ferme toute la session (protection contre le vol). Seule exception : deux onglets du même navigateur qui renouvellent la session au même instant, ce qui est un fonctionnement normal.
10. Les actions qui modifient des données ne sont acceptées que si elles proviennent de l'application G-Banque elle-même (protection contre les requêtes déclenchées à l'insu du collaborateur depuis un autre site).

---

### 7. Qui peut faire quoi

| Action | Qui |
|--------|-----|
| Se connecter | Tout collaborateur avec un compte actif |
| Consulter son propre profil | Tout collaborateur connecté |
| Gérer les comptes utilisateurs | Administrateur système uniquement |
| Gérer les départements | Administrateur système uniquement |

---

<a id="chap2"></a>

## Chapitre 2 — Module Département


> Source de vérité métier pour le module Département.

---

### 1. Périmètre du module

Ce module permet à l'administrateur système de définir et gérer les départements métier de l'organisation. Un département représente une unité fonctionnelle de l'entreprise (Finance, Trésorerie, Paiements, etc.) à laquelle les collaborateurs sont rattachés.

Les départements sont la brique fondamentale du système de droits d'accès de G-Banque : l'appartenance à un département, combinée à un rôle (Membre ou Directeur), détermine ce qu'un collaborateur peut faire dans l'application.

Aucun redéploiement de l'application n'est nécessaire pour ajouter, renommer ou supprimer un département — tout se fait depuis l'interface d'administration.

---

### 2. Définitions métier

**Département** : unité organisationnelle de l'entreprise, représentée dans G-Banque par un nom et une description optionnelle. Son rôle est d'organiser les droits d'accès des collaborateurs.

**Appartenance** : lien entre un collaborateur et un département, avec un rôle associé. Un collaborateur peut appartenir à plusieurs départements simultanément, avec potentiellement des rôles différents dans chacun.

**Rôle dans un département** :

| Rôle | Droits conférés |
|------|-----------------|
| Membre | Lecture et saisie standard dans les modules du département |
| Directeur | Accès complet au périmètre du département, incluant les actions sensibles (clôtures, annulations, suppressions) |

---

### 3. Lien entre départements et droits d'accès

Le système de droits fonctionne ainsi :

1. Un département est créé par l'administrateur (ex. : `FINANCE`).
2. Un ou plusieurs collaborateurs sont rattachés à ce département avec un rôle (Membre ou Directeur).
3. Ce rattachement leur donne accès aux modules et fonctionnalités du périmètre Finance dans G-Banque.

Les droits sont toujours liés à un département précis : un Directeur du département Finance n'a pas automatiquement les droits du département Trésorerie si le rattachement n'a pas été fait.

Les droits sont reconnus par le nom exact du département. Deux noms sont attendus par l'application : `Finance` (modules financiers et Cautions) et `MARCHES` (module Cautions). Le département Marchés, créé à l'origine sous le nom « Marchés », a été renommé `MARCHES` le 26/11/2026 : sous l'ancien nom, ses membres n'avaient accès à aucun écran Cautions. Ses appartenances ont été conservées. Dans l'administration, le département s'affiche désormais « MARCHES ».

---

### 4. Cycle de vie d'un département

```
Création
  │  (nom unique + description optionnelle)
  ↓
Département actif
  │  → Des collaborateurs peuvent être rattachés
  │  → Le département peut être renommé ou sa description modifiée
  │
  ↓ (condition : aucun collaborateur rattaché)
Suppression
```

La suppression est immédiate et irréversible. Elle n'est possible que si aucun collaborateur n'y est encore rattaché.

---

### 5. Convention de nommage

Le nom d'un département est visible dans les journaux d'audit et les rapports.

**Convention recommandée : nom en majuscules, sans espace, sans accent.**

Exemples : `FINANCE`, `TRESORERIE`, `CREDITS`, `MARCHES`, `PAIEMENTS`.

Un nom mal formé (avec espaces ou caractères spéciaux) ne bloque pas le fonctionnement mais peut nuire à la lisibilité dans les journaux et rapports d'audit.

---

### 6. Règles métier

1. Le nom d'un département doit être unique dans le système.
2. La description est facultative — un département peut exister sans description.
3. Un département ne peut pas être supprimé s'il a au moins un collaborateur rattaché, quel que soit le rôle de ce collaborateur.
4. Renommer ou modifier la description d'un département est possible à tout moment, même s'il contient des collaborateurs actifs.
5. Il n'y a pas de limite au nombre de départements dans le système.
6. L'administrateur système n'appartient à aucun département — son accès est transversal et ne dépend d'aucun département.

---

### 7. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter la liste des départements | Administrateur système uniquement |
| Créer un département | Administrateur système uniquement |
| Modifier un département | Administrateur système uniquement |
| Supprimer un département | Administrateur système uniquement |

Les collaborateurs métier (membres, directeurs) ne voient pas ce module dans l'interface.

---

### 8. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|--------|------------------------|
| **Utilisateurs** | Les collaborateurs sont rattachés à des départements via le module Utilisateurs. Un département sans appartenance est vide mais peut être conservé. |
| **Authentification** | Les droits d'accès du collaborateur sont construits à partir de ses appartenances à des départements. Une modification de rattachement prend effet dans les 15 minutes (renouvellement suivant de la session), sans reconnexion. |

---

<a id="chap3"></a>

## Chapitre 3 — Module Utilisateurs


> Source de vérité métier pour le module Utilisateurs.

---

### 1. Périmètre du module

Ce module permet à l'administrateur système de gérer l'ensemble des comptes collaborateurs de G-Banque :

- créer un compte
- activer ou désactiver un compte
- attribuer des droits par département (et modifier ou retirer ces droits)
- changer un mot de passe
- accorder ou retirer le statut d'administrateur système

C'est ici que se pilote **qui accède à quoi dans G-Banque**, sans toucher au code ni redéployer l'application.

---

### 2. Définitions métier

**Compte utilisateur** : enregistrement d'un collaborateur dans G-Banque. Il est identifié par un identifiant unique (username) et porte un mot de passe, un statut actif/inactif, et ses droits d'accès.

**Identifiant (username)** : clé d'identification unique et immuable du compte. Une fois créé, il ne peut jamais être modifié.

**Statut actif / inactif** : un compte inactif ne peut plus se connecter, même avec les bons identifiants. La désactivation est immédiate et réversible.

**Appartenance à un département** : lien entre un compte utilisateur et un département, avec un rôle (Membre ou Directeur). Un utilisateur peut appartenir à plusieurs départements simultanément.

**Rôle dans un département** :

| Rôle | Droits conférés |
|------|-----------------|
| Membre | Lecture et saisie standard dans le périmètre du département |
| Directeur | Accès complet au périmètre du département, incluant les actions sensibles |

---

### 3. Les deux types de profils

#### Administrateur système

Profil transversal avec accès complet à tous les modules. Un administrateur système n'appartient à aucun département — son accès ne dépend pas d'un périmètre métier.

Ce statut est accordé ou retiré manuellement par un autre administrateur système.

#### Utilisateur avec droits département

Profil dont les droits sont définis par ses appartenances aux départements. Un utilisateur peut cumuler plusieurs départements, avec des rôles potentiellement différents dans chacun.

Exemple : Membre du département Finance et Directeur du département Paiements.

**Principe du moindre privilège** : tout nouveau compte est créé sans aucune appartenance à un département. Les accès doivent être accordés explicitement. Par défaut, un nouveau collaborateur ne voit aucune donnée métier.

---

### 4. Cycle de vie d'un compte utilisateur

```
Création du compte
  │  (username unique, mot de passe ≥ 8 caractères, statut actif par défaut)
  ↓
Compte actif, sans droits
  │
  ↓ (attribution de départements et rôles)
Compte actif, avec droits
  │
  ├── Modification des droits (ajout / changement de rôle / retrait d'un département)
  ├── Désactivation (réversible) → compte inactif
  ├── Réactivation → compte actif
  │
  └── Suppression du compte (irréversible)
        → Toutes les appartenances aux départements sont automatiquement retirées
```

---

### 5. Règles métier

#### Création

1. L'identifiant (username) doit être unique dans le système. Toute tentative de création en doublon est refusée.
2. Le mot de passe doit faire au minimum 8 caractères.
3. À la création, le compte est actif par défaut.
4. À la création, le compte ne possède aucune appartenance à un département — les droits doivent être accordés explicitement.

#### Appartenance à un département

5. Un utilisateur ne peut avoir qu'un seul rôle par département. Si on lui en assigne un nouveau, l'ancien est remplacé (pas de doublon, pas d'erreur).
6. Changer un utilisateur de Membre à Directeur dans un département se fait en un seul geste.
7. Supprimer un compte retire automatiquement toutes ses appartenances aux départements.

#### Mot de passe

8. Le mot de passe ne circule jamais en clair — ni dans les réponses du système, ni dans les journaux d'activité.

#### Statut

9. Un compte inactif ne peut pas se connecter à G-Banque.
10. La désactivation est immédiate — l'utilisateur ne peut plus se connecter dès que le statut est basculé.

---

### 6. Droits d'accès

Ce module est **entièrement réservé à l'administrateur système**. Aucun autre profil, pas même un Directeur de département, n'y a accès.

| Action | Qui peut faire |
|--------|----------------|
| Consulter la liste des utilisateurs | Administrateur système uniquement |
| Créer un compte | Administrateur système uniquement |
| Activer / désactiver un compte | Administrateur système uniquement |
| Accorder / retirer le statut admin système | Administrateur système uniquement |
| Attribuer / modifier / retirer des droits de département | Administrateur système uniquement |
| Changer un mot de passe | Administrateur système uniquement |
| Supprimer un compte | Administrateur système uniquement |

---

### 7. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|--------|------------------------|
| **Département** | Les appartenances aux départements référencent les départements créés dans le module Département. La suppression d'un département est bloquée tant qu'il contient des utilisateurs. |
| **Authentification** | Les droits accordés ici sont relus à chaque renouvellement de session. Un changement de droits prend effet dans les 15 minutes pour le collaborateur concerné, sans reconnexion ; une désactivation ferme sa session dans le même délai. |

---

L'authentification et les droits définissent qui peut agir dans G-Banque ; reste à définir sur quoi ces droits s'exercent. Le compte bancaire est ce point d'ancrage central : c'est autour de lui que s'organisent tous les modules financiers qui suivent.

# Comptes bancaires

---

<a id="chap4"></a>

## Chapitre 4 — Module Comptes bancaires


> Source de vérité métier pour le module Comptes bancaires.

---

### 1. Périmètre du module

Ce module centralise la liste des comptes bancaires de l'entreprise. Chaque compte correspond à une banque ou agence avec laquelle l'entreprise travaille. Il constitue le point d'ancrage central de G-Banque : tous les autres modules (rapprochements, lignes fonctionnelles, agios, moyens de paiement) se réfèrent aux comptes définis ici.

---

### 2. Définitions métier

**Compte bancaire** : enregistrement représentant un compte courant ouvert auprès d'une banque ou agence. Dans G-Banque, il est identifié par son numéro RIB (24 chiffres) et porte les informations de référence : nom de la banque, agence, devise, adresse, logo et, facultativement, les adresses e-mail destinataires des courriers de demande de caution.

**RIB (Relevé d'Identité Bancaire)** : identifiant unique et immuable d'un compte. Format strict : 24 chiffres. Ce numéro est la clé d'identification du compte dans tous les modules. Il ne peut jamais être modifié après la création du compte.

**Solde** : montant disponible sur le compte à un instant donné. Le solde est toujours calculé en temps réel à partir des transactions enregistrées — il n'est jamais stocké statiquement. Toute transaction validée modifie immédiatement le solde affiché.

**Plafond FC (Facilité de Caisse)** : montant maximum de découvert autorisé par la banque, configuré dans les lignes fonctionnelles. Affiché dans le tableau de bord Finance pour chaque compte. Toujours stocké et affiché en positif.

**Disponibilité FC** : marge disponible sous la facilité de caisse, calculée en temps réel pour le jour même — Solde actuel + Plafond FC, sans aucune projection de fin de mois. Positive : il reste de la marge sous le plafond. Négative : le plafond est dépassé. Affichée sur chaque carte du tableau de bord Finance *(nouveau, 31/08/2026)*.

**Devise** : unité monétaire du compte. Valeurs possibles : MAD, EUR, USD, GNS.

**Premier rapprochement** : à la création d'un compte, un rapprochement bancaire est automatiquement ouvert pour le mois en cours. Il n'est pas nécessaire d'initier manuellement le premier rapprochement. Son solde de début reprend le solde initial saisi à la création du compte (voir "Solde initial" ci-dessous).

**Solde initial** : montant de départ du compte, saisi obligatoirement à la création (positif ou nul). Il ne représente pas un mouvement bancaire mais le point de départ à partir duquel les transactions ultérieures font évoluer le solde. Il n'est jamais stocké sur le compte lui-même — il devient le solde de début du premier rapprochement et n'est ni modifiable ni consultable après la création.

---

### 3. Cycle de vie d'un compte bancaire

```
Création du compte
  │  (RIB unique, logo obligatoire)
  ↓
Compte actif
  │  → Rapprochements mensuels
  │  → Transactions
  │  → Lignes fonctionnelles
  │  → Agios
  │
  ↓ (condition : solde nul, aucune transaction en attente, aucune ligne active)
Suppression
```

Un compte ne peut jamais être archivé ou désactivé — il est soit actif, soit supprimé (sous conditions strictes).

---

### 4. Le tableau de bord Finance

Le tableau de bord est la vue d'accueil du département Finance. Il présente pour chaque compte bancaire :

| Information | Source |
|-------------|--------|
| Solde actuel | Calculé en temps réel depuis les transactions |
| Solde de début de période | Issu du dernier rapprochement validé |
| Plafond Facilité de Caisse | Configuré dans les lignes fonctionnelles |
| Disponibilité FC *(nouveau, 31/08/2026)* | Solde actuel + Plafond FC — situation du jour, sans projection de fin de mois |
| Nombre de LCN échus | Effets de commerce non encore présentés |
| Nombre de virements échus | Virements programmés non encore exécutés |

Ces indicateurs sont chargés simultanément pour toutes les banques en un seul appel — indépendamment du nombre de comptes.

---

### 5. Règles métier

#### Création

1. Le numéro RIB doit être unique dans le système — un RIB déjà utilisé est refusé.
2. Le RIB doit contenir exactement 24 chiffres.
3. Le logo est obligatoire à la création.
4. Le solde initial est obligatoire à la création et doit être positif ou nul — un solde initial négatif est refusé.
5. À la création, un rapprochement bancaire est automatiquement ouvert pour le mois en cours, avec le solde initial saisi comme solde de début.

#### Modification

6. Le numéro RIB est immuable après création — toute tentative de modification est bloquée.
7. Le logo peut être conservé tel quel si aucun nouveau logo n'est fourni.
8. Le solde initial n'est ni modifiable ni redemandé — il n'existe qu'au moment de la création.

#### Suppression

La suppression est irréversible et soumise à trois conditions cumulatives :

9. Aucune ligne fonctionnelle active ne doit être associée au compte.
10. Aucune transaction en attente ne doit exister sur ce compte.
11. Le solde calculé doit être exactement nul.

Si l'une de ces conditions n'est pas remplie, la suppression est bloquée avec le motif affiché.

#### Solde

12. Le solde est toujours recalculé depuis les transactions — jamais stocké. Il reflète l'état réel du compte à l'instant de la consultation.

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter la liste des comptes | Tout collaborateur authentifié |
| Consulter le tableau de bord Finance | Équipe Finance (membres et directeur), Administrateur système |
| Créer / modifier un compte | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un compte | Administrateur système uniquement |

---

### 7. Audit

Toute création, modification ou suppression d'un compte bancaire est historisée : auteur, date et valeurs avant/après restent consultables ultérieurement. Seules les informations textuelles du compte (nom, numéro de compte, devise, adresse, agence, e-mails du courrier de demande de caution) sont conservées dans cet historique — le logo n'y figure pas.

---

### 8. Logs

La création, la modification et la suppression d'un compte génèrent chacune un événement journalisé, utile au diagnostic. Une tentative de suppression bloquée (lignes fonctionnelles actives, transactions en attente, solde non nul) est également journalisée comme anomalie gérée, sans jamais exposer le solde ou le numéro de compte concerné.

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Rapprochement** | Un rapprochement mensuel est créé automatiquement à la création du compte. Toutes les transactions s'attachent à un rapprochement. |
| **Lignes fonctionnelles** | Les lignes (Facilité de Caisse, Préfinancement, etc.) sont rattachées à un compte bancaire. La suppression d'un compte est bloquée si des lignes actives existent. |
| **Agios** | Le calcul des agios FC reconstruit le solde journalier depuis les transactions du compte. |
| **Moyens de paiement** | LCN, virements, prélèvements et autres moyens de paiement référencent le compte bancaire de débit ou de crédit. |

---

Un compte bancaire ne se limite pas à un solde courant : il porte aussi des produits financiers de moyen et long terme (crédits, autorisations de financement, contrats de crédit-bail) qui engagent l'entreprise sur plusieurs mois ou années. Les trois modules suivants couvrent ces produits rattachés au compte.

# Produits financiers rattachés au compte

---

<a id="chap5"></a>

## Chapitre 5 — Module Crédit Moyen Terme (CMT)


> Source de vérité métier pour le module Crédit Moyen Terme.

---

### 1. Périmètre du module

Le crédit à moyen terme (CMT) est un emprunt bancaire contracté par la banque auprès d'un établissement financier, remboursé par prélèvements périodiques sur une banque de la banque.

Ce module couvre l'intégralité du cycle de vie de ces crédits : de la souscription jusqu'à la clôture (main levée), en passant par le suivi périodique des échéances, le calcul des encours et la notification automatique de fin de crédit.

---

### 2. Définitions métier

**Crédit à moyen terme** : emprunt caractérisé par un montant emprunté (nominal), un taux d'intérêt, une durée totale exprimée en nombre d'échéances, une périodicité entre deux échéances (en mois), et un montant d'échéance fixe. À la création, le système génère automatiquement l'intégralité du plan de remboursement.

**Nominal** : montant total emprunté.

**Taux** : taux d'intérêt du crédit, exprimé en pourcentage.

**Périodicité** : intervalle, en mois, entre deux échéances consécutives (1 pour un rythme mensuel, 3 pour trimestriel, etc.).

**Durée** : nombre total d'échéances du crédit.

**Échéance (montant)** : montant fixe prélevé à chaque échéance, identique du début à la fin du crédit.

**Échéance (statut)** : chaque échéance individuelle du plan de remboursement passe par deux états :

| Statut | Signification |
|--------|---------------|
| PRÉVU | Échéance non encore réglée |
| PAYÉ | Prélèvement effectué, intégré dans le rapprochement bancaire |

Le statut de l'avance (échéance n°1) fait exception : elle **suit directement le statut de son moyen de paiement** (PAYÉE quand il est réglé, PRÉVUE sinon).

**Encours CMT** : pour une banque donnée, somme totale des montants des échéances encore PRÉVUES jusqu'à la fin du mois en cours, tous crédits actifs confondus.

**Main levée** : clôture du crédit une fois toutes les échéances PAYÉES. Le crédit est alors archivé et reste consultable.

---

### 3. Cycle de vie complet

```
[1] Souscrire un crédit à moyen terme
    (banque de prélèvement, désignation, nominal, taux,
     périodicité, durée, montant d'échéance, date de début)
    → Génération automatique du plan de remboursement complet
        ↓
[2] Suivi périodique des échéances
    → Chaque échéance est validée lors du rapprochement bancaire → statut PAYÉ
        ↓
[3] Toutes les échéances sont PAYÉES
    → Notification automatique chaque dimanche
    → Action manuelle : Main levée → crédit clôturé (archivé)
```

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|-------|-------------|
| Liste des crédits encours | Vue principale, filtrable par désignation et banque. Export PDF ou Excel disponible, colonnes au choix (chapitre 34). |
| Création / modification d'un crédit | Formulaire — la modification régénère le plan de remboursement et est bloquée si des échéances sont déjà payées |
| Crédits en attente de main levée | Crédits dont toutes les échéances sont PAYÉES. Export PDF ou Excel disponible, colonnes au choix (chapitre 34). |
| Archives | Crédits clôturés (main levée effectuée). Export PDF ou Excel disponible, colonnes au choix (chapitre 34). |
| Tableau d'amortissement | Détail des échéances d'un crédit, avec totaux (endettement, déjà payé, restant à payer), filtrable par numéro d'échéance, mois, année, statut. Export PDF ou Excel disponible, colonnes au choix (chapitre 34). |
| Encours | Encours global de CMT par banque. Export PDF disponible (nouveau, 23/07/2026). |

---

### 5. Règles métier

1. Le plan de remboursement complet (une échéance par période) est généré automatiquement à la création du crédit, à partir de la date de début, de la périodicité et de la durée.
2. Le montant de chaque échéance est fixe et identique pour toute la durée du crédit.
3. La modification d'un crédit régénère intégralement son plan de remboursement (les anciennes échéances sont supprimées et recréées) — bloquée si au moins une échéance est déjà PAYÉE.
4. La suppression d'un crédit est bloquée si au moins une échéance est déjà PAYÉE ; dans ce cas, le crédit doit être archivé plutôt que supprimé.
5. La clôture (main levée) est bloquée si au moins une échéance est encore PRÉVUE, ou si le crédit est déjà archivé.
6. La validation d'une échéance (rapprochement) crée la transaction bancaire correspondante et passe l'échéance en PAYÉ — bloquée si l'échéance est déjà PAYÉE, ou si le rapprochement ciblé n'est ni EN_COURS ni CLOTURE_PROVISOIRE.
7. Le statut d'une échéance ne se change jamais à la main, quel que soit le profil : elle passe à PAYÉ uniquement par sa validation, et revient à PRÉVU uniquement par l'annulation de sa transaction (chapitre 31).
8. La modification manuelle des informations d'une échéance (date d'échéance, montant, dates d'opération et de valeur, observation, libellé) n'est possible que si l'échéance est encore PRÉVUE — bloquée si elle est déjà PAYÉE. Action sensible réservée à l'administrateur système. Elle se fait sur une page dédiée (et non plus dans une fenêtre superposée au tableau d'amortissement), ouverte depuis le tableau d'amortissement du crédit ou depuis le Récapitulatif des États des encours (bouton Éditer, chapitre 31) ; à l'enregistrement ou à l'annulation, l'utilisateur revient à l'écran d'où il vient.
9. Chaque dimanche, le système détecte automatiquement les crédits dont toutes les échéances sont PAYÉES et envoie une notification pour déclencher la procédure de main levée.
10. L'encours CMT d'une banque correspond à la somme des échéances encore PRÉVUES jusqu'à la fin du mois en cours.
11. Chaque écran de liste (crédits encours, en attente de main levée, archives) et le tableau d'amortissement disposent d'un export PDF : le document contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée. Le tableau d'amortissement exporté reprend également les totaux affichés à l'écran (endettement, montant déjà payé, montant restant à payer).

---

### 6. Valeurs de configuration

| Paramètre | Valeur par défaut | Description |
|-----------|--------|-------------|
| Fréquence du job main levée | **Chaque dimanche à 14h30** | Détection automatique des crédits prêts pour main levée |
| Seuil d'alerte court terme | **7 jours** | Fenêtre de la métrique de suivi "échéances à venir à court terme". Administrable par un administrateur système (écran Configuration CMT). |
| Seuil d'alerte long terme | **30 jours** | Fenêtre de la métrique de suivi "échéances à venir à long terme". Administrable par un administrateur système (écran Configuration CMT). |

Les deux seuils d'alerte ne sont pas des valeurs figées : un administrateur système peut les faire évoluer à tout moment depuis l'écran d'administration dédié, sans intervention technique. Le changement s'applique immédiatement aux métriques de suivi.

---

### 7. Droits d'accès

| Action | Admin système | Directeur Finance | Membre Finance |
|--------|:---:|:---:|:---:|
| **Crédits CMT** — créer, modifier, consulter | ✅ | ✅ | ✅ |
| **Crédits CMT** — supprimer | ✅ | ❌ | ❌ |
| **Crédits CMT** — clôturer (main levée) | ✅ | ✅ | ✅ |
| **Échéances** — consulter, valider (rapprochement) | ✅ | ✅ | ✅ |
| **Échéances** — modifier manuellement (si PRÉVUE) | ✅ | ❌ | ❌ |
| **Batch main levée** — déclencher manuellement | ✅ | ❌ | ❌ |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 8. Audit

Les actions suivantes sont historisées avec l'auteur et la date, et restent consultables ultérieurement pour toute vérification :

- création, modification, suppression ou clôture (main levée) d'un crédit à moyen terme ;
- validation d'une échéance (rapprochement) et toute synchronisation ultérieure de ses dates depuis la transaction bancaire liée.

La consultation seule (listes, tableau d'amortissement, encours) n'est pas historisée.

---

### 9. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- création, modification, archivage ou suppression réussie d'un crédit, ou modification d'une échéance ;
- déclenchement, progression et fin du job hebdomadaire de détection des mains levées, avec le nombre de crédits traités ;
- envoi (réussi ou échoué) des notifications de main levée.

Les tentatives d'opérations invalides sont également journalisées comme anomalies gérées, notamment :

- modification ou suppression d'un crédit alors que des échéances sont déjà payées ;
- clôture (main levée) d'un crédit dont des échéances restent encore prévues, ou déjà archivé ;
- validation d'une échéance déjà payée, ou vers un rapprochement qui n'est pas ouvert.

---

### 10. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque crédit CMT désigne une banque de prélèvement périodique. |
| **Rapprochement** | La validation d'une échéance crée une transaction bancaire dans le rapprochement mensuel de la banque de prélèvement. |
| **Notifications** | Le job du dimanche envoie une alerte pour chaque crédit dont toutes les échéances sont PAYÉES. |

---

<a id="chap6"></a>

## Chapitre 6 — Module Lignes Fonctionnelles


> Source de vérité métier pour le module Lignes Fonctionnelles.

---

### 1. Périmètre du module

Une ligne fonctionnelle représente une autorisation de financement accordée par une banque : un
plafond et un taux, valables sur une période donnée. Le module couvre trois notions :

- le **référentiel des natures** de lignes fonctionnelles (ex. Facilité de Caisse, Caution
  Administrative, Escompte) ;
- les **lignes générales**, rattachées à une banque (pour l'ensemble de son activité, ou pour un ou
  plusieurs marchés précis) ;
- les **lignes spécifiques**, rattachées directement à un marché.

---

### 2. Définitions métier

**Nature de ligne fonctionnelle** : catégorie d'autorisation de financement (ex. Facilité de
Caisse, Caution Administrative, Escompte, Avance sur marché). Chaque nature a un code court
immuable, un libellé, une description, et une **portée** qui détermine où elle peut être utilisée :

| Portée | Utilisable dans |
|---|---|
| Générale | une ligne fonctionnelle générale uniquement |
| Spécifique | une ligne fonctionnelle spécifique uniquement |
| Générale et Spécifique | les deux types de ligne |

**Ligne fonctionnelle générale** : autorisation accordée à une banque, avec un plafond, un taux, et
une période de validité (date de départ, date de fin optionnelle). Elle peut être :
- **sans marché** : couvre l'ensemble de l'activité de la banque pour cette nature ;
- **rattachée à un ou plusieurs marchés** : limitée à ces marchés.

**Ligne mère / Sous-ligne** : une ligne fonctionnelle générale de nature "Caution Administrative"
peut être décomposée en plusieurs sous-lignes (une par type de caution), chacune avec son propre
plafond mais héritant automatiquement de la banque, du taux, des marchés et des dates de la ligne
mère. Une sous-ligne ne peut pas être gérée (modifiée, désactivée, supprimée) indépendamment de sa
ligne mère.

**Ligne fonctionnelle spécifique** : autorisation accordée pour un marché précis (jamais pour
l'ensemble d'une banque), avec son propre plafond, taux et période de validité.

**Ligne active / inactive** : une ligne (générale ou spécifique) peut être désactivée sans être
supprimée ; elle reste alors consultable mais ne compte plus pour les contrôles de doublon.

**Encours d'une ligne** : montant utilisé de la ligne. Pour les lignes de **préfinancement**, de **droit
constaté** et de **factoring**, c'est le cumul des **déblocages moins les remboursements** des marchés
rattachés (voir « Encours et disponible du préfinancement, du droit constaté et du factoring » ci-dessous) ;
pour les lignes de caution, la somme des cautions qui consomment la ligne (chapitre Cautions).

**Disponible d'une ligne** : plafond moins encours. Une valeur négative signale un dépassement du plafond.
Le disponible est présenté dans les tableaux sous l'intitulé **Disponible** (et non plus « Solde »).

**Plafond FC (Facilité de Caisse)** : cas particulier de ligne générale de nature "Facilité de
Caisse" (code système `FC`), consulté par le tableau de bord des comptes bancaires pour afficher
l'encours utilisé par rapport au plafond autorisé.

---

### 3. Cycle de vie complet

```
Nature de ligne fonctionnelle (référentiel)
    ↓
[Ligne générale]                          [Ligne spécifique]
Rattachée à une banque,                   Rattachée à un marché,
sans marché ou avec un/plusieurs marchés  nature à portée Spécifique
    ↓                                          ↓
Active — utilisée pour les contrôles de doublon et les tableaux de suivi
    ↓
Surveillance automatique de l'expiration (batch hebdomadaire, générale et spécifique)
    ↓
Désactivation (conservée, non supprimable si nature encore référencée)
    ↓
Modification / historique (graphique taux et plafond dans le temps)
```

#### Surveillance automatique de l'expiration

Chaque dimanche, un traitement automatique parcourt l'ensemble des lignes actives (générales et
spécifiques) dont la date de fin est renseignée et calcule le nombre de mois restants avant
expiration :

- en-deçà du **seuil d'avertissement** (3 mois par défaut), une notification d'AVERTISSEMENT est
  générée dans l'application ("planifier le renouvellement") ;
- en-deçà du **seuil d'alerte** (1 mois par défaut), une notification d'ALERTE est générée
  ("action immédiate requise") ;
- une ligne déjà expirée (date de fin dépassée) génère également une notification.

Les deux seuils sont administrables (voir section 6).

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|---|---|
| Natures de lignes fonctionnelles | Référentiel : liste filtrable par code/libellé/description/portée, création, modification (le code est immuable), suppression. Export PDF ou Excel disponible, colonnes au choix (chapitre 34). |
| Lignes fonctionnelles — encours | Liste des lignes générales actives (mères et indépendantes), filtrable, avec gestion des sous-lignes. Export PDF ou Excel disponible, colonnes au choix (chapitre 34). |
| Lignes fonctionnelles — archivées | Lignes générales désactivées. Export PDF ou Excel disponible, colonnes au choix (chapitre 34). |
| Lignes fonctionnelles spécifiques — encours | Liste des lignes spécifiques actives, par marché. Export PDF ou Excel disponible, colonnes au choix (chapitre 34). |
| Lignes fonctionnelles spécifiques — archivées | Lignes spécifiques désactivées. Export PDF ou Excel disponible, colonnes au choix (chapitre 34). |
| Suivi d'une ligne spécifique | Détail des opérations (droits constatés / factoring / préfinancement) rattachées au marché de la ligne, avec totaux débit/crédit/reste |
| Historique (graphique) | Évolution du taux et du plafond d'une ligne générale dans le temps, par banque et nature |

---

### 5. Règles métier

1. Le **code** d'une nature est immuable après création ; seuls le libellé, la description et la
   portée peuvent être modifiés.
2. Une nature ne peut être **supprimée** que si elle n'est référencée par aucune ligne
   fonctionnelle (générale ou spécifique), existante ou archivée.
3. Une **ligne générale** ne peut utiliser qu'une nature à portée Générale ou Générale et
   Spécifique ; une **ligne spécifique** ne peut utiliser qu'une nature à portée Spécifique ou
   Générale et Spécifique.
4. Une seule **ligne active** par combinaison (banque + nature) sans marché, ou par combinaison
   (marché + nature), qu'elle soit générale ou spécifique — un marché ne peut jamais avoir
   simultanément une ligne générale et une ligne spécifique actives pour la même nature.
5. Seule la nature "Caution Administrative" peut porter des **sous-lignes**. Une sous-ligne hérite
   automatiquement de la banque, du taux, des marchés et des dates de sa ligne mère ; seuls son
   plafond et sa nature lui sont propres.
6. Une sous-ligne ne peut pas être **modifiée, désactivée ou supprimée directement** — ces
   opérations passent obligatoirement par la ligne mère, qui les répercute en cascade.
7. La **désactivation** d'une ligne mère désactive automatiquement toutes ses sous-lignes actives.
8. La **modification** d'une ligne (banque, nature ou marchés) redéclenche le contrôle de doublon
   d'une ligne active si l'un de ces éléments change.
9. Le **plafond FC** (Facilité de Caisse) d'une banque correspond au plafond de sa ligne générale
   active de nature "Facilité de Caisse" — utilisé par le tableau de bord des comptes bancaires.
10. Les cinq écrans de liste du module (Natures, Lignes générales encours/archivées, Lignes
    spécifiques encours/archivées) disposent chacun d'un **export PDF** : le document contient
    l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas
    seulement la page affichée. Pour les lignes générales et spécifiques, le même export sert les
    écrans encours et archivées — seul le statut demandé (actif/inactif) change le contenu et le
    titre du document ; les montants d'encours et de disponible affichés dans le PDF sont calculés de la
    même façon qu'à l'écran (aucun recalcul distinct).
11. **Encours et disponible du préfinancement, du droit constaté et du factoring** *(nouveau, 22/11/2026)* :
    - **Formule** : encours = déblocages − remboursements des marchés rattachés à la ligne (pour une ligne
      spécifique, son marché) ; disponible = plafond − encours. Sans aucune opération, l'encours est nul et le
      disponible égal au plafond. Sans marché rattaché, l'encours et le disponible restent vides.
    - **Quelles opérations comptent à la date D** : un mouvement **payé** compte à partir de sa **date de valeur**
      (inclusive) ; un mouvement **prévu** compte à partir de sa **date d'émission** (même règle que les États des
      encours). Un mouvement prévu daté après D ne compte donc pas.
    - **Vue « Opérations »** : le filtre **Opérations** des écrans en cours (lignes générales et lignes
      spécifiques) propose **Prévisionnel (Payé + Prévu)**, vue par défaut, qui compte les mouvements payés et
      prévus, et **Payé uniquement**, qui ignore les mouvements prévus. Ce filtre concerne ces trois natures et l'escompte commercial (point 13) ;
      il suit aussi l'export PDF, dont le sous-titre indique « Opérations payées uniquement » lorsqu'il est actif.
      La remise à zéro des filtres le remet sur Prévisionnel.
    - **Date D** : le filtre **Encours au** s'applique à ces trois natures comme aux lignes de caution. Les autres
      natures (avance sur marchés nantis, CREDOC, AVAL, refinancement, confirming) restent à aujourd'hui ; leur
      traitement à une date est suivi à part (la facilité de caisse est traitée au point 12).
12. **Encours de la facilité de caisse à une date passée** *(nouveau, 23/11/2026)* :
    - **Aujourd'hui** (filtre vide ou date du jour) : l'encours est le **solde actuel de la banque** et le disponible
      suit la règle habituelle (solde positif ou nul : disponible = plafond ; découvert : plafond − découvert).
    - **Date passée D** : l'encours est le **solde de la banque à la date D**, soit le solde de début du rapprochement
      **du mois de D** plus les transactions de ce rapprochement dont la **date de valeur est ≤ D** (à défaut de date
      de valeur, la date d'opération). Les transactions de date de valeur postérieure à D ne comptent pas.
    - **Calendrier** : le filtre **Encours au** ne propose aucune date antérieure au **01/01/2026**, début de l'historique
      de l'application (valable pour toutes les natures et pour les trois écrans qui le portent : lignes générales,
      lignes spécifiques, détail d'une ligne de caution). La date ne peut pas non plus être future.
    - **Sans rapprochement ce mois-là** pour une banque donnée (mois autorisé mais sans rapprochement pour elle) :
      l'encours et le disponible de sa ligne restent vides.
13. **Encours de l'escompte commercial** *(nouveau, 23/11/2026, remplace le total de tous les LCN de la ligne)* :
    - **Formule** : encours à la date D = somme des montants des LCN d'escompte rattachés à la ligne qui consomment le
      plafond à D ; disponible = plafond − encours.
    - **LCN réglé** (escompté, rapproché) : il compte de sa **date de valeur** jusqu'à son **échéance incluse**.
    - **LCN encore en cours** : il compte uniquement en vue **Prévisionnel**, de sa **date d'émission** jusqu'à son
      échéance incluse ; en vue **Payé uniquement**, il ne compte pas.
    - **LCN annulé** : il ne compte jamais. Le **lendemain de l'échéance**, un LCN n'est plus dans l'encours.
    - **Date D** : le filtre **Encours au** s'applique ; le filtre **Opérations** (Prévisionnel / Payé uniquement) aussi.
    - **Conséquence** : les encours des lignes d'escompte affichés avant cette règle (somme de tous les LCN, échus et annulés
      compris) baissent d'autant.

---

### 6. Valeurs de configuration

Le code système `FC` (Facilité de Caisse) identifie une nature de référence utilisée par d'autres
modules — ce n'est pas une valeur métier modifiable par un administrateur.

Le batch hebdomadaire de suivi des expirations (générales et spécifiques) applique deux seuils
administrables :

| Paramètre | Valeur par défaut | Description |
|-----------|--------|-------------|
| Fréquence du batch | **Chaque dimanche à 12h** | Détection automatique des lignes expirées ou proches de l'expiration. |
| Seuil d'alerte | **1 mois** | Nombre de mois restants avant expiration en-deçà duquel une notification d'ALERTE (action immédiate requise) est générée. Administrable par un administrateur système (écran Configuration Lignes Fonctionnelles). |
| Seuil d'avertissement | **3 mois** | Nombre de mois restants avant expiration en-deçà duquel une notification d'AVERTISSEMENT (planifier le renouvellement) est générée. Administrable par un administrateur système (écran Configuration Lignes Fonctionnelles). |

Les deux seuils ne sont pas des valeurs figées : un administrateur système peut les faire évoluer à
tout moment depuis l'écran d'administration dédié, sans intervention technique. Le changement
s'applique à la prochaine exécution du batch.

---

### 7. Droits d'accès

| Action | Admin système | Directeur Finance | Membre Finance |
|---|:---:|:---:|:---:|
| **Natures** — consulter (référentiel, dropdowns) | ✅ | ✅ | ✅ *(tout utilisateur authentifié)* |
| **Natures** — créer, modifier | ✅ | ✅ | ✅ |
| **Natures** — supprimer | ✅ | ❌ | ❌ |
| **Natures** — exporter en PDF ou Excel | ✅ | ✅ | ✅ *(tout utilisateur authentifié)* |
| **Lignes générales** — consulter, créer, modifier, désactiver (dont sous-lignes) | ✅ | ✅ | ✅ |
| **Lignes générales** — supprimer | ✅ | ❌ | ❌ |
| **Lignes générales** — exporter en PDF ou Excel | ✅ | ✅ | ✅ |
| **Lignes spécifiques** — consulter, créer, modifier, désactiver | ✅ | ✅ | ✅ |
| **Lignes spécifiques** — supprimer | ✅ | ❌ | ❌ |
| **Lignes spécifiques** — exporter en PDF ou Excel | ✅ | ✅ | ✅ |
| **Configuration des seuils d'expiration** (alerte/avertissement) | ✅ | ❌ | ❌ |
| **Déclenchement manuel du batch de suivi des expirations** | ✅ | ❌ | ❌ |

Détail technique (endpoints, guards Angular, visibilité sidebar) : `docs/rbac/lignes.md`.

---

### 8. Audit

Les actions suivantes sont historisées avec l'auteur et la date, et restent consultables
ultérieurement pour toute vérification (aucun impact sur la consultation, qui n'est jamais
historisée) :

- **Nature de ligne fonctionnelle** : création, modification et suppression.
- **Ligne fonctionnelle générale** : création, modification (y compris désactivation et gestion des
  sous-lignes) et suppression.
- **Ligne fonctionnelle spécifique** : création, modification (y compris désactivation) et
  suppression.
- **Configuration des seuils d'expiration** : toute modification des seuils d'alerte/avertissement.

---

### 9. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- création, modification ou suppression d'une nature de ligne fonctionnelle ;
- création, modification, désactivation, suppression d'une ligne générale (y compris ajout/retrait
  de sous-lignes) ;
- création, modification, désactivation, suppression d'une ligne spécifique ;
- exécution du batch hebdomadaire de suivi des expirations (déclenchement, nombre de lignes
  traitées, notifications générées).

Les tentatives d'opérations invalides sont également journalisées comme anomalies gérées,
notamment :

- label ou code de nature déjà utilisé ;
- suppression d'une nature, d'une ligne générale ou spécifique encore référencée ou bloquée par une
  règle métier ;
- doublon détecté à la création ou modification d'une ligne (même banque/marché et même nature déjà
  active) ;
- tentative de gestion directe d'une sous-ligne (modification/désactivation hors de sa ligne mère).

---

### 10. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Comptes bancaires** | Chaque ligne générale est rattachée à une banque ; le plafond FC alimente le tableau de bord Finance. |
| **Marchés** | Les lignes générales (optionnellement) et les lignes spécifiques (obligatoirement) sont rattachées à un ou plusieurs marchés. |
| **Droits constatés / Factoring / Préfinancement** | Les opérations de ces modules s'imputent sur la ligne fonctionnelle spécifique du marché concerné et alimentent son suivi (débit/crédit/reste). |
| **Cautions** | La nature "Caution Administrative" structure ses lignes générales en ligne mère / sous-lignes. |

---

<a id="chap7"></a>

## Chapitre 7 — Module Leasing


> Source de vérité métier pour le module Leasing.

---

### 1. Périmètre du module

Le crédit-bail (leasing) est un produit bancaire par lequel la banque finance l'acquisition d'un bien (véhicule, matériel industriel, équipement informatique…) pour le compte d'un client, en partenariat avec un organisme de leasing spécialisé.

Ce module couvre l'intégralité du cycle de vie de ces contrats : de la signature jusqu'à la clôture (main levée), en passant par le suivi mensuel des échéances, le calcul des encours et la notification automatique de fin de contrat.

---

### 2. Définitions métier

**Organisme de leasing** : partenaire commercial de la banque qui fournit les biens en crédit-bail. Exemples : BMCI Leasing, CIH Leasing, Wafabail. Un organisme doit être enregistré dans le système avant de pouvoir signer un contrat.

**Contrat cadre** : accord commercial en vigueur entre la banque et un organisme de leasing pour une période donnée. Il fixe :
- le **plafond** : montant maximum que la banque peut engager avec cet organisme sur la période
- la **date de début et de fin** : la période de validité de l'accord
- le **statut** : ACTIF, EXPIRÉ ou ARCHIVÉ

Un organisme ne peut avoir qu'un seul contrat cadre ACTIF à la fois. Sans contrat cadre valide, aucun contrat de leasing ne peut être signé avec cet organisme.

> Analogie : le contrat cadre est l'accord-cadre entre deux entreprises. Les contrats de leasing individuels sont les commandes passées dans ce cadre.

**Contrat de leasing** : contrat individuel lié à un bien précis. Il est toujours rattaché à un organisme via son contrat cadre actif au moment de la signature. À la création, le système génère automatiquement le tableau d'amortissement complet.

**Tableau d'amortissement (plan d'échéances)** : liste de toutes les mensualités à payer mois par mois, plus une échéance finale correspondant à la valeur résiduelle. Généré automatiquement à la création du contrat.

**Valeur résiduelle** : montant que le client paie en fin de contrat pour lever l'option d'achat du bien. Toujours égale à **1% du montant d'achat TTC**. Ce calcul est automatique — la valeur saisie par l'utilisateur est ignorée.

**Phase** : tranche de loyer dans un contrat progressif ou dégressif. Chaque phase définit une durée (en mois) et un montant de mensualité.

**Échéance** : un mois de loyer à payer (ou la valeur résiduelle finale).

**Avance** : premier paiement facultatif d'un contrat, versé à la date de début. Elle est **comprise dans le prix d'achat TTC** (elle ne s'y ajoute pas) et **dans la durée du contrat** : elle occupe l'échéance n°1, et les mensualités commencent un mois plus tard. Elle est définie par le **chèque, la LCN, le virement national ou le prélèvement qui la règle**, choisi directement dans le contrat parmi ceux qui existent déjà (réglés ou en cours) : **le montant de l'avance est celui de ce moyen de paiement**.

**Endettement leasing** : ce que Staport doit encore sur l'ensemble de ses contrats de leasing, suivi mois par mois : il augmente du total de chaque nouveau contrat et diminue des échéances de chaque mois.

| Statut | Signification |
|--------|---------------|
| PRÉVU | Échéance non encore réglée |
| PAYÉ | Prélèvement effectué, intégré dans le rapprochement bancaire |

**Encours de leasing** : pour une banque donnée, somme totale des montants des échéances encore PRÉVUES sur tous les contrats actifs.

**Main levée** : clôture du contrat une fois toutes les échéances PAYÉES. Le contrat est alors archivé et reste consultable.

---

### 3. Cycle de vie complet

```
[1] Créer l'organisme de leasing
        ↓
[2] Créer un Contrat Cadre ACTIF pour cet organisme
    (plafond + dates de validité)
        ↓
[3] Signer un Contrat de leasing
    (organisme, banque de prélèvement, bien, montant, durée, type,
     avance éventuelle : choix du chèque / LCN / virement / prélèvement qui la règle)
    → Génération automatique du tableau d'amortissement
    → Génération automatique des commissions (si règle configurée)
        ↓
[4] Suivi mensuel des échéances
    → Chaque échéance est validée lors du rapprochement bancaire → statut PAYÉ
        ↓
[5] Toutes les échéances sont PAYÉES
    → Notification automatique chaque dimanche
    → Action manuelle : Main levée → contrat clôturé (archivé)
```

---

### 4. Types de contrats

| Type | Description | Contrainte |
|------|-------------|------------|
| LINÉAIRE | Loyer constant sur toute la durée. Une seule phase. | Une phase unique, durée = durée totale du contrat |
| PROGRESSIF | Loyers croissants par tranches (phases). | La somme des durées des phases doit être égale à la durée totale |
| DÉGRESSIF | Loyers décroissants par tranches. | La somme des durées des phases doit être égale à la durée totale |

#### Cycle de vie d'un contrat cadre

```
         Création
            ↓
          ACTIF  ──── (dateFin dépassée, détectée à la demande) ──→  EXPIRÉ
            │
            └──── (archivage manuel) ──→  ARCHIVÉ
```

- Un contrat cadre expiré est détecté au moment de la création d'un contrat leasing.
- Un contrat cadre archivé est mis hors service manuellement.
- Il n'y a pas de suppression : les contrats cadres sont conservés indéfiniment pour l'historique.

---

### 5. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|-------|-------------|
| Liste des contrats actifs | Vue principale, filtrable par banque, organisme, type, numéro |
| Création de contrat (wizard 6 étapes) | Guidage pas à pas : organisme → détails → banque → type → phases → récapitulatif |
| Détail d'un contrat | Informations du contrat + tableau d'amortissement paginé |
| Modification d'un contrat | Formulaire pré-rempli — bloqué si des échéances sont déjà PAYÉES |
| Contrats en attente de main levée | Contrats dont toutes les échéances sont PAYÉES |
| Archives | Contrats clôturés (main levée effectuée) |
| Organismes | Liste et gestion des partenaires |
| Contrats cadres | Tableau paginé des accords commerciaux par organisme, avec filtres et actions |
| Encours | Encours global de leasing par banque, filtrable par organisme et numéro. Export PDF disponible (nouveau, 23/07/2026). |
| Endettement leasing | Tableau mensuel du prélèvement, de l'investissement et de l'endettement leasing, sur une année ou une plage d'années. Export PDF ou Excel. |

#### Le wizard de création (6 étapes)

1. **Organisme** — choisir l'organisme partenaire
2. **Détails généraux** — numéro de contrat, bien financé, montant TTC, date de début
3. **Banque** — compte bancaire de prélèvement mensuel
4. **Type** — LINÉAIRE, PROGRESSIF ou DÉGRESSIF
5. **Phases** — définir les tranches de loyers selon le type
6. **Récapitulatif** — vérification avant validation

Le wizard conserve les données saisies si on revient en arrière.

À l'étape **Détails généraux**, une section **Avance (facultative)** permet de choisir le chèque, la LCN, le virement ou le prélèvement qui règle l'avance : on indique d'abord le type, puis on choisit le moyen de paiement dans une liste qui se charge au fil du défilement ; la zone de recherche en haut de la liste cherche par **numéro ou par montant**, ou par **libellé ou montant** pour un prélèvement, qui n'a pas de numéro (réglés ou en cours, hors ceux déjà utilisés pour l'avance d'un autre contrat). Le moyen retenu s'affiche avec son montant, qui devient l'avance.

Sur l'écran **Tableau d'amortissement**, un contrat avec avance affiche une carte **Avance** (lecture seule) : montant, date, et moyen de paiement (type, numéro, banque, bénéficiaire, statut). Pour changer de moyen de paiement, on modifie le contrat.

#### Export PDF

Les écrans **Organismes**, **Contrats cadres**, **Liste des contrats actifs**, **Contrats en
attente de main levée**, **Archives**, ainsi que le tableau d'amortissement d'un contrat,
disposent chacun d'un bouton **Exporter PDF**. Le document généré reprend l'intégralité des
résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page
affichée. L'export du tableau d'amortissement reprend également les totaux affichés à l'écran
(endettement, montant déjà payé, montant restant à payer).

---

### 6. Règles métier

#### Contrat cadre

1. Un organisme ne peut avoir qu'un seul contrat cadre ACTIF à la fois.
2. L'expiration est détectée en temps réel au moment de la création d'un contrat leasing : si la date de fin est dépassée, le contrat cadre passe automatiquement en EXPIRÉ et la création du contrat leasing est bloquée.
3. Aucun contrat cadre ne peut être supprimé — l'archivage est l'action de mise hors service.
4. L'organisme d'un contrat cadre ne peut pas être modifié après création.
5. Le plafond et les dates peuvent être modifiés à tout moment.

#### Contrat de leasing

6. La valeur résiduelle est toujours égale à 1% du montant d'achat TTC — calculée automatiquement.
7. Un contrat LINÉAIRE ne peut avoir qu'une seule phase, dont la durée doit être égale à la durée totale.
8. Pour PROGRESSIF et DÉGRESSIF, la somme des durées des phases doit être égale à la durée totale.
9. Les numéros de phase doivent être séquentiels depuis 1 et uniques par contrat.
10. Le tableau d'amortissement est généré automatiquement à la création.
11. La modification d'un contrat est bloquée si au moins une échéance est PAYÉE.
12. La suppression d'un contrat est bloquée si au moins une échéance est PAYÉE.
13. La clôture (main levée) est bloquée si au moins une échéance est encore PRÉVUE.

#### Échéances

14. La modification manuelle d'une échéance est bloquée si elle est au statut PAYÉ ; elle est réservée à l'administrateur système. Elle se fait sur une page dédiée (et non plus dans une fenêtre superposée au tableau d'amortissement), ouverte depuis le tableau d'amortissement du contrat ou depuis le Récapitulatif des États des encours (bouton Éditer, chapitre 31) ; à l'enregistrement ou à l'annulation, l'utilisateur revient à l'écran d'où il vient.
15. La validation d'une échéance (rapprochement) crée la transaction bancaire correspondante et passe l'échéance en PAYÉ.

#### Commissions

16. À la création du contrat (et lors de chaque modification régénérant les échéances), une commission est générée automatiquement par échéance, si une règle de commission est configurée pour la banque de prélèvement.
17. Si aucune règle n'existe pour la banque, aucune commission n'est créée et aucune erreur n'est déclenchée.
18. Lors de la régénération des échéances suite à une modification de contrat, les anciennes commissions sont supprimées avant qu'on en crée de nouvelles.
19. Chaque commission générée est **rattachée à son échéance**, et par elle à son contrat. Son libellé et son observation sont « Commission Prelevement Leasing », **sans numéro de contrat**. Ce rattachement ne change pas si l'on modifie la date de l'échéance ou le libellé de la commission. Il garantit une seule commission par échéance, et la suppression ou la régénération d'un contrat ne retire que les commissions rattachées à ses échéances. Une commission saisie à la main n'est rattachée à aucune échéance et n'est jamais supprimée avec un contrat. Les anciennes commissions générées dont la date correspondait à une échéance ont été rattachées et leur texte nettoyé ; les autres ont gardé leur libellé d'origine et ne sont rattachées à aucune échéance. Les transactions déjà validées conservent leur libellé. Les contrats 092212 et 092346 avaient une seconde série de commissions datée du 4 : les doublons encore prévus ont été supprimés et les commissions payées rattachées à leur échéance.

Reprise des données (07/12/2026) : quatre commissions payées de janvier 2026 (contrats 081449, 081566, 088061 et 081277) n'avaient pas de date d'opération ; elles ont reçu la date d'opération et de valeur de leur débit rapproché (06/01 et 26/01) et sont reliées à ce débit. Les commissions payées avant 2026 restent sans date d'opération : le premier rapprochement est celui de janvier 2026. De même, la commission de la première échéance du contrat 090693 (25/01, prélevée le 05/02/2026), qui avait disparu alors que la banque l'avait débitée, a été recréée et reliée à ce débit.

#### Avance

20. L'avance est facultative. Quand elle existe, elle est **strictement inférieure au prix d'achat TTC** (elle en fait partie) et le contrat dure **au moins 2 mois** (1 mois pour l'avance, au moins 1 pour les mensualités).
21. L'avance est l'**échéance n°1**, datée du jour de début du contrat. La première mensualité tombe un mois plus tard ; la valeur résiduelle reste l'échéance finale, et le nombre total de lignes du tableau d'amortissement ne change pas.
22. La durée du contrat **inclut** l'avance : la somme des durées des phases de mensualités doit être égale à la durée du contrat **moins un mois**.
23. La valeur résiduelle reste égale à 1 % du **prix d'achat complet**. L'avance est soumise à la TVA comme les mensualités. **Aucune commission de prélèvement** n'est générée pour l'avance.
24. L'endettement du contrat comprend l'avance (avance + mensualités + valeur résiduelle). Aucune contrainte n'est imposée sur son montant par rapport au prix d'achat : il en résulte du calcul.
25. L'avance est définie par un **chèque, une LCN, un virement national ou un prélèvement déjà créé**, de type décaissement, non annulé, **réglé ou en cours**, et qui ne règle pas déjà l'avance d'un autre contrat. Il se choisit dans le contrat (jamais depuis le moyen de paiement lui-même) et **son montant devient le montant de l'avance**.
26. L'avance est **représentée par son moyen de paiement** : elle suit son statut (PAYÉE quand il est réglé, ou payé pour un prélèvement, PRÉVUE sinon — jamais de statut à resynchroniser), elle ne se valide plus comme une échéance de loyer, et dans les encours et la trésorerie **seul le moyen de paiement figure** : l'avance n'est jamais comptée deux fois. Il n'existe **qu'une seule transaction bancaire, celle du moyen de paiement**.
27. Le **libellé et l'observation** de cette transaction (et du moyen de paiement) indiquent qu'il s'agit d'une avance réglée via ce moyen de paiement, et qu'elle représente l'échéance n°1 du contrat N° x. Si le moyen de paiement est encore en cours, la mention est déjà inscrite sur lui et se retrouve sur la transaction créée à sa validation.
28. Tant que le moyen de paiement n'est pas réglé, le contrat reste modifiable et on peut choisir un autre moyen : l'ancien retrouve ses textes d'origine. Si le moyen de paiement est annulé (ou supprimé, seul cas possible pour un prélèvement, qui ne s'annule pas), l'avance redevient une échéance à payer et réapparaît dans les encours de leasing. Dès qu'il est réglé, l'avance est payée et, comme toute échéance payée, elle verrouille la modification et la suppression du contrat (règles 11 et 12). La suppression d'un contrat retire la mention d'avance du moyen de paiement.
29. Les contrats déjà existants ne sont pas modifiés : la fonction d'avance ne s'applique qu'aux nouveaux contrats.
30. Une règle de commission leasing créée ou modifiée **après** la saisie d'un contrat ne s'applique pas d'elle-même aux échéances déjà générées. Un administrateur peut les rattraper depuis l'écran des règles de commission (« Appliquer aux échéances leasing existantes ») : la commission manquante est alors créée pour chaque échéance **prévue** (avance exclue), au montant de la règle en vigueur et à la date de l'échéance. Les échéances **payées** ne sont jamais touchées, une échéance qui a déjà sa commission est ignorée, et l'action peut être rejouée sans créer de doublon. Les banques sans règle leasing (AWB, CDM) ne reçoivent rien.

#### Endettement leasing

31. L'écran **Endettement leasing** présente, pour une année ou une plage d'années (de 2000 à 2100, année en cours par défaut), une ligne de cumul, une ligne par mois, puis une ligne de total. Il porte sur **tous les contrats enregistrés dans G-Banque**, clôturés compris, en dirhams TTC. Un contrat absent de G-Banque n'y figure pas.
32. **Prélèvement mensuel leasing** : somme des échéances de tous les contrats dont la date d'échéance tombe dans le mois, **payées ou non**.
33. **Investissement leasing** : pour les contrats dont la date de début tombe dans le mois, total de **toutes** leurs échéances (avance, mensualités et valeur résiduelle). Le contrat entier est donc compté le mois où il commence.
34. **Endettement leasing** = endettement du mois précédent − prélèvement du mois + investissement du mois. Le premier mois part de la ligne de cumul.
35. La ligne **Cumul**, en tête, donne la position au 31 décembre de l'année précédant la première année choisie, pour les contrats commencés à cette date : le prélèvement est la somme de leurs échéances **réglées** dont la date est passée, l'investissement est le total de toutes leurs échéances, l'endettement est la différence des deux. Une avance réglée par un chèque, une LCN, un virement ou un prélèvement compte comme réglée dès que ce moyen de paiement l'est (règle 26).
36. La ligne **Total** additionne les mois affichés, sans le cumul, pour le prélèvement et l'investissement. L'endettement ne s'additionne pas : sa case reste vide.
37. Conséquence des règles 32 et 35 : les mois déduisent toutes les échéances, le cumul seulement celles qui sont réglées. Si des échéances passées ou à venir ne sont pas réglées, le cumul d'une année peut donc être supérieur à l'endettement de décembre de cette même année affiché dans une période qui la contient. C'est notamment le cas quand la première année choisie est dans le futur.
38. Si aucun montant n'existe ni avant ni pendant la période, l'écran affiche « Aucun leasing sur cette période ».

#### Notification main levée

19. Chaque dimanche, le système détecte automatiquement les contrats dont toutes les échéances sont PAYÉES et envoie une notification pour déclencher la procédure de main levée.

---

### 7. Valeurs de configuration

| Paramètre | Valeur par défaut | Description |
|-----------|--------|-------------|
| Valeur résiduelle | **1% du montant TTC** | Calculée automatiquement — la valeur saisie par l'utilisateur est ignorée. Taux administrable par un administrateur système (écran Configuration leasing). |
| Taux TVA | **20%** | Appliqué dans le calcul HT/TVA des échéances. Taux administrable par un administrateur système (écran Configuration leasing). |
| Fréquence du job main levée | **Chaque dimanche à 14h00** | Détection automatique des contrats prêts pour main levée |
| Seuil d'alerte court terme | **7 jours** | Fenêtre de la métrique de suivi "échéances à venir à court terme". Administrable par un administrateur système (écran Configuration leasing). |
| Seuil d'alerte long terme | **30 jours** | Fenêtre de la métrique de suivi "échéances à venir à long terme". Administrable par un administrateur système (écran Configuration leasing). |

La valeur résiduelle, le taux de TVA et les deux seuils d'alerte ne sont plus des valeurs figées : un administrateur système peut les faire évoluer à tout moment depuis l'écran d'administration dédié, sans intervention technique. Toute modification de la valeur résiduelle ou du taux de TVA s'applique aux contrats créés ou modifiés après le changement — les contrats déjà signés ne sont pas recalculés rétroactivement. Le changement des seuils d'alerte s'applique immédiatement aux métriques de suivi.

---

### 8. Droits d'accès

| Action | Admin système | Directeur Finance | Membre Finance |
|--------|:---:|:---:|:---:|
| **Organismes** — créer, modifier | ✅ | ✅ | ✅ |
| **Organismes** — supprimer | ✅ | ❌ | ❌ |
| **Contrats cadres** — consulter | ✅ | ✅ | ✅ |
| **Contrats cadres** — créer, modifier, archiver | ✅ | ✅ | ✅ |
| **Contrats leasing** — créer, modifier | ✅ | ✅ | ✅ |
| **Contrats leasing** — supprimer | ✅ | ❌ | ❌ |
| **Contrats leasing** — clôturer (main levée) | ✅ | ✅ | ✅ |
| **Échéances** — consulter, valider (rapprochement) | ✅ | ✅ | ✅ |
| **Avance** — choisir le chèque, la LCN, le virement ou le prélèvement qui la règle (dans le contrat) | ✅ | ✅ | ✅ |
| **Échéances** — modifier manuellement | ✅ | ❌ | ❌ |
| **Batch main levée** — déclencher manuellement | ✅ | ❌ | ❌ |
| **Configuration leasing** — consulter, modifier | ✅ | ❌ | ❌ |
| **Endettement leasing** — consulter, exporter en PDF ou Excel | ✅ | ✅ | ✅ |
| **Export PDF ou Excel** (organismes, contrats cadres, contrats ; PDF du tableau d'amortissement) | ✅ | ✅ | ✅ |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 9. Audit

Les actions suivantes sont historisées avec l'auteur et la date, et restent consultables ultérieurement pour toute vérification :

- création, modification ou suppression d'un organisme de leasing ;
- création, modification ou archivage d'un contrat cadre ;
- création, modification, suppression ou clôture (main levée) d'un contrat de leasing ;
- modification d'une échéance ;
- modification de la configuration leasing (valeur résiduelle, taux de TVA).

La consultation seule (listes, tableau d'amortissement, encours, export PDF) n'est pas historisée.

---

### 10. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- création, modification, archivage ou suppression réussie d'un organisme, d'un contrat cadre, d'un contrat de leasing ou d'une échéance ;
- déclenchement, progression et fin du job hebdomadaire de détection des mains levées, avec le nombre de contrats traités ;
- envoi (réussi ou échoué) des notifications de main levée et des emails d'alerte en cas d'échec du job.

Les tentatives d'opérations invalides sont également journalisées comme anomalies gérées, notamment :

- création d'un contrat cadre alors qu'un contrat cadre ACTIF existe déjà pour l'organisme ;
- signature d'un contrat de leasing avec un contrat cadre expiré ;
- modification ou suppression d'un contrat, ou modification d'une échéance, alors que des échéances sont déjà payées ;
- suppression d'un organisme encore lié à des contrats cadres existants ;
- clôture (main levée) d'un contrat dont des échéances restent encore prévues.

---

### 11. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque contrat leasing désigne une banque de prélèvement mensuel. |
| **Commission** | À la création de chaque échéance, le système consulte les règles de commission configurées et génère automatiquement les commissions applicables. |
| **Rapprochement** | La validation d'une échéance crée une transaction bancaire dans le rapprochement mensuel de la banque de prélèvement. |
| **Notifications** | Le job du dimanche envoie une alerte pour chaque contrat dont toutes les échéances sont PAYÉES. |

---

Au-delà des produits financiers génériques, l'activité de Staport en tant qu'entreprise de BTP s'organise autour de marchés — des contrats de travaux, chacun avec ses propres financements, garanties et règlements. Le chapitre suivant introduit le marché comme notion pivot, puis les modules satellites qui s'y rattachent directement.

# Marchés et satellites

---

<a id="chap8"></a>

## Chapitre 8 — Module Marchés


> Source de vérité métier pour le module Marchés.

---

### 1. Périmètre du module

Un marché désigne un contrat conclu entre Staport (entreprise de BTP) et un maître d'ouvrage pour
la réalisation de travaux, rattaché à une banque. Ce module couvre la gestion complète des
marchés : création, modification, consultation, archivage et suppression, ainsi que la
consultation des lignes fonctionnelles (générales et spécifiques) rattachées à chaque marché.

Le marché est une notion pivot du système : il est référencé par les modules Préfinancements,
Droits constatés, Factoring, Décomptes, Cautions, ainsi que par le calcul automatique des agios et
le calcul d'encours des lignes fonctionnelles.

---

### 2. Définitions métier

**Marché** : contrat BTP identifié par un numéro unique (`numero`), rattaché à une banque, avec un
nom, un montant, un maître d'ouvrage, et deux dates optionnelles (début et achèvement des
travaux).

**Numéro de marché** : identifiant métier unique — deux marchés ne peuvent jamais porter le même
numéro, y compris après modification d'un marché existant.

**Maître d'ouvrage** : entité (cliente) pour le compte de laquelle les travaux du marché sont
réalisés.

**Dates de travaux** : la date de début et la date d'achèvement des travaux sont toutes deux
optionnelles. Si les deux sont renseignées, la date d'achèvement ne peut pas être antérieure à la
date de début.

| Statut (`actif`) | Signification |
|---|---|
| `true`  | Marché actif — pris en compte dans tous les calculs financiers (agios, encours) |
| `false` | Marché archivé — exclu définitivement de tous les calculs financiers, mais reste consultable et son historique n'est pas modifié |

**Archivage** : action manuelle et réversible (via désarchivage) qui n'a aucun effet rétroactif
sur l'historique déjà généré, mais exclut le marché de tout calcul futur dès qu'elle est
appliquée — même si le marché conserve un solde non nul. L'archivage n'est pas dérivé
automatiquement de la date d'achèvement des travaux : c'est une décision explicite de l'équipe
Finance.

---

### 3. Cycle de vie complet

```
[1] Créer le marché
    (banque, numéro, nom, montant, maître d'ouvrage, dates de travaux [optionnelles])
        ↓
[2] Suivi — le marché est pris en compte dans les calculs d'agios et d'encours des lignes
    fonctionnelles auxquelles il est rattaché
        ↓
[3a] Archivage                              [3b] Suppression définitive
    → Exclusion définitive des calculs           → Uniquement si aucune donnée financière
      futurs, historique conservé,                  n'est rattachée (décomptes, préfinancements,
      marché toujours consultable                    droits constatés, factorings, lignes
        ↓                                            spécifiques) — sinon utiliser l'archivage
    [4] Désarchivage possible à tout moment
        → Le marché redevient pris en compte
          dans les calculs futurs
```

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|---|---|
| Liste des marchés | Vue principale, filtrable par numéro, nom, maître d'ouvrage, banque, statut (Actifs / Archivés / Tous) et par période (date de début et date d'achèvement des travaux, indépendamment l'une de l'autre, via un panneau "Période" séparé). Le tableau présente l'identifiant, le numéro, le nom, le montant, le maître d'ouvrage, la banque, les deux dates et le statut ; chaque colonne peut être triée et l'affichage comporte 3, 5, 10, 25 ou 50 marchés par page. |
| Création / modification d'un marché | Formulaire — banque, numéro, nom, montant, maître d'ouvrage, dates de travaux |
| Lignes rattachées à un marché | Vue en deux onglets (lignes spécifiques / lignes générales) listant les lignes fonctionnelles rattachées au marché, avec accès direct au détail de suivi de chacune |

#### Actions disponibles

- **Créer** un marché.
- **Rechercher et filtrer** la liste par numéro, nom, maître d'ouvrage, banque ou statut ; filtrer
  séparément les périodes de début et d'achèvement des travaux. Les filtres de texte s'appliquent
  automatiquement après la saisie. **Réinitialiser** efface tous les critères. Si aucun marché ne
  correspond, un message propose aussi d'effacer les filtres.
- **Trier** les résultats en cliquant sur l'en-tête d'une colonne ; choisir 3, 5, 10, 25 ou 50 marchés par
  page et naviguer entre les pages de résultats.
- **Modifier** un marché (tous les champs, y compris la banque et le numéro).
- **Archiver** un marché actif : il devient invisible pour les calculs futurs mais reste
  consultable.
- **Désarchiver** un marché archivé : il redevient pris en compte dans les calculs futurs.
- **Consulter les lignes fonctionnelles** (générales et spécifiques) rattachées à un marché.
- **Supprimer** définitivement un marché — réservée à l'administrateur système, et uniquement si
  aucune donnée financière n'y est rattachée.
- **Exporter la liste** : bouton **Exporter** (Excel et choix des colonnes depuis le 01/12/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure parmi numéro, nom, montant, maître d'ouvrage, banque, début des travaux, fin des travaux, **décomptes encaissés** (somme des décomptes du marché au statut Payé ; depuis le 02/12/2026) et statut (Actif / Archivé) (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous la colonne Montant si elle est retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). Les filtres pris en compte sont ceux de l'écran : numéro, nom, maître d'ouvrage, banque, statut, période sur les dates de début et d'achèvement des travaux.
- **Export global** : bouton distinct, à côté de **Exporter** ; une info-bulle rappelle ce que fait chacun des deux boutons.
  - Un document PDF unique qui ignore les filtres. Il s'ouvre sur un **sommaire** (une ligne par
    marché actif : numéro, nom, banque, montant du marché, reste à payer en préfinancement, en droits
    constatés et en factoring — reste à payer = déblocages moins remboursements, tous statuts compris ; un
    reste nul s'affiche « — » — et les **décomptes encaissés** (somme des décomptes au statut Payé ; depuis le
    02/12/2026) et le **reste à encaisser** (montant du marché moins les décomptes encaissés, c'est-à-dire
    au statut Payé — un décompte Prévu reste à encaisser ; vert s'il est positif, rouge s'il est négatif,
    « — » s'il est nul ; depuis le 03/12/2026), avec une ligne TOTAL), puis reprend le **dossier de chacun des marchés actifs**, par numéro
    de marché, chaque dossier commençant sur une nouvelle page. Les marchés archivés n'y figurent pas.
- **Exporter le dossier PDF d'un marché** : un seul document regroupe tout ce que G-Banque sait du
  marché. Depuis le 02/12/2026, la fiche du marché et les sections s'enchaînent sans saut de page (une
  section qui ne trouve plus la place de son intitulé et de ses premières lignes commence sur la page suivante) :
  1. **Fiche du marché** — compacte, sur deux colonnes : numéro, nom, maître d'ouvrage, banque, montant,
     dates de début et d'achèvement des travaux, statut (actif ou archivé) ;
  2. **Préfinancements** ;
  3. **Droits constatés** ;
  4. **Factoring** — ces trois sections présentent les opérations du marché classées par date de
     valeur (à date égale, le déblocage avant le remboursement), avec les colonnes banque, type,
     débit (remboursements), crédit (déblocages), date de valeur, date d'émission et statut, puis une
     ligne de totaux : somme des débits, somme des crédits et reste à payer (crédits moins débits),
     tous statuts compris ;
  5. **Décomptes** — libellé, observation, banque d'encaissement, montant, dates d'émission,
     d'opération et de valeur, statut, puis le total des montants.

  Une section qui ne contient aucune donnée pour le marché est omise : le document ne présente jamais
  de tableau vide (la fiche du marché est toujours présente). Mise en forme : charte commune (chapitre 34). Le dossier se télécharge depuis la liste des
  marchés (icône PDF de la ligne) et depuis la page de modification d'un marché ; il ignore les filtres de la liste.

---

### 5. Règles métier

1. Le numéro de marché est unique — vérifié à la création et à la modification (un marché ne peut
   pas se voir refuser sa propre valeur inchangée lors d'une modification).
2. Le montant doit être strictement supérieur à zéro.
3. Si les deux dates de travaux sont renseignées, la date d'achèvement ne peut pas être antérieure
   à la date de début.
4. Un marché archivé (`actif = false`) est exclu définitivement des calculs d'agios et d'encours
   des lignes fonctionnelles, même s'il conserve un solde non nul — aucune exception pour les
   marchés soldés.
5. Un marché archivé est également exclu des écrans de suivi (préfinancement, droits constatés,
   factoring) consultés depuis une ligne fonctionnelle — mêmes règles que le calcul d'encours.
6. La suppression définitive d'un marché est interdite s'il a des décomptes, préfinancements,
   droits constatés, factorings ou lignes fonctionnelles spécifiques rattachés — ces données
   seraient sinon supprimées en cascade avec le marché, détruisant un historique financier réel.
   Dans ce cas, utiliser l'archivage à la place.
7. L'archivage n'a aucun effet rétroactif : les calculs déjà effectués avant l'archivage ne sont
   jamais recalculés ou modifiés.
8. La liste des marchés affiche, sous le montant d'un marché, un avertissement « Dépassement : X DH »
   quand les remboursements payés de ses préfinancements, droits constatés et factorings excèdent leurs
   déblocages payés (somme des excédents source par source, GBAN-40). Il est calculé à l'affichage, jamais stocké.

---

### 6. Droits d'accès

| Action | Admin système | Directeur Finance | Membre Finance |
|---|:---:|:---:|:---:|
| Consulter un marché ou la liste | ✅ | ✅ | ✅ |
| Créer, modifier un marché | ✅ | ✅ | ✅ |
| Archiver, désarchiver un marché | ✅ | ✅ | ✅ |
| Consulter les lignes rattachées à un marché | ✅ | ✅ | ✅ |
| Supprimer définitivement un marché | ✅ | ❌ | ❌ |
| Exporter la liste des marchés (PDF ou Excel, colonnes au choix) | ✅ | ✅ | ✅ |
| Exporter le PDF global (sommaire + dossiers des marchés actifs) | ✅ | ✅ | ✅ |
| Exporter le dossier PDF d'un marché | ✅ | ✅ | ✅ |

---

### 7. Audit

Les actions suivantes sont historisées avec l'auteur et la date, et restent consultables
ultérieurement pour toute vérification :

- création, modification ou suppression d'un marché ;
- archivage ou désarchivage d'un marché.

La consultation seule (liste, détail, lignes rattachées) n'est pas historisée.

---

### 8. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- création, modification, suppression, archivage ou désarchivage réussie d'un marché.

Les tentatives d'opérations invalides sont également journalisées comme anomalies gérées,
notamment :

- création ou modification d'un marché avec un numéro déjà utilisé par un autre marché ;
- date d'achèvement des travaux antérieure à la date de début ;
- suppression définitive refusée en raison de données financières rattachées.

---

### 9. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Comptes bancaires** | Chaque marché est rattaché à une banque. |
| **Lignes fonctionnelles (générales et spécifiques)** | Un marché peut être rattaché à une ou plusieurs lignes fonctionnelles ; son statut d'archivage détermine son inclusion dans le calcul d'encours de ces lignes. |
| **Préfinancements, Droits constatés, Factoring, Décomptes** | Chaque opération de ces modules est rattachée à un marché ; ces données bloquent la suppression définitive du marché. |
| **Cautions** | Une caution peut être rattachée à un marché (facultatif). |
| **Agios (calcul automatique)** | Les calculateurs Préfinancement, Droits constatés et Factoring parcourent les marchés actifs d'une banque pour reconstituer l'encours servant au calcul des agios. |

---

<a id="chap9"></a>

## Chapitre 9 — Module Caution


> Source de vérité métier pour le module Caution.

### Organisation du module et accès

Tout ce qui concerne la caution est regroupé dans le menu sous un seul élément **« Les Cautions »**,
avec cinq sous-éléments : **Demandes de caution**, **Liste des cautions**, **Commissions sur cautions**,
**TVA sur cautions** et **Paramètres** (GBAN-83 : les modèles standards et les règles de commission sur
cautions sont des onglets de « Paramètres » ; ils n'ont plus d'entrée de menu propre).

Le module est partagé entre le département **Finance** et le département **Marchés** (membres et
directeurs des deux départements) : demandes, cautions et modèles standards sont accessibles aux deux.
Les écrans **Commissions sur cautions** et **TVA sur cautions**, ainsi que la génération manuelle des
commissions, restent réservés à Finance. Les suppressions définitives (demande, modèle, caution)
restent réservées à l'administrateur système.

Les demandes et les modèles standards suivent le même fonctionnement que les cautions : chaque écran
est une **liste** portant un bouton d'ajout ; ce bouton, comme le lien **Modifier** d'une ligne, ouvre
une **page de formulaire** dédiée (ajout ou modification). Il n'existe pas d'entrée de menu
« nouvelle demande » : l'ajout se fait toujours depuis la liste.

### Dépôt d'une demande interne — première étape

Un membre (ou directeur) du département Marchés ou Finance peut déposer une demande interne de caution dans G-Banque. Le contexte de la demande découle de la nature de la caution : une **caution provisoire** accompagne un appel d’offres, dont les informations sont saisies manuellement ; une **caution diverse** se rattache à un **fournisseur**, saisi en texte libre, sans marché ni appel d’offres (G-Banque ne gère pas encore de référentiel des fournisseurs ; décision HMAYDA du 03/12/2026) ; toute **autre nature** (définitive, restitution d’avance, retenue de garantie) se rattache à un marché acquis, que l’utilisateur choisit parmi les marchés actifs enregistrés dans G-Banque et dont les données de référence sont reprises dans la demande. Le contexte n’est donc jamais saisi à part. La banque n’est pas choisie à cette étape : la Direction financière la choisit au moment de sa validation (voir « Circuit de validation »).

Les champs obligatoires sont :

| Information | Utilité |
|---|---|
| Nature de la caution | Cinq natures : provisoire, définitive, restitution d’avance, retenue de garantie, diverse. Détermine le contexte : provisoire = appel d'offres (données saisies), diverse = fournisseur (saisi en texte libre), autre nature = marché acquis (sélection dans G-Banque). |
| Fournisseur (caution diverse uniquement) | Nom du fournisseur concerné, en texte libre (255 caractères au plus). Obligatoire pour une caution diverse ; sans objet pour toute autre nature (il est effacé si l'on change de nature). |
| Référence et nom (ou objet) | Permettent d'identifier le dossier concerné. Pour un appel d'offres, on parle de **numéro** et d'**objet** de l'appel d'offres ; pour un marché acquis, de **numéro** et de nom du marché (même terme que dans les cautions) ; pour une caution diverse, de **référence** et d'**objet**. |
| Budget (appel d'offres) ou montant du marché (marché acquis) | Montant déclaré par Marchés pour ce dossier : le budget de l'appel d'offres, ou le montant du marché acquis. Sans objet pour une caution diverse, qui n'a ni marché ni budget. |
| Ville d'exécution | Ville où les travaux seront exécutés. Obligatoire pour tous les types de demande. |
| Date d'ouverture (appel d'offres uniquement) | Date limite d'acceptation des candidatures pour cet appel d'offres. Obligatoire pour une caution provisoire ; sans objet pour un marché acquis comme pour une caution diverse. |
| Montant de la caution | Décrit la garantie demandée (la nature est choisie à la première étape). |
| Maître d'ouvrage / bénéficiaire | Identifie l'organisme qui recevra la caution (« Bénéficiaire » pour une caution diverse). |
| Mode de dépôt | Indique comment la demande parviendra à la banque : **électronique** (Marchés la dépose sur le portail des marchés publics) ou **physique** (le coursier dépose la demande papier à la banque). Choisi pour **chaque demande**, sans valeur proposée par défaut (décision du 25/11/2026, GBAN-73). Il est modifiable tant que la demande peut l'être (voir « Modifier ou supprimer une demande »). Il aiguille la demande après la validation de la Direction financière : dépôt physique → « À récupérer par secrétariat », dépôt électronique → « À déposer sur le portail » (voir « Circuit de validation »). |
| Date souhaitée de réception | Indique quand Marchés souhaite recevoir la caution. La date ne peut pas être passée et, pour un appel d'offres, elle doit être **antérieure à la date d'ouverture** (le jour même est refusé) : la caution doit arriver avant l'ouverture pour que le dossier puisse être soumis. Pour un appel d'offres, elle est proposée automatiquement selon la règle des jours ouvrés (voir « Date souhaitée : règle des jours ouvrés ») tant que l'utilisateur ne l'a pas saisie lui-même ; elle reste modifiable. |

Le système enregistre l'auteur et l'heure du dépôt au statut **À valider DT**. Les demandes sont consultables dans les vues Tableau et Kanban. **Fiche d'une demande** (05/12/2026) : un clic sur une ligne du tableau ou une carte du Kanban ouvre, dans une fenêtre, tout le détail de la demande (appel d'offres ou marché, échéances avec le compte à rebours, caution, et circuit : dépôt, validation DT, validation DAF et banque, refus et motif, avec l'auteur et l'heure de chaque étape). La fiche est en lecture seule ; elle permet d'imprimer la demande et, tant qu'elle est « À valider DT », d'ouvrir le formulaire de modification. Elle remplace le détail qui se dépliait sous la ligne. **Indicateurs par état (GBAN-86, 26/11/2026)** : le nombre de demandes dans chaque état du circuit (À valider DT, À valider DAF, À récupérer par secrétariat, À déposer sur le portail, Refusée) ne figure plus en tête de la liste des demandes. Il est présenté sur le **tableau de bord Marchés**, avec une carte par état qui rappelle ce qui reste à faire, et sur le **tableau de bord Finance** sous la forme d'un **bandeau d'une seule ligne**, placé sous la barre d'outils et au-dessus des cartes banques, qui restent l'information principale de la Finance : une pastille par état avec son nombre (grisée à zéro), ce qui reste à faire au survol. Cliquer sur une carte ou une pastille ouvre la liste des demandes filtrée sur cet état ; le titre « Demandes de caution » du bandeau ouvre la liste complète. Le tableau de bord Marchés est la page d'accueil des membres et directeurs Marchés ; un collaborateur à la fois Finance et Marchés, comme l'administrateur système, arrive sur le tableau de bord Finance. En haut de la liste, une **frise du circuit** (GBAN-78) présente les étapes dans l'ordre : Toutes, 1 À valider DT, 2 À valider DAF, 3 À récupérer par secrétariat ou À déposer sur le portail, puis Refusées, chacune avec son nombre de demandes ; cliquer sur une étape filtre le tableau sur cet état (elle remplace l'ancienne liste déroulante « État »). La page utilise toute la largeur de l'écran. Le Kanban présente une colonne par état du circuit ; aucun glisser-déposer ne change le statut (il change à chaque validation ou refus, voir « Circuit de validation »). L’émission de la caution dans le module Caution n’est pas encore intégrée au circuit.

**Document interne (PDF) et sélection groupée** (décision HMAYDA du 03/12/2026). Toute demande s'imprime **à tout moment, quel que soit son état** : le document est un **PDF généré par le serveur** à chaque téléchargement, avec l’en-tête et le pied de page de Staport, à partir de l'état actuel des demandes ; **rien n'est enregistré** (il n'existe plus de « suivi de signature » ni de regroupement à défaire). Pour une seule demande, c'est un **formulaire détaillé** : contexte (appel d'offres, marché ou fournisseur), caution demandée (nature, montant, date souhaitée, modèle, mode de dépôt, banque émettrice — « Choisie par la Direction financière lors de sa validation » tant qu'elle ne l'est pas —, auteur et date de la demande), puis deux cadres **Direction technique (DT)** et **Direction financière (DAF)**. Pour plusieurs demandes, c'est **un seul tableau** : une ligne par demande et une colonne par information (référence DC-n, numéro, objet avec la ville et, pour une caution diverse, le fournisseur, nature, montant, date d'ouverture — « — » quand elle n'existe pas —, date souhaitée, mode de dépôt, banque, validation DT, validation DAF), le total des montants et, s'il y a des refus, la liste des **motifs de refus**. Une validation acquise s'imprime comme un **cachet électronique** : « Validée électroniquement par [utilisateur] le [date] à [heure] » (le cadre DAF ajoute la banque choisie) ; une validation attendue reste « En attente » ; un refus porte son auteur, sa date et son motif ; le cadre DAF d'une demande refusée par la DT est « sans objet ». Il n'y a ni signature manuscrite ni certificat légal (décision du 25/11/2026). Le document porte la mention « Document interne G-Banque — ne pas transmettre à la banque » : il **reste interne** et n'est jamais joint au courrier envoyé à la banque. Pour plusieurs demandes, la liste propose des cases à cocher dans la vue Tableau comme dans la vue Kanban, **sur toute demande, quel que soit son état** (la sélection est conservée d'une page à l'autre ; une case en tête de colonne coche toute la page ou toute la colonne), puis une barre d'action propose **Imprimer (PDF)** ; l'impression ne change pas la sélection. 50 demandes au maximum par document. Après un import Excel, un bouton imprime d'un coup toutes les demandes créées.

**Date souhaitée : règle des jours ouvrés** (décision HMAYDA du 26/11/2026, GBAN-80). La date souhaitée proposée pour un appel d'offres est la **date d'ouverture moins N jours ouvrés**. N est le **délai avant l'ouverture** fixé dans « Les Cautions › Paramètres » : **3 jours ouvrés** au départ, de 1 à 30, modifiable par l'administrateur système seul. Les jours ouvrés vont du lundi au vendredi, hors jours fériés : les samedis, les dimanches et les jours fériés ne comptent pas (voir « Jours fériés », GBAN-82). Exemple avec 3 jours : ouverture le mardi 08/12/2026 → date proposée le jeudi 03/12/2026 ; ouverture le lundi 14/12/2026 → mercredi 09/12/2026.
- **Trop tard pour respecter le délai** : si ouverture moins N jours ouvrés est déjà passée, la date proposée est le **prochain jour ouvré après aujourd'hui**, sans dépasser la **veille ouvrée de l'ouverture**, et jamais avant aujourd'hui (exemple, le jeudi 26/11/2026 : ouverture le lundi 30/11 → vendredi 27/11 ; ouverture le vendredi 27/11 → jeudi 26/11). La demande est alors signalée **urgente** ; sa création reste permise.
- **Urgence** : une demande est urgente quand sa date souhaitée tombe après « ouverture moins N jours ouvrés ». L'urgence se déduit toujours des dates et du délai en vigueur : elle n'est pas enregistrée avec la demande. Le formulaire l'indique au moment où la date est proposée (« Délai de N jours ouvrés impossible : demande urgente. ») ; l'import Excel l'indique par un avertissement non bloquant à l'étape « Contrôler », puis par la mention « urgent » et la note de la date souhaitée à l'étape « Compléter ». Les listes affichent, elles, l'urgence de l'ouverture (voir « Compte à rebours et tri des listes »).
- **Changement du délai** : il vaut pour les dates proposées ensuite ; les dates souhaitées déjà enregistrées ne changent pas.
- La date proposée n'est qu'une proposition : une date saisie par l'utilisateur n'est jamais remplacée, et une demande en modification garde sa date.
- La date proposée est calculée par G-Banque à un seul endroit pour le formulaire, l'import Excel et l'exemple du fichier modèle : tous suivent la même règle.

**Paramètres des cautions** (GBAN-80). La page « Les Cautions › Paramètres » réunit les réglages du domaine Caution. Elle est visible de tous les utilisateurs du module Caution (Finance et Marchés) ; chaque section n'est modifiable que par l'administrateur système, les autres utilisateurs la voient en lecture seule. Chaque modification est tracée (auteur, date, ancienne et nouvelle valeur). Depuis GBAN-83 (30/11/2026), la page est organisée en **quatre onglets** :
- **Délai et jours fériés** : délai avant l'ouverture (ci-dessus), jours non ouvrés et fêtes de chaque année (ci-dessous) ;
- **Commissions** : taux de TVA des commissions et règles de commission par banque (voir « Valeurs de configuration ») ;
- **Courrier aux banques** : adresses en copie et adresses e-mail de chaque banque (voir « Courrier à la banque ») ;
- **Modèles standards** : le référentiel des modèles de caution des banques (voir « Modèles standards de caution »).

Le premier onglet s'ouvre par défaut. Les anciennes adresses des écrans « Modèles standards » et « Commissions sur cautions » (administration) ouvrent directement l'onglet correspondant. Deux exceptions à la règle « seul l'administrateur système modifie » : les adresses e-mail des banques (modifiables aussi par Finance) et les modèles standards (voir leur section). Le circuit sans papier n'a pas de signature à paramétrer : chaque validation porte le nom de l'utilisateur qui l'a faite.

**Jours fériés** (GBAN-82, décisions HMAYDA du 30/11/2026). Les jours fériés sont exclus des jours ouvrés, comme les samedis et dimanches, partout où la règle des jours ouvrés s'applique : date souhaitée proposée (formulaire, import Excel, exemple du fichier modèle), urgence d'une demande et seuil « urgent » du compte à rebours. Ils proviennent de trois sources :
- **Fêtes civiles** : 11 fêtes à date fixe, connues d'office chaque année (statut « Automatique ») : Nouvel an (1er janvier), Manifeste de l'indépendance (11 janvier), Nouvel an amazigh (14 janvier), Fête du travail (1er mai), Fête du Trône (30 juillet), Allégeance d'Oued Ed-Dahab (14 août), Révolution du Roi et du Peuple (20 août), Fête de la jeunesse (21 août), Fête de l'unité (31 octobre), Marche verte (6 novembre), Fête de l'indépendance (18 novembre). Chacune dure un jour.
- **Fêtes religieuses** : Aïd Al Fitr (1er Chawwal, 2 jours), Aïd Al Adha (10 Dhou al-Hijja, 2 jours), 1er Moharram (1 jour), Aïd Al Mawlid (12 Rabi' al-Awwal, 2 jours). Leur date est **estimée** d'après le calendrier hégirien (calendrier Umm al-Qura, calculé par l'application sans connexion extérieure) et porte le statut « Estimée » ; exemple : Aïd Al Fitr 2027 estimé les 09 et 10/03/2027. L'administrateur système **confirme ou corrige** le premier jour dès l'annonce officielle du ministère des Habous : la date porte alors le statut « Confirmée », remplace l'estimation pour cette année de l'hégire et reste modifiable. Les jours suivants de la fête suivent le premier jour (exemple : premier jour confirmé le 10/03/2027 → fériés les 10 et 11/03/2027).
- **Jours ajoutés** : l'administrateur peut ajouter un jour férié ponctuel (pont, jour décrété), avec une date et un libellé (120 caractères au plus) ; il porte le statut « Ajouté » et peut être retiré. Une même date ne peut être ajoutée qu'une fois.

Un jour férié qui tombe un samedi ou un dimanche **n'est pas reporté** : il est sans effet sur le calcul. Une fête civile et une fête religieuse peuvent tomber le même jour (exemple : 14/08/2027) ; ce jour ne compte qu'une fois.

**Fêtes de chaque année.** L'administrateur règle, pour chaque fête, si elle s'applique (case « Appliquée ») et, pour une fête religieuse, son nombre de jours (de 1 à 5) ; la durée d'une fête civile reste d'un jour. Ces réglages s'appliquent **dès l'enregistrement, à toutes les années**, passées comme futures : décocher une fête la retire immédiatement du calcul.

**Recalcul des demandes « À valider DT ».** Contrairement au délai avant l'ouverture (dont un changement ne vaut que pour les dates proposées ensuite), **toute modification des jours fériés** (confirmation ou correction d'une date, ajout ou retrait d'un jour, réglage des fêtes) **recalcule la date souhaitée de toutes les demandes au statut « À valider DT »**, y compris celles dont la date avait été saisie à la main, puis leur compte à rebours et leur urgence. Seul ce statut est recalculé, parce que la demande n'est pas encore validée : dès que la DT l'a validée (ou refusée), la demande garde la date avec laquelle elle a été validée, qui ne doit plus changer. Seules les demandes dont la date d'ouverture est **postérieure à aujourd'hui** sont recalculées ; une demande dont l'ouverture est aujourd'hui ou passée garde sa date. La nouvelle date suit la règle des jours ouvrés avec le délai en vigueur (y compris le cas « trop tard », qui propose le prochain jour ouvré). Le recalcul est **automatique et immédiat** (décision HMAYDA du 30/11/2026, GBAN-89) : il n'y a ni aperçu ni seconde confirmation ; l'enregistrement de la modification recalcule aussitôt les demandes. L'application affiche ensuite le résultat : la liste des demandes dont la date souhaitée a changé (référence, ouverture, ancienne et nouvelle date), ou le message « Jours non ouvrés enregistrés : aucune date souhaitée ne change. » quand aucune ne change. Les demandes dont la date ne change pas ne sont pas listées. Chaque modification des jours fériés est tracée (auteur, date, ancienne et nouvelle valeur).

**Enregistrement annuel des jours non ouvrés** (GBAN-89, décisions HMAYDA du 30/11/2026). Les jours non ouvrés (samedis, dimanches et jours fériés) sont **enregistrés une fois par an**, pour **l'année en cours et l'année suivante** : ils ne sont pas ajoutés au fil des demandes. Une tâche automatique s'exécute **chaque 1er janvier à 00h05** et enregistre l'année qui commence et la suivante. Si l'application était arrêtée le 1er janvier (ou à sa première mise en service), l'année manquante est enregistrée dès le démarrage suivant. Toute modification des jours fériés par l'administrateur (confirmation d'une date, ajout ou retrait d'un jour, réglage des fêtes) réenregistre aussitôt les années déjà enregistrées, puis recalcule les demandes « À valider DT » (ci-dessus). Les jours ouvrés (date souhaitée, urgence, compte à rebours) se calculent à partir des jours enregistrés ; pour une date au-delà de l'année suivante (ouverture lointaine), les jours fériés sont calculés selon les mêmes règles, sans être enregistrés.

**Consultation.** La section « Jours non ouvrés » de l'onglet « Délai et jours fériés » affiche, pour l'année en cours ou l'année suivante : la date et l'heure de son enregistrement avec le nombre de samedis et dimanches et le nombre de jours fériés enregistrés (ou la mention que l'année n'est pas encore enregistrée), le nombre de dates estimées à confirmer, puis le tableau des jours fériés (date, fête, type, statut ; un jour férié qui tombe un samedi ou un dimanche est signalé). La section « Fêtes de chaque année » liste les 15 fêtes, leur type, leur repère (« 30 juillet », « 1er Chawwal »), leur nombre de jours et si elle est appliquée. Finance et Marchés les voient en lecture seule.

**Compte à rebours et tri des listes** (GBAN-81, décision HMAYDA du 30/11/2026). Les listes de demandes (Tableau et Kanban) sont **triées par date d'ouverture, la plus proche en premier** ; les demandes sans date d'ouverture (cautions hors provisoire) viennent en dernier, puis, à date égale, la plus récemment déposée en premier. Sous la date d'ouverture, un **compte à rebours** indique le nombre de **jours calendaires** restants : « J-x », « Aujourd'hui » le jour même. Trois niveaux : **gris** quand l'ouverture est dans les délais ; **orange « J-x · urgent »** quand il reste N jours ouvrés ou moins avant l'ouverture (N = le délai avant l'ouverture des paramètres des cautions, aujourd'hui compris ; exemple avec 3 jours le lundi 30/11/2026 : ouverture jusqu'au jeudi 03/12 → urgent, vendredi 04/12 → gris) ; **rouge « Dépassée »** quand la date d'ouverture est passée. Le compte à rebours est calculé à chaque affichage à partir de la date du jour et du délai en vigueur : il n'est pas enregistré. Aucune légende n'est affichée au-dessus de la liste (retirée le 05/12/2026 à la demande de HMAYDA) : l'étiquette se lit seule. Le compte à rebours s'affiche sur **toute demande qui a une date d'ouverture, quel que soit son état** : la règle « il disparaît dès que la caution est reçue » attend un état « caution reçue », qui n'existe pas encore dans le circuit ; elle sera appliquée quand cet état sera créé. L'étape « Compléter » de l'import Excel affiche le même compte à rebours.

Le formulaire de création est présenté en deux étapes : (1) nature de la caution et contexte (appel d'offres saisi pour une provisoire, fournisseur saisi pour une diverse, marché acquis sélectionné pour les autres natures) ; (2) mode de dépôt, montant, date souhaitée et modèle bancaire. Les listes (Tableau et Kanban) affichent le mode de dépôt de chaque demande ; le PDF le reprend (ligne « Mode de dépôt » du formulaire d'une demande, colonne « Dépôt » du tableau de plusieurs demandes). Le mode de dépôt et la ville d'exécution sont obligatoires pour toute demande, sans exception : aucune demande ne peut exister sans eux. Changer de nature en cours de saisie efface la sélection ou la saisie du marché. Si le modèle est spécifique, un exemple doit être joint. La banque émettrice n'est pas saisie au dépôt : la DAF la choisit au moment de sa validation (voir « Circuit de validation »). Après l'enregistrement, l'utilisateur revient à la liste ; le PDF ne se télécharge plus automatiquement, il s'imprime à la demande.

#### Modifier ou supprimer une demande

- **Modifier** : depuis la liste, le lien **Modifier** ouvre le même formulaire en deux étapes,
  pré-rempli. Toutes les informations saisies au dépôt sont modifiables, avec les mêmes contrôles
  qu'au dépôt (notamment : la date souhaitée ne peut pas être passée au moment de l'enregistrement et doit
  être antérieure à la date d'ouverture). La date souhaitée n'est pas recalculée en modification.
  Pour un modèle spécifique, l'exemple déjà joint est conservé si aucun nouveau fichier n'est choisi ;
  choisir un fichier le remplace. Passer d'un modèle spécifique à un modèle standard retire l'exemple
  joint. Pour un marché acquis, les données de référence (référence, nom, montant, maître d'ouvrage)
  sont préremplies avec celles du marché sélectionné, qui doit être actif ; l'utilisateur peut les modifier, sans que le marché lui-même change. L'état de la demande, son auteur et sa
  date de dépôt ne changent pas. Après enregistrement, l'utilisateur revient à la liste.
- **Supprimer** : réservé à l'administrateur système, après confirmation ; la suppression est définitive.
- **Restriction liée à l'état** : une demande ne peut être modifiée ni supprimée que tant qu'elle est **À valider DT**. Dès que la DT l'a validée ou refusée, elle est figée (message : « La demande n° … ne peut plus être modifiée : la Direction technique l'a déjà validée ou refusée. »).

#### Circuit de validation

Circuit **sans papier ni scan** (GBAN-76 et GBAN-77, décisions HMAYDA des 25/11 et 03/12/2026) : la Direction technique puis la Direction financière valident ou refusent **dans G-Banque**. Le statut d'une demande change **à chaque validation ou refus**, jamais à la main :

| Statut | Signification | Qui agit | Action |
|---|---|---|---|
| **À valider DT** | Demande enregistrée par Marchés. | Direction technique (directeur du département Marchés) | **Valide** la demande (elle passe à « À valider DAF ») ou la **refuse** avec un motif. |
| **À valider DAF** | Validée par la DT. | Direction financière (directeur du département Finance) | **Choisit la banque** de la caution, avec le contrôle de la ligne de caution, puis **valide** (état suivant selon le mode de dépôt) ou **refuse** avec un motif. |
| **À récupérer par secrétariat** | Validée par la DAF, dépôt **physique**. | Secrétariat | Remet la demande au coursier, qui la dépose à la banque. Finance peut envoyer le courrier à la banque (voir ci-dessous). |
| **À déposer sur le portail** | Validée par la DAF, dépôt **électronique**. | Marchés | Dépose la demande sur le portail des marchés publics. Finance peut envoyer le courrier à la banque. |
| **Refusée** | Refusée par la DT ou par la DAF. | — | **État définitif** : la demande ne peut plus être validée, modifiée ni supprimée. Marchés saisit une nouvelle demande si besoin. |

Le circuit **s'arrête** à « À récupérer par secrétariat » et « À déposer sur le portail » : les étapes suivantes (remise au coursier, dépôt sur le portail, caution reçue) ne sont pas encore suivies dans G-Banque et attendent une décision (décision du 25/11/2026).

**Validation et refus, une ou plusieurs demandes à la fois.** La DT et la DAF peuvent valider ou refuser une demande depuis sa ligne, ou **plusieurs demandes cochées** en une seule fois (50 au maximum). Une action groupée est **tout ou rien** : si une seule des demandes cochées n'est plus à l'état attendu (validée entre-temps par un collègue, par exemple), rien n'est enregistré et le message indique les demandes en cause. Les actions de validation ne sont proposées que lorsque toutes les demandes cochées sont au même état et que l'utilisateur est la direction attendue ; sinon la sélection ne propose que l'impression. La validation DT demande une confirmation.

**Refus.** Le **motif est obligatoire** (500 caractères au plus) ; un refus groupé applique le même motif à chaque demande cochée. Le refus est **définitif**. L'auteur, la date et le motif sont enregistrés, visibles dans le détail de la demande (clic sur la ligne), sur sa carte Kanban et dans le document PDF. La DT ne refuse que des demandes « À valider DT », la DAF que des demandes « À valider DAF ».

**Traçabilité.** Chaque validation enregistre son auteur et sa date et heure (validation DT, validation DAF), chaque refus son auteur, sa date et son motif ; ces informations apparaissent dans le détail de la demande et dans le PDF interne (cachet électronique). Toute modification de la demande est en outre historisée.

**Écran « À valider »** (GBAN-78, maquettes validées par HMAYDA). La DT et la DAF disposent d'un écran dédié à leurs décisions, atteint par le bouton **À valider** de la liste (avec le nombre de demandes en attente) ; il n'est proposé qu'aux directions (directeur Marchés, directeur Finance, administrateur système), et un utilisateur qui est les deux passe de l'une à l'autre sur le même écran. Les demandes en attente de la direction y figurent, l'ouverture la plus proche en premier (50 au plus à la fois, les suivantes apparaissent après les décisions). Chaque demande peut être imprimée, refusée ou, pour la DT, validée seule ; les demandes cochées se valident, se refusent ou s'impriment ensemble depuis la barre du bas, qui rappelle leur nombre et leur montant total. La validation demande toujours une confirmation.

**Validation de la Direction financière : choix des banques.** La DAF choisit la **banque** de chaque caution directement sur sa ligne ; choisir une banque coche la demande. Pour chaque demande, G-Banque rappelle qui l'a validée pour la DT et montre la **ligne de caution fonctionnelle** de cette banque pour la nature demandée (provisoire, définitive, restitution d'avance, retenue de garantie, **diverse** : ligne « cautions diverses ») : une barre situe l'encours, la demande et l'éventuel dépassement par rapport au plafond, et un clic en détaille les chiffres (plafond, encours actuel, **disponible avant**, montant demandé, **disponible après**). La ligne utilisée est celle qui s'appliquerait à une caution créée (ligne spécifique du marché si elle existe, sinon ligne générale de la banque ; une caution diverse, sans marché, utilise la ligne générale). Les demandes cochées qui consomment la même ligne se cumulent : la suivante voit le disponible diminué par la précédente ; une demande décochée sort du calcul. Un **dépassement** est signalé en toute lisibilité (avec le montant dépassé) mais **ne bloque jamais**. Si aucune ligne n'est trouvée pour la banque et la nature, un message l'indique. La validation n'est possible que lorsque **toutes** les demandes cochées ont leur banque ; elle enregistre la banque de chaque demande et fait passer chacune à « À récupérer par secrétariat » (dépôt physique) ou « À déposer sur le portail » (dépôt électronique). Depuis le même écran, la DAF peut aussi **refuser** les demandes cochées avec un motif. La banque n'est plus modifiable après la validation DAF.

**Courrier à la banque** (adapté a minima le 03/12/2026, en attendant la nouvelle solution annoncée par HMAYDA). Une fois la demande validée par la DAF (« À récupérer par secrétariat » ou « À déposer sur le portail »), Finance peut préparer **le courrier de cette demande** à la banque choisie. Le courrier est **toujours envoyé à la main** par l'agent Finance, après un **aperçu** : l'objet et le corps sont standard et construits à partir de la banque et de la caution (référence, numéro, fournisseur pour une caution diverse, objet ou marché, nature, bénéficiaire, montant, date souhaitée). **Seule pièce jointe : le modèle de caution** de cette demande (modèle standard de la banque, ou exemple spécifique joint à la demande) ; le document interne de la demande **n'est jamais joint**. Les adresses sont **paramétrables** : les **destinataires** viennent des **adresses de la banque** (section « Adresses des banques » de l'onglet « Courrier aux banques » de la page « Les Cautions › Paramètres » : facultatives, adresses séparées par une virgule ou un point-virgule, 500 caractères au plus, modifiables par Finance et par l'administrateur système) et les **copies** (secrétariat, agent Finance, agent Marchés) de la section **Adresses en copie** du même onglet (modifiable par l'administrateur système seul, modification tracée) ; ces valeurs préremplissent la fenêtre d'envoi et restent modifiables pour l'envoi en cours. Si le modèle standard de la banque est absent pour une demande à modèle standard, le courrier est refusé avec un message explicite. Chaque envoi est tracé (demande, banque, date, auteur, destinataires, copies) et l'historique s'affiche dans la fenêtre du courrier ; un nouvel envoi pour la même demande est possible. Un échec du serveur de messagerie est signalé à l'agent et rien n'est tracé.

**Demande remplie à la main et scannée (banque qui refuse les demandes préremplies — GBAN-96, décision du 09/12/2026).** Certaines banques, aujourd'hui **CIH**, refusent de recevoir une demande préremplie et imposent leur propre formulaire. Un réglage **par banque** (« Demande remplie à la main », modifiable par l'administrateur système seul, activé pour CIH) décrit ce cas. Il ne s'applique que si la banque choisie par la DAF a ce réglage **et** que la demande est au **modèle standard** : avec un **modèle spécifique** (exemple imposé par le bénéficiaire), rien ne change, seul l'exemple spécifique part dans le courrier, sans scan. La demande porte alors la mention **« À remplir à la main »** (puis **« Demande signée jointe »**) dans la liste et le Kanban.
- Aux états « À récupérer par secrétariat » et « À déposer sur le portail » uniquement, Marchés (agent ou directeur), Finance et l'administrateur système, avec les mêmes droits, **impriment le formulaire vierge** de la banque (le fichier du modèle standard du référentiel, sans aucun préremplissage) et la **fiche de remplissage** (le document interne existant), le remplissent à la main, le font signer, le scannent puis **joignent le scan** à la demande.
- **Un seul fichier par demande**, PDF ou Word (.pdf, .doc, .docx), **10 Mo au plus**. L'auteur, son département (Marchés, Finance ou Administration) et la date de jonction sont enregistrés et affichés. Le scan est **remplaçable ou retirable tant que le courrier n'est pas envoyé**, puis **figé**.
- Aucun nouveau statut : « scan joint » est une condition. Le **courrier à la banque** (toujours envoyé par Finance ou l'administrateur) est **refusé sans scan** (« Joignez d'abord la demande CIH signée avant d'envoyer le courrier. ») ; avec scan, **le scan remplace le modèle standard** comme pièce jointe.
- Les demandes déjà validées de cette banque dont le courrier n'est pas encore parti devront donc recevoir leur scan avant l'envoi. Le formulaire vierge de la banque doit figurer dans « Modèles standards » : le réglage ne le crée pas.

**Comptes du circuit** (GBAN-75, décision du 25/11/2026). Trois comptes sont créés à la mise en service : un **agent Marchés** (membre du département Marchés), la **DT** (directeur du département Marchés) et la **DAF** (directeur du département Finance) ; identifiant et mot de passe seulement, sans adresse e-mail. Leurs identifiants sont remis hors de l'application. Un compte qui existe déjà sous le même identifiant n'est pas modifié. Tout autre directeur de ces départements, comme l'administrateur système, a les mêmes droits de validation.

**Droits.** Voir le chapitre correspondant de `docs/rbac/README.md` : validation et refus DT réservés au directeur Marchés, validation (avec choix des banques) et refus DAF au directeur Finance, courrier à la banque à Finance, l'administrateur système pouvant tout faire ; la consultation et l'impression restent ouvertes à Finance et Marchés.

#### Importer plusieurs demandes depuis un fichier Excel

Depuis la liste des demandes, le bouton **Importer des appels d’offres** (réservé aux mêmes profils que le dépôt d'une demande ; libellé du 05/12/2026, qui dit ce que contient le fichier : une liste d'appels d'offres, chacun donnant une demande de caution provisoire) ouvre un assistant qui crée plusieurs demandes d'un coup. Le menu du bouton propose **Télécharger le modèle d’appels d’offres**.

**Le fichier modèle.** Il est généré par G-Banque avec les champs de l'application, dans l'ordre de lecture. Il contient une feuille « Demandes » (intitulés + une ligne d'exemple « EXEMPLE — à supprimer », ignorée à l'import) et une feuille « Mode d'emploi ». Colonnes obligatoires, dans cet ordre : **AO N°**, **Objet**, **Ville d'exécution**, **Montant de la Caution**, **Date d'ouverture**, **Maître d'Ouvrage**, **Budget** (intitulés du fichier de référence de Finance) ; huitième colonne facultative : **Date souhaitée de réception** (ordre de l'import de Finance, décision du 23/11/2026, GBAN-17). La date souhaitée de la ligne d'exemple suit la règle des jours ouvrés avec le délai en vigueur, et la feuille « Mode d'emploi » rappelle qu'une date vide est proposée par l'application. Il n'y a pas de colonne « nature » ni « modèle » : l'import ne crée que des cautions provisoires, et le modèle se choisit dans l'assistant, ligne par ligne.

**Lecture du fichier.** Seul le format .xlsx est accepté (30 Mo et 500 lignes de demandes au maximum). Les colonnes sont lues **par position** : les intitulés du fichier ne sont pas interprétés. La ligne d'intitulés est la première ligne qui porte au moins deux cellules remplies (une ligne de titre peut la précéder, dans les 30 premières lignes). Le fichier doit comporter **exactement 7 colonnes, ou 8 avec la date souhaitée**, de la colonne A jusqu'à la dernière, sans colonne vide entre elles ; sinon l'import est refusé avec un message qui rappelle l'ordre attendu et renvoie au modèle. Une colonne en trop est toujours refusée, y compris lorsque seules des lignes de données y portent une valeur. Un contrôle de bon sens sur les types signale en anomalie bloquante toute valeur incompatible avec son champ (texte dans un montant ou une date, par exemple), ce qui protège contre une inversion de colonnes. La feuille « Demandes » est lue en priorité, à défaut la première feuille. Les lignes vides sous les données sont ignorées. Nettoyages automatiques (non détaillés à l'étape « Contrôler » ; la case « Afficher seulement les lignes à examiner » ne retient que les lignes avec anomalie ou doublon) : espaces superflus supprimés en début, en fin et en doublon (sans le signaler ; un numéro d'appel d'offres qui contient encore un espace au milieu reçoit un avertissement non bloquant, car il peut porter du texte parasite), dates Excel ou saisies en texte (jj/mm/aaaa, jj-mm-aaaa, jj.mm.aaaa, aaaa-mm-jj) converties, montants écrits en texte (« 1 234 567,50 MAD ») convertis et arrondis à deux décimales, ville mise en forme (majuscule initiale, sans autre transformation, sans le signaler). **Date souhaitée à l'import** (décision du 26/11/2026, GBAN-80, qui remplace la décision du 23/11/2026 de ne jamais la proposer) : si le fichier n'en contient pas et que l'ouverture est connue et pas encore passée, elle est **proposée selon la règle des jours ouvrés** et l'étape « Contrôler » l'indique (« Date souhaitée proposée : N jours ouvrés avant l'ouverture. ») ; si l'ouverture est passée ou illisible, elle reste vide et l'utilisateur la saisit à l'étape « Compléter ». Une date fournie par le fichier est contrôlée : passée ou pas antérieure à l'ouverture, c'est une anomalie bloquante ; trop proche de l'ouverture, un avertissement non bloquant signale la demande urgente (« Moins de N jours ouvrés avant l'ouverture : demande urgente. »), comme pour une date proposée trop tard. Une valeur manquante ou illisible est une anomalie bloquante, à corriger dans l'assistant.

**Cautions provisoires uniquement** (décision GBAN-74, 26/11/2026). L'import Excel ne crée que des demandes de caution **provisoire**, sans marché G-Banque rattaché. Les autres natures (définitive, restitution d'avance, retenue de garantie) se déposent une par une depuis « Nouvelle demande ». Le serveur refuse toute ligne d'une autre nature avec le message « L'import Excel ne crée que des demandes de caution provisoire. » ; la feuille « Mode d'emploi » du modèle demande de retirer ces lignes du fichier avant l'import.

**Les quatre étapes.**
1. **Importer** : dépôt du fichier ; rien n'est enregistré.
2. **Contrôler** : synthèse (lignes lues, corrections, anomalies, doublons) et détail des lignes à examiner. L'utilisateur peut exclure une ligne (elle ne sera pas créée) et doit trancher chaque doublon possible.
3. **Compléter** (refonte GBAN-74, maquette validée le 26/11/2026) : **un tableau pleine largeur**, une ligne par demande, **trié par date d'ouverture, la plus proche en premier** (une ligne sans date d'ouverture vient en dernier). Colonnes : ouverture (avec le compte à rebours des listes : « J-x » en gris, « J-x · urgent » en orange quand il reste N jours ouvrés ou moins, « Dépassée » en rouge ; voir « Compte à rebours et tri des listes »), appel d'offres (numéro, numéro de ligne du fichier, objet), ville, montant de la caution, **date souhaitée** (modifiable dans le tableau, avec une note qui l'explique : « Ouverture − N jours ouvrés » quand elle suit la règle, « Délai de N jours ouvrés impossible : demande urgente » quand la règle ne peut plus être tenue, « Moins de N jours ouvrés avant l'ouverture : demande urgente » quand l'utilisateur choisit une date trop tardive), **modèle** (standard ou spécifique, aucun choix par défaut), **mode de dépôt** (électronique ou physique, aucun choix par défaut), exemple (bouton « Joindre l'exemple » pour un modèle spécifique) et **état**. L'état d'une ligne vaut, dans cet ordre de priorité : « Exclue », « Anomalie à corriger » (une donnée du fichier est manquante ou invalide), « Date souhaitée à revoir », « Modèle à choisir », « Mode de dépôt à choisir », « Exemple à joindre », sinon « Complète ». Les données venues du fichier (numéro, objet, ville, date d'ouverture, budget, montant, maître d'ouvrage) ne se modifient pas dans le tableau : un clic sur une ligne (ou l'action « Ouvrir la fiche de la ligne ») ouvre la **même fiche que la liste des demandes, mais modifiable** (05/12/2026, à la place du panneau latéral « Corriger »), avec toutes les données de la ligne (celles du fichier, la date souhaitée, le montant, le mode de dépôt, le modèle et l'exemple) et la liste de ce qui reste à corriger ou à renseigner ; rien n'est modifié tant que l'utilisateur n'a pas cliqué sur **Appliquer** (« Annuler » abandonne). Si la date d'ouverture change et que la date souhaitée n'a pas été changée dans la fiche, la date souhaitée est de nouveau proposée selon la règle des jours ouvrés ; une date souhaitée choisie dans la fiche est conservée. Une ligne exclue n'a pas de fiche. Chaque ligne peut être exclue (elle ne sera pas créée) puis réintégrée. Un compteur indique le nombre de lignes complètes, la case « Afficher seulement les lignes à compléter » masque les lignes complètes et les cellules à renseigner sont surlignées. Aucun raccourci « appliquer à toutes les lignes » n'existe (décision du 23/11/2026) : date souhaitée, modèle et mode de dépôt se choisissent ligne par ligne, pour que chaque valeur soit voulue. La date souhaitée doit être antérieure à l'ouverture. Les règles de validation sont celles du dépôt individuel.
4. **Créer** : récapitulatif (nombre de demandes, montant total demandé). Le serveur contrôle de nouveau toutes les lignes ; s'il relève un problème, les lignes concernées sont listées avec un lien « Corriger ». Sinon toutes les demandes sont créées, puis listées avec un lien d'impression.

**Doublons.** Une ligne est signalée lorsque son numéro (insensible à la casse et aux espaces) correspond à une demande déjà enregistrée, au numéro d'appel d'offres d'une caution, ou à une autre ligne du même fichier. L'assistant liste les demandes et les cautions déjà liées à ce numéro, pour que l'utilisateur sache ce qui est déjà fait, et lui demande, pour chaque ligne, de **créer quand même** ou d'**exclure** ; il ne peut pas continuer tant qu'il n'a pas tranché. Si une correction change le numéro d'une ligne, la décision est redemandée au contrôle final.

**Tout ou rien.** La création se fait en une seule opération : si une seule ligne est refusée, aucune demande n'est créée, et le message indique les lignes en cause. Chaque demande créée suit ensuite les règles habituelles (statut **À valider DT**, auteur, traçabilité propre).

**Brouillon.** L'avancement de l'assistant est conservé dans le navigateur le temps de la session : actualiser la page ou revenir plus tard reprend là où l'utilisateur s'était arrêté. Les fichiers « exemple » des modèles spécifiques ne sont pas conservés et doivent être joints de nouveau.

**N° d'appel d'offres sur les cautions.** Pour permettre de retrouver les cautions liées à un appel d'offres, une caution **provisoire** peut porter, de façon facultative, le **numéro de l'appel d'offres** (100 caractères maximum). Les autres natures ne peuvent pas en porter : l'enregistrement est refusé avec le message « Le numéro d'appel d'offres ne concerne que la caution provisoire ». Les cautions existantes n'en ont pas ; aucune donnée n'a été modifiée, et les utilisateurs peuvent le renseigner en modifiant la caution.

#### Modèles standards de caution

Le référentiel des modèles standards associe à une banque le fichier de modèle de caution qu'elle
fournit. **Une banque ne porte qu'un seul modèle standard.** L'onglet **Modèles standards** de la page « Les Cautions › Paramètres » liste les
modèles (banque, fichier, date d'enregistrement) et permet :

- **Ajouter un modèle** : choisir une banque (seules les banques sans modèle sont proposées) et le
  fichier, tous deux obligatoires ;
- **Modifier** un modèle : changer la banque (seules les banques sans autre modèle sont proposées)
  et/ou remplacer le fichier ; sans nouveau fichier, le fichier actuel est conservé ;
- **Télécharger** le fichier d'un modèle ;
- **Supprimer** un modèle : réservé à l'administrateur système, après confirmation, définitif.

Si une banque déjà dotée d'un modèle est choisie (par exemple par deux utilisateurs simultanés),
l'enregistrement est refusé avec le message « Un modèle standard existe déjà pour cette banque ».

---

### 1. Périmètre du module

Une caution bancaire est une garantie émise par une banque au bénéfice d'un tiers (organisme),
couvrant les obligations de Staport dans le cadre d'un contrat ou d'un marché. Ce module couvre
l'intégralité du cycle de vie d'une caution : de sa prise (émission) jusqu'à sa main levée
(clôture), en passant par le calcul et la génération mensuelle automatique des commissions
bancaires dues, propres à chaque banque.

---

### 2. Définitions métier

**Caution** : garantie bancaire identifiée par un numéro unique (`numeroCaution`), émise par une
banque pour un organisme bénéficiaire, avec un montant et un taux de commission. Elle peut être
liée à un marché (facultatif) et à une nature de ligne fonctionnelle (obligatoire).

**Prise** (`dateDePrise`) : date d'émission de la caution. Ne peut pas être dans le futur.

**Main levée** (`dateDeMainLevee`) : date de clôture de la caution. Vide tant que la caution est
active — impossible à saisir à la création, elle se renseigne exclusivement via l'action
**Clôturer**. Une fois la caution clôturée, cette date reste corrigeable depuis le formulaire de
modification (voir section 4, action **Modifier**).

| Statut (`actif`) | Signification |
|---|---|
| `true`  | Caution en cours |
| `false` | Caution clôturée (main levée effectuée) |

**Commission sur caution** : montant facturé par la banque, calculé au prorata journalier selon
une formule et un calendrier propres à chaque banque (voir section 6). Une commission de clôture
est également générée à la main levée. Certaines banques génèrent en plus une TVA sur la
commission.

**Configuration de commission caution** : pour chaque banque, deux paramètres administrables
(montant minimum de commission, diviseur du prorata journalier) — voir section 7. Sans
configuration enregistrée pour une banque, aucune commission ne peut être calculée pour ses
cautions.

---

### 3. Cycle de vie complet

```
[1] Créer la caution
    (banque, nature, marché [obligatoire sauf caution provisoire], numéro, désignation, organisme, montant, taux, date de prise)
        ↓
    → Aucune commission à la création : si la stratégie de la banque le prévoit, le prorata d'entrée
      (jours de la période de prise, daté du jour de prise) est généré par le traitement automatique
      à la fin de cette période, + TVA si la banque l'exige
        ↓
[2] Suivi périodique — génération automatique des commissions
    (fin de mois pour AWB/BMCI/SAHAM BANK, début de mois pour CDM, fin de trimestre pour BP — voir section 6)
        ↓
[3] Clôture (main levée)
    → Génération de la commission de clôture (prorata jusqu'à la date de main levée)
    → TVA si la banque l'exige
    → Caution passée à actif = false, dateDeMainLevee renseignée
```

Une caution clôturée n'est plus incluse dans la génération mensuelle des commissions. Elle reste
modifiable (voir section 4, action **Modifier**) : toute correction d'un champ qui influence le
calcul de la commission de clôture (banque, montant, taux, date de prise, date de main levée)
déclenche son recalcul automatique.

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|---|---|
| Liste des cautions | Vue principale, filtrable par numéro, banque, nature, marché, organisme, date de prise, montant, statut ; une colonne **N° AO** affiche le numéro d'appel d'offres des cautions provisoires qui en portent un (« — » sinon, notamment pour les cautions existantes avant son introduction), triable et reprise dans l'export |
| Création / modification d'une caution | Formulaire — la date de main levée n'apparaît qu'en modification d'une caution déjà clôturée (correction) |
| Commissions sur cautions | Liste des commissions générées (prorata d'entrée, mensuelles, clôture) — export PDF ou Excel, colonnes au choix (chapitre 34) |
| TVA sur cautions | Liste des TVA générées sur les commissions (banques concernées uniquement) — export PDF ou Excel, colonnes au choix (chapitre 34) |
| Export (PDF ou Excel) | Export (colonne **N° AO** comprise, sélectionnable comme les autres) de l'intégralité des cautions filtrées (pas seulement la page affichée) — format et colonnes du document sélectionnables à la demande (Excel : nouveau, 20/09/2026). Le PDF est structuré par banque puis par nature, avec une synthèse d'orientation des nouvelles demandes (voir « Contenu du PDF des cautions » ci-dessous) |
| Rattrapage des commissions | Assistant réservé à l'administrateur système : choix du mois de génération, lot début/fin et banques, aperçu des lignes manquantes et sélection avant création |

#### Actions disponibles

- **Créer** une caution — sans date de main levée : ce champ n'existe pas sur le formulaire de
  création, il se renseigne uniquement via l'action **Clôturer**.
- **Modifier** une caution, active ou déjà clôturée (tous les champs sont modifiables, y compris
  la banque, la nature, le marché et le numéro) :
  - pour une caution **active**, le formulaire est identique à la création (pas de champ main
    levée) ;
  - pour une caution **déjà clôturée**, le champ date de main levée apparaît en plus, pour
    correction — il reste obligatoire. Modifier un champ qui influence le calcul de la commission
    de clôture (banque, montant, taux, date de prise, date de main levée) recalcule
    automatiquement cette commission ; l'opération est bloquée si cette commission est déjà
    réglée (payée) ou si elle est introuvable (caution clôturée avant l'introduction de cette
    fonctionnalité) — dans ces deux cas, une correction manuelle par un administrateur est
    nécessaire.
- **Clôturer** (main levée) une caution active : demande la date de main levée, génère
  automatiquement la commission de clôture.
- **Rouvrir** une caution clôturée par erreur (annuler la main levée) — réservé à l'administrateur système, motif obligatoire.
- **Supprimer** définitivement une caution active — réservée à l'administrateur système.
- **Exporter** les cautions selon les filtres appliqués, en choisissant au préalable le format
  (PDF ou Excel) et les colonnes à inclure dans le document (numéro de caution, banque, nature,
  marché, organisme, désignation, date de prise, main levée, montant, taux, statut) — au moins une
  colonne doit être sélectionnée ; toutes sont cochées par défaut, le format PDF est présélectionné.
- **Exporter en PDF ou en Excel**, colonnes au choix, les commissions sur cautions ou les TVA sur cautions selon les
  filtres appliqués à chacun de ces deux écrans (chapitre 34).

- **Générer manuellement** les commissions du mois (normalement automatique, voir section 6).

#### Contenu du PDF des cautions

Le PDF des cautions (nouveau, 20/11/2026) est conçu pour aider le financier à décider **où diriger
une nouvelle demande de caution**. Il peut contenir une seule banque ou plusieurs, selon les filtres.
Les montants n'y sont pas suivis de la devise : toutes les banques utilisées fonctionnent en dirhams.

**Seules les cautions actives y figurent** (tableaux, totaux et nombre de cautions de l'en-tête), quel
que soit le filtre de statut de l'écran : une caution clôturée ne mobilise plus la ligne. Pour cette raison
les colonnes Statut et Main levée, sans objet pour des cautions actives, ne sont jamais reprises dans le
PDF (elles restent disponibles dans l'export Excel), pas plus que Banque et Nature, déjà portées par les
titres des tableaux. Si aucune caution active ne correspond aux critères, le PDF l'indique.

1. **Synthèse « Où diriger une nouvelle demande de caution »** (première page, un seul tableau compact) :
   pour chaque nature de caution présente dans l'état, les banques disposant d'une **ligne fonctionnelle
   active** pour cette nature, classées par **disponible décroissant**. Chaque ligne indique le plafond,
   l'encours, le disponible (en vert ; en rouge s'il est négatif, c'est-à-dire en dépassement), le taux et
   la date de fin de la ligne. Les banques sans ligne active pour une nature n'y figurent pas. Si un
   filtre de banque est posé, seule cette banque est présentée ; sinon, toutes les banques ayant une
   ligne active sur les natures concernées le sont, même sans caution dans l'état. L'encours et le
   disponible sont ceux calculés pour les natures de caution (voir « Encours et disponible des lignes de
   caution » ci-dessous), à la date du jour ; si pour une nature l'encours n'était pas calculable, le
   disponible resterait vide et la nature serait classée par **plafond décroissant**, avec une note sous
   le tableau. Lorsqu'une banque a une **ligne mère** (Caution Administrative) dont dépend la nature,
   le plafond, l'encours et le disponible présentés sont ceux de la **ligne mère**.
2. **Détail par banque** : chaque banque (ordre alphabétique) commence sur une nouvelle page, sauf la
   première, qui suit directement la synthèse sur la même page (aucune page vide, y compris lorsque
   l'état ne contient qu'une banque) ; puis, pour chaque nature (ordre alphabétique), un tableau des cautions actives (de la plus récente à la plus ancienne date de prise).
   Le titre du tableau (banque › nature, nombre de cautions) est répété à chaque page lorsque le tableau
   s'étend sur plusieurs pages. Il se termine par une ligne **TOTAL** (nombre de cautions et montant
   cumulé), affichée si la colonne Montant est sélectionnée. Les taux sont affichés sans zéros inutiles
   (par exemple 0,60).
3. **Disponibilité de la ligne** : dernière ligne de chaque tableau, elle rappelle la ligne fonctionnelle
   active de la banque pour cette nature (plafond, encours, disponible, taux, fin), ou indique
   qu'aucune ligne active n'existe. Elle est rouge si le disponible est négatif ; l'encours et le
   disponible sont indiqués « non calculé » lorsqu'ils ne le sont pas.

Règles : les valeurs de plafond, encours et disponible sont celles de la ligne fonctionnelle (voir
le module Lignes fonctionnelles) et sont indépendantes des filtres appliqués aux cautions. Si une
banque a plusieurs lignes actives pour une même nature, la ligne non rattachée à des marchés est
retenue. L'export Excel reste inchangé (tableau unique, toutes les cautions filtrées, colonnes au choix).

#### Encours et disponible des lignes de caution

Pour les six natures de caution (codes `CAUT_ADMIN`, `CAUT_REST_ACOMP`, `CAUT_PROV`, `CAUT_DEF`,
`CAUT_RET_GAR`, `CAUT_DIV`), l'**encours** d'une ligne fonctionnelle est calculé à
chaque affichage à partir des cautions ; il n'est jamais saisi ni stocké. Le **disponible** est le
**plafond moins l'encours**. Les autres natures gardent leur propre calcul
ou n'en ont pas (Avance sur Marchés Nantis, CREDOC, AVAL, Refinancement, CONFIRMING : encours vide).

- **Ce qui consomme le plafond** : le **montant** des cautions. À une date D, une caution consomme la ligne
  si sa date de prise est **antérieure ou égale à D** et si elle n'a **pas de main levée, ou une main levée
  postérieure à D**. Une caution dont la date de prise est dans le futur ne compte donc pas encore ; une
  caution dont la main levée est à la date D ne compte plus ce jour-là (le plafond est libéré le jour de la
  main levée). Corriger la date de prise, la date de main levée ou le montant d'une caution met l'encours à
  jour immédiatement, y compris pour une caution déjà clôturée.
- **Consultation à une date D** : par défaut, l'encours et le disponible affichés sont ceux d'aujourd'hui.
  Sur l'écran des lignes fonctionnelles en cours, le filtre **Encours au** permet de les consulter à une date
  passée (la règle ci-dessus s'applique à cette date) ; la date du jour est la limite, une date future est
  refusée. Le même filtre **Encours au** existe sur l'écran des lignes **spécifiques** en cours ; les écrans
  des lignes archivées n'ont pas de filtre de date. La date choisie s'applique aussi à l'export PDF, dont le
  sous-titre rappelle alors la date de consultation. L'encours et le disponible des **lignes de caution**, du **préfinancement**, du **droit constaté** et du
  **factoring** dépendent de la date ; pour les autres natures, les valeurs restent celles d'aujourd'hui. Le plafond, le taux et les dates de la ligne
  sont toujours ceux d'aujourd'hui (la consultation ne reconstitue pas l'historique de la ligne elle-même).
- **Détail d'une ligne de caution** : chaque ligne de caution (générale ou spécifique, en cours ou archivée)
  dispose d'un écran de détail, ouvert par le bouton « les encours » de la liste (celui que les autres natures
  utilisent déjà pour leur suivi). Il affiche la banque, le marché pour une ligne spécifique, le plafond,
  l'encours et le disponible, puis la liste des cautions **comptées dans l'encours** à la date choisie : numéro,
  marché, désignation, montant, date de prise et date de main levée, triées par date de prise. Le total de la
  liste est l'encours de la ligne. Pour une ligne mère, les cautions de ses sous-lignes sont incluses (comme dans
  son encours). Le détail propose son propre filtre **Encours au** (aujourd'hui par défaut, jamais dans le futur) ;
  si l'on y arrive depuis une liste dont la date était renseignée, cette date est reprise. Une caution non encore
  prise ou déjà levée à cette date n'apparaît pas : la liste explique ainsi l'encours affiché, pas l'ensemble des
  cautions de la banque. Une ligne qui n'est pas une ligne de caution n'a pas ce détail (elle garde son écran de
  suivi propre).
- **Pas dans le Récapitulatif** (décision du 23/11/2026, GBAN-7) : l'encours et le disponible des cautions ne sont pas repris dans le Récapitulatif des États des encours, qui suit les opérations à valider et la trésorerie. Ils se consultent uniquement dans les écrans des lignes fonctionnelles et leur détail.
- **Quelle ligne une caution consomme** : une seule, jamais deux. Pour une caution rattachée à un marché
  et à une nature : la ligne **spécifique** de ce marché pour cette nature si elle existe ; sinon la ligne
  **générale** de la banque pour cette nature qui liste ce marché ; sinon la ligne générale de la banque
  pour cette nature qui n'est liée à aucun marché. Une caution sans marché (la caution provisoire)
  consomme la ligne générale de sa banque et de sa nature, de préférence celle qui n'est liée à aucun
  marché. Un marché ne peut avoir qu'une ligne active par nature, générale ou spécifique : l'application le
  garantit déjà à la création des lignes.
- **Ligne mère et sous-lignes** : la ligne mère (nature Caution Administrative) répartit en interne son
  plafond entre des sous-lignes. Seule la **ligne mère** porte l'encours et le disponible affichés, y
  compris dans le PDF : une caution consomme à la fois sa sous-ligne et la mère, mais le disponible est
  celui de la mère, pas le plus petit des deux.
- **Dépassement du plafond** : il n'est jamais bloquant. La caution est enregistrée, un **avertissement
  en français** s'affiche (plafond, encours, montant du dépassement) et le disponible apparaît en rouge, en
  négatif.

Contrôles ajoutés à la création et à la modification d'une caution (et rappel du contrôle de la date de
main levée, voir règles métier) : voir la section 5.

---

### 5. Règles métier

1. Le numéro de caution est unique.
2. La date de prise ne peut pas être dans le futur.
3. Une caution est obligatoirement rattachée à un marché, **sauf la caution provisoire** (nature
   « Cautions Provisoires », liée à un appel d'offres donc sans marché acquis), qui peut exister sans
   marché. La règle est contrôlée à la création, à la modification et à la clôture. Conséquence pour
   les cautions antérieures à cette règle : une caution d'une autre nature enregistrée sans marché n'est
   pas modifiée automatiquement, mais ne peut plus être corrigée ni clôturée tant qu'un marché n'a pas
   été renseigné.
4. La modification d'une caution reste possible après sa clôture (correction) : toute correction
   d'un champ qui influence la commission de clôture la recalcule ; la modification est bloquée si
   cette commission est déjà payée ou introuvable (voir section 4, action **Modifier**).
5. La suppression définitive est interdite si la caution est clôturée — elle doit avoir été créée
   par erreur pour être supprimable.
6. La clôture (main levée) est interdite si la caution est déjà clôturée.
6 bis. **Réouverture.** Seul l'administrateur système peut rouvrir une caution clôturée par erreur, en indiquant un motif obligatoire ; une caution encore active ne peut pas être rouverte. La caution redevient active et sa date de main levée est effacée. La commission de clôture (et sa TVA) est **supprimée** si elle n'est pas encore réglée. Si elle est **déjà réglée**, la réouverture reste autorisée : la commission est **conservée telle quelle**, un avertissement le signale et la régularisation est à traiter à part avec Finance. Si la clôture avait supprimé le prorata d'entrée (caution prise et clôturée le même mois), la réouverture ne le recrée pas. Le motif est consigné dans le journal applicatif ; l'historique d'audit conserve le changement de statut et de date.
7. La clôture exige qu'une stratégie de commission soit enregistrée pour la banque de la caution ;
   à défaut, l'opération est bloquée.
8. Si la caution est créée et clôturée dans la même période, aucun prorata d'entrée n'est généré
   (le traitement ne considère que les cautions actives). Un prorata d'entrée antérieur, déjà
   généré pour une caution clôturée dans le même mois et non encore payé, est supprimé avant de
   générer la commission de clôture, afin d'éviter une double facturation des mêmes jours. S'il
   est déjà payé, il n'est pas supprimé.
9. La génération des commissions est idempotente : une caution ne reçoit jamais deux commissions
   pour la même date d'émission. Le prorata d'entrée est ignoré s'il existe déjà une commission de
   la caution à la date de prise.
10. Le **prorata d'entrée** n'est plus créé à la création de la caution : il est généré par le
   traitement automatique **à la fin de la période de prise** (fin du mois pour BMCI et SAHAM BANK,
   1er du mois suivant pour CDM, fin du trimestre civil pour BP), avec **la date de prise comme date
   d'émission**. AWB calcule déjà ce premier mois dans son traitement mensuel.
11. **Caution provisoire = jamais de marché.** Une caution de nature « Cautions Provisoires » (code
    `CAUT_PROV`) ne peut pas être rattachée à un marché : la création ou la modification est refusée si un
    marché est saisi. Sur le formulaire, le champ Marché est vidé et désactivé pour cette nature.
12. **Marché de la banque de la caution.** Pour toute autre nature, le marché doit appartenir à la **même
    banque** que la caution ; sinon la création ou la modification est refusée, avec un message qui nomme
    le marché et les deux banques.
13. **Une ligne active est nécessaire.** La création (et la modification d'une caution active) est refusée
    si aucune ligne fonctionnelle active ne peut être consommée par la caution (voir « Encours et
    disponible des lignes de caution »). Une caution déjà **clôturée** reste corrigeable même si la ligne
    qui la couvrait n'est plus active.
14. **Date de main levée jamais dans le futur.** À la clôture comme à la correction de la date, une date
    postérieure à aujourd'hui est refusée ; l'écran ne propose pas de date future.
15. **Dépassement de plafond** : avertissement, jamais de blocage (voir plus haut).

Tous les messages d'erreur sont rédigés en français et indiquent la cause et la marche à suivre. Les
cautions déjà enregistrées qui ne respectent pas ces règles (marché d'une autre banque, marché sur une
provisoire, absence de ligne active) ne sont **pas modifiées** : leur liste est établie à part et la
correction se décide au cas par cas ; ces cautions ne pourront toutefois plus être modifiées sans corriger
l'anomalie.

---

### 6. Calcul des commissions par banque

Le calcul est propre à chaque banque partenaire. Toutes les formules reposent sur le principe
`(montant de la caution × taux × nombre de jours) / diviseur`, avec un montant minimum appliqué si
le résultat est inférieur à ce seuil. Le nombre de jours et la date d'émission varient selon la
banque :

| Banque | Génération | Date d'émission | Mois facturé | Prorata d'entrée | Prorata de sortie | TVA générée |
|---|---|---|---|---|---|---|
| **AWB** | Fin de mois | Dernier jour du mois de référence | Mois courant | Géré par le traitement mensuel (pas à la création), jour de délivrance non facturé | Oui (jusqu'à la date de main levée) | Non |
| **BMCI** | Fin de mois | Dernier jour du mois M+1 | Mois suivant (M+1) | Oui, par le traitement de fin de mois (`dateEmission = dateDePrise`) | Non (mois entier à la clôture) | Oui (10 % du montant HT) |
| **CDM** | Début de mois | Premier jour du mois de référence | Mois courant | Oui, par le traitement du 1er du mois suivant (`dateEmission = dateDePrise`) | Non (mois entier à la clôture) | Non |
| **SAHAM BANK** | Fin de mois | Dernier jour du mois de référence | Mois suivant (M+1), sauf 1er mois | Oui, par le traitement de fin de mois (`dateEmission = dateDePrise`) | Non (mois entier à la clôture) | Non |
| **BP** | Fin de trimestre civil (31/03, 30/06, 30/09, 31/12) | Dernier jour du trimestre | Trimestre civil entier (90 à 92 jours réels) | Oui, par le traitement de fin de trimestre (`dateEmission = dateDePrise`), du jour de prise (inclus) à la fin du trimestre | Oui (du début du trimestre — ou du jour de prise s'il est postérieur — jusqu'à la date de main levée incluse, `dateEmission = date de main levée`) | Non (montant TTC) |

Le rattrapage manuel des commissions automatiques se fait dans l'écran **Commissions sur cautions**,
réservé à `SYSTEM_ADMIN`. Le mois choisi est le mois du cycle d'exécution, et non nécessairement
celui couvert : par exemple, un cycle BMCI d'octobre émet le 31/10 pour couvrir novembre. Le lot
début de mois cible CDM; le lot fin de mois cible les autres stratégies, BP uniquement à la fin d'un
trimestre. L'aperçu détecte les lignes déjà présentes et celles bloquées par une commission historique
sans rattachement à sa caution source. Seules les lignes manquantes sélectionnées sont générées. Les
valeurs courantes de la caution et de sa configuration sont utilisées; l'historique de ces valeurs
n'est pas rejoué. Un cycle futur ou dont l'échéance automatique n'est pas passée ne peut pas être
exécuté.

**Particularité BP — facturation trimestrielle.** BP est la seule banque facturée par trimestre : le
traitement automatique de fin de mois ne la traite qu'en mars, juin, septembre et décembre, pour le
trimestre civil qui s'achève. Les commissions générées portent le type **Trimestrielle** (à côté de
« prorata d'entrée », « mensuelle » et « clôture »). Une caution prise pendant le trimestre ne reçoit
que son prorata d'entrée pour ce trimestre (pas de commission trimestrielle en plus) ; la première
génération a lieu le 31/12/2026 pour le trimestre octobre–décembre 2026, sans rattrapage du passé, et
les commissions déjà existantes ne sont pas modifiées. BP n'applique aucun montant minimum (diviseur
36 000, minimum 0 dans la configuration).

Cas particulier commun à toutes les banques : si la date de prise et la date de main levée tombent
dans le même mois calendaire, le nombre de jours facturés à la clôture est calculé entre les deux
dates exactes (et non sur le mois entier).

**Particularité AWB — jour de délivrance non facturé.** AWB ne facture pas le jour de délivrance
de la caution (la date de prise). Pour le premier mois d'une caution AWB, le décompte des jours
commence donc le lendemain de la date de prise et va jusqu'au dernier jour du mois inclus. Il en
va de même lorsque la date de prise et la date de main levée tombent dans le même mois : le jour
de prise n'est pas compté, le jour de main levée l'est. Les mois complets et le prorata de sortie
(du 1er du mois jusqu'à la date de main levée incluse) ne sont pas concernés. Le montant minimum
de la banque continue de s'appliquer si le résultat lui est inférieur.

Exemples pour une caution AWB de 1 000 000 MAD au taux de 1,5 % (diviseur 36 000) :

| Situation | Jours facturés | Commission |
|---|---|---|
| Prise le 19/05, premier mois | du 20/05 au 31/05 = 12 jours | 500,00 MAD |
| Prise le 10/05, main levée le 20/05 | du 11/05 au 20/05 = 10 jours | 416,67 MAD |
| Mois complet de juin | 30 jours | 1 250,00 MAD |

Cette règle s'applique aux commissions calculées à partir du 06/10/2026 ; les commissions déjà
générées auparavant ne sont pas recalculées automatiquement.

---

### 7. Valeurs de configuration

#### Règles de commission par banque (onglet « Commissions » des paramètres des cautions)

Consultables par Finance et Marchés, modifiables (ajout, modification, suppression) par l'administrateur
système seul (GBAN-83). Une banque ne porte qu'une règle ; l'ajout ne propose que les banques sans règle.

| Banque | Montant minimum de commission | Diviseur du prorata journalier |
|---|---|---|
| AWB | 20,00 MAD | 36 000 |
| BMCI | 70,00 MAD | 36 000 |
| CDM | 70,00 MAD | 36 000 |
| SAHAM BANK | 55,00 MAD | 36 000 |

Ces valeurs sont administrables à tout moment par un administrateur système, sans intervention
technique. Elles constituent les valeurs de référence à saisir lors de la mise en service de ce
module — sans configuration enregistrée pour une banque, la génération de commission pour ses
cautions échoue avec une erreur explicite (aucune valeur par défaut n'est appliquée
silencieusement).

#### Autres paramètres

| Paramètre | Valeur | Administrable |
|---|---|---|
| Taux de TVA sur commission | 10 % | Oui (GBAN-83) : onglet « Commissions » des paramètres des cautions, administrateur système, de 0 à 100 %, modification tracée. Le taux s'applique aux commissions calculées après son enregistrement ; les commissions et TVA déjà calculées ne changent pas. |
| Génération fin de mois (AWB, BMCI) | Dernier jour du mois à 20h00 (heure Casablanca) | Non — fréquence fixe |
| Génération début de mois (CDM) | 1er jour du mois à 03h00 (heure Casablanca) | Non — fréquence fixe |

---

### 8. Droits d'accès

| Action | Admin système | Finance (membre ou directeur) | Marchés (membre ou directeur) |
|---|:---:|:---:|:---:|
| Consulter, créer, modifier (avant signature DT), télécharger le PDF d'une demande de caution | ✅ | ✅ | ✅ |
| Supprimer définitivement une demande de caution | ✅ | ❌ | ❌ |
| Consulter, ajouter, modifier, télécharger un modèle standard | ✅ | ✅ | ✅ |
| Supprimer définitivement un modèle standard | ✅ | ❌ | ❌ |
| Consulter, créer, modifier, clôturer une caution | ✅ | ✅ | ✅ |
| Exporter les cautions (PDF ou Excel) | ✅ | ✅ | ✅ |
| Consulter les commissions et TVA sur cautions (et leurs exports) | ✅ | ✅ | ❌ |
| Générer manuellement les commissions du mois | ✅ | ✅ | ❌ |
| Supprimer définitivement une caution | ✅ | ❌ | ❌ |
| Consulter les règles de commission par banque et le taux de TVA des commissions | ✅ | ✅ | ✅ |
| Modifier les règles de commission par banque et le taux de TVA des commissions | ✅ | ❌ | ❌ |
| Modifier les adresses e-mail de courrier d'une banque | ✅ | ✅ | ❌ |
| Modifier le délai, les jours fériés et les adresses en copie | ✅ | ❌ | ❌ |

---

### 9. Audit

Les actions suivantes sont historisées avec l'auteur et la date, et restent consultables
ultérieurement pour toute vérification :

- création, modification ou suppression d'une caution ;
- clôture (main levée) d'une caution ;
- dépôt, modification ou suppression d'une demande de caution ;
- ajout, modification ou suppression d'un modèle standard ;
- modification d'un paramètre des cautions (délai, taux de TVA des commissions, adresses en copie, jours fériés et fêtes) et des adresses e-mail de courrier d'une banque.

La consultation seule (liste, export PDF, tableau des commissions/TVA) n'est pas historisée.

---

### 10. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- création, modification, suppression ou clôture réussie d'une caution ;
- dépôt, modification ou suppression d'une demande de caution ;
- déclenchement, progression et fin des deux traitements mensuels automatiques (fin de mois et
  début de mois), avec le nombre de commissions créées et ignorées ;
- création d'une configuration de commission caution (montant minimum, diviseur) pour une banque.

Les tentatives d'opérations invalides sont également journalisées comme anomalies gérées,
notamment :

- modification, suppression ou clôture d'une caution déjà clôturée ;
- clôture d'une caution sans stratégie de commission enregistrée pour sa banque ;
- génération de commission pour une banque sans configuration enregistrée (seuil minimum,
  diviseur) ;
- commission déjà existante pour une caution à une date d'émission donnée (idempotence).

---

### 11. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Comptes bancaires** | Chaque caution est rattachée à une banque émettrice. |
| **Lignes fonctionnelles** | Chaque caution est rattachée à une nature de ligne fonctionnelle. |
| **Marchés** | Une caution peut être rattachée à un marché (facultatif). |
| **Commission** | Toute commission générée pour une caution (prorata d'entrée, mensuelle, clôture) est créée dans le module Commission. |
| **Impôts et taxes** | La TVA sur commission (BMCI) est créée dans le module Impôts et Taxes. |

---

<a id="chap10"></a>

## Chapitre 10 — Module Décomptes


> Source de vérité métier pour le module Décomptes.

---

### 1. Périmètre du module

Un décompte est un règlement de travaux facturé dans le cadre d'un marché, encaissé auprès d'une
banque désignée. Ce module couvre la saisie, le suivi et le règlement de ces décomptes, ainsi que leur suivi, tant qu'ils ne sont pas réglés, dans l'espace États des encours — Récapitulatif
(chapitre 31).

Contrairement aux modules Préfinancement, Factoring et Droits Constatés, un décompte n'est pas
rattaché à une ligne fonctionnelle et n'intervient pas dans le calcul automatique des agios.

---

### 2. Définitions métier

**Décompte** : règlement de travaux relatif à un marché, portant un montant, une date d'émission
et un libellé obligatoire, encaissé par une banque désignée à la saisie (banque d'encaissement).

**Banque d'encaissement** : banque auprès de laquelle le décompte est réglé. Elle est choisie
librement à la saisie et peut différer de la banque associée au marché lui-même.

| Statut | Signification |
|---|---|
| Prévu | Le décompte est saisi mais pas encore réglé. |
| Payé | Le décompte a été réglé (validation dans le Récapitulatif, qui crée sa transaction). |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 3. Cycle de vie complet

```
[1] Créer le décompte
    (marché, banque d'encaissement, montant, date d'émission, libellé)
        ↓
[2] Le décompte reste "Prévu" tant qu'il n'est pas validé dans le Récapitulatif des États des encours de sa banque d'encaissement
        ↓
[3] Validation dans le Récapitulatif : le statut passe à "Payé" (transaction créée) ; seule l\'annulation de cette transaction le remet à "Prévu"
```

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|---|---|
| Liste des décomptes | Vue principale, filtrable par marché, banque d'encaissement, statut, plage de date d'émission, plage de date d'opération, plage de date valeur, montant exact |
| Création / modification d'un décompte | Formulaire (marché, banque d'encaissement, montant, date d'émission, libellé) |
| Encours des décomptes (États des encours — Récapitulatif) | Les décomptes "Prévu" dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés et validés depuis la carte « Décomptes » du Récapitulatif (chapitre 31) |
| Export (PDF ou Excel) | Export de l'intégralité des décomptes filtrés (pas seulement la page affichée), format et colonnes au choix (Excel : nouveau, 01/12/2026) |

#### Actions disponibles

- **Créer** un décompte.
- **Modifier** un décompte existant.
- Le statut ne se change pas à la main : il passe à « Payé » par la validation et revient à « Prévu » uniquement par l'annulation de sa transaction (chapitre 31).
- **Supprimer** définitivement un décompte — réservé à l'administrateur système, refusé si le
  décompte est déjà Payé.
- **Exporter** la liste des décomptes : bouton **Exporter** (Excel et choix des colonnes depuis le 01/12/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure parmi ID, marché, banque d'encaissement, montant, observation, date d'émission, date d'opération, date de valeur et statut (Prévu / Payé) (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous la colonne Montant si elle est retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Regroupement par marché** (depuis le 01/12/2026) : seules les opérations des marchés actifs sont exportées ; les marchés se suivent par date de création (le plus ancien d'abord) ; dans un marché, les opérations sont classées par date d'émission (la plus ancienne d'abord, celles sans date en dernier). Depuis le 02/12/2026, **chaque marché a son propre tableau** : dans le PDF, l'intitulé « Marché N° — nom », puis le tableau avec ses en-têtes et une ligne **Total** de ses montants ; dans l'Excel, **une feuille par marché** (nommée d'après le numéro du marché), avec la même présentation. Il n'y a pas de total général.
- **Valider** un décompte « Prévu » depuis le Récapitulatif des États des encours (chapitre 31).

---

### 5. Règles métier

1. Le marché et la banque d'encaissement sont obligatoires à la création comme à la modification.
2. Le libellé est un champ de saisie libre obligatoire (contrairement aux modules Préfinancement/
   Factoring/Droits Constatés, où le libellé est généré automatiquement).
3. Un décompte est créé au statut "Prévu" par défaut.
4. Seuls les décomptes "Prévu" dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont proposés à la validation dans le Récapitulatif des États des encours ; le
   tri par défaut de la liste place les décomptes sans date valeur en dernier.
5. Un décompte ne peut être supprimé que s'il est encore au statut "Prévu". Toute tentative de
   suppression d'un décompte déjà Payé est rejetée.

Reprise des données (14/12/2026) : les encaissements 2024 et 2025 du marché GUERCIF-NADOR (04/2023/DRETLO), soit l'avance et les DP 2 à 20 (20 décomptes, 248 813 842,24 DH), ont été ajoutés d'après l'état des encaissements de la Finance du 12/12/2026. Ils sont Payés, encaissés à la BMCI, avec une date d'émission égale à la date d'opération et une date de valeur au jour ouvré suivant. Aucune transaction bancaire n'a été créée pour eux : le premier rapprochement est celui de janvier 2026. L'état ne comporte pas de DP 1.

---

### 6. Sécurité

- Consultation, création, modification, export PDF : équipe Finance (membre ou directeur) ou
  administrateur système.
- Suppression définitive : administrateur système uniquement.

Détail technique (endpoints, guards Angular, sidebar) : `docs/rbac/decomptes.md`.

---

### 7. Audit

Les actions suivantes sont historisées avec l'auteur et la date, et restent consultables
ultérieurement pour toute vérification :

- création, modification ou suppression d'un décompte ;
- changement du statut Prévu/Payé (avec la suppression de la transaction liée quand il remet l'opération « Prévu », voir chapitre 31).

La consultation seule (liste, export PDF) n'est pas historisée.

---

### 8. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- création, modification et suppression réussies d'un décompte ;
- export PDF de la liste.

Les tentatives portant sur un décompte, un marché ou une banque introuvable sont également
journalisées comme anomalies gérées.

---

### 9. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Marchés** | Chaque décompte est rattaché à un marché. |
| **Comptes bancaires** | Chaque décompte est rattaché à une banque d'encaissement. |

---

<a id="chap11"></a>

## Chapitre 11 — Module Préfinancements


> Source de vérité métier pour le module Préfinancements.

---

### 1. Périmètre du module

Un préfinancement est un mouvement de trésorerie lié au financement anticipé d'un marché : soit un
**déblocage** de fonds par la banque, soit un **remboursement** de ces fonds par Staport. Ce module
couvre la saisie, le suivi et le règlement de ces mouvements, ainsi que leur suivi, tant qu'ils ne sont pas réglés, dans l'espace États des encours — Récapitulatif (chapitre 31).

Contrairement au module Décomptes, chaque préfinancement doit être rattaché à une ligne
fonctionnelle Préfinancement active (spécifique ou générale) du marché, et intervient dans le
calcul automatique des agios de cette ligne.

---

### 2. Définitions métier

**Préfinancement** : mouvement de trésorerie (déblocage ou remboursement) relatif à un marché,
portant un montant et une date d'émission. Le libellé est généré automatiquement selon le type de
mouvement (contrairement au module Décomptes, où il est saisi librement).

**Type** :

| Type | Signification |
|---|---|
| Déblocage | La banque verse des fonds de préfinancement à Staport pour ce marché (crédit). |
| Remboursement | Staport rembourse à la banque les fonds préalablement débloqués (débit). |

**Statut** :

| Statut | Signification |
|---|---|
| Prévu | Le mouvement est saisi mais pas encore réglé. |
| Payé | Le mouvement a été réglé (validation dans le Récapitulatif, qui crée sa transaction). |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

**Ligne fonctionnelle Préfinancement active** : ligne fonctionnelle (spécifique au marché en
priorité, sinon générale liée au marché) de nature "PREFINANCEMENT", à laquelle chaque mouvement de
préfinancement est rattaché. Un marché sans ligne Préfinancement active ne peut pas recevoir de
nouveau préfinancement.

---

### 3. Cycle de vie complet

```
[1] Créer le préfinancement (marché, montant, date d'émission, type)
        ↓
[2] Résolution automatique de la ligne fonctionnelle Préfinancement active du marché
    (priorité : ligne spécifique > ligne générale) — échec si aucune ligne active
        ↓
[3] Le mouvement reste \"Prévu\" tant qu'il n'est pas validé dans le Récapitulatif des États des encours de la banque du marché
        ↓
[4] Validation dans le Récapitulatif : le statut passe à "Payé" (transaction créée) ; seule l\'annulation de cette transaction le remet à "Prévu"
```

Si le marché est modifié sur un préfinancement existant, la ligne fonctionnelle active est
re-résolue pour le nouveau marché.

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|---|---|
| Liste des préfinancements | Vue principale, filtrable par marché, banque, type (déblocage/remboursement), statut, plage de date d'émission, plage de date d'opération, plage de date valeur (nouveau, 2026-07-24) |
| Création / modification d'un préfinancement | Formulaire (marché, montant, date d'émission, type) |
| Encours (États des encours — Récapitulatif) | Les remboursements et déblocages "Prévu" dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés et validés depuis la carte correspondante du Récapitulatif (chapitre 31) |
| Suivi de ligne (depuis une ligne fonctionnelle) | Récapitulatif agrégé (total débit, total crédit, reste) et détail des mouvements de préfinancement d'une ligne fonctionnelle générale ou spécifique |

#### Actions disponibles

- **Créer** un préfinancement.
- **Modifier** un préfinancement existant.
- Le statut ne se change pas à la main : il passe à « Payé » par la validation et revient à « Prévu » uniquement par l'annulation de sa transaction (chapitre 31).
- **Supprimer** définitivement un préfinancement — réservé à l'administrateur système, refusé si le
  préfinancement est déjà Payé.
- **Valider** un mouvement « Prévu » depuis le Récapitulatif des États des encours (chapitre 31).
- **Consulter le suivi** des préfinancements d'une ligne fonctionnelle.
- **Exporter** : bouton **Exporter** (Excel et choix des colonnes depuis le 01/12/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure parmi ID, marché, banque, montant, observation, date d'émission, date d'opération, date de valeur, type (Déblocage / Remboursement) et statut (Prévu / Payé) (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous la colonne Montant si elle est retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Regroupement par marché** (depuis le 01/12/2026) : seules les opérations des marchés actifs sont exportées ; les marchés se suivent par date de création (le plus ancien d'abord) ; dans un marché, les opérations sont classées par date d'émission (la plus ancienne d'abord, celles sans date en dernier). Depuis le 02/12/2026, **chaque marché a son propre tableau** : dans le PDF, l'intitulé « Marché N° — nom », puis le tableau avec ses en-têtes et une ligne **Total** de ses montants ; dans l'Excel, **une feuille par marché** (nommée d'après le numéro du marché), avec la même présentation. Il n'y a pas de total général.
- Il n'y a plus d'**Export global** sur cette liste (retiré le 01/12/2026) : l'export de la liste, regroupé par marché, le remplace. La présentation « état par marché » (débit, crédit, reste à payer) reste celle du dossier PDF d'un marché (voir chapitre des marchés).

---

### 5. Règles métier

1. Le marché, le montant, la date d'émission et le type sont obligatoires à la création comme à la
   modification.
2. Un préfinancement est créé au statut "Prévu" par défaut.
3. À la création (ou lors d'un changement de marché en modification), le système recherche la ligne
   fonctionnelle Préfinancement active du marché : la ligne spécifique du marché est prioritaire ;
   à défaut, la ligne générale liée au marché est utilisée. Si aucune des deux n'est active, la
   création/modification est refusée.
4. Le libellé est généré automatiquement : "Déblocage préfinancement marché [nom]" ou
   "Remboursement préfinancement marché [nom]" selon le type.
5. Seuls les mouvements "Prévu" dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont proposés à la validation dans le Récapitulatif des États des encours.
6. Le suivi de ligne fonctionnelle agrège tous les préfinancements des marchés couverts par cette
   ligne : total débit (remboursements), total crédit (déblocages), et reste (crédit − débit).
7. Un préfinancement ne peut être supprimé que s'il est encore au statut "Prévu". Toute tentative de
   suppression d'un préfinancement déjà Payé est rejetée.

---

**Cumul des remboursements (GBAN-40).** Pour un marché, le cumul des remboursements payés ne doit pas dépasser le cumul des déblocages payés (seuls les déblocages payés comptent ; le cumul est propre à chaque marché). Quand une validation de remboursement, ou la modification d'une ligne payée (montant, sens ou marché), ferait dépasser ce cumul, l'application affiche le montant du dépassement et demande confirmation : « Confirmer quand même ? ». Le surplus n'est pas saisi ensuite comme agios ou frais : il reste visible par un avertissement « Dépassement : X DH » calculé à l'affichage (jamais stocké) sur la ligne de remboursement concernée (sa part, remboursements pris dans l'ordre chronologique de leur date de valeur), sur la ligne du marché (somme, sur les trois sources, de l'excédent des remboursements payés sur les déblocages payés) et, dans le récapitulatif, sur un remboursement prévu (« Dépassement prévu » : celui que sa validation provoquerait). Modifier le montant depuis la transaction déclenche le même contrôle. Sans confirmation, rien n'est enregistré ; avec confirmation, l'opération passe. Sur une validation en lot, le contrôle porte sur le cumul de tout le lot et la confirmation vaut pour l'ensemble. Une ligne seulement prévue se modifie librement (elle ne compte pas encore), et une modification qui ne change ni montant, ni sens, ni marché ne déclenche aucune question.

### 6. Sécurité

- Consultation, création, modification et consultation du suivi de ligne : équipe
  Finance (membre ou directeur) ou administrateur système.
- Suppression définitive : administrateur système uniquement.
- Export de la liste (PDF ou Excel) : même niveau d'autorisation que la consultation — équipe Finance (membre ou
  directeur) ou administrateur système. La validation depuis le Récapitulatif suit les droits du
  chapitre 31.

Détail technique (endpoints, guards Angular, sidebar) : `docs/rbac/prefinancements.md`.

---

### 7. Audit

Les actions suivantes sont historisées avec l'auteur et la date, et restent consultables
ultérieurement pour toute vérification :

- création, modification ou suppression d'un préfinancement ;
- changement du statut Prévu/Payé (avec la suppression de la transaction liée quand il remet le mouvement « Prévu », voir chapitre 31).

La consultation seule (liste, suivi de ligne) n'est pas historisée.

---

### 8. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- création, modification et suppression réussies d'un préfinancement.

Les tentatives portant sur un préfinancement, un marché ou une ligne fonctionnelle Préfinancement
introuvable (ou absente/inactive) sont journalisées comme anomalies gérées.

---

### 9. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Marchés** | Chaque préfinancement est rattaché à un marché. |
| **Comptes bancaires** | La banque d'un préfinancement est celle du marché associé. |
| **Lignes fonctionnelles** (générales et spécifiques) | Chaque préfinancement doit être couvert par une ligne fonctionnelle Préfinancement active ; alimente le calcul des agios et l'écran de suivi de ligne. |

---

<a id="chap12"></a>

## Chapitre 12 — Module Factoring


> Source de vérité métier pour le module Factoring.

---

### 1. Périmètre du module

Un factoring est un mouvement de trésorerie lié à la cession de créances d'un marché à un
organisme de factoring : soit un **déblocage** de fonds, soit un **remboursement** de ces fonds.
Ce module couvre la saisie, le suivi et le règlement de ces mouvements, ainsi que leur suivi, tant qu'ils ne sont pas réglés, dans l'espace États des encours — Récapitulatif (chapitre 31).

Comme le module Préfinancement, chaque factoring doit être rattaché à une ligne fonctionnelle
Factoring active (spécifique ou générale) du marché, et intervient dans le calcul automatique des
agios de cette ligne.

---

### 2. Définitions métier

**Factoring** : mouvement de trésorerie (déblocage ou remboursement) relatif à un marché, portant
un montant et une date d'émission. Le libellé est généré automatiquement selon le type de
mouvement.

**Type** :

| Type | Signification |
|---|---|
| Déblocage | L'organisme de factoring verse des fonds à Staport pour ce marché (crédit). |
| Remboursement | Staport rembourse à l'organisme de factoring les fonds préalablement débloqués (débit). |

**Statut** :

| Statut | Signification |
|---|---|
| Prévu | Le mouvement est saisi mais pas encore réglé. |
| Payé | Le mouvement a été réglé (validation dans le Récapitulatif, qui crée sa transaction). |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

**Ligne fonctionnelle Factoring active** : ligne fonctionnelle (spécifique au marché en priorité,
sinon générale liée au marché) de nature "FACTORING", à laquelle chaque mouvement de factoring est
rattaché. Un marché sans ligne Factoring active ne peut pas recevoir de nouveau factoring.

---

### 3. Cycle de vie complet

```
[1] Créer le factoring (marché, montant, date d'émission, type)
        ↓
[2] Résolution automatique de la ligne fonctionnelle Factoring active du marché
    (priorité : ligne spécifique > ligne générale) — échec si aucune ligne active
        ↓
[3] Le mouvement reste \"Prévu\" tant qu'il n'est pas validé dans le Récapitulatif des États des encours de la banque du marché
        ↓
[4] Validation dans le Récapitulatif : le statut passe à "Payé" (transaction créée) ; seule l\'annulation de cette transaction le remet à "Prévu"
```

Si le marché est modifié sur un factoring existant, la ligne fonctionnelle active est re-résolue
pour le nouveau marché.

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|---|---|
| Liste des factorings | Vue principale, filtrable par marché, banque, type (déblocage/remboursement), statut, plage de date d'émission, plage de date d'opération, plage de date valeur (nouveau, 2026-07-24) |
| Création / modification d'un factoring | Formulaire (marché, montant, date d'émission, type) |
| Encours (États des encours — Récapitulatif) | Les remboursements et déblocages "Prévu" dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés et validés depuis la carte correspondante du Récapitulatif (chapitre 31) |
| Suivi de ligne (depuis une ligne fonctionnelle) | Récapitulatif agrégé (total débit, total crédit, reste) et détail des mouvements de factoring d'une ligne fonctionnelle générale ou spécifique |

#### Actions disponibles

- **Créer** un factoring.
- **Modifier** un factoring existant.
- Le statut ne se change pas à la main : il passe à « Payé » par la validation et revient à « Prévu » uniquement par l'annulation de sa transaction (chapitre 31).
- **Supprimer** définitivement un factoring — réservé à l'administrateur système, refusé si le
  factoring est déjà Payé.
- **Valider** un mouvement « Prévu » depuis le Récapitulatif des États des encours (chapitre 31).
- **Consulter le suivi** des factorings d'une ligne fonctionnelle.
- **Exporter** : bouton **Exporter** (Excel et choix des colonnes depuis le 01/12/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure parmi ID, marché, banque, montant, observation, date d'émission, date d'opération, date de valeur, type (Déblocage / Remboursement) et statut (Prévu / Payé) (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous la colonne Montant si elle est retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Regroupement par marché** (depuis le 01/12/2026) : seules les opérations des marchés actifs sont exportées ; les marchés se suivent par date de création (le plus ancien d'abord) ; dans un marché, les opérations sont classées par date d'émission (la plus ancienne d'abord, celles sans date en dernier). Depuis le 02/12/2026, **chaque marché a son propre tableau** : dans le PDF, l'intitulé « Marché N° — nom », puis le tableau avec ses en-têtes et une ligne **Total** de ses montants ; dans l'Excel, **une feuille par marché** (nommée d'après le numéro du marché), avec la même présentation. Il n'y a pas de total général.
- Il n'y a plus d'**Export global** sur cette liste (retiré le 01/12/2026) : l'export de la liste, regroupé par marché, le remplace. La présentation « état par marché » (débit, crédit, reste à payer) reste celle du dossier PDF d'un marché (voir chapitre des marchés).

---

### 5. Règles métier

1. Le marché, le montant, la date d'émission et le type sont obligatoires à la création comme à la
   modification.
2. Un factoring est créé au statut "Prévu" par défaut.
3. À la création (ou lors d'un changement de marché en modification), le système recherche la
   ligne fonctionnelle Factoring active du marché : la ligne spécifique du marché est prioritaire ;
   à défaut, la ligne générale liée au marché est utilisée. Si aucune des deux n'est active, la
   création/modification est refusée.
4. Le libellé est généré automatiquement : "Déblocage factoring marché [nom]" ou "Remboursement
   factoring marché [nom]" selon le type.
5. Seuls les mouvements "Prévu" dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont proposés à la validation dans le Récapitulatif des États des encours.
6. Le suivi de ligne fonctionnelle agrège tous les factorings des marchés couverts par cette
   ligne : total débit (remboursements), total crédit (déblocages), et reste (crédit − débit).
7. Un factoring ne peut être supprimé que s'il est encore au statut "Prévu". Toute tentative de
   suppression d'un factoring déjà Payé est rejetée.

---

**Cumul des remboursements (GBAN-40).** Pour un marché, le cumul des remboursements payés ne doit pas dépasser le cumul des déblocages payés (seuls les déblocages payés comptent ; le cumul est propre à chaque marché). Quand une validation de remboursement, ou la modification d'une ligne payée (montant, sens ou marché), ferait dépasser ce cumul, l'application affiche le montant du dépassement et demande confirmation : « Confirmer quand même ? ». Le surplus n'est pas saisi ensuite comme agios ou frais : il reste visible par un avertissement « Dépassement : X DH » calculé à l'affichage (jamais stocké) sur la ligne de remboursement concernée (sa part, remboursements pris dans l'ordre chronologique de leur date de valeur), sur la ligne du marché (somme, sur les trois sources, de l'excédent des remboursements payés sur les déblocages payés) et, dans le récapitulatif, sur un remboursement prévu (« Dépassement prévu » : celui que sa validation provoquerait). Modifier le montant depuis la transaction déclenche le même contrôle. Sans confirmation, rien n'est enregistré ; avec confirmation, l'opération passe. Sur une validation en lot, le contrôle porte sur le cumul de tout le lot et la confirmation vaut pour l'ensemble. Une ligne seulement prévue se modifie librement (elle ne compte pas encore), et une modification qui ne change ni montant, ni sens, ni marché ne déclenche aucune question.

### 6. Sécurité

- Consultation, création, modification et consultation du suivi de ligne : équipe
  Finance (membre ou directeur) ou administrateur système.
- Suppression définitive : administrateur système uniquement.
- Export de la liste (PDF ou Excel) : même niveau d'autorisation que la consultation — équipe Finance (membre ou
  directeur) ou administrateur système. La validation depuis le Récapitulatif suit les droits du
  chapitre 31.

Détail technique (endpoints, guards Angular, sidebar) : `docs/rbac/factoring.md`.

---

### 7. Audit

Les actions suivantes sont historisées avec l'auteur et la date, et restent consultables
ultérieurement pour toute vérification :

- création, modification ou suppression d'un factoring ;
- changement du statut Prévu/Payé (avec la suppression de la transaction liée quand il remet le mouvement « Prévu », voir chapitre 31).

La consultation seule (liste, suivi de ligne) n'est pas historisée.

---

### 8. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- création, modification et suppression réussies d'un factoring.

Les tentatives portant sur un factoring, un marché ou une ligne fonctionnelle Factoring introuvable
(ou absente/inactive) sont journalisées comme anomalies gérées.

---

### 9. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Marchés** | Chaque factoring est rattaché à un marché. |
| **Comptes bancaires** | La banque d'un factoring est celle du marché associé. |
| **Lignes fonctionnelles** (générales et spécifiques) | Chaque factoring doit être couvert par une ligne fonctionnelle Factoring active ; alimente le calcul des agios et l'écran de suivi de ligne. |

---

<a id="chap13"></a>

## Chapitre 13 — Module Droits Constatés


> Source de vérité métier pour le module Droits Constatés.

---

### 1. Périmètre du module

Un droit constaté est un mouvement de trésorerie lié à un marché : soit un **déblocage** de fonds,
soit un **remboursement** de ces fonds. Ce module couvre la saisie, le suivi et le règlement de ces
mouvements, ainsi que leur suivi, tant qu'ils ne sont pas réglés, dans l'espace États des encours — Récapitulatif (chapitre 31).

Particularité par rapport aux modules Préfinancement et Factoring : la banque d'un droit constaté
n'est **pas** automatiquement celle du marché — c'est un champ propre au mouvement, pré-rempli à
l'écran depuis la banque du marché mais librement modifiable par l'utilisateur (par exemple si les
fonds transitent par un autre compte que celui du marché).

Comme les modules sœurs, chaque droit constaté doit être rattaché à une ligne fonctionnelle Droit
Constaté active du marché, et intervient dans le calcul automatique des agios de cette ligne.

---

### 2. Définitions métier

**Droit constaté** : mouvement de trésorerie (déblocage ou remboursement) relatif à un marché,
portant une banque, un montant et une date d'émission. Le libellé est généré automatiquement selon
le type de mouvement.

**Type** :

| Type | Signification |
|---|---|
| Déblocage | Le Trésor verse des fonds à Staport pour ce marché (crédit). |
| Remboursement | Staport rembourse au Trésor les fonds préalablement débloqués (débit). |

**Statut** :

| Statut | Signification |
|---|---|
| Prévu | Le mouvement est saisi mais pas encore réglé. |
| Payé | Le mouvement a été réglé (validation dans le Récapitulatif, qui crée sa transaction). |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

**Banque du droit constaté** : banque sur laquelle transite le mouvement. À la création, l'écran de
saisie pré-remplit ce champ avec la banque du marché sélectionné dès que celui-ci est choisi, mais
l'utilisateur peut la remplacer par une autre banque avant validation. Une fois enregistrée, la
banque du droit constaté n'est plus liée à celle du marché : modifier la banque du marché par la
suite n'a aucun effet rétroactif sur les droits constatés déjà créés.

**Ligne fonctionnelle Droit Constaté active** : ligne fonctionnelle (spécifique au marché en
priorité, sinon générale liée au marché) de nature "DROIT_CONSTATE", à laquelle chaque mouvement de
droit constaté est rattaché. Un marché sans ligne Droit Constaté active ne peut pas recevoir de
nouveau droit constaté.

---

### 3. Cycle de vie complet

```
[1] Créer le droit constaté (marché, banque, montant, date d'émission, type)
        ↓
[2] Résolution automatique de la ligne fonctionnelle Droit Constaté active du marché
    (priorité : ligne spécifique > ligne générale) — échec si aucune ligne active
        ↓
[3] Le mouvement reste \"Prévu\" tant qu'il n'est pas validé dans le Récapitulatif des États des encours de la banque du droit constaté
        ↓
[4] Validation dans le Récapitulatif : le statut passe à "Payé" (transaction créée) ; seule l\'annulation de cette transaction le remet à "Prévu"
```

Si le marché est modifié sur un droit constaté existant, la ligne fonctionnelle active est
re-résolue pour le nouveau marché. La banque est systématiquement mise à jour à partir de la valeur
choisie sur le formulaire, qu'il y ait ou non changement de marché.

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|---|---|
| Liste des droits constatés | Vue principale, filtrable par marché, banque, type (déblocage/remboursement), statut, plage de date d'émission, plage de date d'opération, plage de date valeur (nouveau, 2026-07-24) |
| Création / modification d'un droit constaté | Formulaire (marché, banque, montant, date d'émission, type) — la banque est pré-remplie depuis le marché mais reste modifiable |
| Encours (États des encours — Récapitulatif) | Les remboursements et déblocages "Prévu" dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés et validés depuis la carte correspondante du Récapitulatif (chapitre 31) |
| Suivi de ligne (depuis une ligne fonctionnelle) | Récapitulatif agrégé (total débit, total crédit, reste) et détail des mouvements de droit constaté d'une ligne fonctionnelle générale ou spécifique |

#### Actions disponibles

- **Créer** un droit constaté.
- **Modifier** un droit constaté existant.
- Le statut ne se change pas à la main : il passe à « Payé » par la validation et revient à « Prévu » uniquement par l'annulation de sa transaction (chapitre 31).
- **Supprimer** définitivement un droit constaté — réservé à l'administrateur système, refusé si le
  droit constaté est déjà Payé.
- **Valider** un mouvement « Prévu » depuis le Récapitulatif des États des encours (chapitre 31).
- **Consulter le suivi** des droits constatés d'une ligne fonctionnelle.
- **Exporter** : bouton **Exporter** (Excel et choix des colonnes depuis le 01/12/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure parmi ID, marché, banque, montant, observation, date d'émission, date d'opération, date de valeur, type (Déblocage / Remboursement) et statut (Prévu / Payé) (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous la colonne Montant si elle est retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Regroupement par marché** (depuis le 01/12/2026) : seules les opérations des marchés actifs sont exportées ; les marchés se suivent par date de création (le plus ancien d'abord) ; dans un marché, les opérations sont classées par date d'émission (la plus ancienne d'abord, celles sans date en dernier). Depuis le 02/12/2026, **chaque marché a son propre tableau** : dans le PDF, l'intitulé « Marché N° — nom », puis le tableau avec ses en-têtes et une ligne **Total** de ses montants ; dans l'Excel, **une feuille par marché** (nommée d'après le numéro du marché), avec la même présentation. Il n'y a pas de total général.
- Il n'y a plus d'**Export global** sur cette liste (retiré le 01/12/2026) : l'export de la liste, regroupé par marché, le remplace. La présentation « état par marché » (débit, crédit, reste à payer) reste celle du dossier PDF d'un marché (voir chapitre des marchés).

---

### 5. Règles métier

1. Le marché, la banque, le montant, la date d'émission et le type sont obligatoires à la création
   comme à la modification.
2. Un droit constaté est créé au statut "Prévu" par défaut.
3. À la création (ou lors d'un changement de marché en modification), le système recherche la ligne
   fonctionnelle Droit Constaté active du marché : la ligne spécifique du marché est prioritaire ; à
   défaut, la ligne générale liée au marché est utilisée. Si aucune des deux n'est active, la
   création/modification est refusée.
4. La banque du droit constaté est celle choisie explicitement par l'utilisateur sur le formulaire
   (l'écran la pré-remplit avec la banque du marché dès sa sélection, mais ne l'impose pas) ; elle
   est indépendante de la banque du marché en base et n'est jamais recalculée automatiquement après
   création.
5. Le libellé est généré automatiquement : "Déblocage droit constaté marché [nom]" ou
   "Remboursement droit constaté marché [nom]" selon le type.
6. Seuls les mouvements "Prévu" dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont proposés à la validation dans le Récapitulatif des États des encours, sous
   la banque propre du droit constaté (et non celle du marché).
7. Le suivi de ligne fonctionnelle agrège tous les droits constatés des marchés couverts par cette
   ligne : total débit (remboursements), total crédit (déblocages), et reste (crédit − débit).
8. Un droit constaté ne peut être supprimé que s'il est encore au statut "Prévu". Toute tentative de
   suppression d'un droit constaté déjà Payé est rejetée.

---

**Cumul des remboursements (GBAN-40).** Pour un marché, le cumul des remboursements payés ne doit pas dépasser le cumul des déblocages payés (seuls les déblocages payés comptent ; le cumul est propre à chaque marché). Quand une validation de remboursement, ou la modification d'une ligne payée (montant, sens ou marché), ferait dépasser ce cumul, l'application affiche le montant du dépassement et demande confirmation : « Confirmer quand même ? ». Le surplus n'est pas saisi ensuite comme agios ou frais : il reste visible par un avertissement « Dépassement : X DH » calculé à l'affichage (jamais stocké) sur la ligne de remboursement concernée (sa part, remboursements pris dans l'ordre chronologique de leur date de valeur), sur la ligne du marché (somme, sur les trois sources, de l'excédent des remboursements payés sur les déblocages payés) et, dans le récapitulatif, sur un remboursement prévu (« Dépassement prévu » : celui que sa validation provoquerait). Modifier le montant depuis la transaction déclenche le même contrôle. Sans confirmation, rien n'est enregistré ; avec confirmation, l'opération passe. Sur une validation en lot, le contrôle porte sur le cumul de tout le lot et la confirmation vaut pour l'ensemble. Une ligne seulement prévue se modifie librement (elle ne compte pas encore), et une modification qui ne change ni montant, ni sens, ni marché ne déclenche aucune question.

### 6. Sécurité

- Consultation, création, modification et consultation du suivi de ligne : équipe
  Finance (membre ou directeur) ou administrateur système.
- Suppression définitive : administrateur système uniquement.
- Export de la liste (PDF ou Excel) : même niveau d'autorisation que la consultation — équipe Finance (membre ou
  directeur) ou administrateur système. La validation depuis le Récapitulatif suit les droits du
  chapitre 31.

Détail technique (endpoints, guards Angular, sidebar) : `docs/rbac/droits-constate.md`.

---

### 7. Audit

Les actions suivantes sont historisées avec l'auteur et la date, et restent consultables
ultérieurement pour toute vérification :

- création, modification ou suppression d'un droit constaté ;
- changement du statut Prévu/Payé (avec la suppression de la transaction liée quand il remet le mouvement « Prévu », voir chapitre 31).

La consultation seule (liste, suivi de ligne) n'est pas historisée.

---

### 8. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- création, modification et suppression réussies d'un droit constaté.

Les tentatives portant sur un droit constaté, un marché, une banque ou une ligne fonctionnelle
Droit Constaté introuvable (ou absente/inactive) sont journalisées comme anomalies gérées.

---

### 9. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Marchés** | Chaque droit constaté est rattaché à un marché. |
| **Comptes bancaires** | Le droit constaté référence une banque propre, distincte de celle du marché (pré-remplie à la saisie, modifiable). |
| **Lignes fonctionnelles** (générales et spécifiques) | Chaque droit constaté doit être couvert par une ligne fonctionnelle Droit Constaté active ; alimente le calcul des agios et l'écran de suivi de ligne. |

---

Les marchés et les produits financiers rattachés aux comptes génèrent des flux financiers à régler concrètement — encaissements et décaissements. Les moyens de paiement sont les instruments par lesquels ces flux transitent effectivement sur les comptes bancaires.

<a id="chap13bis"></a>

## Chapitre 13 bis — Module Crédit spot

> Source de vérité métier pour le module Crédit spot. Ce chapitre décrit la ligne de crédit elle-même (**étape 1**), ses **déblocages** (**étape 2b**, section 11) et ses **remboursements** (**étape 3**, section 12), y compris les agios dus à chaque remboursement (section 12, « Agios du remboursement »), puis l'**encours et le disponible** de chaque crédit à une date choisie (section 13) et l'**alerte d'expiration** (section 14).

---

### 1. Périmètre du module

Un crédit spot est une ligne de crédit à court terme ouverte par une banque au profit de Staport : la banque accorde un **plafond** de financement, à un **taux annuel**, pendant une **période de validité**. Ce module enregistre ces lignes de crédit et les rend consultables, exportables et archivables. Il porte aussi les **déblocages** (sommes tirées sur la ligne, section 11) et les **remboursements** (section 12), avec leurs agios, et suit l'**encours** de chaque ligne (section 13) et son **expiration** (section 14).

---

### 2. Définitions métier

**Crédit spot** : une ligne de crédit rattachée à une banque, définie par son plafond, son taux annuel, sa date de début et sa date de fin.

**Plafond** : montant maximum que Staport peut utiliser sur cette ligne, en dirhams (MAD). Toujours strictement supérieur à zéro.

**Taux annuel** : taux d'intérêt de la ligne, exprimé en pourcentage par an, entre 0 % et 100 %. C'est le taux appliqué aux agios de chaque remboursement (section 12, « Agios du remboursement »).

**Période de validité** : de la date de début à la date de fin, bornes comprises.

**Statut** : l'un des deux suivants :
- **Actif** : la ligne est en vigueur et peut être modifiée.
- **Archivé** : la ligne est clôturée ; elle reste consultable mais ne peut plus être modifiée.

Il n'y a ni référence, ni libellé, ni observation sur un crédit spot, et tous les montants sont en dirhams : il n'y a pas de choix de devise.

---

### 3. Cycle de vie d'un crédit spot

```
Création
  ↓
ACTIF ──→ Modification (autant de fois que nécessaire)
  │
  └──→ Archivage ──→ ARCHIVÉ (définitif)
```

---

### 4. Règles métier

#### Création

1. La banque, le plafond, le taux annuel, la date de début et la date de fin sont obligatoires.
2. Le plafond est strictement supérieur à zéro, avec au plus deux décimales ; le taux annuel est compris entre 0 et 100 %, avec au plus quatre décimales.
3. La date de fin ne peut pas précéder la date de début ; une date de fin égale à la date de début est acceptée.
4. Le statut d'un crédit créé est toujours **Actif**.
5. Une banque peut avoir **plusieurs crédits actifs en même temps** : il n'y a aucune limite ni contrôle de chevauchement.

#### Modification

6. Un crédit **actif** peut être modifié (banque, plafond, taux, dates), avec les mêmes contrôles qu'à la création.
7. Un crédit **archivé** ne peut plus être modifié : toute tentative est refusée avec le message « le crédit est archivé ».
7 bis. Dès qu'un crédit porte au moins un déblocage ou un remboursement (prévu ou payé), sa modification est encadrée ; chaque refus est net, avec un message explicite :
   - la **banque** ne peut plus changer ;
   - le **plafond** ne peut pas **baisser** sous l'encours prévisionnel le plus haut que le crédit atteint, à quelque date que ce soit (section 11, règle 5) ; le message donne cet encours et sa date. Un plafond inchangé ou relevé n'est jamais refusé pour cette raison ;
   - la **période** (date de début, date de fin) doit continuer de contenir la date d'émission de **chaque** déblocage ; le message nomme le premier déblocage qui en sortirait et sa date ;
   - la **date de début** ne peut pas dépasser la date d'émission d'un **remboursement** (section 12, règle 3) ; le message nomme le premier remboursement concerné et sa date ;
   - le **taux annuel** reste librement modifiable.

#### Archivage

8. L'archivage est **définitif** : un crédit archivé ne se réactive pas. Pour reprendre une activité avec la banque, on **crée une nouvelle ligne**.
9. Archiver un crédit déjà archivé est refusé.

#### Suppression

10. La suppression d'un crédit est réservée à l'administrateur système. Un crédit qui porte au moins un déblocage ou un remboursement (prévu ou payé) ne peut pas être supprimé : il s'archive.
11. L'archivage d'un crédit est refusé tant qu'il porte un déblocage **prévu** ou un remboursement **prévu** : il faut d'abord le payer ou le supprimer.

---

### 5. Liste de choix

Dans les écrans qui demandent de choisir un crédit (déblocages, remboursements), seuls les **crédits actifs** sont proposés, avec une recherche paginée côté serveur : les crédits archivés n'apparaissent jamais dans ces choix, mais restent visibles dans la liste du module.

---

### 6. Export

La liste des crédits spot s'exporte en **PDF** (paysage) et en **Excel**. L'export reprend l'ensemble des crédits correspondant aux filtres appliqués à l'écran (banque, statut ; statut Actif par défaut), pas seulement la page affichée, ainsi que la **date de l'encours** et la **vue des opérations** choisies (section 13). Colonnes : banque, plafond (DH), encours (DH), disponible (DH), taux annuel (%), date de début, date de fin, statut. Le sous-titre indique la date d'export, la date de l'encours lorsqu'elle est passée (« Encours au jj/mm/aaaa »), la mention « Opérations payées uniquement » lorsque cette vue est choisie, et le nombre de crédits.

---

### 7. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter, créer, modifier, archiver, exporter | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un crédit | Administrateur système uniquement |

Les autres départements n'ont aucun accès au module.

---

### 8. Audit

Toute création, modification, archivage et suppression d'un crédit spot est historisée : auteur, date et valeurs avant/après restent consultables ultérieurement.

---

### 9. Logs et indicateurs

Les accès au module génèrent des événements journalisés utiles au diagnostic. Deux indicateurs de suivi donnent le nombre de crédits spot actifs et le nombre de crédits archivés.

---

### 10. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque crédit spot est rattaché à une banque. |
| **Déblocages** | Chaque déblocage est tiré sur un crédit actif ; le plafond et la période de validité du crédit le bornent (section 11). |
| **Remboursements** | Chaque remboursement est rattaché à un crédit (jamais à un déblocage) ; le total des remboursements d'un crédit ne dépasse jamais celui de ses déblocages (section 12). |
| **Transactions et rapprochement** | Le paiement d'un déblocage crée une transaction d'encaissement, celui d'un remboursement une transaction de décaissement, dans le rapprochement de la banque du crédit. |
| **États des encours (Récapitulatif)** | Les déblocages prévus apparaissent sous « Crédit spot – Déblocage » (encaissements), les remboursements prévus sous « Crédit spot – Remboursement » (décaissements). |
| **Agios** | Chaque remboursement payé porte un agios « Crédit spot », calculé au taux du crédit (section 12, « Agios du remboursement ») et rapproché dans le module Agios (chapitre 23). |
| **Notifications** | Chaque dimanche, les crédits actifs proches de leur date de fin, ou déjà expirés, font l'objet d'une notification (section 14). |

---

### 11. Déblocages de crédit spot

#### Définition

Un **déblocage** est une somme tirée sur un crédit spot : la banque verse à Staport tout ou partie du plafond. C'est un **encaissement**. Il comporte : le crédit, un libellé, une observation, un montant (strictement positif, deux décimales), une date d'émission (jour du versement attendu) et une date d'échéance (jour où la somme est due à la banque), toutes deux obligatoires.

**Statuts** : **Prévu** (annoncé, pas encore versé) puis **Payé** (versé : une transaction existe dans le rapprochement, avec date d'opération et date de valeur).

#### Règles à la saisie

1. Le crédit choisi doit être **actif**.
2. Le montant est strictement supérieur à zéro, avec au plus deux décimales.
3. La date d'échéance est **postérieure** à la date d'émission.
4. La date d'émission est comprise dans la **période de validité du crédit** (bornes incluses).
5. **Plafond daté** : le plafond se contrôle **date par date**, sur l'**encours prévisionnel** du crédit (section 13) : à chaque date, déblocages moins remboursements, un mouvement payé comptant à partir de sa date de valeur et un mouvement prévu à partir de sa date d'émission. Un déblocage est **refusé** si, avec lui, cet encours dépasserait le plafond à **une date quelconque**. À la création, le remboursement créé automatiquement à son échéance (règle 5 bis) est pris en compte : le déblocage occupe donc le plafond de sa date d'émission à sa date d'échéance. Un remboursement ne libère du plafond qu'**à partir de sa date**. Le message donne le plafond, la **première date** de dépassement et l'encours qu'atteindrait alors le crédit. Aucune confirmation ni contournement n'est proposé. Exemple : crédit de 300 000 DH ; un déblocage de 300 000 DH émis le 10/12 à échéance du 10/01 ; un second de 300 000 DH émis le 20/12 est refusé (600 000 DH le 20/12), tandis qu'un second émis le 10/01 est accepté (le premier est remboursé ce jour-là). Seule une date où l'opération fait **monter** l'encours au-delà du plafond lui est reprochée : un dépassement déjà présent, que l'opération n'aggrave pas, ne la bloque pas.
5 bis. **Remboursement automatique** : créer un déblocage crée en même temps un **remboursement prévu** sur le même crédit, du même montant, émis à la **date d'échéance** du déblocage, avec le libellé « Remboursement – » suivi du libellé du déblocage (coupé à 255 caractères) et la même observation. Ce remboursement n'est lié au déblocage par aucun lien : c'est aussitôt un remboursement ordinaire (section 12), que l'on modifie, complète ou supprime librement ; il n'est créé **qu'à la création** du déblocage, jamais à sa modification.
6. Libellé et observation sont obligatoires (255 caractères au plus).

#### Modification

7. Un déblocage **prévu** est entièrement modifiable, crédit compris, avec les mêmes contrôles qu'à la création : le plafond daté est recalculé avec le déblocage tel qu'il sera (montant et date d'émission), sans le compter deux fois. Le remboursement créé avec lui **ne suit pas** la modification : l'écran le rappelle sous la date d'échéance.
8. Un déblocage **payé** ne se modifie **jamais** depuis l'écran des déblocages : on modifie la **transaction** correspondante dans le rapprochement (montant, date d'émission), et le déblocage se met à jour automatiquement. Le plafond daté est contrôlé de la même façon (le déblocage payé comptant à sa date de valeur) et un dépassement est refusé. La date de valeur ne peut pas précéder la date d'émission (règle 9).
8 bis. **Couverture des remboursements** : baisser le montant d'un déblocage, le déplacer vers un autre crédit, le supprimer ou annuler sa transaction est **refusé** si, après l'opération, les remboursements du crédit dépasseraient ses déblocages — tous statuts confondus d'une part, payés contre payés d'autre part. Le message donne les deux totaux et le remède : réduire ou supprimer d'abord un remboursement prévu (ou, pour les payés, remettre d'abord un remboursement payé à « prévu »). En pratique, supprimer un déblocage suppose d'abord de supprimer ou réduire le remboursement prévu créé avec lui.

#### Paiement (passage au rapprochement)

9. Un déblocage prévu se valide depuis le **Récapitulatif** (source « Crédit spot – Déblocage »), dans le rapprochement de la banque du crédit : l'utilisateur renseigne la date de valeur, la date d'opération et la TVA déductible. Une transaction d'**encaissement** est créée, le déblocage passe à **Payé** et quitte le récapitulatif des prévus. La **date de valeur** ne peut pas précéder la **date d'émission** du déblocage : sinon la validation est refusée (« La date de valeur (jj/mm/aaaa) ne peut pas précéder la date d'émission de l'opération (jj/mm/aaaa) »). Il n'y a pas de contrôle du plafond à la validation : la date de valeur est un fait bancaire.
10. Dans le récapitulatif, un déblocage prévu est daté de sa **date d'émission** ; la date d'échéance figure dans sa propre colonne.

#### Retour à « Prévu »

11. Un déblocage payé redevient « prévu » uniquement par l'annulation de sa transaction (écran Rapprochement, équipe Finance ou administrateur système, chapitre 31) : ses dates d'opération et de valeur sont effacées. Il n'existe aucun bouton de retour dans la liste.
12. Cette annulation est refusée si le **crédit est archivé** (un crédit archivé ne reçoit plus de déblocage prévu), si le rapprochement est définitivement clôturé, si les remboursements payés du crédit dépasseraient alors ses déblocages payés (règle 8 bis), ou si un remboursement payé du crédit dépasserait alors ce qui était débloqué et payé à sa date de valeur (section 12, « Agios du remboursement », règle 16).

#### Suppression

13. La suppression est réservée à l'administrateur système, uniquement pour un déblocage **prévu** sans transaction, et sous réserve de la règle 8 bis. Un déblocage payé ne se supprime pas : on annule d'abord sa transaction.

#### Liste, filtres et export

La liste présente : banque, crédit (plafond et période), libellé, montant, date d'émission, date d'échéance, statut, date d'opération, date de valeur, observation. Filtres : banque, libellé, observation, statut, montant min./max., et une plage pour chacune des quatre dates. L'export **PDF** (paysage) et **Excel** reprend tous les déblocages correspondant aux filtres, pas seulement la page affichée.

#### Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter, créer, modifier un déblocage prévu, exporter, valider dans le rapprochement | Équipe Finance (membres et directeur), Administrateur système |
| Annuler la transaction d'un déblocage payé (retour à « prévu ») | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un déblocage | Administrateur système uniquement |

#### Audit

Création, modification, validation, annulation de la transaction et suppression sont historisées (auteur, date, valeurs avant/après).

---

### 12. Remboursements de crédit spot

#### Définition

Un **remboursement** est une somme rendue par Staport à la banque sur un crédit spot. C'est un **décaissement**. Il est rattaché au **crédit seulement**, jamais à un déblocage : un remboursement peut couvrir plusieurs déblocages, et l'utilisateur n'a pas à dire lequel il rembourse. Il comporte : le crédit, un libellé, une observation, un montant (strictement positif, deux décimales) et une date d'émission (jour prévu du remboursement), obligatoires. Il n'a **pas** de date d'échéance. La banque est celle du crédit.

**Statuts** : **Prévu** puis **Payé** (une transaction existe dans le rapprochement, avec date d'opération et date de valeur).

**Origine** : un remboursement est soit créé à la main, soit créé automatiquement avec un déblocage (section 11, règle 5 bis). Les deux se traitent exactement de la même façon.

#### Règle « remboursements ≤ déblocages »

Le total des remboursements d'un crédit ne dépasse **jamais** le total de ses déblocages. Le contrôle est fait deux fois, et chaque dépassement est **refusé net**, sans confirmation, avec un message donnant les deux totaux :
- **à la saisie** (création, modification d'un remboursement prévu, modification du montant de sa transaction) : remboursements **prévus et payés** contre déblocages **prévus et payés** ;
- **au paiement** (validation dans le rapprochement, modification du montant de sa transaction) : remboursements **payés** contre déblocages **payés**. Un remboursement ne se paie donc qu'une fois des déblocages payés suffisants enregistrés.

Côté déblocages, la même règle empêche de baisser, déplacer, supprimer ou d'annuler la transaction d'un déblocage si elle cessait d'être vraie (section 11, règle 8 bis).

#### Chronologie datée (GBAN-87)

Les totaux ne suffisent pas : les remboursements ne dépassent les déblocages à **aucune date**. Le contrôle se fait date par date, sur l'**encours prévisionnel** du crédit (section 13 : déblocages moins remboursements, un mouvement payé comptant à partir de sa date de valeur, un mouvement prévu à partir de sa date d'émission) : cet encours ne doit jamais devenir **négatif**. Un remboursement ne peut donc pas être émis avant les déblocages qui le couvrent. Exemple : déblocage de 300 000 DH émis le 10/12 ; un remboursement anticipé de 100 000 DH émis le 05/12 est refusé, même si les totaux tiennent ; émis le 10/12, il est accepté.

Le contrôle s'applique, avec refus net, à la création, la modification et la suppression d'un déblocage ou d'un remboursement prévu, et à la modification du montant ou de la date d'émission de leur transaction. Le message donne la première date à découvert et le montant du dépassement : « Opération impossible : le jj/mm/aaaa, les remboursements du crédit spot dépasseraient ses déblocages de X DH (…). Un remboursement ne peut pas précéder les déblocages qui le couvrent. »

Comme pour le plafond daté, seule une date où l'opération **crée ou aggrave** le découvert lui est reprochée. Le **paiement** (validation) et la **date de valeur** d'une transaction ne sont jamais refusés pour cette raison : ce sont des faits bancaires. Un déblocage payé à une date de valeur tardive peut donc laisser un remboursement prévu à découvert : l'opération passe, l'agios prévisionnel de ce remboursement ne compte pas d'intérêts sur la part découverte (règle 15 bis), et une modification ultérieure du remboursement qui aggraverait ce découvert est refusée. L'annulation d'une transaction n'est pas non plus contrôlée sur ce point.

#### Règles à la saisie

1. Le crédit choisi doit être **actif** ; un crédit archivé ne reçoit plus de remboursement.
2. Le montant est strictement supérieur à zéro, avec au plus deux décimales.
3. La date d'émission ne peut pas **précéder la date de début** du crédit (refus : « La date d'émission du remboursement (…) ne peut pas précéder la date de début du crédit spot (…) »). Elle peut en revanche tomber **après la date de fin** du crédit (remboursement tardif).
4. Libellé et observation sont obligatoires (255 caractères au plus).
5. La règle « remboursements ≤ déblocages » (saisie) et la chronologie datée s'appliquent ; à la modification, le remboursement ne se compte pas deux fois.

#### Modification

6. Un remboursement **prévu** est entièrement modifiable, crédit compris, avec les mêmes contrôles qu'à la création.
7. Un remboursement **payé** ne se modifie jamais depuis l'écran des remboursements : on modifie la **transaction** correspondante dans le rapprochement (montant, dates, libellé, observation, TVA) et le remboursement se met à jour automatiquement. Un nouveau montant qui ferait dépasser les déblocages (tous statuts, ou payés contre payés) est refusé.
7 bis. **Protection du plafond** : comme un remboursement libère du plafond à partir de sa date (règle 10), le **réduire**, le **reporter** à une date plus tardive, le **déplacer** vers un autre crédit, le **supprimer**, ou réduire le montant ou reporter la date d'émission de sa **transaction**, est **refusé** si l'encours prévisionnel du crédit d'origine dépassait alors son plafond à une date quelconque (section 11, règle 5). Le message donne l'encours qu'atteindrait le crédit, la date et son plafond, et indique le remède : réduire ou supprimer d'abord un déblocage prévu. Augmenter un remboursement ou l'avancer n'est jamais refusé pour cette raison.

#### Paiement (passage au rapprochement)

8. Un remboursement prévu se valide depuis le **Récapitulatif** (source « Crédit spot – Remboursement »), dans le rapprochement de la banque du crédit : l'utilisateur renseigne la date de valeur, la date d'opération et la TVA déductible. Une transaction de **décaissement** du montant du remboursement est créée, le remboursement passe à **Payé** et reprend les dates, le libellé et l'observation de la transaction ; il quitte le récapitulatif des prévus. Comme pour un déblocage, la **date de valeur** ne peut pas précéder la **date d'émission** du remboursement (refus net) ; ce contrôle vaut aussi à la modification de la transaction.
9. Dans le récapitulatif, un remboursement prévu est daté de sa **date d'émission** et classé dans la famille des financements.
10. Un remboursement, prévu ou payé, libère du plafond du crédit **à partir de sa date** : sa date d'émission s'il est prévu, sa date de valeur s'il est payé (section 11, règle 5).

#### Retour à « Prévu »

11. Un remboursement payé redevient « prévu » uniquement par l'annulation de sa transaction (écran Rapprochement, équipe Finance ou administrateur système, chapitre 31) : ses dates d'opération et de valeur sont effacées et son agios redevient prévisionnel (règle 18). Il n'existe aucun bouton de retour dans la liste. L'annulation est refusée si le **crédit est archivé**, si le rapprochement est définitivement clôturé, ou si l'agios du remboursement est déjà rapproché (règle 18).

#### Suppression

12. La suppression est réservée à l'administrateur système, uniquement pour un remboursement **prévu** sans transaction. Son agios prévisionnel est supprimé avec lui. Un remboursement payé ne se supprime pas : on annule d'abord sa transaction.

#### Agios du remboursement

13. **Création** : dès qu'un remboursement existe, même **prévu** (créé à la main ou automatiquement avec son déblocage), un agios lui est créé automatiquement dans le module Agios : type **Crédit spot**, rattaché à ce remboursement seul, statut **À payer**. Tant que le remboursement est prévu, c'est un **agios prévisionnel** : il est daté de la date d'émission du remboursement et figure à cette date dans le Récapitulatif et la trésorerie prévisionnelle ; une fois le remboursement payé, il est daté de sa date de valeur. Libellé : « Agios crédit spot {banque} – remboursement du jj/mm/aaaa – crédit n° N ». L'observation détaille le calcul : montant remboursé, crédit, taux, puis pour chaque déblocage consommé sa part, sa date de valeur et son nombre de jours.
14. **Ordre « premier débloqué, premier remboursé »** : les déblocages **payés** du crédit sont classés par date de valeur (puis par ordre d'enregistrement à date égale) ; les remboursements **payés** du crédit sont classés de même. Chaque remboursement consomme ce qui reste des déblocages les plus anciens, jusqu'à couvrir son montant ; un remboursement peut donc porter sur plusieurs déblocages, et un déblocage être remboursé en plusieurs fois. Les remboursements **prévus** passent ensuite, classés par date d'émission : ils consomment ce qui reste dû, déblocages payés (à leur date de valeur) et déblocages prévus (à leur date d'émission) confondus, du plus ancien au plus récent. Les agios des remboursements payés ne dépendent donc jamais des opérations prévues.
15. **Formule** : pour chaque part consommée, nombre de jours = de la date de valeur du déblocage (non comptée) à la date de valeur du remboursement (comptée). Intérêts HT = somme des (part × jours) × taux annuel du crédit ÷ 36 000, arrondis une seule fois au centime (au plus proche). TTC = HT + TVA, avec une TVA de 10 % tant que le taux réel n'est pas connu ; le taux et le montant TTC facturés sont saisis au rapprochement de l'agios, comme pour tout agios individuel. Exemple à 6 % : déblocages de 100 000 DH (valeur 10/12/2026) et 50 000 DH (valeur 20/12/2026), remboursement de 120 000 DH (valeur 09/01/2027) : 100 000 × 30 jours + 20 000 × 20 jours, × 6 ÷ 36 000 = 566,67 DH HT, 623,34 DH TTC ; un second remboursement de 30 000 DH (valeur 19/01/2027) donne 30 000 × 30 jours × 6 ÷ 36 000 = 150,00 DH HT.
15 bis. **Agios prévisionnel** : pour un remboursement prévu, la même formule s'applique en prenant sa **date d'émission** comme fin de période, et pour un déblocage prévu sa date d'émission comme début. Un remboursement créé automatiquement est émis à l'échéance de son déblocage : son agios prévisionnel court donc de l'émission du déblocage à son échéance. Exemple à 6 % : déblocage prévu de 200 000 DH émis le 10/12/2026, échéance le 10/01/2027 : 200 000 × 31 jours × 6 ÷ 36 000 = 1 033,33 DH HT, 1 136,66 DH TTC. La part d'un remboursement prévu qu'aucun déblocage ne couvre encore à sa date (cas d'un déblocage payé à une date de valeur tardive) ne porte pas d'intérêts ; aucun refus n'en découle.
16. **Chronologie impossible** : si un remboursement payé dépasse ce qui était débloqué et payé à sa date de valeur, l'opération qui provoquerait cette situation est refusée en entier : « Chronologie impossible : le remboursement du jj/mm/aaaa (X DH) dépasse de Y DH ce qui a été débloqué et payé à cette date de valeur… ». Cela concerne la validation d'un remboursement, la modification d'une transaction (montant, date de valeur) et l'annulation de la transaction d'un déblocage.
17. **Recalcul** : à chaque création, modification ou suppression d'un déblocage ou d'un remboursement prévu, à chaque validation, modification de transaction ou annulation de transaction d'un déblocage ou d'un remboursement du crédit, et à chaque modification du taux du crédit, tous les agios **non rapprochés** du crédit, prévisionnels compris, sont recalculés ensemble (un agios manquant est créé). Quand un déblocage ou un remboursement change de crédit, les deux crédits sont recalculés. Un agios **rapproché** (payé), ou dont le montant facturé est déjà saisi, reste figé : ni son calcul ni son facturé ne changent.
17 bis. **Rapprochement** : l'agios d'un remboursement **prévu** ne se rapproche pas, puisque la banque facture les intérêts au remboursement : « Cet agios est prévisionnel : son remboursement de crédit spot est encore prévu. Payez d'abord le remboursement, puis rapprochez son agios. »
18. **Annulation du remboursement** : annuler la transaction d'un remboursement remet son agios en prévisionnel (recalculé jusqu'à la date d'émission du remboursement) s'il n'est pas rapproché. S'il est rapproché, l'annulation est refusée : « Ce remboursement possède un agios déjà rapproché. Annulez d'abord la transaction de l'agios N, puis annulez la transaction du remboursement. » Elle est aussi refusée tant que l'agios porte des compléments (chapitre 23).
19. **Pas de modification directe** : l'agios d'un remboursement ne se modifie ni ne se supprime depuis la liste des agios ; il suit son remboursement. Les remboursements payés avant la mise en service de ce calcul n'ont pas reçu d'agios rétroactif : ils en reçoivent un au prochain recalcul de leur crédit.
20. **Affichage** : la liste et les exports PDF et Excel des remboursements montrent une colonne **Agios TTC (DH)** : le facturé TTC si l'agios est rapproché, sinon le calculé TTC, marqué à l'écran « prévisionnel » tant que le remboursement est prévu et « calculé » une fois payé. Le montant est lu dans l'agios, jamais recopié sur le remboursement. La fiche de calcul de l'agios (module Agios) détaille chaque part : date du déblocage, montant remboursé et jours ; pour un agios prévisionnel, son origine est « Remboursement prévu du jj/mm/aaaa ».

#### Liste, filtres et export

La liste présente : banque, crédit (plafond et période), libellé, montant, agios TTC (règle 20), date d'émission, statut, date d'opération, date de valeur, observation. Filtres : banque, libellé, observation, statut, montant min./max., et une plage pour chacune des trois dates. L'export **PDF** (paysage) et **Excel** reprend tous les remboursements correspondant aux filtres, pas seulement la page affichée.

#### Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter, créer, modifier un remboursement prévu, exporter, valider dans le rapprochement | Équipe Finance (membres et directeur), Administrateur système |
| Annuler la transaction d'un remboursement payé (retour à « prévu ») | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un remboursement | Administrateur système uniquement |

#### Audit

Création (y compris le remboursement automatique), modification, validation, annulation de la transaction et suppression sont historisées (auteur, date, valeurs avant/après), ainsi que la création, le recalcul et la suppression de l'agios du remboursement.

---

### 13. Encours et disponible d'un crédit spot

#### Définitions

**Encours à une date D** : somme des déblocages du crédit comptés à la date D, moins la somme de ses remboursements comptés à la date D. L'encours est toujours calculé à la demande ; il n'est jamais enregistré.

**Disponible** : plafond du crédit moins son encours. Un disponible **négatif** signale que l'encours dépasse le plafond à cette date ; il est affiché tel quel, en rouge.

#### Quand une opération compte-t-elle ?

1. Un déblocage ou un remboursement **payé** compte à partir de sa **date de valeur** (incluse).
2. Un déblocage ou un remboursement **prévu** compte à partir de sa **date d'émission** (incluse).
3. Une opération dont cette date est postérieure à D ne compte pas à la date D.

C'est la même règle que pour les lignes fonctionnelles (préfinancement, droit constaté, factoring).

#### Vue des opérations

4. **Prévisionnel (Payé + Prévu)** — vue par défaut : les opérations payées et prévues comptent.
5. **Payé uniquement** : seules les opérations payées comptent ; les opérations prévues sont ignorées.

#### Date de consultation (« Encours au »)

6. Par défaut, l'encours est calculé à **aujourd'hui**.
7. Une date passée peut être choisie, à partir du 1er janvier 2026 ; une date **future** est refusée avec le message « La date de consultation (…) ne peut pas être postérieure à aujourd'hui. Choisissez la date du jour ou une date passée. »

#### Où l'encours apparaît

8. **Liste des crédits spot** : deux colonnes, **Encours** et **Disponible**, calculées à la date et dans la vue choisies dans les filtres « Encours au » et « Opérations ». « Réinitialiser » ramène la date à aujourd'hui et la vue à « Prévisionnel ».
9. **Détail de l'encours** (une page par crédit) : la banque, la période, le plafond, l'encours et le disponible, puis la liste des opérations comptées — nature (déblocage ou remboursement), libellé, statut, date d'émission, date de valeur, date à partir de laquelle l'opération compte, montant signé (+ pour un déblocage, − pour un remboursement). Les opérations sont classées par date de comptage, déblocages avant remboursements à date égale. Le total de la colonne Montant est égal à l'encours. La page reprend la date et la vue de la liste d'où l'on vient, et permet de les changer.
10. **Exports PDF et Excel** de la liste : colonnes Encours et Disponible, à la date et dans la vue choisies (section 6).
11. L'encours d'un crédit spot n'apparaît **pas** dans le Récapitulatif des états des encours.

#### Encours et plafond

12. Les contrôles de plafond (section 11, règle 5) reposent sur ce même encours, en vue **Prévisionnel**, calculé à **chaque date** (passée comme future) : le crédit ne doit dépasser son plafond à aucune date. Le suivi et le contrôle utilisent donc une seule et même mesure.

#### Exemple

Crédit de 1 000 000 DH du 01/01/2026 au 31/12/2026. Déblocage n° 1 de 300 000 DH émis le 01/03/2026, payé avec une date de valeur au 05/03/2026 ; déblocage n° 2 de 200 000 DH émis le 01/04/2026, prévu.
- Au 03/03/2026 : encours 0 (le déblocage n° 1 ne compte qu'à partir du 05/03).
- Au 05/03/2026 : encours 300 000 DH.
- Au 15/04/2026, vue prévisionnelle : encours 500 000 DH, disponible 500 000 DH ; vue « Payé uniquement » : encours 300 000 DH.

#### Droits d'accès

Consultation de l'encours, du détail et des exports : équipe Finance (membres et directeur) et administrateur système, comme le reste du module.

---

### 14. Alerte d'expiration d'un crédit spot

1. Chaque **dimanche**, en même temps que la surveillance des lignes fonctionnelles et avec les **mêmes seuils** (paramétrés dans la configuration des lignes fonctionnelles : seuil d'alerte, 1 mois par défaut ; seuil d'avertissement, 3 mois par défaut), chaque crédit spot **actif** est examiné, qu'il soit utilisé ou non, et même entièrement remboursé.
2. Selon le temps restant jusqu'à sa date de fin, une notification visible de tous est émise :
   - date de fin dépassée : « Crédit spot expiré » (alerte), invitant à l'archiver une fois ses mouvements soldés ;
   - nombre de mois entiers restants inférieur ou égal au seuil d'alerte : « Crédit spot - Expiration imminente » (alerte, message « URGENT … Action immédiate requise ») ;
   - inférieur ou égal au seuil d'avertissement : « Crédit spot - Expiration prochaine » (avertissement, invitant à planifier son renouvellement) ;
   - au-delà : aucune notification.
3. Le message rappelle le numéro du crédit, la banque, le plafond, la date de fin et, avant expiration, le nombre de mois entiers restants (0 lorsqu'il reste moins d'un mois).
4. Un crédit **archivé** n'est jamais signalé : l'archiver arrête les alertes.
5. L'administrateur système peut déclencher la surveillance à la demande (hors du planning du dimanche) ; le résultat indique le nombre de notifications émises.

---

# Moyens de paiement

---

<a id="chap14"></a>

## Chapitre 14 — Module Chèques


> Source de vérité métier pour le module Chèques.

---

### 1. Périmètre du module

Ce module gère les chèques bancaires de l'entreprise, dans les deux sens :

- **Encaissement** : chèques reçus par Staport (saisis manuellement).
- **Décaissement** : chèques émis par Staport (alimentés par la synchronisation avec le système de paiement externe FunPaiement — non saisis manuellement).

---

### 2. Définitions métier

**Chèque** : moyen de paiement papier, associé à une banque, un montant, une date d'émission et, optionnellement, une date d'échéance.

**Encaissement** : chèque reçu par Staport d'un tiers (l'émetteur). Le bénéficiaire est toujours Staport.

**Décaissement** : chèque émis par Staport au profit d'un tiers (le bénéficiaire).

**Statut** : état du chèque, l'un des trois suivants :
- **ENCOURS** : chèque non encore réglé — reçu du système de paiement externe ou saisi manuellement.
- **REGLE** : chèque validé/réglé côté G-Banque.
- **ANNULE** : chèque annulé côté système de paiement externe (uniquement possible si le chèque était encore ENCOURS ; un chèque déjà REGLE ne peut plus être annulé par cette voie).

**Encours** : ensemble des chèques ENCOURS d'une banque donnée, dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'un chèque

```
Création
  │  (manuelle pour un encaissement, ou reçue de FunPaiement pour un décaissement)
  ↓
ENCOURS
  │
  ├──→ Validation (rapprochement) ──→ REGLE
  │
  └──→ Annulation côté FunPaiement ──→ ANNULE
```

Un chèque REGLE ne peut plus être modifié, supprimé, ni annulé. Un chèque ANNULE ne peut plus changer de statut.

---

### 4. Règles métier

#### Création (encaissement uniquement)

1. La saisie manuelle d'un chèque ne concerne que les encaissements — un chèque de décaissement provient exclusivement de la synchronisation FunPaiement.
2. Le bénéficiaire d'un chèque d'encaissement est toujours Staport.
3. La banque associée est obligatoire.
4. Le statut initial d'un chèque créé manuellement est toujours ENCOURS.
5. Pour un chèque de décaissement issu de la synchronisation FunPaiement, le libellé et l'observation reçoivent automatiquement la même valeur (référence courte du type et du numéro, ex. « CHQ N°123 »).

#### Modification

6. Seul un chèque d'encaissement peut être modifié — un chèque de décaissement (issu de FunPaiement) ne l'est pas.
7. Un chèque déjà REGLE ne peut plus être modifié.

#### Suppression

8. Un chèque déjà REGLE ne peut pas être supprimé.
9. Un chèque issu de la synchronisation FunPaiement ne peut pas être supprimé, quel que soit son statut. La synchronisation relit l'intégralité de l'historique à chaque exécution : une ligne supprimée est systématiquement recréée à l'identique lors de la synchronisation suivante. Pour retirer un tel chèque des encours, il faut l'annuler — une ligne déjà présente n'est jamais recréée ni écrasée par la synchronisation. Seuls les chèques saisis manuellement peuvent être supprimés, et leur suppression est définitive.

#### Statut piloté par la transaction

10. Le statut d'un chèque ne se change jamais à la main : il passe de ENCOURS à REGLE uniquement par la validation (rapprochement), et revient à ENCOURS uniquement par l'annulation de sa transaction (chapitre 31).
11. Un chèque ANNULE ne change plus de statut.

#### Validation (rapprochement)

12. Valider un chèque (encaissement ou décaissement) crée une transaction bancaire rattachée à un rapprochement, calcule la TVA associée, puis marque le chèque REGLE.
13. Un chèque qui n'est pas ENCOURS ne peut pas être validé.

---

### 5. Encours

Les chèques au statut En cours dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés en PDF et validés (un par un ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Chèque ». Il n'existe plus d'écran d'encours propre au module.

Les deux écrans de liste du module (encaissements, décaissements) disposent chacun d'un bouton **Exporter** (PDF depuis le 22/07/2026, Excel et choix des colonnes depuis le 30/11/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous chaque colonne de montant retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier un chèque | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF ou Excel, colonnes au choix (liste ou encours) | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un chèque | Administrateur système uniquement |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 7. Audit

Toute création, modification ou suppression d'un chèque est historisée : auteur, date et valeurs avant/après restent consultables ultérieurement.

---

### 8. Logs

La création, la modification et la suppression d'un chèque génèrent chacun un événement journalisé, utile au diagnostic. Une tentative de modification ou de suppression bloquée (chèque déjà réglé) est également journalisée comme anomalie gérée.

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque chèque est rattaché à un compte bancaire. |
| **Rapprochement** | La validation d'un chèque crée une transaction rattachée à un rapprochement. |
| **Synchronisation FunPaiement** | Alimente automatiquement les chèques de décaissement et leur passage à l'état ANNULE. |

---

<a id="chap15"></a>

## Chapitre 15 — Module LCN


> Source de vérité métier pour le module LCN (lettres de change normalisées).

---

### 1. Périmètre du module

Ce module gère les LCN (lettres de change normalisées) de l'entreprise, dans les deux sens :

- **Encaissement** : LCN reçus par Staport (saisis manuellement), de nature ENCAISSEMENT ou ESCOMPTE.
- **Décaissement** : LCN émis par Staport (alimentés par la synchronisation avec le système de paiement externe FunPaiement — non saisis manuellement).

---

### 2. Définitions métier

**LCN** : lettre de change normalisée, moyen de paiement associé à une banque, un montant, une date d'émission et une date d'échéance.

**Encaissement** : LCN reçu par Staport d'un tiers (l'émetteur). Le bénéficiaire est toujours Staport.

**Décaissement** : LCN émis par Staport au profit d'un tiers (le bénéficiaire).

**Nature** (uniquement pour les LCN d'encaissement) : précise le motif de l'encaissement, l'une des deux valeurs suivantes :
- **ENCAISSEMENT** : encaissement standard.
- **ESCOMPTE** : le LCN est escompté auprès de la banque avant son échéance. Cette nature n'est autorisée que pour des LCN de type ENCAISSEMENT et déclenche une association automatique à une ligne fonctionnelle d'escompte commercial (voir section 6).

**Statut** : état du LCN, l'un des trois suivants :
- **ENCOURS** : LCN non encore réglé — reçu du système de paiement externe ou saisi manuellement.
- **REGLE** : LCN validé/réglé côté G-Banque.
- **ANNULE** : LCN annulé côté système de paiement externe (uniquement possible si le LCN était encore ENCOURS ; un LCN déjà REGLE ne peut plus être annulé par cette voie).

**Encours** : ensemble des LCN ENCOURS d'une banque donnée, dont la date de référence (échéance pour un encaissement standard ou un décaissement, émission pour un escompte) ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'un LCN

```
Création
  │  (manuelle pour un encaissement, ou reçue de FunPaiement pour un décaissement)
  ↓
ENCOURS
  │
  ├──→ Validation (rapprochement) ──→ REGLE
  │
  └──→ Annulation côté FunPaiement ──→ ANNULE
```

Un LCN REGLE ne peut plus être modifié, supprimé, ni annulé. Un LCN ANNULE ne peut plus changer de statut.

---

### 4. Règles métier

#### Création (encaissement uniquement)

1. La saisie manuelle d'un LCN ne concerne que les encaissements — un LCN de décaissement provient exclusivement de la synchronisation FunPaiement.
2. Le bénéficiaire d'un LCN d'encaissement est toujours Staport.
3. La banque associée est obligatoire.
4. La nature (ENCAISSEMENT ou ESCOMPTE) est obligatoire.
5. Un LCN de nature ESCOMPTE doit obligatoirement être de type ENCAISSEMENT — toute autre combinaison est rejetée.
6. Le statut initial d'un LCN créé manuellement est toujours ENCOURS.
7. Pour un LCN de décaissement issu de la synchronisation FunPaiement, le libellé et l'observation reçoivent automatiquement la même valeur (référence courte du type et du numéro, ex. « LCN N° 123 »).

#### Modification

8. Seul un LCN d'encaissement peut être modifié — un LCN de décaissement (issu de FunPaiement) ne l'est pas.
9. Un LCN déjà REGLE ne peut plus être modifié.
10. Changer la nature d'un LCN vers ESCOMPTE associe automatiquement la ligne fonctionnelle d'escompte commercial active de la banque du LCN. Changer la nature depuis ESCOMPTE vers autre chose dissocie cette ligne.

#### Suppression

11. Un LCN déjà REGLE ne peut pas être supprimé.
12. Un LCN issu de la synchronisation FunPaiement ne peut pas être supprimé, quel que soit son statut. La synchronisation relit l'intégralité de l'historique à chaque exécution : une ligne supprimée est systématiquement recréée à l'identique lors de la synchronisation suivante. Pour retirer un tel LCN des encours, il faut l'annuler — une ligne déjà présente n'est jamais recréée ni écrasée par la synchronisation. Seuls les LCN saisis manuellement peuvent être supprimés, et leur suppression est définitive.

#### Statut piloté par la transaction

13. Le statut d'un LCN ne se change jamais à la main : il passe de ENCOURS à REGLE uniquement par la validation (rapprochement), et revient à ENCOURS uniquement par l'annulation de sa transaction (chapitre 31).
14. Un LCN ANNULE ne change plus de statut.

#### Validation (rapprochement)

15. Valider un LCN (encaissement ou décaissement) crée une transaction bancaire rattachée à un rapprochement, calcule la TVA associée, puis marque le LCN REGLE.
16. Un LCN qui n'est pas ENCOURS ne peut pas être validé.
17. Le sens comptable de la transaction créée dépend à la fois du type et, pour un encaissement, de la nature : décaissement, encaissement standard ou encaissement escompte sont distingués dans le suivi comptable.

---

### 5. Encours

Les LCN au statut En cours dont la date de référence ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés en PDF et validés (un par un ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous les cartes « LCN Décaissement », « LCN Encaissement » et « LCN Escompte ». La date de référence diffère selon la nature du LCN : date d'échéance pour un décaissement ou un encaissement standard, date d'émission pour un escompte. Il n'existe plus d'écran d'encours propre au module.

Les deux écrans de liste du module (encaissements, décaissements) disposent chacun d'un bouton **Exporter** (PDF depuis le 22/07/2026, Excel et choix des colonnes depuis le 30/11/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous chaque colonne de montant retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

### 6. Suivi par ligne fonctionnelle (ESCOMPTE)

Chaque ligne fonctionnelle d'escompte commercial dispose d'un écran de suivi dédié listant l'ensemble des LCN de nature ESCOMPTE qui lui sont associés, avec le montant total cumulé de ces LCN. Cet écran est accessible depuis la fiche de la ligne fonctionnelle concernée.

---

### 7. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier un LCN | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF ou Excel, colonnes au choix (liste ou encours) | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un LCN | Administrateur système uniquement |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 8. Audit

Toute création, modification ou suppression d'un LCN est historisée : auteur, date et valeurs avant/après restent consultables ultérieurement.

---

### 9. Logs

La création, la modification et la suppression d'un LCN génèrent chacun un événement journalisé, utile au diagnostic. Une tentative de modification ou de suppression bloquée (LCN déjà réglé), ainsi qu'une violation de la règle ESCOMPTE ⇒ ENCAISSEMENT, sont également journalisées comme anomalies gérées.

---

### 10. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque LCN est rattaché à un compte bancaire. |
| **Lignes fonctionnelles** | Un LCN de nature ESCOMPTE est associé à la ligne fonctionnelle d'escompte commercial active de sa banque. |
| **Rapprochement** | La validation d'un LCN crée une transaction rattachée à un rapprochement. |
| **Synchronisation FunPaiement** | Alimente automatiquement les LCN de décaissement et leur passage à l'état ANNULE. |

---

<a id="chap16"></a>

## Chapitre 16 — Module Virements


> Source de vérité métier pour le module Virements (virements nationaux).

---

### 1. Périmètre du module

Ce module gère les virements bancaires nationaux de l'entreprise, dans les deux sens :

- **Encaissement** : virements reçus par Staport (saisis manuellement).
- **Décaissement** : virements émis par Staport (alimentés par la synchronisation avec le système de paiement externe FunPaiement — non saisis manuellement).

Les virements internationaux relèvent d'un module distinct (voir `docs/modules/virement-international.md`).

---

### 2. Définitions métier

**Virement** : moyen de paiement dématérialisé, associé à un montant et une date d'émission, et impliquant deux banques potentielles : une banque émettrice et une banque bénéficiaire.

**Encaissement** : virement reçu par Staport d'un tiers (l'émetteur). Le bénéficiaire est toujours Staport. La banque concernée est la banque bénéficiaire (compte Staport crédité).

**Décaissement** : virement émis par Staport au profit d'un tiers (le bénéficiaire). La banque concernée est la banque émettrice (compte Staport débité).

**Banque bénéficiaire** : peut être renseignée soit par une référence à une banque connue de G-Banque, soit par un nom libre (`nomBanqueBeneficiaireLibre`) lorsque la banque du tiers n'est pas répertoriée. À l'affichage, le nom de la banque référencée prévaut ; à défaut, le nom libre est affiché.

**Statut** : état du virement, l'un des trois suivants :
- **ENCOURS** : virement non encore réglé — reçu du système de paiement externe ou saisi manuellement.
- **REGLE** : virement validé/réglé côté G-Banque.
- **ANNULE** : virement annulé côté système de paiement externe (uniquement possible si le virement était encore ENCOURS ; un virement déjà REGLE ne peut plus être annulé par cette voie).

**Encours** : ensemble des virements ENCOURS d'une banque donnée, dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'un virement

```
Création
  │  (manuelle pour un encaissement, ou reçue de FunPaiement pour un décaissement)
  ↓
ENCOURS
  │
  ├──→ Validation (rapprochement) ──→ REGLE
  │
  └──→ Annulation côté FunPaiement ──→ ANNULE
```

Un virement REGLE ne peut plus être modifié, supprimé, ni annulé. Un virement ANNULE ne peut plus changer de statut.

---

### 4. Règles métier

#### Création (encaissement uniquement)

1. La saisie manuelle d'un virement ne concerne que les encaissements — un virement de décaissement provient exclusivement de la synchronisation FunPaiement.
2. Le bénéficiaire d'un virement d'encaissement est toujours Staport.
3. La banque bénéficiaire (banque d'encaissement) est obligatoire.
4. Le statut initial d'un virement créé manuellement est toujours ENCOURS.
5. Pour un virement de décaissement issu de la synchronisation FunPaiement, le libellé et l'observation reçoivent automatiquement la même valeur (référence courte du type et du numéro, ex. « VIREMENT N° 010009 »).

#### Modification

6. Seul un virement d'encaissement peut être modifié — un virement de décaissement (issu de FunPaiement) ne l'est pas.
7. Un virement déjà REGLE ne peut plus être modifié.

#### Suppression

8. Un virement déjà REGLE ne peut pas être supprimé.
9. Un virement issu de la synchronisation FunPaiement ne peut pas être supprimé, quel que soit son statut. La synchronisation relit l'intégralité de l'historique à chaque exécution : une ligne supprimée est systématiquement recréée à l'identique lors de la synchronisation suivante. Pour retirer un tel virement des encours, il faut l'annuler — une ligne déjà présente n'est jamais recréée ni écrasée par la synchronisation. Seuls les virements saisis manuellement peuvent être supprimés, et leur suppression est définitive.

#### Statut piloté par la transaction

10. Le statut d'un virement ne se change jamais à la main : il passe de ENCOURS à REGLE uniquement par la validation (rapprochement), et revient à ENCOURS uniquement par l'annulation de sa transaction (chapitre 31).
11. Un virement ANNULE ne change plus de statut.

#### Validation (rapprochement)

12. Valider un virement (encaissement ou décaissement) crée une transaction bancaire rattachée à un rapprochement, calcule la TVA associée, puis marque le virement REGLE.
13. Un virement qui n'est pas ENCOURS ne peut pas être validé.
14. La banque retenue pour la transaction dépend du sens du virement : banque émettrice pour un décaissement, banque bénéficiaire pour un encaissement. Si cette banque n'est pas renseignée sur le virement, le recalcul de solde en cascade n'est simplement pas déclenché pour cette validation (la transaction est tout de même créée).

---

### 5. Encours

Les virements au statut En cours dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés en PDF et validés (un par un ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Virement ». Il n'existe plus d'écran d'encours propre au module.

Les deux écrans de liste du module (encaissements, décaissements) disposent chacun d'un bouton **Exporter** (PDF depuis le 22/07/2026, Excel et choix des colonnes depuis le 30/11/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous chaque colonne de montant retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier un virement | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF ou Excel, colonnes au choix (liste ou encours) | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un virement | Administrateur système uniquement |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 7. Audit

Toute création, modification ou suppression d'un virement est historisée : auteur, date et valeurs avant/après restent consultables ultérieurement.

---

### 8. Logs

La création, la modification et la suppression d'un virement génèrent chacun un événement journalisé, utile au diagnostic. Une tentative de modification ou de suppression bloquée (virement déjà réglé) est également journalisée comme anomalie gérée.

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque virement est rattaché à une banque émettrice et/ou une banque bénéficiaire. |
| **Rapprochement** | La validation d'un virement crée une transaction rattachée à un rapprochement. |
| **Synchronisation FunPaiement** | Alimente automatiquement les virements de décaissement et leur passage à l'état ANNULE. |

---

<a id="chap17"></a>

## Chapitre 17 — Module Virements Internationaux


> Source de vérité métier pour le module Virements Internationaux.

---

### 1. Périmètre du module

Ce module gère les virements bancaires internationaux de l'entreprise, dans les deux sens :

- **Encaissement** : virements internationaux reçus par Staport.
- **Décaissement** : virements internationaux émis par Staport.

**Particularité par rapport aux autres moyens de paiement** : contrairement aux Chèques, LCN et
Virements nationaux, ce module n'est alimenté par **aucune synchronisation automatique** avec le
système de paiement externe FunPaiement. Encaissements et décaissements sont **tous deux saisis
et modifiés manuellement**, via le même formulaire, le sens (encaissement/décaissement) étant
choisi librement à la saisie.

Les virements nationaux relèvent d'un module distinct (voir `docs/modules/virement.md`).

---

### 2. Définitions métier

**Virement international** : moyen de paiement dématérialisé impliquant une contrepartie à
l'étranger, associé à une banque, un montant et une date d'émission.

**Encaissement** : virement international reçu par Staport d'un tiers (l'émetteur).

**Décaissement** : virement international émis par Staport au profit d'un tiers (le bénéficiaire).

**Statut** : état du virement international, l'un des trois suivants :
- **ENCOURS** : virement international saisi, non encore réglé.
- **REGLE** : virement international validé/réglé côté G-Banque.
- **ANNULE** : statut prévu par le modèle, qu'aucune action de l'application n'attribue (aucune source
  externe n'annule automatiquement un virement international, à la différence des autres moyens
  de paiement synchronisés, et aucune action manuelle ne change le statut).

**Encours** : ensemble des virements internationaux ENCOURS d'une banque donnée, dont la date
d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'un virement international

```
Création (saisie manuelle, encaissement ou décaissement)
  ↓
ENCOURS
  │
  ├──→ Validation (rapprochement) ──→ REGLE
  │
  └──→ Annulation de la transaction ──→ ENCOURS
```

Un virement international REGLE ne peut plus être modifié ni supprimé.

---

### 4. Règles métier

#### Création

1. La banque, le bénéficiaire, l'émetteur, le montant, la date d'émission et le type
   (ENCAISSEMENT ou DECAISSEMENT) sont obligatoires.
2. Le statut initial d'un virement international créé est toujours ENCOURS.
3. Le libellé et l'observation sont générés automatiquement à partir du type, de l'émetteur ou du
   bénéficiaire, et du montant.

#### Modification

4. Un virement international déjà REGLE ne peut plus être modifié.
5. Contrairement aux autres moyens de paiement, la modification est possible aussi bien pour un
   encaissement que pour un décaissement (les deux sont saisis manuellement).

#### Suppression

6. Un virement international déjà REGLE ne peut pas être supprimé.

#### Statut piloté par la transaction

7. Le statut d'un virement international ne se change jamais à la main : il passe de ENCOURS à REGLE uniquement par la validation (rapprochement), et revient à ENCOURS uniquement par l'annulation de sa transaction (chapitre 31).

#### Validation (rapprochement)

8. Valider un virement international (encaissement ou décaissement) crée une transaction bancaire
   rattachée à un rapprochement, calcule la TVA associée, puis marque le virement international
   REGLE.
9. Un virement international qui n'est pas ENCOURS ne peut pas être validé.

---

### 5. Encours

Les virements internationaux au statut En cours dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés en PDF et validés (un par un ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Virement international ». Il n'existe plus d'écran d'encours propre au module.

La liste combinée (encaissements et décaissements confondus) dispose d'un bouton **Exporter** (PDF depuis le 22/07/2026, Excel et choix des colonnes depuis le 30/11/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous chaque colonne de montant retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier un virement international | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF ou Excel, colonnes au choix (liste ou encours) | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un virement international | Administrateur système uniquement |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 7. Audit

Toute création, modification ou suppression d'un virement international est historisée : auteur,
date et valeurs avant/après restent consultables ultérieurement.

---

### 8. Logs

La création, la modification et la suppression d'un virement
international génèrent chacun un événement journalisé, utile au diagnostic. Une tentative de
modification ou de suppression bloquée (virement international déjà réglé) est également
journalisée comme anomalie gérée.

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque virement international est rattaché à une banque. |
| **Rapprochement** | La validation d'un virement international crée une transaction rattachée à un rapprochement. |

Ce module n'a, à la différence des autres moyens de paiement, aucune dépendance avec la
synchronisation FunPaiement.

---

<a id="chap18"></a>

## Chapitre 18 — Module Mises à Disposition


> Source de vérité métier pour le module Mises à Disposition.

---

### 1. Périmètre du module

Ce module gère les mises à disposition de fonds émises par l'entreprise : uniquement des **décaissements**, alimentés par la synchronisation avec le système de paiement externe FunPaiement. Aucune mise à disposition n'est saisie ni modifiée à la main dans G-Banque : elles y arrivent déjà complètes, et l'équipe Finance les consulte, les exporte, les valide dans le rapprochement et, si besoin, constate leur annulation.

---

### 2. Définitions métier

**Mise à disposition** : moyen de paiement associé à une banque, un montant, une date d'émission, un bénéficiaire et sa CIN (carte d'identité nationale).

**Décaissement** : mise à disposition émise par Staport au profit d'un tiers (le bénéficiaire), dont la CIN est également enregistrée. C'est le seul sens utilisé.

**Statut** : état de la mise à disposition, l'un des trois suivants :
- **ENCOURS** : mise à disposition non encore réglée, reçue du système de paiement externe.
- **REGLE** : mise à disposition validée/réglée côté G-Banque.
- **ANNULE** : mise à disposition annulée côté système de paiement externe (uniquement possible si elle était encore ENCOURS ; une mise à disposition déjà REGLE ne peut plus être annulée par cette voie).

**Encours** : ensemble des mises à disposition ENCOURS d'une banque donnée, dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'une mise à disposition

```
Réception de FunPaiement
  ↓
ENCOURS
  │
  ├──→ Validation (rapprochement) ──→ REGLE
  │
  └──→ Annulation côté FunPaiement ──→ ANNULE
```

Une mise à disposition REGLE ne peut plus être annulée. Une mise à disposition ANNULE ne peut plus changer de statut.

---

### 4. Règles métier

#### Réception

1. Une mise à disposition n'est jamais saisie ni modifiée manuellement : elle provient exclusivement de la synchronisation FunPaiement, avec son bénéficiaire, sa CIN, son montant, sa date d'émission et sa banque.
2. Le statut initial d'une mise à disposition reçue est ENCOURS.
3. Le libellé et l'observation reçoivent automatiquement la même valeur (référence courte du type et du numéro, ex. « MAD 123 »).

#### Suppression

4. Une mise à disposition ne peut pas être supprimée. La synchronisation relit l'intégralité de l'historique à chaque exécution : une ligne supprimée serait systématiquement recréée à l'identique lors de la synchronisation suivante. Pour retirer une mise à disposition des encours, il faut l'annuler — une ligne déjà présente n'est jamais recréée ni écrasée par la synchronisation.

#### Statut piloté par la transaction

5. Le statut d'une mise à disposition ne se change jamais à la main : il passe de ENCOURS à REGLE uniquement par la validation (rapprochement), et revient à ENCOURS uniquement par l'annulation de sa transaction (chapitre 31).
6. Une mise à disposition ANNULE ne change plus de statut.

#### Validation (rapprochement)

7. Valider une mise à disposition crée une transaction bancaire rattachée à un rapprochement, calcule la TVA associée, puis marque la mise à disposition REGLE.
8. Une mise à disposition qui n'est pas ENCOURS ne peut pas être validée.

---

### 5. Encours

Les mises à disposition au statut En cours dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultées, filtrées, exportées en PDF et validées (une par une ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Mise à disposition ». Il n'existe plus d'écran d'encours propre au module.

L'écran de liste des décaissements dispose d'un bouton **Exporter** (Excel et choix des colonnes depuis le 30/11/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous chaque colonne de montant retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter la liste, la détailler | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF ou Excel, colonnes au choix | Équipe Finance (membres et directeur), Administrateur système |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 7. Audit

Le changement manuel de statut d'une mise à disposition est historisé : auteur, date et valeurs avant/après restent consultables ultérieurement.

---

### 8. Logs

La validation d'une mise à disposition et l'annulation de sa transaction sont journalisées par les modules Rapprochement et Transactions (chapitres 18 et 31).

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque mise à disposition est rattachée à un compte bancaire. |
| **Rapprochement** | La validation d'une mise à disposition crée une transaction rattachée à un rapprochement. |
| **Synchronisation FunPaiement** | Alimente automatiquement les mises à disposition et leur passage à l'état ANNULE. |

---

<a id="chap19"></a>

## Chapitre 19 — Module Recap Encaissement / Recap Décaissement


> Source de vérité métier pour le Recap Encaissement / Recap Décaissement des moyens de paiement.

---

### 1. Périmètre du module

Ce module offre une vue consolidée, sur deux écrans, de tous les encaissements d'une part et de tous les décaissements d'autre part, tous moyens de paiement confondus : Chèques, LCN, Virements nationaux, Virements internationaux et Mises à disposition.

Les Prélèvements et les Cautions ne font pas partie de ce périmètre — ce sont des sections distinctes dans le menu et ils ne sont pas consolidés ici.

---

### 2. Définitions métier

**Recap Encaissement** : liste unique regroupant tous les encaissements de tous les moyens de paiement ci-dessus, quel que soit leur statut (En cours, Réglé ou Annulé) et quelle que soit leur banque.

**Recap Décaissement** : liste unique regroupant tous les décaissements de tous les moyens de paiement ci-dessus, dans les mêmes conditions.

Contrairement au Récapitulatif du module États des encours (qui ne montre que les opérations encore en cours, prévues sur le mois courant, banque par banque), ce module montre l'historique complet, toutes banques confondues, avec la banque comme simple filtre.

---

### 3. Origine de la banque affichée pour un Virement

Un Virement national porte deux banques possibles (une banque émettrice et une banque bénéficiaire). Pour rester cohérent avec la présentation des virements dans le Récapitulatif des États des encours :

- Sur le Recap Décaissement, la banque affichée est la banque émettrice (celle qui paie).
- Sur le Recap Encaissement, la banque affichée est la banque bénéficiaire (celle qui reçoit).

Les autres moyens de paiement (Chèques, LCN, Virements internationaux, Mises à disposition) ne portent qu'une seule banque : aucune ambiguïté ne se pose pour eux.

---

### 4. Règles métier

1. Le module est en lecture seule : aucune création, modification ou suppression n'est possible depuis ces deux écrans. Pour agir sur une opération, l'utilisateur doit se rendre sur l'écran dédié à son moyen de paiement d'origine.
2. Chaque ligne affiche, selon l'écran : pour Recap Encaissement, l'émetteur (celui qui a payé Staport) ; pour Recap Décaissement, le bénéficiaire (celui que Staport a payé ou doit payer).
3. Chaque ligne affiche sa date d'émission (pour un virement reçu, sa date de réception). La date d'échéance n'est affichée que pour les Chèques et les LCN — les autres moyens de paiement n'en portent pas et affichent un tiret.
4. Le total affiché en haut de l'écran correspond à la somme des montants filtrés (pas seulement de la page affichée).

---

### 5. Filtres, tri et export

Chaque écran propose les filtres suivants, tous combinables : banque, moyen de paiement (un ou plusieurs), statut (un ou plusieurs), numéro (contient), libellé (contient), montant (plage min/max), date d'émission (plage, depuis le 05/12/2026), date d'opération (plage) et date de valeur (plage). Les bornes d'une plage sont incluses.

Le tri par défaut se fait sur la date de valeur, du plus récent au plus ancien ; toute colonne affichée peut être utilisée pour trier.

Chaque écran dispose d'un bouton **Exporter** (Excel et choix des colonnes depuis le 30/11/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste, un rappel des filtres appliqués et, sous chaque colonne de montant retenue, son total. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). La colonne du tiers s'intitule « Émetteur » sur le Recap Encaissement et « Bénéficiaire » sur le Recap Décaissement. **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter le Recap Encaissement / Recap Décaissement | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF ou Excel, colonnes au choix | Équipe Finance (membres et directeur), Administrateur système |

---

### 7. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Chèques, LCN, Virements, Virements internationaux, Mises à disposition** | Chacun de ces 5 modules alimente le Recap Encaissement / Recap Décaissement ; toute opération créée, modifiée ou dont le statut change dans l'un de ces modules apparaît (ou disparaît) immédiatement dans le recap correspondant. |
| **Comptes bancaires** | Le filtre banque du recap s'appuie sur les comptes bancaires existants. |

---

<a id="chap20"></a>

## Chapitre 20 — Module Prélèvements


> Source de vérité métier pour le module Prélèvements.

---

### 1. Périmètre du module

Ce module gère les prélèvements bancaires de Staport — des débits initiés par un tiers (ex.
prélèvement d'assurance, d'abonnement, cotisation CNSS) sur un compte de Staport. Un prélèvement peut
être saisi manuellement par l'équipe Finance, ou généré automatiquement chaque mois pour les charges
récurrentes connues à l'avance (voir section 4, "Génération automatique récurrente"). Contrairement
aux autres moyens de paiement (Chèques, LCN, Virements, Mises à disposition), il n'existe en revanche
aucune synchronisation avec le système de paiement externe FunPaiement pour ce module — la génération
automatique décrite ci-dessus est un mécanisme interne à G-Banque (charges fixes), distinct de cette
synchronisation externe.

---

### 2. Définitions métier

**Prélèvement** : opération associée à une banque, un libellé, une observation, un montant et une
date d'émission.

**Statut** : état du prélèvement, l'un des deux suivants :
- **PREVU** : prélèvement enregistré, pas encore réglé.
- **PAYE** : prélèvement validé/réglé côté G-Banque.

Contrairement aux autres moyens de paiement, il n'existe pas de statut d'annulation (ANNULE) — un
prélèvement ne peut être qu'en attente (PREVU) ou réglé (PAYE).

**Charge fixe** : prélèvement récurrent, propre à une banque, dont le libellé et le montant sont
connus à l'avance (ex. cotisation CNSS) et qui est généré automatiquement chaque mois sans saisie
manuelle (voir section 4, "Génération automatique récurrente").

**Encours** : ensemble des prélèvements PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'un prélèvement

```
Création (saisie manuelle)
  ↓
PREVU
  │
  └──→ Validation (rapprochement) ──→ PAYE
```

---

### 4. Règles métier

#### Création manuelle

1. La banque associée est obligatoire.
2. Le statut initial d'un prélèvement créé (manuel ou automatique) est toujours PREVU.

#### Génération automatique récurrente (charges fixes)

3. Certains prélèvements récurrents sont générés automatiquement, le **dernier jour de chaque mois à
   07h00**, pour certaines banques (ex. cotisation CNSS). Cette génération est idempotente : un même
   prélèvement (même banque, même libellé, même fenêtre de période — mois ou trimestre selon le cas)
   n'est jamais généré deux fois dans la même période.
4. Le mécanisme de génération automatique est commun aux modules Prélèvements, Frais bancaires,
   Impôts et Taxes et Agios — chacun avec ses propres charges configurées par banque.
5. Ces charges (banque, libellé, montant, jour d'émission, etc.) sont administrables via l'écran
   Administration → Charges fixes bancaires (voir `docs/modules/frais-bancaires.md`, section 5, et
   `docs/rbac/frais-bancaires.md`) — aucune n'est codée en dur dans l'application.

#### Modification et suppression

4. Un prélèvement déjà PAYE ne peut plus être modifié ni supprimé — comportement aligné (11/07/2026)
   sur les Chèques/LCN/Virements/Mises à disposition, qui bloquent tous la modification/suppression
   d'une opération déjà réglée. Tenter de modifier ou supprimer un prélèvement PAYE renvoie une
   erreur explicite ("Modification interdite" / "Suppression interdite : le prélèvement id ... est
   déjà payé.").

#### Statut piloté par la transaction

5. Le statut d'un prélèvement ne se change jamais à la main : il passe de PREVU à PAYE uniquement par la validation (rapprochement), et revient à PREVU uniquement par l'annulation de sa transaction (chapitre 31).

#### Validation (rapprochement)

6. Valider un prélèvement crée une transaction bancaire rattachée à un rapprochement, calcule la
   TVA associée, puis marque le prélèvement PAYE.
7. Un prélèvement déjà PAYE ne peut pas être validé une seconde fois.

---

### 5. Encours

Les prélèvements au statut PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés en PDF et validés (un par un ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Prélèvement ». Il n'existe plus d'écran d'encours propre au module.

L'écran de liste se filtre par banque, statut, libellé et **date d'émission** (bouton **Période** : date de début et date de fin, bornes incluses, chacune facultative — depuis le 05/12/2026).

L'écran de liste dispose d'un bouton **Exporter** (PDF depuis le 22/07/2026, Excel et choix des colonnes depuis le 30/11/2026) : l'utilisateur choisit le format (**PDF** ou **Excel**) et les colonnes à inclure (toutes cochées à chaque ouverture, au moins une ; le choix n'est pas mémorisé d'un export à l'autre). Le fichier contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée, les colonnes dans l'ordre de la liste et un rappel des filtres appliqués. Depuis le 05/12/2026, il est **toujours groupé par banque** : un tableau par banque en PDF, une feuille par banque en Excel, les banques par ordre alphabétique, chaque tableau trié par date d'émission (la plus ancienne d'abord) et terminé par le total de chaque colonne de montant retenue pour cette banque ; il n'y a pas de total général. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés).

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier un prélèvement | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF ou Excel, colonnes au choix (liste ou encours) | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un prélèvement | Administrateur système uniquement |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 7. Audit

Toute création, modification ou suppression d'un prélèvement est historisée : auteur, date et
valeurs avant/après restent consultables ultérieurement. La génération automatique récurrente des
prélèvements (charges fixes) est également historisée au même titre qu'une création.

---

### 8. Logs

La création, la modification et la suppression d'un prélèvement génèrent
chacun un événement journalisé, utile au diagnostic. La génération automatique récurrente produit
également un événement journalisé récapitulatif.

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque prélèvement est rattaché à un compte bancaire. |
| **Rapprochement** | La validation d'un prélèvement crée une transaction rattachée à un rapprochement. |
| **Frais bancaires, Impôts et Taxes, Prélèvements** | Partagent le même mécanisme de génération automatique récurrente (charges fixes). |
| **Leasing** | Un prélèvement peut régler l'avance d'un contrat de leasing : il porte alors la mention de l'avance dans son libellé et son observation (chapitre Leasing, règles 25 à 28). Une charge fixe ainsi utilisée n'est pas générée une seconde fois. |

Aucune dépendance avec la synchronisation FunPaiement — ce module en est totalement absent (voir
section 1). Ne pas confondre cette absence de synchronisation externe avec la génération automatique
interne (charges fixes) décrite en section 4 : ce sont deux mécanismes distincts.

---

Qu'ils proviennent d'une échéance de crédit, d'un moyen de paiement ou de tout autre module, tous ces mouvements validés convergent vers une même notion de bas niveau : la transaction bancaire élémentaire, qui centralise et historise l'ensemble des mouvements produits ailleurs dans G-Banque.

# Transactions

---

<a id="chap21"></a>

## Chapitre 21 — Module Transactions


> Source de vérité métier pour le module Transactions.

---

### 1. Périmètre du module

Une transaction représente un mouvement bancaire élémentaire (un débit ou un crédit) rattaché à un
rapprochement bancaire. Toute opération validée dans un autre module (échéance de leasing ou de
crédit moyen terme, chèque, LCN, virement, mise à disposition, prélèvement, commission, agios,
caution, impôt et taxe, préfinancement, factoring, droit constaté, décompte, frais bancaire,
restitution, opération erronée, impayée) produit exactement une transaction. Ce module n'est donc
pas un point de saisie — il centralise, historise et permet la correction ponctuelle des
mouvements déjà produits par les autres modules.

---

### 2. Définitions métier

**Transaction** : mouvement bancaire élémentaire, rattaché à un rapprochement et, sauf exception, à
une banque. Porte un débit ou un crédit (l'un des deux est à zéro), une date d'émission, une date
d'opération, une date de valeur, un libellé, une observation, une TVA déductible et une TVA
collectée.

**Source** : module d'origine de la transaction (leasing, CMT, chèque, LCN décaissement/encaissement/
escompte, virement, virement international, mise à disposition, préfinancement, droit constaté,
décompte, commission, agios, frais bancaire, factoring, prélèvement, caution, impôt et taxe,
restitution, opération erronée, impayée).

**Référent** : identifiant de l'opération source ayant produit la transaction (par exemple l'ID de
l'échéance de leasing) — absent pour toute transaction qui n'est pas synchronisable avec son
origine.

**Statut du rapprochement** : hérité du rapprochement auquel la transaction appartient — en cours,
clôture provisoire ou clôture définitive. Une transaction d'un rapprochement clôturé définitivement
reste corrigeable (dates, libellé, observation, TVA) mais ni son montant ni sa date d'émission ; elle ne peut pas être annulée.

---

### 3. Cycle de vie complet

```
[1] Validation d'une opération dans son module source
    (échéance, moyen de paiement, agios, commission, etc.)
        ↓
    → Création de la transaction, rattachée au rapprochement en cours de la banque concernée
        ↓
[2] Consultation
    → Historique global (tous rapprochements, toutes banques)
    → Vue par banque, agrégée par rapprochement
        ↓
[3] Correction ponctuelle (facultative)
    → Modification de la date de valeur, de la date d'opération ou des montants de TVA
    → Répercutée automatiquement sur l'opération source correspondante
        ↓
[4] Le rapprochement passe en clôture provisoire puis définitive
    → Après clôture définitive, la transaction reste corrigeable (sauf son montant et sa date d'émission) mais ne peut plus être annulée
```

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|---|---|
| Historique des transactions | Vue globale, filtrable par libellé, banque, source, montant, statut du rapprochement |
| Détail d'un rapprochement | Liste des transactions du rapprochement, avec les mêmes filtres |

#### Actions disponibles

- **Consulter** l'historique complet, avec filtres et pagination.
- **Consulter** le détail d'une transaction.
- **Exporter** l'intégralité de l'historique correspondant aux filtres actifs (mêmes critères que la
  consultation, sans pagination), en **PDF** ou en **Excel** (depuis le 30/11/2026), avec les colonnes
  choisies parmi celles de la liste : identifiant, banque, dates d'émission, d'opération et de valeur,
  débit, crédit, TVA déductible, TVA collectée, source, statut de rapprochement, libellé, observation et
  référent (toutes cochées à chaque ouverture). Les colonnes de montants retenues sont totalisées.
- **Modifier** la date de valeur, la date d'opération, la TVA déductible et la TVA collectée d'une
  transaction — la répercussion vers l'opération source est automatique et transparente pour
  l'utilisateur.
- **Annuler** une transaction erronée (action disponible depuis les écrans du module
  Rapprochement) : supprime la transaction et remet l'opération source à son état initial (non
  traitée). Permet à l'équipe Finance de corriger elle-même une erreur de saisie ou un écart
  constaté après réception du relevé définitif de la banque, sans passer par un administrateur
  système.

Aucune création directe d'une transaction n'est possible depuis ce module — elle est toujours
produite par la validation d'une opération dans son module source.

---

### 5. Règles métier

1. Une transaction est toujours rattachée à un rapprochement.
2. Le débit et le crédit ne sont jamais négatifs ; l'un des deux est nécessairement à zéro.
3. La modification d'une transaction reste possible quand son rapprochement est en clôture définitive (décision du 17/10/2026, pour rattraper les erreurs découvertes lors de la vérification du calcul des agios) : seuls la date de valeur, la date d'opération, le libellé, l'observation et la TVA sont corrigeables ; le montant et la date d'émission ne sont plus modifiables (décision du 24/11/2026) ; la banque, le rapprochement et l'opération d'origine ne changent jamais, donc les soldes du rapprochement restent identiques. Seule l'annulation est interdite sur un rapprochement clôturé définitivement.
4. Une transaction peut être corrigée avec les mêmes champs que lors de sa validation : date de valeur, date d'opération, libellé, observation et TVA (un taux ou un montant, jamais les deux). Le **montant TTC** et la **date d'émission** sont également modifiables (GBAN-66), uniquement tant que le rapprochement est en cours ou en clôture provisoire, et seulement si la source l'autorise (la date d'émission d'une échéance de leasing ou de crédit moyen terme est sa date d'échéance : non modifiable) ; la banque ne l'est jamais. La transaction est la source de vérité d'une opération payée : le montant (TVA comprise, 1 pour 1 avec la source) et la date d'émission sont recopiés dans l'opération source, pour toutes les sources ; pour un agios, c'est le montant facturé qui suit la transaction (le montant calculé n'est pas touché). Le formulaire recalcule la TVA avec le même taux effectif que l'opération quand le montant change ; l'utilisateur peut la corriger, et le serveur en vérifie les bornes. Un montant modifié en clôture provisoire recalcule les soldes d'ouverture des rapprochements suivants, et les agios concernés. Un remboursement de préfinancement, de droit constaté ou de factoring dont le nouveau montant fait dépasser les déblocages payés demande confirmation (contrôle du cumul, voir les chapitres 11, 12 et 13). Chaque correction est répercutée automatiquement sur l'opération source dont elle provient (échéance, moyen de paiement, etc.), afin que les deux restent toujours cohérentes ; la TVA est recalculée sur le montant (éventuellement nouveau) de la transaction. La TVA nette d'un rapprochement clos est donc susceptible de changer : à signaler à la comptabilité si elle a déjà été déclarée. Si la date de valeur est corrigée, les agios sont recalculés immédiatement pour les périodes encore ouvertes (celle de l'ancienne date et celle de la nouvelle) ; une période d'agios déjà clôturée n'est jamais recalculée : la modification est acceptée et un avertissement signale que l'agios définitif de cette période est à vérifier.
5. Une transaction sans opération source synchronisable (pas de référent) peut être modifiée sans
   répercussion — seule la transaction elle-même est mise à jour.
5 bis. **La transaction fait foi pour les dates.** Les dates de valeur et d'opération d'une opération rapprochée sont toujours celles de sa transaction : chaque modification des dates d'une transaction les recopie dans l'opération d'origine, pour tous les types d'opération, et le retour « en cours » les efface. Une correction unique a aligné sur leur transaction toutes les opérations rapprochées dont les dates divergeaient (un jour d'écart, essentiellement de janvier à avril 2026) ; montants, statuts et soldes de rapprochement n'ont pas bougé.
5 ter. **Une opération rapprochée ne se supprime pas, et n'a qu'une seule transaction.** Tant qu'une transaction est liée à une opération (quel que soit son statut), cette opération ne peut pas être supprimée : le message « Suppression interdite : une transaction de rapprochement est liée à cette opération » invite à annuler d'abord la transaction depuis le rapprochement. Cette règle vaut pour tous les types d'opération (agios, commissions, décomptes, droits constatés, factoring, frais bancaires, impayées, impôts et taxes, opérations erronées, préfinancements, prélèvements, provisions, restitutions, chèques, LCN, virements, virements internationaux). Par ailleurs, une même opération ne peut jamais porter deux transactions : toute tentative de doublon (par exemple une double validation simultanée) est refusée avec le message « Cette opération vient d'être validée : une transaction de rapprochement lui est déjà rattachée », sans rien enregistrer.
6. Le retour « en cours » manuel d'une opération rapprochée (administrateur système) a le même effet que l'annulation de sa transaction (chapitre 31). L'annulation (suppression) d'une transaction remet l'opération source dans son statut de départ (elle redevient « à valider ») et efface ses dates de valeur et d'opération ; elle est interdite si son rapprochement est en clôture définitive — c'est le statut du rapprochement, et non le rôle de l'utilisateur, qui protège une
   période définitivement arrêtée. Tant que le rapprochement est en cours ou en clôture
   provisoire, l'équipe Finance peut annuler elle-même une transaction erronée, sans intervention
   d'un administrateur système.
7. Le libellé et l'observation sont **obligatoires** sur toute transaction, quelle que soit sa
   source — l'objectif est de pouvoir identifier et tracer une transaction dans l'historique global
   sans avoir à rouvrir son module d'origine. Leur contenu dépend de la source :

   | Source | Libellé | Observation |
   |---|---|---|
   | Leasing | Organisme + numéro de contrat (ex. "CIH, contrat N° 123", "CIH, V.R. pour le contrat N° 123" pour la valeur résiduelle) | "Prélèvement leasing - échéance n°X/Y - contrat N° 123" |
   | Crédit Moyen Terme (CMT) | Banque + désignation du crédit | "Prélèvement CMT - échéance n°X/Y - crédit "désignation"" |
   | Chèque / Virement / LCN | Sens (Décaissement/Encaissement) + bénéficiaire + émetteur (ex. "Décaissement - Bénéficiaire: X / Émetteur: N/A") | Type + numéro de la pièce (ex. "CHQ N°123", " LCN N° 456", " VIREMENT N° 789") |
   | Mise à disposition | Bénéficiaire + émetteur | " MAD 123" |
   | Virement international | "Encaissement de {émetteur} - Montant: X" ou "Décaissement vers {bénéficiaire} - Montant: X" | Identique au libellé |
   | Préfinancement / Factoring / Droits constatés | Marché (nom) + type d'opération (déblocage/remboursement, etc.) | Numéro du marché |
   | Décompte | Libellé saisi manuellement (obligatoire) | "Marche: {numéro}" |
   | Commission / Frais bancaire / Impôts et Taxes / Prélèvement / Agios / Impayée / Restitution | Libellé saisi manuellement (obligatoire) | Observation saisie manuellement (obligatoire) |
   | Opération erronée | Libellé saisi manuellement (obligatoire) | Observation saisie manuellement (obligatoire) |

   Cette règle s'applique aussi bien à la validation unitaire qu'à la validation en lot : lorsque le
   lot ne fournit pas de libellé/observation propre à chaque opération, la valeur appliquée à la
   transaction est celle déjà portée par l'opération source (renseignée dès sa création), jamais une
   valeur vide.

---

### 6. Droits d'accès

| Action | Admin système | Directeur Finance | Membre Finance |
|---|:---:|:---:|:---:|
| Consulter l'historique et le détail d'une transaction | ✅ | ✅ | ✅ |
| Modifier une transaction (dates, libellé, observation, TVA ; montant et date d'émission hors clôture définitive) | ✅ | ✅ | ✅ |

---

### 7. Audit

Toute modification d'une transaction (date de valeur, date d'opération, libellé, observation, TVA déductible, TVA collectée) est historisée avec l'auteur et la date, et reste consultable ultérieurement. La
consultation seule (historique, détail) n'est pas historisée.

---

### 8. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- récupération de l'historique et des transactions agrégées d'une banque ;
- modification réussie d'une transaction, ainsi que la répercussion vers son opération source.

Les tentatives d'opérations invalides sont également journalisées comme anomalies gérées.

---

### 9. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Rapprochement** | Chaque transaction appartient à un rapprochement ; les agrégats (débit, crédit, TVA) d'un rapprochement sont calculés à partir de ses transactions. |
| **Comptes bancaires** | Chaque transaction est rattachée à une banque. |
| **Tous les modules produisant des opérations bancaires** (Leasing, CMT, moyens de paiement, Agios, Commission, Caution, Impôts et Taxes, Préfinancement, Factoring, Droits Constatés, Décomptes, Frais bancaires, Restitution, Opérations erronées, Impayées) | Chacun produit ses propres transactions lors de la validation d'une opération, et reçoit en retour la synchronisation lors d'une correction. |

---

Outre les mouvements liés à l'activité commerciale et aux produits financiers, les banques facturent directement à Staport des charges propres à la relation bancaire — frais, agios, impôts et taxes, commissions. Ces charges suivent le même circuit de validation et produisent elles aussi des transactions.

# Charges appliquées

---

<a id="chap22"></a>

## Chapitre 22 — Module Frais bancaires


> Source de vérité métier pour le module Frais bancaires.

---

### 1. Périmètre du module

Ce module gère les frais bancaires de Staport : commissions, abonnements et autres charges fixes ou
ponctuelles facturées par les banques. Un frais bancaire est rattaché à une banque, avec un montant,
un libellé, une observation et une date d'émission. Il peut être saisi manuellement par l'équipe
Finance, ou généré automatiquement chaque mois pour les charges récurrentes connues (voir section 5).

---

### 2. Définitions métier

**Frais bancaire** : opération associée à une banque, un libellé, une observation, un montant et une
date d'émission.

**Statut** : état du frais bancaire, l'un des deux suivants :
- **PREVU** : frais enregistré, pas encore réglé.
- **PAYE** : frais réglé (validé) côté G-Banque.

**Charge fixe** : frais bancaire récurrent, propre à une banque, dont le libellé et le montant sont
connus à l'avance (abonnement, commission de tenue de compte, etc.) et qui est généré automatiquement
chaque mois sans saisie manuelle.

**Encours** : ensemble des frais bancaires PREVU d'une banque donnée, dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'un frais bancaire

```
Création (manuelle ou automatique)
  ↓
PREVU
  │
  └──→ Validation (rapprochement) ──→ PAYE
```

---

### 4. Règles métier

#### Création

1. La banque associée, le montant (strictement positif), la date d'émission, le libellé et
   l'observation sont saisis à la création manuelle.
2. Le statut initial d'un frais bancaire créé (manuel ou automatique) est toujours PREVU.

#### Modification

3. Un frais bancaire peut être modifié tant qu'il n'a pas été supprimé : banque, montant, libellé,
   observation et date d'émission sont modifiables via l'écran de modification.

#### Statut piloté par la transaction

4. Le statut d'un frais bancaire ne se change jamais à la main : il passe de PREVU à PAYE uniquement par la validation (rapprochement), et revient à PREVU uniquement par l'annulation de sa transaction (chapitre 31).

#### Suppression

5. Un frais bancaire ne peut être supprimé que s'il est encore au statut **PREVU**. Toute tentative
   de suppression d'un frais bancaire déjà PAYE est rejetée.

#### Validation (rapprochement)

6. Valider un frais bancaire crée une transaction bancaire rattachée à un rapprochement, puis marque
   le frais bancaire PAYE. La validation n'est possible que vers un rapprochement encore ouvert (en
   cours ou en clôture provisoire).

---

### 5. Génération automatique mensuelle

Un traitement automatique génère chaque mois, pour chaque banque concernée, les charges fixes
bancaires connues à l'avance (abonnements, commissions de tenue de compte, etc.), au statut PREVU,
sans intervention de l'équipe Finance. Ce traitement s'exécute le **dernier jour de chaque mois, à
07h00**.

Règles de génération :

- Chaque charge fixe est définie une seule fois (banque, libellé, montant, jour d'émission dans le
  mois) et régénérée automatiquement chaque mois par le traitement.
- Le traitement est **idempotent** : si une charge portant le même libellé a déjà été générée pour la
  même banque dans la période courante, elle n'est pas dupliquée.
- Certains libellés intègrent automatiquement la période (mois ou trimestre) lors de la génération
  (ex. « IAM 06/2026 »).
- Ce même traitement automatique génère également, selon la charge, des impôts et taxes, des agios ou
  des prélèvements — ces types ne relèvent pas de ce module (voir `docs/modules/impots-taxes.md`,
  `docs/modules/agios.md`, module Prélèvements).
- Depuis le 16/07/2026, la liste de ces charges (banque, libellé, montant, jour d'émission, ajout de
  la période, etc.) n'est plus codée en dur dans l'application : elle est administrable via l'écran
  Administration → Charges fixes bancaires, réservé à l'administrateur système (voir
  `docs/guide-utilisateur/admin.md`, section "Configuration Charges fixes bancaires", et
  `docs/rbac/frais-bancaires.md`). Les charges historiques y ont été reprises telles quelles au moment
  de la migration.

#### Rattrapage mensuel des charges fixes

Un administrateur système peut lancer un rattrapage depuis Administration → Charges fixes bancaires → **Rattraper une génération**. Le mois choisi représente le mois du cycle d'émission. L'aperçu calcule les libellés, dates et montants à partir des configurations actuelles, puis signale les écritures déjà présentes et les configurations qui produiraient un doublon. Les configurations trimestrielles sont exclues de cet écran. Seules les lignes sélectionnées dans l'aperçu sont créées; une nouvelle vérification d'idempotence est faite au moment de l'exécution. Pour une période passée, les anciennes valeurs de configuration ne sont pas reconstituées : l'aperçu utilise les valeurs actuelles. L'exécution d'un cycle courant ou futur est refusée.

---

### 6. Encours

Les frais bancaires au statut PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés en PDF et validés (un par un ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Frais bancaire ». Il n'existe plus d'écran d'encours propre au module.

L'écran de liste principal dispose d'un **export PDF** (nouveau, 22/07/2026) : le document contient l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran (banque, libellé, statut), pas seulement la page affichée, avec le montant total des frais exportés.

---

### 7. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier un frais bancaire | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF la liste des frais bancaires | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un frais bancaire | Administrateur système uniquement |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 8. Audit

Toute création, modification ou suppression d'un frais bancaire est historisée : auteur, date et
valeurs avant/après restent consultables ultérieurement. La génération automatique mensuelle des
charges fixes est également historisée au même titre qu'une création.

---

### 9. Logs

La création, la modification, la suppression et la validation
(rapprochement) d'un frais bancaire génèrent chacun un événement journalisé, utile au diagnostic. La
génération automatique mensuelle produit également un événement journalisé récapitulatif.

---

### 10. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque frais bancaire est rattaché à un compte bancaire. |
| **Rapprochement** | La validation d'un frais bancaire crée une transaction rattachée à un rapprochement. |
| **Impôts et Taxes / Prélèvements** | Partagent le même traitement automatique mensuel de génération des charges fixes, chacun pour son propre type de charge. |

---

<a id="chap23"></a>

## Chapitre 23 — Module Agios


> Source de vérité métier pour le module Agios.

**Reprise historique T4 2025.** Les charges validées sont classées par type et période ; le factoring de décembre conserve sa période mensuelle. Le débit BP de 178 458,60 DH est ventilé en trois agios et une commission sur caution ; le débit CDM de 105 370,74 DH en trois agios. Chaque charge payée possède sa propre transaction ; les totaux bancaires, la TVA, les dates et les rapprochements clôturés sont conservés. Pour les agios initiaux 4 à 10, le calculé de reprise est égal au facturé. Pour le préfinancement BMCE T4 2025, Finance a communiqué un calculé de 25 778,42 DH pour un facturé de 71 010,26 DH : l'écart est de +45 231,84 DH. Aucun détail journalier 2025 n'est reconstitué pour ces reprises.

Pour le factoring BMCI de janvier 2026, Finance a confirmé un calculé de 157 127,70 DH et un facturé de 150 330,11 DH ; l'écart est de −6 797,59 DH. La transaction de paiement et les détails du calcul restent conservés.

**Complément d'agios.** Lorsque la banque débite un montant supplémentaire pour un agios déjà facturé (par exemple après avoir revérifié son calcul), ce débit est enregistré comme un agios à part entière, avec sa propre transaction et sa propre validation, rattaché à l'agios principal de même type et de même période. Seul l'agios principal porte le montant calculé. Dans la liste, le complément indique l'agios dont il dépend et le principal indique la somme de ses compléments ; l'écart de l'agios principal est calculé sur le facturé du groupe (principal plus compléments) moins le calculé. Un complément n'a pas d'écart propre. Dans la liste, les compléments sont regroupés sous leur agios principal : un chevron sur la ligne du principal les déplie et les replie, la pagination portant sur les agios principaux (les exports PDF et Excel restent à plat, compléments inclus). Premier cas : le complément de 718,98 DH débité par AWB le 08/04/2026 pour la facilité de caisse du 1er trimestre 2026 (agios 28, rattaché à l'agios 27) : facturé du groupe 118 926,15 DH, calculé 122 647,28 DH, écart −3 721,13 DH (Bénéfique).

La liste affiche, lorsqu'ils sont renseignés, le type, la période, le calculé, le facturé et l'écart signé en DH. L'écart est obtenu par facturé moins calculé (compléments inclus dans le facturé). **Seuil accepté : 1 DH (décision de la direction, GBAN-25).** Un écart d'au plus 1 DH en valeur absolue (borne incluse) est considéré comme nul et affiché « Aucun écart » ; au-delà, un écart positif est une « Réclamation » et un écart négatif « Bénéfique ». Si l'un des deux montants est absent, l'écart n'est pas disponible. Le détail journalier de chaque agios est consultable depuis la liste, par le bouton Détail journalier de la ligne (voir « Agios repris et détail journalier »).

---

### 1. Périmètre du module

Le module Agios couvre deux périmètres distincts :

**Agios ponctuels** : charges d'agios facturées par la banque et saisies dans le système (pénalités, commissions, etc.). Elles sont suivies jusqu'à leur paiement lors du rapprochement bancaire mensuel.

**Calcul automatique** : moteur qui tourne chaque nuit et calcule les agios pour les types configurés (Facilité de Caisse, Préfinancement, Droits Constatés, Factoring). Chaque période — trimestre pour les trois premiers types, mois pour le Factoring (voir §2) — est portée par un agios de la liste des agios, qui garde son détail jour par jour et dont le montant calculé est la somme de ce détail. La liste des agios est l'unique source de vérité du module : il n'existe plus d'écran « Calcul des agios » ni de période calculée à part. Le même calcul se relance à la demande par le bouton **Recalculer** de la liste des agios.

---

### 2. Définitions métier

**Agios** : charge financière facturée par une banque sur un compte courant. Dans G-Banque, un agios est rattaché à une banque, daté, porteur d'un libellé et de deux montants TTC (le calculé et le facturé), et suit un cycle de vie à deux statuts.

**Facilité de Caisse (FC)** : autorisation de découvert accordée par la banque. L'agios FC est calculé sur le montant des jours où le solde du compte est négatif (découvert).

**Découvert** : situation où le solde du compte courant d'une banque est négatif. La valeur retenue pour le calcul est la valeur absolue de ce solde négatif.

**Préfinancement (PREFI)** : financement bancaire accordé pour un marché spécifique. L'agios PREFI est calculé sur l'encours reconstitué de chaque marché, sauf pour les banques facturées par remboursement (BMCI) : leur agios est alors calculé pour chaque remboursement (voir « Agios de préfinancement facturés par remboursement »).

**Encours de préfinancement** : montant encore dû à la banque pour un marché à une date donnée. Il est reconstitué comme suit :

```
Encours au jour J = total des déblocages payés jusqu'au jour J (date de valeur ≤ J)
                  − total des remboursements payés jusqu'à la veille du jour J (date de valeur ≤ J − 1)
```

Seules les opérations effectivement payées (statut PAYE) sont prises en compte. Les opérations prévues n'ont pas d'effet sur l'encours.

**Factoring** : cession de créances à la banque pour un marché spécifique. L'agios Factoring est calculé sur l'encours reconstitué de chaque marché, selon la même logique que le Préfinancement et les Droits Constatés.

**Encours de factoring** : montant encore dû à la banque pour un marché à une date donnée. Il est reconstitué comme suit :

```
Encours au jour J = total des déblocages payés jusqu'au jour J (date de valeur ≤ J)
                  − total des remboursements payés jusqu'à la veille du jour J (date de valeur ≤ J − 1)
```

Seules les opérations effectivement payées (statut PAYE) sont prises en compte.

**Période de calcul** : unité de gestion du calcul automatique, portée par un agios de la liste des agios. Sa nature dépend du type d'agios :

**Agios par marché (GBAN-92, décision HMAYDA du 03/12/2026).** Pour le préfinancement (hors banques facturées par remboursement), les droits constatés et le factoring, la période est portée par **un agios par marché** : un agios par banque, marché et période (par exemple, pour AWB au T4 2026 en droits constatés, un agios par marché ayant eu de l'encours). Chaque agios de marché a son propre détail journalier, limité à ce marché, son propre calculé, son propre facturé et son propre rapprochement. La facilité de caisse, calculée sur le solde du compte, reste un agios par banque et par période ; l'escompte LCN et le crédit spot restent un agios par opération.

- **Trimestrielle** — Facilité de Caisse, Préfinancement, Droits Constatés : identifiée par un numéro de trimestre (1 à 4), une année, et la banque concernée.
- **Mensuelle** — Factoring : identifiée par un numéro de mois (1 à 12), une année, et la banque concernée. Elle s'écrit partout **« M1 » à « M12 »** (ex. « M9/2026 » pour septembre 2026), comme « T3/2026 » pour un trimestre : liste des agios, détail journalier, filtre de période et libellé de l'agios. Le Factoring est le seul type dont la période est mensuelle plutôt que trimestrielle.

| Trimestre | Période |
|-----------|---------|
| T1 | 1er janvier — 31 mars |
| T2 | 1er avril — 30 juin |
| T3 | 1er juillet — 30 septembre |
| T4 | 1er octobre — 31 décembre |

**Date valeur** : date à laquelle une opération financière prend effet comptablement. C'est cette date (et non la date de saisie) qui est utilisée pour reconstituer les soldes et encours.

**Jour de remboursement** (Préfinancement, Droits Constatés, Factoring ; règle du 13/10/2026) : un remboursement n'agit sur l'encours que **le lendemain** de sa date de valeur, donc le jour du remboursement est encore facturé sur l'ancien encours (comme dans l'échelle d'intérêts d'une banque qui compte le jour de remboursement). Un déblocage, lui, agit dès son jour de valeur. La Facilité de Caisse n'est pas concernée : elle part du solde comptable. Un agios payé n'est pas recalculé ; un agios non payé prend la règle au prochain recalcul.

**Ligne fonctionnelle** : paramétrage négocié avec la banque qui définit le type de financement, le plafond autorisé, le taux, et les dates de validité. Une ligne peut être générale (applicable à la banque entière) ou spécifique (applicable à un marché précis).

**Statut d'un agios** :

| Statut | Signification |
|--------|---------------|
| À payer (PREVU) | Agios saisi ou calculé, en attente de paiement et de rapprochement |
| Payé (PAYE) | Agios validé — transaction bancaire créée, intégré dans le rapprochement |

---

### 3. Types d'agios gérés

#### Facilité de Caisse

- Calcul par banque.
- Déclenché pour chaque jour où le solde reconstitué du compte est négatif.
- Le solde est reconstitué depuis les rapprochements et transactions de la banque, en appliquant chaque transaction à sa date valeur.
- Un seul résultat par jour et par banque.

#### Préfinancement

- Calcul par marché, pour chaque banque.
- Déclenché pour chaque jour où l'encours d'un marché est positif.
- Chaque marché avec une ligne préfinancement active donne lieu à un résultat distinct par jour.
- Un marché sans ligne préfinancement active est ignoré silencieusement.

#### Droits Constatés

- Calcul par marché, pour chaque banque.
- Déclenché pour chaque jour où l'encours de droits constatés d'un marché est positif.
- L'encours est reconstitué depuis les opérations de déblocage et remboursement de droits constatés au statut Payé.
- Chaque marché avec une ligne droits constatés active (spécifique ou générale) donne lieu à un résultat distinct par jour.
- Un marché sans ligne droits constatés active est ignoré silencieusement.

#### Factoring

- Calcul par marché, pour chaque banque.
- Déclenché pour chaque jour où l'encours de factoring d'un marché est positif.
- L'encours est reconstitué depuis les opérations de déblocage et remboursement de factoring au statut Payé.
- Chaque marché avec une ligne factoring active (spécifique ou générale) donne lieu à un résultat distinct par jour.
- Un marché sans ligne factoring active est ignoré silencieusement.
- Contrairement aux trois autres types, la période est **mensuelle** et non trimestrielle (voir §2).

---

### 4. Formules de calcul

#### Facilité de Caisse

Applicable uniquement si le solde du jour est négatif (découvert).

```
Découvert du jour     = valeur absolue du solde journalier négatif

Agios HT du jour      = (Découvert × Taux FC / 100) / 360

TVA du jour           = Agios HT du jour × 10 / 100

Agios TTC du jour     = Agios HT du jour + TVA du jour
```

Si le solde du jour est positif ou nul : aucun agios calculé pour ce jour.

#### Préfinancement

Applicable uniquement si l'encours du marché au jour J est positif.

```
Encours au jour J     = Σ(déblocages PAYE, date valeur ≤ J)
                      − Σ(remboursements PAYE, date valeur ≤ J − 1)

Agios HT du jour      = (Encours × Taux PREFI / 100) / 360

TVA du jour           = Agios HT du jour × 10 / 100

Agios TTC du jour     = Agios HT du jour + TVA du jour
```

Si l'encours du jour est nul ou négatif : aucun agios calculé pour ce marché ce jour-là.

#### Droits Constatés

Applicable uniquement si l'encours de droits constatés du marché au jour J est positif.

```
Encours au jour J     = Σ(déblocages DC PAYE, date valeur ≤ J)
                      − Σ(remboursements DC PAYE, date valeur ≤ J)

Agios HT du jour      = (Encours × Taux DC / 100) / 360

TVA du jour           = Agios HT du jour × 10 / 100

Agios TTC du jour     = Agios HT du jour + TVA du jour
```

Si l'encours du jour est nul ou négatif : aucun agios calculé pour ce marché ce jour-là.

#### Factoring

Applicable uniquement si l'encours du marché au jour J est positif.

```
Encours au jour J     = Σ(déblocages FACTORING PAYE, date valeur ≤ J)
                      − Σ(remboursements FACTORING PAYE, date valeur ≤ J)

Agios HT du jour      = (Encours × Taux Factoring / 100) / 360

TVA du jour           = Agios HT du jour × 10 / 100

Agios TTC du jour     = Agios HT du jour + TVA du jour
```

Si l'encours du jour est nul ou négatif : aucun agios calculé pour ce marché ce jour-là.

#### Agrégation par période

```
Total HT de la période  = Σ(Agios HT de chaque jour calculé)
Total TVA de la période = Σ(TVA de chaque jour calculé)
Total TTC de la période = Σ(Agios TTC de chaque jour calculé)
```

La période est un trimestre pour FC, PREFI et DC ; un mois pour le Factoring (voir §2).

Pour le comptage des jours :

- **FC** — Jours avec découvert : nombre de jours distincts où le solde était négatif.
- **PREFI / DC / Factoring** — Jours avec encours : nombre de jours où le marché de l'agios avait un encours positif (chaque agios ne porte qu'un marché).
- **Dénominateur** : toujours le nombre total de jours calendaires de la période (ex. T2 = 91 jours ; un mois de 30 ou 31 jours pour le Factoring), indépendamment de la date du dernier calcul.

---

### 5. Valeurs de configuration

| Paramètre | Valeur | Portée |
|-----------|--------|--------|
| Base de division (convention bancaire) | **360 jours** | FC, PREFI, DC et Factoring |
| Taux de TVA sur agios | **10 %** | FC, PREFI, DC et Factoring |
| Arrondi des montants | **HALF_UP, 2 décimales** | Tous les calculs |
| Heure du calcul automatique | **02h00, heure de Casablanca** | Chaque nuit |
| Horizon du calcul | **Veille de la date courante au plus tard** | FC, PREFI, DC et Factoring |

Ces valeurs sont fixes dans le système. Toute modification nécessite une décision d'architecture.

---

### 6. Résolution du taux applicable

#### Facilité de Caisse

Le taux FC est celui de la ligne fonctionnelle générale de nature "Facilité de Caisse" active sur la banque, à la date du calcul.

Si aucune ligne FC active n'existe pour la banque, celle-ci est exclue du calcul.

#### Préfinancement

Le taux PREFI est résolu dans cet ordre de priorité, pour chaque marché :

1. **Ligne spécifique** : ligne fonctionnelle rattachée directement au marché, de nature Préfinancement, active à la date du calcul.
2. **Ligne générale** : ligne fonctionnelle générale de la banque incluant ce marché dans son périmètre, de nature Préfinancement, active à la date du calcul.
3. **Aucune ligne** : le marché est ignoré pour ce trimestre — aucun agios calculé, aucune erreur.

#### Droits Constatés

Le taux DC est résolu dans le même ordre de priorité que le PREFI, pour chaque marché :

1. **Ligne spécifique** : ligne fonctionnelle rattachée directement au marché, de nature Droits Constatés, active à la date du calcul.
2. **Ligne générale** : ligne fonctionnelle générale de la banque incluant ce marché dans son périmètre, de nature Droits Constatés, active à la date du calcul.
3. **Aucune ligne** : le marché est ignoré pour ce trimestre — aucun agios calculé, aucune erreur.

#### Factoring

Le taux Factoring est résolu dans le même ordre de priorité que le PREFI et le DC, pour chaque marché :

1. **Ligne spécifique** : ligne fonctionnelle rattachée directement au marché, de nature Factoring, active à la date du calcul.
2. **Ligne générale** : ligne fonctionnelle générale de la banque incluant ce marché dans son périmètre, de nature Factoring, active à la date du calcul.
3. **Aucune ligne** : le marché est ignoré pour ce mois — aucun agios calculé, aucune erreur.

#### Banques et marchés calculés (Préfinancement, Droits Constatés, Factoring)

Un marché n'est calculé pour un de ces trois types que s'il remplit **deux conditions** : il a une ligne fonctionnelle active du type (voir ci-dessus) **et** au moins une opération payée de ce type. Une banque est calculée dès qu'un de ses marchés remplit les deux conditions. Sans opération payée, l'encours est nul à tout moment : aucune période n'est créée (plus de périodes vides à 0 jour et 0 MAD dans le tableau de bord). Dès la première opération payée, la période en cours est créée et calculée depuis son premier jour. Une banque qui a déjà des opérations payées reste calculée même si son encours est redevenu nul (période à 0 MAD, normale).

---

### Agios repris et détail journalier

Lorsqu'un agios facturé est repris (type, période, calculé et facturé renseignés) et qu'il possède un détail journalier, ce détail est rattaché à l'agios lui-même : l'agios est le seul porteur de sa période. Chaque nuit, le calcul recalcule ses lignes journalières selon les règles habituelles, et son montant calculé est la somme de ce détail ; le facturé reste celui du rapprochement et l'écart est facturé moins calculé. Un agios déjà payé n'est plus recalculé : son calculé reste celui retenu au rapprochement, et ses lignes journalières ne sont plus modifiées.

**Création automatique de l'agios prévu (facilité de caisse, préfinancement, droits constatés, factoring).** Lorsqu'une période (trimestre ou mois) a de l'encours et qu'elle n'est portée par aucun agios, le calcul de nuit crée lui-même l'agios correspondant : statut prévu, sans facturé, libellé « AGIOS / FACILITÉ DE CAISSE T4 2026 » pour la facilité de caisse ; pour le préfinancement, les droits constatés et le factoring, un agios par marché ayant de l'encours sur la période, libellé avec le numéro du marché : « AGIOS / DROITS CONSTATÉS T4 2026 – HZ/18/2025 » ou « AGIOS / FACTORING 11/2026 – M-12 » (l'observation reprend le libellé). Un marché sans aucun jour d'encours ni montant sur la période ne reçoit pas d'agios. Chaque nuit, l'agios de chaque marché est recalculé tant qu'il n'est pas payé ; l'agios payé d'un marché est figé (calculé et détail) pendant que les autres marchés de la même période continuent d'être calculés.

**Agios antérieurs à la division par marché.** Les agios payés avant le 03/12/2026 restent tels quels : un seul agios pour la banque et la période, tous marchés confondus, avec son facturé, sa transaction et son détail. Une période ainsi portée par un agios payé sans marché n'est plus calculée (pas d'agios de marché créé à côté). Les agios à payer de ces trois types ont été divisés une fois pour toutes par marché lors de la mise à jour : chaque agios de marché reprend la banque, le type, la période, l'année et la date d'émission de l'agios d'origine, son calculé est la somme du détail de son marché, et son observation indique le type, le marché et la période (« Droits Constatés – Marché HZ/18/2025 – T4 2026 » ; période « 11/2026 » pour un agios mensuel). Ce format, décidé par HMAYDA le 04/12/2026, est aussi celui de tout nouvel agios de marché ; la mise à jour du 04/12/2026 l'a appliqué aux agios de marché à payer dont l'observation était encore celle posée automatiquement (« Division par marché de l'agios n° … » ou le libellé), sans toucher aux agios payés ni aux observations saisies à la main. Un agios à payer déjà engagé (facturé saisi, complément ou transaction) n'a pas été divisé. Il porte son détail journalier et son calculé, recalculés chaque nuit jusqu'au rapprochement. Tant que l'agios n'est pas payé, seul son calculé évolue ; le facturé est saisi au rapprochement. La date d'émission est la date de création de l'agios, renseignée automatiquement. Une période sans aucun jour d'encours (0 DH) ne crée pas d'agios. Au rapprochement, le facturé est saisi, l'agios devient payé et son calcul s'arrête. La table des périodes calculées a été supprimée (GBAN-47) : elle était vide, chaque période étant déjà portée par un agios. Un agios non payé de la période, même saisi sans détail journalier, reçoit son détail et son calculé au prochain calcul.

**Consulter le détail journalier depuis la liste des agios.** Chaque agios calculé jour par jour (facilité de caisse, droit constaté, préfinancement trimestriel, factoring mensuel) offre, dans la liste des agios, un accès à son détail journalier : une page propre à cet agios, avec un rappel de la banque, du libellé, du montant calculé (TTC) et du montant facturé, puis un jour par ligne (date, marché le cas échéant, solde, base de calcul, taux, agios hors taxes, TVA, agios TTC) triés par date, avec le total en pied de tableau. Pour un agios de préfinancement, de droit constaté ou de factoring qui couvre au moins deux marchés, le détail se filtre par marché (GBAN-91) : seuls les marchés présents dans le détail de l'agios sont proposés ; le filtre restreint les lignes, leur nombre et les totaux du pied de tableau au marché choisi, sans modifier le montant calculé ni le montant facturé de l'agios, rappelés en haut de page. Ce détail est celui porté par l'agios lui-même : il se met à jour chaque nuit tant que l'agios n'est pas payé, puis reste figé. Les compléments n'ont ni détail journalier ni fiche de calcul et n'offrent pas cet accès ; les agios sur LCN à l'escompte et ceux du préfinancement facturé par remboursement n'ont pas de détail jour par jour mais une fiche de calcul (voir ci-dessous) ; un agios saisi à la main qui n'a pas de calcul journalier affiche « Aucun détail journalier pour cet agios ». La consultation est ouverte à l'équipe Finance et aux administrateurs ; elle ne modifie rien.

**Fiche de calcul des agios sur LCN et sur remboursement.** Ces deux types n'ont pas de détail jour par jour : leurs intérêts sont calculés en une seule fois, sur toute la période couverte, selon la formule montant × taux annuel × nombre de jours ÷ 36 000. Dans la liste des agios, le même accès affiche pour eux une fiche de calcul : l'opération d'origine, la période couverte (du premier au dernier jour compté), le nombre de jours, le montant de base (celui de la LCN ou du remboursement), le taux annuel, les intérêts hors taxes, la TVA et le total TTC. Pour une LCN, la date de valeur et la date d'échéance sont toutes deux comptées. Pour un remboursement de préfinancement, la période démarre le lendemain de la dernière opération payée du marché (ce jour n'est pas compté) et se termine à la date du remboursement (ce jour est compté). Les montants affichés sont ceux enregistrés sur l'agios ; la fiche est en lecture seule.

Les agios sur LCN à l'escompte et ceux du préfinancement facturé par remboursement ne passent pas par ce calcul de nuit : ils sont créés et calculés une fois, au moment de l'opération, et apparaissent déjà dans la liste des agios.

### Fusion d'agios de marché (GBAN-93)

**Pourquoi.** La banque facture souvent en un seul débit, pour une période, les intérêts de plusieurs marchés. Les agios de marché de ce débit se **fusionnent** pour être rapprochés ensemble, tout en restant suivis marché par marché (décision HMAYDA du 03/12/2026).

**Ce qui se fusionne.** Des agios de marché (préfinancement trimestriel, droits constatés, factoring) **à payer**, de la **même banque**, du **même type** et de la **même période**, au moins deux à la fois. Un agios payé, un agios sans marché (facilité de caisse, escompte LCN, crédit spot, préfinancement par remboursement, agios antérieur à la division par marché), un complément ou un agios déjà fusionné ne se fusionnent pas.

**La fusion.** Elle crée un agios « fusion » à payer : même banque, type, périodicité et période, sans marché ; libellé « AGIOS / DROITS CONSTATÉS T4 2026 – FUSION HZ/18/2025, M-B » (numéros de marché par ordre, libellé limité à 150 caractères) ; observation « Droits Constatés – Marchés HZ/18/2025, M-B – T4 2026 » (type, numéros de marché par ordre, période ; limitée à 500 caractères, les fusions existantes ayant été réécrites ainsi le 04/12/2026) ; date d'émission = la plus ancienne de ses agios de marché ; calculé = somme des calculés de ses agios de marché. Les agios de marché restent dans la base, avec leur détail journalier et leur calculé, et sont rattachés à la fusion.

**Choisir quoi fusionner (décision HMAYDA du 04/12/2026).** G-Banque propose lui-même les groupes fusionnables : chaque groupe réunit les agios de marché à payer, non fusionnés, d'une même banque, d'un même type et d'une même période, dès qu'ils sont au moins deux. Les groupes sont présentés de la période la plus récente à la plus ancienne, puis par banque et par type, avec le nombre de marchés et la somme de leurs calculés. Dans le groupe choisi, tous les marchés sont retenus au départ ; on peut en écarter, tant qu'il en reste au moins deux. La somme affichée suit les marchés retenus. Si un agios a changé entre-temps (payé, fusionné ailleurs), la fusion est refusée avec le motif et les groupes sont relus.

**Ce qui change pour les agios fusionnés.**
- Dans la liste des agios, ils n'apparaissent plus au premier niveau : la fusion les représente et se déplie sur eux. Une recherche qui ne trouve qu'un de ses agios de marché (libellé, marché…) fait remonter la fusion.
- Les exports PDF et Excel listent la fusion, pas ses agios de marché (aucun montant compté deux fois).
- Le récapitulatif prévisionnel (États des encours) et les prévisions de trésorerie comptent la fusion pour son calculé ; ses agios de marché n'y figurent pas.
- Le calcul de nuit continue de recalculer chaque agios de marché à payer ; le calculé de la fusion suit la somme de ses agios de marché.
- Un agios fusionné ne se rapproche, ne se modifie, ne se supprime ni ne reçoit de complément seul : il faut passer par sa fusion, ou la défaire.

**Rapprochement de la fusion.** La fusion se rapproche comme un agios : une seule transaction, un seul facturé (saisi au rapprochement). Ses agios de marché passent payés avec elle, aux mêmes dates de valeur et d'opération ; le facturé reste porté par la fusion. L'écart est celui de la fusion : facturé (compléments inclus) moins somme des calculés. Une correction des dates de la transaction se répercute sur la fusion et ses agios de marché ; l'annulation de la transaction les remet tous à payer. Un complément s'ajoute à la fusion payée, jamais à un de ses agios de marché.

**Défusion.** Une fusion à payer, sans complément ni transaction, se défait : ses agios de marché redeviennent indépendants (chacun se rapproche à nouveau séparément) et la fusion disparaît. Une fusion payée ne se défait pas : il faut d'abord annuler sa transaction.

**Filtre marché de la liste des agios.** La liste se filtre sur un marché actif (recherche par numéro, nom ou maître d'ouvrage) : elle affiche les agios de ce marché et la fusion qui en contient un. Le filtre s'applique aussi aux exports, dont l'en-tête rappelle « Marché : … ».

**Filtre type de la liste des agios (04/12/2026).** La liste se filtre aussi sur un type d'agios (facilité de caisse, préfinancement, droits constatés, factoring, escompte LCN, crédit spot). Une fusion est retenue par son propre type, qui est celui de ses agios de marché. Le filtre s'applique aux exports PDF et Excel.

### Agios sur LCN à l'escompte

Chaque LCN escomptée rapprochée produit un agios individuel lié à cette LCN. Les intérêts sont calculés sur le montant de la LCN, au taux de sa ligne d'escompte retenu lors du rapprochement, entre la date de valeur et la date d'échéance incluses, sur une base de 360 jours. Les intérêts HT sont arrondis à deux décimales, puis la TVA est ajoutée pour obtenir le calculé TTC.

Dès la création, l'agios porte son calculé TTC, qui alimente la liste, les encours et les prévisions : la TVA retenue est de 10 % tant que le taux réel n'est pas connu. Lors du rapprochement de l'agios, Finance renseigne le montant TTC facturé et la TVA de la transaction. Si la TVA est saisie par un taux, ce taux remplace les 10 % dans le calcul théorique ; si elle est saisie par un montant, Finance renseigne séparément le taux pour le calcul théorique. La TVA théorique est calculée sur les intérêts HT et arrondie à deux décimales. L'écart compare le facturé TTC au calculé TTC. Annuler la transaction de l'agios le remet en attente avec son calculé TTC à 10 %.

Modifier la transaction de la LCN recalcule son agios avec le taux d'escompte initial. Le facturé et sa transaction sont conservés. Annuler la transaction de la LCN supprime son agios s'il n'est pas facturé ; s'il est rapproché, il faut annuler d'abord la transaction de l'agios. Une ligne ou un taux d'escompte manquant, ou une date de valeur après l'échéance, bloque le rapprochement avec un message. Les montants prévisionnels agrégés incluent les agios d'escompte non facturés en TTC.

**Deux montants seulement (GBAN-46, décision du 21/11/2026).** Un agios ne porte que deux montants, tous deux TTC : le **calculé**, qui alimente les prévisions et les encours et se fige au rapprochement, et le **facturé**, saisi au rapprochement. L'écart se déduit toujours (facturé − calculé) et n'est jamais saisi. Un agios non payé est valorisé par son calculé ; s'il porte déjà un facturé (saisie manuelle), c'est le facturé. Il n'existe plus de troisième montant « prévu » distinct. Les encours affichent donc « le facturé s'il existe, sinon le calculé ».

**Saisie manuelle.** Un agios créé à la main (sans type ni période) ne porte pas de calculé : le montant saisi est son facturé. Il est obligatoire et strictement positif.

**Rapprochement d'un agios.** Le montant facturé TTC est obligatoire pour rapprocher n'importe quel agios (périodique, LCN, préfinancement) : c'est lui qui devient le débit de la transaction. Pour un agios issu d'une saisie manuelle, il est déjà renseigné et sert de montant par défaut. Annuler la transaction d'un agios calculé le remet en attente à son calculé et efface son facturé ; un agios saisi à la main garde son montant.

**Charge fixe « agios ».** Le type de charge fixe « Agios » n'existe plus. La charge fixe n°15 (« AGIOS UTILISATION LIGNE ASMN FACTORING », montant fixe) est supprimée : le factoring est calculé chaque nuit comme les autres agios. L'agios forfaitaire de 110 DH d'AWB fera l'objet d'un traitement dédié (GBAN-20).

Si la TVA de la transaction de l'agios est modifiée après son rapprochement, le montant calculé TTC est recalculé avec le nouveau taux. Lorsque la TVA est corrigée en montant, Finance renseigne aussi le taux de TVA du calcul théorique ; sans ce taux la modification est refusée avec un message explicite. Une modification qui laisse la TVA inchangée (dates, libellé, observation) ne touche pas au calcul théorique.

### Agios de préfinancement facturés par remboursement

Certaines banques ne facturent pas le préfinancement au trimestre : elles prélèvent les intérêts à l'arrivée de chaque remboursement. Chaque banque porte donc un réglage « mode de facturation du préfinancement » : **trimestriel** (réglage par défaut : calcul quotidien regroupé par trimestre) ou **par remboursement**. Ce réglage est posé par l'équipe technique ; **BMCI est en mode « par remboursement »**. Pour une banque de ce mode, le calcul trimestriel du préfinancement n'existe plus : il n'y a ni période calculée ni détail journalier de préfinancement.

À la validation d'un remboursement de préfinancement, le logiciel crée un agios individuel lié à ce remboursement. Les intérêts HT sont calculés ainsi : montant remboursé × taux annuel de la ligne de préfinancement du marché ÷ 360 × nombre de jours. Les jours vont de la date de la dernière opération payée du marché (déblocage ou remboursement antérieur, ce jour-là non compté) jusqu'à la date du remboursement (ce jour-là compté). Exemple : remboursement du 18/02/2026 après un déblocage du 29/01/2026, soit 20 jours. Le taux est celui de la ligne de préfinancement active du marché ; sans ligne, ou sans opération payée antérieure, la validation du remboursement est refusée avec un message explicite.

Comme pour l'escompte LCN, l'agios porte dès sa création son calculé TTC (TVA de 10 % tant que le taux réel n'est pas connu) ; Finance saisit ensuite le montant TTC facturé et la TVA au rapprochement (si la TVA est saisie en montant, elle indique aussi le taux de TVA du calcul théorique). La liste affiche alors le calculé TTC, le facturé et l'écart (facturé − calculé : positif = « Réclamation », négatif = « Bénéfique »). Un agios porte son propre libellé : « Agios préfinancement BMCI – remboursement du jj/mm/aaaa – nom du marché ».

Modifier la date du remboursement (via sa transaction) recalcule l'agios ; le facturé et sa transaction sont conservés. Annuler la transaction du remboursement supprime son agios s'il n'est pas encore facturé ; s'il est rapproché, il faut annuler d'abord sa transaction, puis celle du remboursement. Un agios lié à un remboursement ne se modifie ni ne se supprime directement depuis la liste.

Reprise de BMCI (Guercif-Nador, 1er trimestre 2026, confirmée par Finance) : les agios 10 (remboursement du 29/01, calculé 37 633,43 DH pour 39 469,20 DH facturés, écart +1 835,77 DH, calculé depuis le remboursement précédent du 19/12/2025), 109 (remboursement du 18/02, calculé 13 376,43 DH, facturé 13 376,45 DH, écart +0,02 DH) et 22 (remboursement du 16/03, calculé 8 950,87 DH, facturé 8 950,86 DH, écart −0,01 DH) sont du premier trimestre 2026 par date de remboursement. Les remboursements antérieurs à cette reprise n'ont pas d'agios dans G-Banque.

### Agios de crédit spot

Chaque remboursement de crédit spot, dès qu'il existe (prévisionnel tant qu'il est prévu, GBAN-87), porte un agios individuel de type **Crédit spot**, créé et recalculé automatiquement (règles complètes : chapitre 13 bis, section 12, « Agios du remboursement »). Comme pour l'escompte LCN et le préfinancement par remboursement, il ne passe pas par le calcul de nuit, porte son calculé TTC dès sa création (TVA de 10 % tant que le taux réel n'est pas connu), reçoit son facturé et sa TVA au rapprochement, et ne se modifie ni ne se supprime directement. Il n'a pas de détail journalier : sa fiche de calcul affiche le montant remboursé, le taux, les intérêts HT, la TVA et le TTC, et un tableau des déblocages remboursés (date de valeur du déblocage, montant remboursé, jours) ; la période affichée est celle de la part la plus ancienne. Dans la liste, sa période s'affiche « Remboursement du jj/mm/aaaa ».

### Compléments d'agios

Une banque peut débiter un montant supplémentaire pour un agios qu'elle a déjà facturé (revérification de son calcul). Ce débit supplémentaire s'appelle un **complément**. C'est un agios à part entière : il a son propre libellé, son propre montant facturé TTC, son propre statut **À payer** puis **Payé**, et il passe par le rapprochement comme n'importe quel agios, avec sa propre transaction bancaire. Il est rattaché à l'agios dont il complète la facturation (l'agios principal) ; il n'a jamais de calculé, seul l'agios principal porte le calculé.

**Saisie (GBAN-25, décisions du 22/11/2026).** Le complément est la seule chose qui se crée à la main dans le module Agios : les agios principaux sont calculés par G-Banque et leur facturé se précise au rapprochement, il n'existe donc plus de saisie manuelle d'un agios principal. Le bouton **Ajouter** du Récapitulatif (source Agios) et le bouton **Ajouter un complément** de la liste des agios ouvrent le même écran : on y choisit l'agios principal à compléter (la banque sert à filtrer la liste), puis on saisit le complément. L'action **Ajouter un complément** de la ligne d'un agios ouvre le même écran avec cet agios déjà choisi. L'agios principal doit réunir quatre conditions : être un agios calculé (quel que soit son type : facilité de caisse, préfinancement trimestriel ou par remboursement, droit constaté, factoring, escompte de LCN), être déjà **Payé** (c'est-à-dire déjà facturé et rapproché, un complément étant un débit en plus d'un agios déjà facturé), ne pas être lui-même un complément, et ne pas être une saisie manuelle sans type. Un agios prévu, un complément ou une saisie manuelle n'est donc pas proposé.

Le complément reprend de l'agios principal sa banque, son type, sa périodicité, sa période et son année. Finance renseigne le montant facturé TTC (strictement positif, deux décimales au plus), la date d'émission, le libellé (150 caractères au plus, prérempli « Complément – » suivi du libellé de l'agios principal) et l'observation (500 caractères au plus). À la création, le complément est **À payer** ; ses dates de valeur et d'opération restent vides jusqu'au rapprochement.

**Effet sur les montants.** Le facturé de l'agios principal comprend ses compléments, qu'ils soient encore à payer ou déjà payés, dès leur saisie : l'écart affiché pour l'agios principal est (facturé + compléments) − calculé. Un complément à payer compte dans les encours et les prévisions à hauteur de son facturé, comme tout agios saisi à la main.

**Suppression et annulation.** Un complément encore **À payer** peut être supprimé, comme tout agios saisi à la main. Un agios qui a des compléments ne peut pas être supprimé : il faut d'abord supprimer ses compléments. De même, l'annulation de la transaction d'une LCN ou d'un remboursement de préfinancement est refusée tant que l'agios de cette opération a des compléments : supprimez-les d'abord, puis annulez l'opération.

**Verrouillage du principal.** Tant qu'un agios payé a des compléments, on ne peut ni annuler son rapprochement (annulation de sa transaction) ni le repasser « À payer » : il faut d'abord supprimer ou annuler ses compléments, faute de quoi des compléments resteraient attachés à un agios sans facturé. Sa banque, son type, sa période et son calculé ne se modifient plus non plus ; ils sont aussi figés pour un complément, qui suit son agios principal (son libellé, son observation, son facturé et sa date restent modifiables).

**Agios payé non modifiable.** Un agios déjà payé (principal ou complément) ne se modifie pas : il faut d'abord annuler son rapprochement, qui le remet « À payer ». Cela évite qu'un montant modifié diverge de la transaction déjà enregistrée au rapprochement.

**Vie du complément.** Un complément se rapproche comme tout agios, vers un rapprochement en cours ou clôturé provisoirement, avec sa propre transaction (débit égal à son facturé, que Finance peut préciser à ce moment) ; la transaction du principal n'est ni dupliquée ni modifiée. Annuler la transaction d'un complément le remet « À payer » avec son facturé conservé, puisqu'il n'a pas de calculé. Un complément à payer figure dans le récapitulatif prévisionnel pour son facturé, à sa date d'émission, et en sort une fois rapproché. Un complément payé ne se supprime pas : il faut d'abord annuler sa transaction.

### 7. Cycle de vie d'un agios

#### Agios ponctuel (saisie manuelle)

```
Création (manuelle ou automatique)
        │
        ▼
  Statut : À PAYER
        │
        ▼ (validation lors du rapprochement mensuel)
  Statut : PAYÉ ──── Transaction bancaire créée
        │
        ▼ (annulation si erreur)
  Statut : À PAYER ──── Transaction retirée du rapprochement
```

#### Agios calculé automatiquement (FC, PREFI, DC et Factoring)

```
Calcul quotidien (chaque nuit) ou bouton « Recalculer »
        │
        ▼
  Agios créé pour la période (statut : À PAYER), détail journalier et calculé
        │ (recalcul chaque nuit, tant que l'agios n'est pas payé)
        ▼ (validation lors du rapprochement : facturé saisi)
  Statut : PAYÉ — calcul arrêté, détail figé
```

#### Workflow de validation

1. L'utilisateur ouvre l'écran **États des encours — Récapitulatif** (chapitre 31) de la banque concernée, sous la carte « Agios ».
2. Il clique sur **Valider** à la ligne de l'agios concerné (ou sélectionne plusieurs agios pour une validation en lot).
3. Une fenêtre s'ouvre : date d'émission (non modifiable), TVA, date de valeur, date d'opération, libellé, observation.
4. Après confirmation, la transaction bancaire est créée et intégrée au rapprochement mensuel.
5. L'agios passe au statut **Payé**.

#### Annulation

Si la transaction est annulée (quel qu'en soit le motif), l'agios associé repasse automatiquement au statut **À payer**. Ses dates de valeur et d'opération sont effacées. Il peut être re-validé.

Il n'existe aucune autre façon de changer le statut d'un agios : ni bouton ni interrupteur, quel que soit le profil. Un agios devient payé uniquement par sa validation, et redevient à payer uniquement par l'annulation de sa transaction.

---

### 8. Calcul automatique

#### Fréquence

Le calcul tourne automatiquement chaque nuit à 02h00 (heure de Casablanca). Il couvre, pour toutes les banques éligibles et tous les types, la période en cours (trimestre pour FC/PREFI/DC, mois pour le Factoring) puis les périodes passées de l'**année en cours**, de la première (janvier, ou 1er trimestre) à la veille de la période courante. Une période qui n'a pas encore d'agios en reçoit un, conservé seulement si elle a de l'encours ; une période vide (aucun jour avec encours, 0 MAD) n'en crée pas. Le calcul ne remonte pas avant le 1er janvier de l'année en cours.

Chaque période est traitée indépendamment : si le calcul d'une période échoue (par exemple parce que le rapprochement d'un mois n'existe pas), les autres périodes de la même banque sont tout de même recalculées.

#### Recalcul à la demande

Le bouton **Recalculer** de la liste des agios (équipe Finance et administrateurs) rejoue exactement le même traitement que le calcul de nuit, pour toutes les banques et tous les types. Il n'existe pas de recalcul propre à une banque ou à une période.

Une correction de la **date de valeur** d'une transaction recalcule aussitôt les agios qui portaient l'ancienne ou portent la nouvelle date. Si un de ces agios est déjà payé, il n'est pas recalculé : la modification est acceptée et un avertissement « agios payé, non recalculé — à vérifier » est affiché.

#### Périmètre du calcul à une date donnée

Le calcul s'arrête toujours à la **veille de la date courante**. Il n'anticipe pas sur les jours futurs.

Exemple : si le calcul tourne le 30 juin à 02h00, il calcule du 1er avril au 29 juin (ou, pour le Factoring, du 1er au 29 juin).

#### Idempotence

Chaque résultat journalier est identifié de façon unique par la combinaison (date, banque, type, marché). Un recalcul remplace toujours le résultat précédent pour cette combinaison — il ne crée pas de doublon.

#### Agios payés

Un agios payé n'est plus jamais recalculé : son calculé et son détail journalier sont figés au rapprochement.

---

### 9. Export PDF et Excel

Chacun des écrans du module dispose d'un bouton **Exporter PDF**. Le document généré reprend
l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas
seulement la page affichée, ainsi que le ou les totaux pertinents :

- **Liste des agios** : libellé, banque, type, marché (agios de marché du préfinancement, des droits constatés et du factoring ; vide sinon), période, facturé, calculé TTC, écart, nature de l'écart
  (Réclamation, Bénéfique ou Aucun écart, selon le seuil accepté de 1 DH) et statut
  de chaque agios correspondant aux filtres (banque, statut, libellé, plages de dates), avec les totaux facturé,
  calculé et écart. Le document est en A4 paysage. Un montant absent s'affiche « — » : un facturé manquant n'est
  jamais lu comme un zéro, et l'écart n'est alors pas calculé.
- **Liste des agios en Excel** (bouton **Exporter Excel**, même écran) : mêmes lignes, mêmes filtres, mêmes colonnes
  et mêmes totaux que le PDF, avec des montants numériques exploitables dans un tableur (une cellule reste vide
  quand le montant est absent).
- **Carte « Agios » du Récapitulatif** (par banque) : l'export du Récapitulatif reprend exactement les lignes filtrées (voir chapitre 31).

---

### 10. Charges fixes récurrentes

Certains agios sont récurrents (mensuels ou trimestriels). Ils sont configurés dans le système et
générés automatiquement le **dernier jour de chaque mois, à 07h00**.

**Règle d'idempotence** : avant toute génération automatique, le système vérifie si un agios avec le même libellé a déjà été créé pour la période concernée. Si oui, la génération est ignorée — aucun doublon n'est possible.

Types de charges pouvant être automatisées : frais bancaires, impôts et taxes, prélèvements (les agios ne passent plus par les charges fixes : ils sont calculés chaque nuit).

#### Frais d'arrêté de compte (GBAN-20)

À chaque **fin de trimestre**, une banque facture un frais d'arrêté de compte pour chaque type d'agios trimestriel qu'elle a facturé. G-Banque le génère automatiquement, **le dernier jour du trimestre à 20h00** (31/03, 30/06, 30/09, 31/12), sous forme de **frais bancaires** :

- **Banques concernées** : celles qui ont une configuration dans Administration → Frais d'arrêté de compte (aujourd'hui AWB, à **110,00 DH** par type d'agios). Le montant se modifie dans cet écran, sans intervention technique ; il s'applique aux générations suivantes et ne change pas les frais déjà émis.
- **Types d'agios concernés** : facilité de caisse, droit constaté, préfinancement (agios trimestriel). Le factoring et l'escompte LCN sont exclus.
- **Un frais par type existant** : si la banque n'a pas d'agios d'un type pour le trimestre, ou si son montant est à zéro, ce type est ignoré. Le montant testé est celui que l'on voit dans la liste des agios : le facturé s'il existe, sinon le calculé.
- **Agios par marché et fusions (GBAN-94, décision HMAYDA du 03/12/2026)** : la règle reste **un frais par type d'agios**, quel que soit le nombre d'agios de marché du type (préfinancement, droits constatés) ou de fusions pour le trimestre. Trois agios de droits constatés AWB au T4 2026, un par marché, donnent un seul frais « Droits constatés ». Les débits observés chez AWB (4 × 110 DH par trimestre, quel que soit le nombre de types) ont été examinés : la règle par type est maintenue.
- **Libellé** : porte la banque, le type et la période, par exemple « Frais arrêté de compte AWB – Facilité de caisse – T4 2026 » ; l'observation reprend le même texte. La date d'émission est le dernier jour du trimestre ; le frais est créé **À payer (PREVU)** et suit ensuite le cycle de vie d'un frais bancaire.
- **Anti-doublon** : un frais déjà présent pour la même banque, le même libellé et le même trimestre n'est jamais recréé. Cela vaut aussi quand deux générations se lancent en même temps (génération automatique et rattrapage manuel, par exemple) : elles s'exécutent l'une après l'autre, la seconde constate les frais déjà créés par la première.
- **Rattrapage manuel** : si la génération automatique n'a pas pu s'exécuter (application arrêtée le jour de la fin de trimestre), un administrateur peut relancer un trimestre **terminé** depuis Administration → Frais d'arrêté de compte (bouton « Générer les frais du trimestre »). Les règles sont identiques et l'opération est répétable sans risque de doublon. Un trimestre non terminé est refusé. Si des frais d'arrêté de compte ont déjà été saisis à la main pour la banque et le trimestre sous un libellé unique sans type d'agios (cas des trimestres T4 2025 à T3 2026), rien n'est généré pour cette banque.
- **Première génération automatique** : le 31/12/2026 (T4 2026). Les frais des trimestres T4 2025 à T3 2026 ont été repris à la main et ne sont pas régénérés.

Les définitions de ces charges (banque, libellé, montant, jour d'émission, etc.) sont
administrables via l'écran Administration → Charges fixes bancaires (voir
`docs/modules/frais-bancaires.md`, section 5, et `docs/rbac/frais-bancaires.md`).

---

### 11. Règles métier

#### Création d'un agios

0. **Accès (GBAN-25).** Les boutons **Ajouter** (liste des agios et Récapitulatif) ne créent que des compléments, sur un agios principal payé choisi dans l'écran. La création manuelle d'un agios principal n'existe plus : les agios sont calculés automatiquement et leur facturé se précise au rapprochement. Le Récapitulatif conserve son action « Éditer ».
1. La banque doit exister dans le système.
2. Le montant doit être strictement positif.
3. Le libellé est obligatoire.
4. À la création, le statut est toujours **À payer**.
5. Les dates de valeur et d'opération sont vides à la création — elles sont renseignées uniquement lors de la validation.
6. Un agios ponctuel ne peut être supprimé que s'il est encore au statut **À payer**. Toute tentative de suppression d'un agios déjà Payé est rejetée.
- **Création manuelle limitée aux compléments.** Seul un complément se saisit à la main (équipe Finance ou administrateur) : voir « Compléments d'agios ». Les agios manuels déjà enregistrés restent tels quels, sans modification.

#### Validation

6. Un agios déjà **Payé** ne peut pas être re-validé.
7. La validation ne peut pas être effectuée sur un rapprochement finalisé ou fermé.
8. Si le rapprochement cible est en clôture provisoire, le recalcul de solde en cascade est déclenché automatiquement après la validation.

#### Calcul automatique

9. Un agios payé n'est jamais recalculé.
10. Le calcul ne peut pas dépasser la veille de la date courante.
11. Un marché sans ligne préfinancement active est ignoré — aucune erreur n'est générée.
12. Seules les opérations de préfinancement au statut **Payé** contribuent à l'encours PREFI. Les opérations prévues n'ont aucun effet.
13. Un marché sans ligne droits constatés active est ignoré — aucune erreur n'est générée.
14. Seules les opérations de droits constatés au statut **Payé** contribuent à l'encours DC. Les opérations prévues n'ont aucun effet.
15. Un marché sans ligne factoring active est ignoré — aucune erreur n'est générée.
16. Seules les opérations de factoring au statut **Payé** contribuent à l'encours Factoring. Les opérations prévues n'ont aucun effet.
17. Si l'encours d'un marché (PREFI, DC ou Factoring) est nul ou négatif un jour donné, ce jour n'est pas compté dans les jours avec encours et ne contribue pas aux totaux.
18. Une période sans aucun jour d'encours (total TTC nul) ne crée pas d'agios ; pour le préfinancement, les droits constatés et le factoring, la règle s'applique marché par marché.
18 bis. Un seul agios par banque, type, période et marché (GBAN-92). La banque, le type, la période et le calculé d'un agios de marché ne se modifient pas ; un complément ajouté à un agios de marché reprend son marché.
19. Le Factoring est le seul type dont la période est mensuelle (1–12) plutôt que trimestrielle (1–4) — le numéro de période de l'agios est alors le numéro de mois.

#### Encours à payer

20. Seuls les agios au statut **À payer** dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont proposés à la validation dans le Récapitulatif des États des encours.

---

### 12. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter les agios | Équipe Finance (membres et directeur), Administrateur système |
| Créer / modifier un agios | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un agios | Administrateur système uniquement |
| Valider un agios (rapprochement) | Équipe Finance (membres et directeur), Administrateur système |
| Déclencher un recalcul (bouton « Recalculer » de la liste des agios) | Équipe Finance (membres et directeur), Administrateur système |
| Fusionner des agios de marché, défaire une fusion à payer (GBAN-93) | Équipe Finance (membres et directeur), Administrateur système |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 13. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Rapprochement** | La validation d'un agios crée une transaction dans le rapprochement mensuel. L'annulation d'une transaction retire l'agios de son état payé. |
| **Lignes fonctionnelles** | Le calcul FC, PREFI et DC dépend des lignes fonctionnelles actives de la banque pour obtenir le taux applicable. |
| **Marchés** | Le calcul PREFI et DC parcourt les marchés de la banque. Un marché sans ligne active pour le type concerné est ignoré. |
| **Préfinancement** | L'encours PREFI est reconstitué depuis les opérations de déblocage et remboursement du module Préfinancement. |
| **Droits Constatés** | L'encours DC est reconstitué depuis les opérations de déblocage et remboursement du module Droits Constatés. |
| **Factoring** | L'encours Factoring est reconstitué depuis les opérations de déblocage et remboursement du module Factoring. |
| **Crédit spot** | Chaque remboursement payé d'un crédit spot crée et tient à jour son agios « Crédit spot », au taux du crédit, d'après les déblocages et remboursements payés (chapitre 13 bis). |
| **Charges fixes** | Les charges fixes ne génèrent plus d'agios : les agios récurrents sont calculés chaque nuit (voir « Création automatique de l'agios prévu »). |

---

<a id="chap24"></a>

## Chapitre 24 — Module Impôts et Taxes


> Source de vérité métier pour le module Impôts et Taxes.

---

### 1. Périmètre du module

Ce module gère les impôts et taxes de Staport auprès de ses banques : TVA, IR, IS, retenue à la
source, pénalités de retard, et autres prélèvements fiscaux ou parafiscaux (DGI, ADII, taxe
professionnelle, taxe communale). Un impôt/taxe peut être saisi manuellement par l'équipe Finance,
ou généré automatiquement selon les cas décrits en section 4.

---

### 2. Définitions métier

**Impôt/Taxe** : opération associée à une banque, un libellé, une observation, un montant, un motif
et une date d'émission.

**Motif** : nature de l'impôt/taxe, l'un des suivants :
- TVA
- IR
- Retenue à la source
- Pénalité de retard
- Direction Générale des Impôts (DGI)
- Administration des Douanes et Impôts Indirects (ADII)
- Impôts sur les sociétés (IS)
- Communal
- TVA sur commission sur caution
- Taxe Professionnelle
- Vignette
- Autre Assurance
- Distribution dividendes

**Statut** : état de l'impôt/taxe, l'un des deux suivants :
- **PREVU** : impôt/taxe enregistré, pas encore réglé.
- **PAYE** : impôt/taxe validé/réglé côté G-Banque.

**Encours** : ensemble des impôts/taxes PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'un impôt/taxe

```
Création (manuelle ou automatique — voir section 4)
  ↓
PREVU
  │
  ├──→ Validation (rapprochement) ──→ PAYE
  │
  └──→ Fusion avec d'autres impôts/taxes PREVU (TVA) ──→ nouvel impôt/taxe PREVU
```

---

### 4. Règles métier

#### Création manuelle

1. La banque associée, le motif, le libellé, l'observation, le montant et la date d'émission sont
   obligatoires.
2. Le statut initial d'un impôt/taxe créé est toujours PREVU.

#### Génération automatique récurrente (charges fixes)

3. Certains impôts/taxes récurrents sont générés automatiquement, le **dernier jour de chaque mois à
   07h00**, pour certaines banques (ex. TVA mensuelle sur relevé bancaire, IS trimestriel). Cette
   génération est idempotente : un même impôt/taxe (même banque, même libellé, même fenêtre de
   période — mois ou trimestre selon le cas) n'est jamais généré deux fois dans la même période.
4. Le mécanisme de génération automatique est commun aux modules Impôts et Taxes, Frais bancaires,
   Agios et Prélèvements — chacun avec ses propres charges configurées par banque.
5. Depuis le 16/07/2026, ces charges (banque, libellé, montant, jour d'émission, etc.) ne sont plus
   codées en dur : elles sont administrables via l'écran Administration → Charges fixes bancaires
   (voir `docs/modules/frais-bancaires.md`, section 5, et `docs/rbac/frais-bancaires.md`).

#### Commission automatique (règle SAHAM BANK)

6. Tout impôt/taxe émis par la banque **SAHAM BANK**, quel que soit son motif, génère automatiquement
   une commission fixe de 5,50 MAD à sa création. Cette commission n'est générée qu'à la création —
   elle n'est pas resynchronisée si l'impôt/taxe est modifié ou supprimé ultérieurement.

#### TVA générée depuis une Caution

6. Lorsqu'une commission est générée automatiquement sur une caution (module Cautions), une TVA
   correspondante (motif "TVA sur commission sur caution") est créée automatiquement dans ce module,
   rattachée à la fois à la commission source et à la caution d'origine.
7. Si la commission source est supprimée, la TVA liée est supprimée automatiquement. Si le montant de
   la commission source est modifié, le montant de la TVA liée est mis à jour automatiquement.

#### Fusion de TVA

8. Plusieurs impôts/taxes de motif TVA peuvent être fusionnés en un seul, sous réserve que :
   - au moins 2 TVA soient sélectionnées ;
   - toutes soient au statut PREVU ;
   - toutes appartiennent à la même banque ;
   - toutes aient la même date d'émission ;
   - toutes aient le même motif.
9. La fusion supprime les TVA sources et crée une nouvelle TVA au statut PREVU, dont le montant est
   la somme des montants sources et dont le libellé est fourni par l'utilisateur. La TVA fusionnée
   n'est plus rattachée à aucune commission source.

#### Modification et suppression

10. Un impôt/taxe déjà **PAYE** ne peut plus être ni modifié ni supprimé — harmonisé le 14/07/2026
    avec le comportement des autres moyens de paiement (Prélèvement, etc.). Toute tentative de
    modification ou de suppression sur un impôt/taxe PAYE est rejetée.

#### Statut piloté par la transaction

11. Le statut d'un impôt/taxe ne se change jamais à la main : il passe de PREVU à PAYE uniquement par la validation (rapprochement), et revient à PREVU uniquement par l'annulation de sa transaction (chapitre 31).

#### Validation (rapprochement)

12. Valider un impôt/taxe crée une transaction bancaire rattachée à un rapprochement, calcule la TVA
    déductible/collectée associée, puis marque l'impôt/taxe PAYE.

---

### 5. Encours

Les impôts et taxes au statut PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultés, filtrés, exportés en PDF et validés (un par un ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Impôt / Taxe », avec un filtre « Motif Impôt/Taxe ». Il n'existe plus d'écran d'encours propre au module.

---

### 5 bis. Export PDF

L'écran **Impôts et Taxes**, ainsi que l'écran **TVA sur cautions** du module Cautions (qui affiche les impôts/taxes de motif "TVA sur commission sur caution"), disposent chacun d'un bouton **Exporter PDF**. Le document généré reprend l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran (banque, libellé, motif, montant, statut), pas seulement la page affichée, ainsi que le montant total cumulé.

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier / fusionner un impôt/taxe | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF (liste ou encours) | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer un impôt/taxe | Administrateur système uniquement |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 7. Audit

Toute création, modification ou suppression d'un impôt/taxe est historisée : auteur, date et valeurs
avant/après restent consultables ultérieurement. La fusion de TVA est également historisée comme une
création (l'impôt/taxe fusionné constitue une nouvelle entité).

---

### 8. Logs

La création, la modification, la suppression, la fusion et la génération
automatique (charges fixes, commission SAHAM BANK, TVA sur caution) d'un impôt/taxe génèrent chacun
un événement journalisé, utile au diagnostic.

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque impôt/taxe est rattaché à un compte bancaire. |
| **Rapprochement** | La validation d'un impôt/taxe crée une transaction rattachée à un rapprochement. |
| **Commissions** | Un impôt/taxe SAHAM BANK génère automatiquement une commission. Inversement, une TVA peut être générée depuis une commission (voir Cautions). |
| **Cautions** | La clôture d'une caution génère une commission qui génère elle-même une TVA dans ce module ; la suppression ou la modification de la commission source répercute automatiquement la TVA liée. |
| **Frais bancaires, Impôts et Taxes, Prélèvements** | Partagent le même mécanisme de génération automatique récurrente (charges fixes). |

---

<a id="chap25"></a>

## Chapitre 25 — Module Commission


> Source de vérité métier pour le module Commission.

---

### 1. Périmètre du module

Le module Commission gère trois responsabilités distinctes :

**Génération configurable des commissions** : les autres modules (leasing, virements, LCN de décaissement, mises à disposition de décaissement, cautions, etc.) génèrent automatiquement des commissions lors de certaines opérations, selon des règles paramétrables par l'administrateur (banque, type d'opération, organisme).

**Génération automatique fixe** : certaines commissions sont générées par une règle métier fixe, indépendante des règles configurables — c'est le cas de la commission sur impôt et taxe SAHAM BANK (voir section 7).

**Suivi et règlement** : ce module enregistre toutes les commissions, quelle que soit leur origine, et en assure le suivi jusqu'au paiement.

---

### 2. Définitions métier

**Commission** : charge facturée à l'entreprise par une banque à l'occasion d'une opération financière (paiement d'un loyer leasing, émission d'un virement, etc.). Elle est générée automatiquement par le module source au moment de l'opération.

**Règle de commission** : paramétrage qui définit le montant de commission applicable pour une combinaison (banque, type d'opération, condition). Ces règles sont gérées depuis l'interface d'administration.

**Organisme** : partenaire externe impliqué dans l'opération (ex. : BMCI Leasing, CIH Leasing). Certaines règles de commission dépendent de l'organisme concerné.

**Type d'opération** : nature de l'opération qui génère la commission (leasing, virement, LCN de décaissement, mise à disposition de décaissement, caution, crédit moyen terme, etc.).

**Condition** : critère qui détermine quelle règle appliquer lorsque plusieurs règles coexistent pour la même banque et le même type d'opération :

| Condition | Signification |
|-----------|---------------|
| Par défaut (DEFAULT) | Règle générale — s'applique si aucune autre condition ne correspond |
| Si correspondance (SI_MATCH) | S'applique si l'organisme de l'opération correspond exactement à celui de la règle |
| Si non-correspondance (SI_NON_MATCH) | S'applique si une règle SI_MATCH existe pour la banque mais qu'aucune ne correspond à l'organisme de l'opération |

---

### 3. Règles de résolution du montant de commission

Lorsqu'une opération génère une commission, le système cherche le montant applicable selon cet ordre de priorité :

```
1. Existe-t-il une règle SI_MATCH pour cette banque + type d'opération + organisme ?
   → OUI : appliquer ce montant

2. Existe-t-il au moins une règle SI_MATCH pour cette banque + type d'opération (quel que soit l'organisme),
   mais aucune ne correspond à l'organisme de l'opération ?
   → OUI : chercher une règle SI_NON_MATCH et appliquer ce montant

3. Aucune règle SI_MATCH n'existe pour cette banque + type d'opération ?
   → Chercher une règle DEFAULT et appliquer ce montant

4. Aucune règle trouvée ?
   → Aucune commission générée (aucune erreur)
```

La recherche est insensible à la casse sur le nom de la banque et de l'organisme.

---

### 4. Cycle de vie d'une commission

```
Opération déclenchante (ex. : loyer leasing validé)
        │
        ↓
Résolution du montant selon les règles configurées
        │
        ├── Aucune règle → aucune commission créée
        │
        └── Règle trouvée → Commission créée (statut : À PAYER)
                │
                ↓ (validation lors du rapprochement bancaire)
        Statut : PAYÉ
```

Les commissions suivent le même circuit de validation que les autres charges : elles apparaissent dans les encours jusqu'à leur règlement lors du rapprochement mensuel.

Une commission ne peut être supprimée que si elle est encore au statut **À PAYER**. Toute tentative
de suppression d'une commission déjà PAYÉE est rejetée.

---

### 5. Configuration des règles

Les règles de commission sont entièrement gérées depuis l'interface d'administration, sans modification du code. Chaque règle définit :

- La **banque** concernée
- Le **type d'opération** (leasing, virement, LCN de décaissement, mise à disposition de décaissement, caution, importation, etc.)
- La **condition** (DEFAULT, SI_MATCH, SI_NON_MATCH)
- L'**organisme** (obligatoire pour SI_MATCH, vide pour DEFAULT et SI_NON_MATCH)
- Le **montant** en MAD

La suppression d'une règle est immédiate et sans impact sur les commissions déjà générées.

La création ou la modification d'une règle n'a, elle non plus, aucun effet sur les commissions leasing des échéances déjà générées : elle ne s'applique qu'aux contrats saisis ensuite. Pour l'étendre aux échéances prévues existantes, l'administrateur déclenche l'action **« Appliquer aux échéances leasing existantes »** (voir le chapitre Leasing, règle 30) ; elle ne crée jamais de doublon et ne touche pas aux échéances payées.

---

### 6. Valeurs configurées

Règles actuellement en base (`commission_config`), confirmées par requête le 14/07/2026 —
modifiables à tout moment depuis l'administration :

| Banque | Organisme | Type | Condition | Montant (MAD) |
|--------|-----------|------|-----------|---------------|
| CIH | — | Leasing | Par défaut | 11,00 |
| SAHAM BANK | — | Leasing | Par défaut | 11,00 |
| BMCI | BMCI LEASING | Leasing | Si correspondance | 16,50 |
| BMCI | — | Leasing | Si non-correspondance | 55,00 |
| BMCI | BMCI | Virement | Si correspondance | 27,50 |
| BMCI | — | Virement | Si non-correspondance | 33,00 |
| CDM | — | Virement | Par défaut | 22,00 |
| BP | — | LCN de décaissement | Par défaut | 11,00 |
| BMCI | — | Mise à disposition | Par défaut | 33,00 |

---

### 7. Commission automatique sur impôt et taxe (SAHAM BANK)

**Règle métier :** tout impôt et taxe créé pour la banque **SAHAM BANK**, quel que soit son motif (TVA, IR, IS, Communal, Pénalité de retard, DGI, ADII, Taxe professionnelle, Vignette, Retenue à la source, TVA sur commission caution, etc.), génère automatiquement une commission.

Caractéristiques de la commission générée :

| Champ | Valeur |
|-------|--------|
| Montant | Fixe : 5,50 DH |
| Banque | Identique à celle de l'impôt/taxe (SAHAM BANK) |
| Date d'émission | Identique à la date d'émission de l'impôt/taxe |
| Libellé | « Commission sur impôt et taxe — {motif de l'impôt/taxe} » |
| Observation | Identique au libellé |
| Statut initial | À payer |

**Déclenchement :** uniquement à la création de l'impôt/taxe. Une modification ou une suppression ultérieure de l'impôt/taxe n'a aucun effet automatique sur la commission déjà générée — celle-ci doit être traitée manuellement si nécessaire.

**Portée :** cette règle est indépendante du mécanisme de règles configurables décrit aux sections 3 à 6 — elle ne passe pas par la résolution banque/organisme/condition et ne peut pas être désactivée depuis l'administration. Elle ne s'applique qu'à la banque SAHAM BANK.

---

### 8. Règles métier

1. Une règle SI_MATCH doit toujours préciser un organisme — une règle SI_MATCH sans organisme est invalide.
2. Une règle DEFAULT ou SI_NON_MATCH ne doit pas avoir d'organisme.
3. Il peut exister plusieurs règles SI_MATCH pour la même banque, mais chacune pour un organisme distinct.
4. Il ne doit exister qu'une seule règle DEFAULT et qu'une seule règle SI_NON_MATCH par combinaison (banque + type d'opération).
5. Si aucune règle n'est configurée pour une banque + type d'opération, aucune commission n'est générée — ce n'est pas une erreur.
6. La suppression d'une règle n'affecte pas les commissions déjà créées.
7. Tout impôt/taxe créé pour SAHAM BANK génère systématiquement une commission de 5,50 DH (voir section 7) — cette règle fixe s'ajoute aux règles configurables et ne les remplace pas.
8. **Virements internes (bénéficiaire STAPORT)** : un virement dont le bénéficiaire est STAPORT (mouvement entre banques Staport) ne génère normalement aucune commission, ni côté encaissement ni côté décaissement. Exception confirmée : côté décaissement uniquement, lorsque la banque émettrice est **BMCI**, une commission est générée normalement (résolue via les règles configurées, aucun montant codé en dur) — le côté encaissement de ce même virement interne reste exclu pour éviter une double facturation.
9. **Fusion interdite pour BMCI** : la fusion de commissions sur cautions (section 9) n'est pas autorisée lorsque la banque concernée est BMCI, car sa TVA est gérée séparément — fusionner briserait la cohérence comptable.
10. Les commissions sur LCN et mises à disposition ne sont générées que pour les opérations de **décaissement** — les opérations d'encaissement (créées manuellement) ne déclenchent jamais de commission via ce mécanisme.

---

### 9. Fusion de commissions sur cautions

La fusion regroupe plusieurs commissions sur cautions distinctes (statut PREVU) en une seule commission, avec recalcul de la TVA associée.

Conditions requises pour fusionner un ensemble de commissions :

- toutes de type **CAUTION** ;
- toutes au statut **PREVU** (une commission déjà PAYÉE ne peut pas être fusionnée) ;
- toutes rattachées à la **même banque** et à la **même date d'émission** ;
- banque différente de **BMCI** (voir règle métier 9, section 8).

Effet de la fusion (opération atomique) :

1. Suppression de la TVA liée à chaque commission source (si une TVA avait été générée).
2. Suppression des commissions sources.
3. Création d'une commission fusionnée : montant TTC = somme des montants HT des commissions sources × 1,10 (TVA 10 % incluse dans le nouveau montant).
4. Aucune nouvelle TVA n'est créée après une fusion — le montant fusionné intègre déjà la TVA.

La fusion conserve également les références aux cautions sources afin que le rattrapage automatique
ne recrée pas leurs commissions. Pour les anciennes commissions fusionnées dont les cautions sources
ne peuvent pas être reconstituées avec certitude, le système bloque les lignes correspondantes et
demande une vérification manuelle.

---

### 9 bis. Export PDF

L'écran **Commissions** dispose d'un bouton **Exporter PDF**. Le document généré reprend l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran (banque, libellé, type d'opération, montant, statut, nature), pas seulement la page affichée, ainsi que le montant total cumulé.

---

### 10. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier une commission | Équipe Finance (membres et directeur), Administrateur système |
| Fusionner des commissions sur cautions | Équipe Finance (membres et directeur), Administrateur système |
| Exporter les commissions en PDF | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer une commission | Administrateur système uniquement |
| Consulter les règles de commission | Administrateur système uniquement |
| Créer / modifier / supprimer une règle | Administrateur système uniquement |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

Détail technique des accès (endpoints, guards, sidebar) : `docs/rbac/commission.md`.

---

### 11. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|--------|------------------------|
| **Leasing** | Génère automatiquement une commission par échéance leasing, selon les règles configurées. Lors d'une modification de contrat, les anciennes commissions sont supprimées et recréées. |
| **Virements** | Peut générer une commission lors de l'émission d'un virement selon les règles banque/type (voir règle métier 8, section 8, pour l'exception des virements internes). |
| **LCN** | Peut générer une commission lors de l'émission d'un LCN de décaissement selon les règles banque/type. |
| **Mise à disposition** | Peut générer une commission lors de l'émission d'une mise à disposition de décaissement selon les règles banque/type. |
| **Cautions** | Peut générer des commissions sur les cautions émises (prorata d'entrée, mensuelle, clôture) ; ces commissions peuvent ensuite être fusionnées (section 9). |
| **Impôts et taxes** | Tout impôt/taxe créé pour SAHAM BANK génère automatiquement une commission fixe de 5,50 DH (voir section 7). |
| **Rapprochement** | Les commissions générées entrent dans le circuit de validation et de rapprochement bancaire mensuel. |

---

À côté des charges normalement facturées, certains mouvements bancaires correspondent à des anomalies — rejets, erreurs de saisie, sommes à restituer — qui nécessitent un suivi et une régularisation dédiés.

# Anomalies

---

<a id="chap26"></a>

## Chapitre 26 — Module Impayées


> Source de vérité métier pour le module Impayées.

---

### 1. Périmètre du module

Ce module gère les impayées de Staport : chèques, effets ou autres moyens de paiement présentés à
l'encaissement ou à l'encaissement/décaissement et rejetés par la banque. Une impayée est toujours
saisie manuellement par l'équipe Finance, en rattachement à la banque concernée et au moyen de
paiement d'origine (motif).

---

### 2. Définitions métier

**Impayée** : opération associée à une banque, un type (encaissement ou décaissement), un motif, un
libellé, une observation, un montant et une date d'émission.

**Type** : sens de l'impayée, l'un des deux suivants :
- **ENCAISSEMENT** : le moyen de paiement rejeté était destiné à un encaissement pour Staport.
- **DECAISSEMENT** : le moyen de paiement rejeté était destiné à un décaissement de Staport.

**Motif** : moyen de paiement d'origine à l'origine de l'impayée (Chèque, LCN, Virement, Mise à
Disposition, Prélèvement, etc. — même liste que les sources de transaction utilisées ailleurs dans
G-Banque).

**Numéro** (ajouté le 03/08/2026) : numéro du chèque ou de la LCN d'origine. Obligatoire lorsque le
motif vaut Chèque, LCN Encaissement, LCN Décaissement ou LCN Escompte ; facultatif pour tous les
autres motifs.

**Statut** : état de l'impayée, l'un des deux suivants :
- **PREVU** : impayée enregistrée, pas encore régularisée.
- **PAYE** : impayée régularisée (validée) côté G-Banque.

**Encours** : ensemble des impayées PREVU, d'un type donné, dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'une impayée

```
Création manuelle
  ↓
PREVU
  │
  └──→ Validation (rapprochement) ──→ PAYE
```

---

### 4. Règles métier

#### Création

1. La banque associée, le type (encaissement/décaissement), le motif, le montant (strictement
   positif), la date d'émission, le libellé et l'observation sont saisis à la création. Le numéro
   est également saisi à la création — obligatoire si le motif est Chèque, LCN Encaissement, LCN
   Décaissement ou LCN Escompte, facultatif sinon.
2. Le statut initial d'une impayée créée est toujours PREVU.

#### Modification

3. Une impayée peut être modifiée tant qu'elle n'a pas été supprimée. Le type d'origine n'est pas
   modifiable après création (seuls banque, montant, motif, numéro, date d'émission, libellé et
   observation le sont via l'écran de modification). La même règle d'obligation du numéro selon le
   motif s'applique à la modification : si le motif est changé vers Chèque ou une variante LCN, le
   numéro devient obligatoire.

#### Statut piloté par la transaction

4. Le statut d'une impayée ne se change jamais à la main : il passe de PREVU à PAYE uniquement par la validation (rapprochement), et revient à PREVU uniquement par l'annulation de sa transaction (chapitre 31).

#### Suppression

5. Une impayée ne peut être supprimée que si elle est encore au statut **PREVU**. Toute tentative de
   suppression d'une impayée déjà PAYE est rejetée.

#### Validation (rapprochement)

6. Valider une impayée crée une transaction bancaire rattachée à un rapprochement, calcule la TVA
   déductible ou collectée associée selon le type (DECAISSEMENT → TVA déductible, ENCAISSEMENT → TVA
   collectée), puis marque l'impayée PAYE.

---

### 5. Encours

Les impayées au statut PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultées, filtrées, exportées en PDF et validées (une par une ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Impayé », dans les deux sens. Il n'existe plus d'écran d'encours propre au module.

---

### 5 bis. Export PDF

L'écran **Impayées** dispose d'un bouton **Exporter PDF** (nouveau, 23/07/2026) — aucun export n'existait sur ce module avant cette date. Le document généré reprend l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran (banque, libellé, motif, type, montant, statut), pas seulement la page affichée, ainsi que le montant total cumulé. Chaque ligne du document inclut désormais la colonne numéro (03/08/2026).

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier une impayée | Équipe Finance (membres et directeur), Administrateur système |
| Exporter en PDF (liste ou encours) | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer une impayée | Administrateur système uniquement |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 7. Audit

Toute création, modification ou suppression d'une impayée est historisée : auteur, date et valeurs
avant/après restent consultables ultérieurement.

---

### 8. Logs

La création, la modification, la suppression et la validation
(rapprochement) d'une impayée génèrent chacun un événement journalisé, utile au diagnostic.

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque impayée est rattachée à un compte bancaire. |
| **Rapprochement** | La validation d'une impayée crée une transaction rattachée à un rapprochement. |
| **Moyens de paiement (Chèque, LCN, Virement, Mise à Disposition, Prélèvement)** | Le champ motif référence le moyen de paiement d'origine ayant généré l'impayée, sans lien technique direct (simple valeur d'énumération). |

---

<a id="chap27"></a>

## Chapitre 27 — Module Opérations Erronées


> Source de vérité métier pour le module Opérations Erronées.

---

### 1. Périmètre du module

Ce module gère les opérations erronées de Staport : des mouvements bancaires enregistrés par erreur
(saisie incorrecte, doublon, opération à tort) et devant être régularisés. Une opération erronée est
toujours saisie manuellement par l'équipe Finance, en rattachement à la banque concernée et au moyen
de paiement d'origine (motif).

---

### 2. Définitions métier

**Opération erronée** : opération associée à une banque, un motif, un libellé, une observation, un
montant et une date d'émission.

**Motif** : moyen de paiement ou origine de l'opération erronée (Chèque, LCN, Virement, Mise à
Disposition, Prélèvement, etc. — même liste que les sources de transaction utilisées ailleurs dans
G-Banque).

**Statut** : état de l'opération erronée, l'un des deux suivants :
- **PREVU** : opération erronée enregistrée, pas encore régularisée.
- **PAYE** : opération erronée régularisée (validée) côté G-Banque.

**Encours** : ensemble des opérations erronées PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'une opération erronée

```
Création manuelle
  ↓
PREVU
  │
  └──→ Validation (rapprochement) ──→ PAYE
```

---

### 4. Règles métier

#### Création

1. La banque associée, le motif, le montant, la date d'émission, le libellé et l'observation sont
   saisis à la création.
2. Le statut initial d'une opération erronée créée est toujours PREVU.

#### Modification

3. Une opération erronée peut être modifiée tant qu'elle n'a pas été supprimée.

#### Statut piloté par la transaction

4. Le statut d'une opération erronée ne se change jamais à la main : il passe de PREVU à PAYE uniquement par la validation (rapprochement), et revient à PREVU uniquement par l'annulation de sa transaction (chapitre 31).

#### Suppression

5. Une opération erronée ne peut être supprimée que si elle est encore au statut **PREVU**. Toute
   tentative de suppression d'une opération erronée déjà PAYE est rejetée.

#### Validation (rapprochement)

6. Valider une opération erronée crée une transaction bancaire rattachée à un rapprochement, calcule
   la TVA déductible ou collectée associée, puis marque l'opération erronée PAYE.

---

### 5. Encours

Les opérations erronées au statut PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultées, filtrées, exportées en PDF et validées (une par une ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Opération erronée ». Il n'existe plus d'écran d'encours propre au module.

---

### 5 bis. Export PDF

L'écran **Opérations Erronées** dispose d'un bouton **Exporter PDF** (nouveau, 23/07/2026) — aucun export n'existait sur ce module avant cette date. Le document généré reprend l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran (banque, libellé, motif, statut), pas seulement la page affichée, ainsi que le montant total cumulé.

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier une opération erronée | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer une opération erronée | Administrateur système uniquement |
| Exporter la liste ou l'encours en PDF | Équipe Finance (membres et directeur), Administrateur système |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 7. Audit

Toute création, modification ou suppression d'une opération erronée est historisée : auteur, date et
valeurs avant/après restent consultables ultérieurement.

---

### 8. Logs

La création, la modification, la suppression et la validation
(rapprochement) d'une opération erronée génèrent chacun un événement journalisé, utile au
diagnostic.

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque opération erronée est rattachée à un compte bancaire. |
| **Rapprochement** | La validation d'une opération erronée crée une transaction rattachée à un rapprochement. |
| **Moyens de paiement (Chèque, LCN, Virement, Mise à Disposition, Prélèvement)** | Le champ motif référence le moyen de paiement d'origine ayant généré l'opération erronée, sans lien technique direct (simple valeur d'énumération). |

---

<a id="chap28"></a>

## Chapitre 28 — Module Provision


> Source de vérité métier pour le module Provision.

---

### 1. Périmètre du module

Ce module gère les provisions de trésorerie de Staport : des écritures manuelles ponctuelles,
rattachées à une banque, permettant d'anticiper un encaissement ou un décaissement futur avant que
l'opération réelle ne soit constatée sur le relevé bancaire. Contrairement aux autres modules
d'anomalies (Opérations erronées, Impayées, Restitution) qui ne génèrent qu'un seul sens de
mouvement, une provision peut représenter indifféremment un encaissement ou un décaissement, selon
son sens.

---

### 2. Définitions métier

**Provision** : opération financière manuelle associée à une banque, un motif, un libellé, une
observation, un montant, une date d'émission et un sens.

**Motif** : origine ou nature de la provision (même liste que les sources de transaction utilisées
ailleurs dans G-Banque — Chèque, LCN, Virement, Frais bancaires, etc.), à titre de catégorisation
uniquement. Tous les motifs de cette liste sont disponibles, y compris Importation.

**Sens de l'opération** : ENCAISSEMENT ou DECAISSEMENT — détermine l'impact de la provision sur le
solde de la banque une fois validée. Le montant d'une provision est toujours saisi positif ; c'est
le sens, et lui seul, qui porte la direction du mouvement.

**Statut** : état de la provision, l'un des deux suivants :
- **PREVU** : provision enregistrée, pas encore validée.
- **PAYE** : provision validée (rapprochée) côté G-Banque.

**Encours** : ensemble des provisions PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre). Parce qu'une provision peut être un encaissement ou un décaissement, l'encours est présenté
sur deux écrans distincts (décaissements et encaissements), chacun filtré sur le sens correspondant.

---

### 3. Cycle de vie d'une provision

```
Création manuelle (sens choisi à la création)
  ↓
PREVU
  │
  └──→ Validation (rapprochement) ──→ PAYE
```

---

### 4. Règles métier

#### Création

1. La banque associée, le motif, le montant (toujours positif), le sens (ENCAISSEMENT ou
   DECAISSEMENT), la date d'émission, le libellé et l'observation sont saisis à la création.
2. Le statut initial d'une provision créée est toujours PREVU.

#### Modification

3. Une provision peut être modifiée tant qu'elle n'a pas été supprimée.

#### Statut piloté par la transaction

4. Le statut d'une provision ne se change jamais à la main : il passe de PREVU à PAYE uniquement par la validation (rapprochement), et revient à PREVU uniquement par l'annulation de sa transaction (chapitre 31).

#### Suppression

5. Une provision ne peut être supprimée que si elle est encore au statut **PREVU**. Toute tentative
   de suppression d'une provision déjà PAYE est rejetée.

#### Validation (rapprochement)

6. Valider une provision crée une transaction bancaire rattachée à un rapprochement. Le sens de la
   provision détermine l'écriture générée :
   - **DECAISSEMENT** : la transaction porte le montant au débit, et la TVA calculée est déductible.
   - **ENCAISSEMENT** : la transaction porte le montant au crédit, et la TVA calculée est collectée.
7. Une fois la transaction créée, la provision passe au statut PAYE. Comme pour les autres modules
   à validation (Frais bancaires, Opérations erronées), le taux de TVA est saisi au moment de la
   validation — il n'est pas un champ de l'entité Provision elle-même.

---

### 5. Encours

Les provisions au statut PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultées, filtrées, exportées en PDF et validées (une par une ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Provision », dans les deux sens (décaissement et encaissement). Il n'existe plus d'écran d'encours propre au module.

---

### 6. Export PDF

L'écran **Provisions** dispose d'un bouton **Exporter PDF**. Le document généré reprend
l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran, pas
seulement la page affichée, ainsi que le montant total cumulé.

---

### 7. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier une provision | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer une provision | Administrateur système uniquement |
| Exporter la liste ou l'encours en PDF | Équipe Finance (membres et directeur), Administrateur système |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 8. Audit

Toute création, modification ou suppression d'une provision est historisée : auteur, date et valeurs
avant/après restent consultables ultérieurement.

---

### 9. Logs

La création, la modification, la suppression et la validation
(rapprochement) d'une provision génèrent chacun un événement journalisé, utile au diagnostic.

---

### 10. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque provision est rattachée à un compte bancaire. |
| **Rapprochement** | La validation d'une provision crée une transaction rattachée à un rapprochement, et peut déclencher un recalcul du solde de la banque. |

---

<a id="chap29"></a>

## Chapitre 29 — Module Restitution


> Source de vérité métier pour le module Restitution.

---

### 1. Périmètre du module

Ce module gère les restitutions de Staport auprès de ses banques — des sommes qu'une banque doit
reverser à Staport. Une restitution est toujours saisie manuellement par l'équipe Finance, en
rattachement à la banque concernée.

---

### 2. Définitions métier

**Restitution** : opération associée à une banque, un libellé, une observation, un montant et une
date d'émission.

**Statut** : état de la restitution, l'un des deux suivants :
- **PREVU** : restitution enregistrée, pas encore encaissée.
- **PAYE** : restitution régularisée (validée) côté G-Banque.

**Encours** : ensemble des restitutions PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre).

---

### 3. Cycle de vie d'une restitution

```
Création manuelle
  ↓
PREVU
  │
  └──→ Validation (rapprochement) ──→ PAYE
```

---

### 4. Règles métier

#### Création

1. La banque associée, le montant, la date d'émission, le libellé et l'observation sont saisis à la
   création.
2. Le statut initial d'une restitution créée est toujours PREVU.

#### Modification

3. Une restitution peut être modifiée quel que soit son statut.

#### Statut piloté par la transaction

4. Le statut d'une restitution ne se change jamais à la main : il passe de PREVU à PAYE uniquement par la validation (rapprochement), et revient à PREVU uniquement par l'annulation de sa transaction (chapitre 31).

#### Suppression

5. Une restitution ne peut être supprimée que si elle est encore au statut **PREVU**. Toute
   tentative de suppression d'une restitution déjà PAYE est rejetée.

#### Validation (rapprochement)

6. Valider une restitution crée une transaction bancaire (toujours un encaissement) rattachée à un
   rapprochement, calcule la TVA collectée associée, puis marque la restitution PAYE.

---

### 5. Encours

Les restitutions au statut PREVU dont la date d'émission ne dépasse pas l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) sont consultées, filtrées, exportées en PDF et validées (une par une ou en lot) depuis l'écran **États des encours — Récapitulatif** (chapitre 31), sous la carte « Restitution ». Il n'existe plus d'écran d'encours propre au module.

---

### 5 bis. Export PDF

L'écran **Restitutions** dispose d'un bouton **Exporter PDF** (nouveau, 23/07/2026) — aucun export n'existait sur ce module avant cette date. Le document généré reprend l'intégralité des résultats correspondant aux filtres actuellement appliqués à l'écran (banque, libellé, statut), pas seulement la page affichée, ainsi que le montant total cumulé.

---

### 6. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / créer / modifier une restitution | Équipe Finance (membres et directeur), Administrateur système |
| Supprimer une restitution | Administrateur système uniquement |
| Exporter la liste ou l'encours en PDF | Équipe Finance (membres et directeur), Administrateur système |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

---

### 7. Audit

Toute création, modification ou suppression d'une restitution est historisée : auteur, date et
valeurs avant/après restent consultables ultérieurement.

---

### 8. Logs

La création, la modification, la suppression et la validation
(rapprochement) d'une restitution génèrent chacun un événement journalisé, utile au diagnostic.

---

### 9. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Comptes bancaires** | Chaque restitution est rattachée à un compte bancaire. |
| **Rapprochement** | La validation d'une restitution crée une transaction (encaissement) rattachée à un rapprochement. |

---

Qu'elles soient normales ou anomales, toutes ces transactions doivent être confrontées chaque mois au relevé bancaire réel avant d'être considérées comme définitivement arrêtées. C'est l'objet du rapprochement bancaire mensuel.

# Rapprochement

---

<a id="chap30"></a>

## Chapitre 30 — Module Rapprochement


> Source de vérité métier pour le module Rapprochement.

---

### 1. Périmètre du module

Un rapprochement représente une période mensuelle de rapprochement bancaire pour une banque
donnée : il regroupe l'ensemble des mouvements (transactions) survenus sur cette banque durant le
mois, et permet de vérifier que le solde calculé correspond au relevé bancaire réel avant de
clôturer la période. Ce module ne saisit aucune opération directement — il agrège les transactions
produites par tous les autres modules (leasing, moyens de paiement, agios, commissions, etc.) et
pilote le passage d'un mois à l'autre.

---

### 2. Définitions métier

**Rapprochement** : période mensuelle (une par mois et par banque) durant laquelle les transactions
de cette banque sont regroupées. Porte un solde de début, un statut, et permet de dériver un solde
de fin et des totaux (débit, crédit, TVA) à partir des transactions qui lui sont rattachées.

**Statut du rapprochement** :
- **En cours** — période active, les transactions continuent d'y être rattachées.
- **Clôture provisoire** — période figée en vue d'un contrôle avant verrouillage définitif ; reste
  modifiable (une transaction peut encore y être ajoutée, corrigée ou annulée).
- **Clôturé définitivement** — période verrouillée de façon permanente ; plus aucune transaction
  rattachée ne peut être ajoutée ni annulée, et les montants ne changent jamais. Seules les dates, le
  libellé, l'observation et la TVA d'une transaction restent corrigeables (voir chapitre 21).

**Solde de début** : solde bancaire au premier jour de la période. Pour le tout premier
rapprochement d'une banque, il correspond au solde initial saisi à la création de la banque. Pour
tous les suivants, il correspond au solde de fin calculé de la période précédente.

**Solde de fin** : jamais stocké — toujours recalculé à la demande à partir du solde de début et des
totaux débit/crédit des transactions de la période (solde de fin = solde de début + total crédit −
total débit).

**TVA due** : différence entre la TVA collectée et la TVA déductible des transactions de la
période, calculée à la demande, jamais stockée.

**Rapprochements actifs** : à tout instant, une banque possède exactement un rapprochement
En cours, et au maximum un rapprochement en Clôture provisoire (les deux peuvent coexister le temps
du contrôle avant verrouillage définitif). Aucun autre statut ne peut coexister avec ces deux-là.

---

### 3. Cycle de vie complet

```
[1] Création de la banque
        ↓
    → Premier rapprochement créé automatiquement (statut En cours),
      solde de début = solde initial saisi à la création de la banque
        ↓
[2] En cours
    → Les transactions des autres modules s'y rattachent au fil de l'eau
        ↓
[3] Clôture provisoire (déclenchée manuellement)
    → Le solde de fin est calculé et figé
    → Le mois suivant est ouvert automatiquement (nouveau rapprochement En cours),
      avec pour solde de début le solde de fin qui vient d'être calculé
    → Toute correction encore apportée à une transaction de la période provisoire
      recalcule le solde de fin et le répercute automatiquement comme solde de
      début du mois suivant (tant que celui-ci n'a pas lui-même été modifié)
        ↓
[4] Clôture définitive (déclenchée manuellement, depuis une clôture provisoire)
    → Verrouillage permanent — aucune transaction de la période ne peut plus
      être ajoutée, modifiée ou annulée
```

---

### 4. Fonctionnement de l'interface

#### Vues disponibles

| Écran | Description |
|---|---|
| Historique des rapprochements | Liste paginée et filtrable (banque, période, statut) de tous les rapprochements |
| Détail d'un rapprochement | Soldes, totaux, TVA, et liste paginée et filtrable des transactions de la période |
| Sélection du rapprochement actif | Snapshot du rapprochement En cours et, s'il existe, de celui en Clôture provisoire, pour une banque donnée |

#### Actions disponibles

- **Consulter** l'historique des rapprochements et le détail de chacun.
- **Clôturer provisoirement** le rapprochement En cours d'une banque — ouvre automatiquement le
  mois suivant.
- **Clôturer définitivement** un rapprochement en Clôture provisoire — verrouillage permanent, sans
  action de retour possible.
- **Télécharger le rapport PDF** d'un rapprochement, en deux versions : *Finance* (inclut la TVA et
  la date d'émission de chaque transaction) ou *Comptabilité* (sans TVA ni date d'émission).
  Déclenchable depuis l'écran historique (rapport complet, toutes les transactions de la période)
  ou depuis l'écran détail (nouveau, 23/07/2026 — rapport limité aux transactions correspondant aux
  filtres actuellement appliqués sur cet écran : libellé, observation, montant, source, dates
  d'opération). Dans les deux cas, les soldes et totaux affichés en en-tête du rapport restent ceux
  de la période entière, non filtrés.

---

### 5. Règles métier

1. Une banque possède à tout instant exactement un rapprochement En cours.
2. Une banque ne peut avoir plus d'un rapprochement en Clôture provisoire à la fois — la clôture
   provisoire est refusée si une clôture provisoire existe déjà pour cette banque.
3. La clôture définitive n'est possible que depuis le statut Clôture provisoire — elle est refusée
   sur un rapprochement En cours ou déjà clôturé définitivement.
4. Le solde de fin et la TVA due ne sont jamais stockés : toujours recalculés à partir des
   transactions rattachées au moment de la consultation ou de la clôture.
5. Toute modification ou annulation d'une transaction rattachée à un rapprochement en Clôture
   provisoire recalcule automatiquement le solde de fin de cette période et le répercute comme
   solde de début du rapprochement En cours suivant.
6. Aucune transaction ne peut être ajoutée, modifiée ou annulée sur un rapprochement Clôturé
   définitivement — cette règle protège l'intégrité d'une période arrêtée, quel que soit le rôle de
   l'utilisateur qui tente l'opération (voir `docs/modules/transactions.md`, règle 6).

---

### 6. Droits d'accès

| Action | Admin système | Directeur Finance | Membre Finance |
|---|:---:|:---:|:---:|
| Consulter l'historique et le détail d'un rapprochement | ✅ | ✅ | ✅ |
| Clôturer provisoirement | ✅ | ✅ | ✅ |
| Clôturer définitivement | ✅ | ✅ | ✅ |
| Télécharger le rapport PDF | ✅ | ✅ | ✅ |

La clôture définitive, bien qu'irréversible, n'est pas réservée à l'administrateur système : le
garde-fou métier réel est l'enchaînement strict des statuts (règles 2 et 3 ci-dessus), pas une
restriction de rôle supplémentaire — même principe que l'annulation de transaction (voir
`docs/modules/transactions.md`).

---

### 7. Audit

La création du premier rapprochement d'une banque, la clôture provisoire et la clôture définitive
sont toutes historisées avec l'auteur et la date, et restent consultables ultérieurement. La
consultation seule (historique, détail, téléchargement du rapport) n'est pas historisée.

---

### 8. Logs

Les traitements suivants produisent un événement utile au diagnostic :

- recalcul et répercussion du solde entre un rapprochement en Clôture provisoire et le rapprochement
  En cours suivant, à la suite d'une correction de transaction.

Les tentatives d'opérations invalides sont également journalisées comme anomalies gérées,
notamment une clôture provisoire demandée alors qu'une clôture provisoire existe déjà pour la
banque, ou une clôture définitive demandée sur un rapprochement qui n'est pas en Clôture
provisoire.

---

### 9. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Transactions** | Chaque rapprochement contient les transactions qui lui sont rattachées ; les totaux (débit, crédit, TVA) et le solde de fin sont calculés à partir d'elles. |
| **Comptes bancaires** | Chaque rapprochement appartient à une banque ; le premier rapprochement d'une banque est créé automatiquement à sa création, avec le solde initial saisi comme solde de début. |
| **Tous les modules produisant des opérations bancaires** (Leasing, CMT, moyens de paiement, Agios, Commission, Caution, Impôts et Taxes, Préfinancement, Factoring, Droits Constatés, Décomptes, Frais bancaires, Restitution, Opérations erronées, Impayées) | Chacun rattache la transaction qu'il produit au rapprochement En cours (ou à celui explicitement désigné) de la banque concernée. |

---

Le rapprochement organise les transactions déjà validées ; mais avant validation, l'équipe Finance a besoin d'un espace de travail unique pour consulter et traiter, banque par banque, tout ce qui reste encore en attente à travers l'ensemble des modules. C'est le rôle des États des encours et de son sous-module Récapitulatif.

# États des encours / Récapitulatif

---

<a id="chap31"></a>

## Chapitre 31 — Module États des encours et Récapitulatif


> Source de vérité métier pour le module États des encours (et son sous-module Récapitulatif).
> Ce module ne redéfinit aucune règle métier propre à un type d'opération — chacun reste régi par
> son propre module (voir section 9, "Dépendances fonctionnelles", et `docs/modules/<module>.md`).

---

### 1. Périmètre du module

États des encours est l'espace de travail consolidé qui regroupe, pour une banque et une période de
rapprochement données, l'ensemble des opérations bancaires encore en attente de validation —
échéances de crédit et de leasing, moyens de paiement, préfinancement, factoring, droits constatés,
décomptes, commissions, agios, prélèvements, frais bancaires, impôts et taxes, restitutions,
provisions, opérations erronées, impayées. C'est le **point d'entrée unique** pour consulter ces
opérations, les valider (une par une ou en lot), les créer ou les corriger avant validation, puis,
une fois validées, les retrouver dans le rapprochement pour les corriger ou les annuler.

L'espace de travail comporte deux écrans :
- **Récapitulatifs** : toutes les opérations en attente, tous types confondus, regroupées par type
  d'opération. C'est l'écran ouvert par défaut ;
- **Rapprochement** : les transactions déjà validées de la période affichée.

Il n'existe plus d'écran dédié par type d'opération : chaque type d'opération a sa carte dans
l'écran Récapitulatifs, avec les mêmes fonctions pour tous les types.

Le sous-module Récapitulatif produit aussi des rapports PDF : un récapitulatif simple (liste des
opérations filtrées) et un récapitulatif général détaillé (situation du jour et projection jusqu'à
la fin du mois ou du trimestre, regroupées par catégorie métier).

Il alimente enfin l'écran **Trésorerie prévisionnelle** (accessible depuis le menu latéral et le
tableau de bord Finance) : le plan de trésorerie de toutes les banques, ou d'une seule, du solde actuel
jusqu'à la fin du mois ou du trimestre (voir section 4, « Écran Trésorerie prévisionnelle »).

Tous ces écrans et rapports partagent un même **horizon** : la fin du mois en cours par défaut, ou la
fin du trimestre en cours au choix de l'utilisateur.

---

### 2. Définitions métier

**Encours** : une opération bancaire (d'un des types listés en section 1) dont le statut est encore
« à payer »/« en cours » — « prévu » pour les échéances et opérations calculées, « en cours » pour
les moyens de paiement — et dont la date de référence est antérieure ou égale à l'**horizon** choisi
(fin du mois en cours par défaut). La date de référence est la date d'échéance pour le leasing, le CMT et les LCN (sauf
escompte), et la date d'émission pour tous les autres types. Une fois validé, un encours quitte
l'écran Récapitulatifs et devient une transaction rattachée au rapprochement.

**Horizon** : date jusqu'à laquelle les encours sont pris en compte. Deux choix : **fin de mois**
(dernier jour du mois en cours, valeur par défaut partout) ou **fin de trimestre** (dernier jour du
trimestre civil en cours : 31 mars, 30 juin, 30 septembre ou 31 décembre). Le Récapitulatif global
propose en plus **à ce jour** (aujourd'hui). L'horizon n'a pas de borne basse : un encours en retard,
non encore validé, est toujours compté, quelle que soit son ancienneté.

**Sens** : chaque encours est soit un **Décaissement** (sortie d'argent), soit un **Encaissement**
(entrée d'argent). Le sens est porté par l'opération elle-même ; l'utilisateur ne le choisit jamais
au moment de valider.

**Récapitulatif** : vue consolidée, pour une banque, de tous les encours du mois, **les deux sens
réunis**, présentée sous forme de **cartes, une par type d'opération**. Chaque carte affiche le
nom du type, le nombre d'opérations à valider, le total débit et le total crédit, et, si des
opérations sont échues, un repère d'alerte avec leur nombre. Au-dessus des cartes, quatre
**indicateurs globaux** résument l'ensemble : total débit prévisionnel, total crédit prévisionnel,
nombre d'opérations à valider, nombre d'opérations échues à ce jour. Les cartes et les indicateurs
suivent toujours les **filtres globaux**. Cette grille de cartes, appelée **vue d'ensemble**, est
l'écran d'arrivée. Un clic sur une carte ouvre la **vue focus** de ce type : l'écran se concentre sur lui,
sur toute la largeur, avec ses propres filtres.

**Filtres globaux et filtres d'un type** : seuls l'**horizon**, le **sens** et le **type de transaction**
sont globaux ; ils s'appliquent aux indicateurs, aux cartes et au tableau du type ouvert. Tous les autres critères
(libellé / observation, N° de pièce, montant, période, motif) sont **propres à chaque type** : ils
ne concernent que le tableau du type ouvert, jamais les cartes ni les autres types.

**Échue à ce jour** : opération dont la date de référence est atteinte (ou dépassée) à la date du jour.

**Validation d'un encours** : action qui transforme un encours en transaction bancaire, en lui
associant une date de valeur, une date d'opération, un libellé, une observation et, selon le type
d'opération, une TVA déductible ou collectée. C'est cette action qui fait apparaître l'opération dans le
rapprochement de la banque (voir chapitre 30). La date d'émission est reprise de l'opération et
n'est jamais modifiable à ce moment-là. Le sens de la TVA (déductible ou collectée) découle du sens
de l'opération.

**Saisie de la TVA** : l'utilisateur indique soit un **taux**, soit un **montant** de TVA, jamais les
deux. Le montant de TVA ne peut pas dépasser le montant de l'opération. Pour les crédits (CMT) et le
leasing, la TVA est facultative.

**Validation en lot** : variante permettant de valider en une seule fois plusieurs encours **du même
type et du même sens**, avec une date de valeur, une date d'opération et un **taux** de TVA communs à
tout le lot (la saisie d'un montant de TVA libre n'est pas offerte en lot, puisqu'un même montant ne
peut convenir à plusieurs opérations). Le libellé, l'observation et la date d'émission restent propres à
chaque opération et ne sont jamais saisis en lot — chaque opération conserve automatiquement les
siens. Traitement tout-ou-rien : si une opération du lot échoue, aucune n'est validée. Une sélection
qui mélange plusieurs types ou plusieurs sens est refusée, avec un message explicite.

**Annulation d'une transaction** : depuis l'écran Rapprochement, une transaction validée peut être
supprimée tant que son rapprochement n'est pas clôturé définitivement. L'opération d'origine
retrouve alors son statut de départ (elle redevient « à valider ») et ses dates de valeur et
d'opération sont effacées ; elle réapparaît dans l'écran Récapitulatifs, prête à être validée de
nouveau. Les soldes du rapprochement concerné sont recalculés.

**Modification d'une transaction validée** : depuis l'écran Rapprochement, une transaction validée
peut être corrigée avec les mêmes champs que lors de la validation — date de valeur, date
d'opération, libellé, observation, TVA (taux ou montant). Le montant, la banque et la date
d'émission ne sont jamais modifiables. Chaque correction est répercutée automatiquement sur
l'opération d'origine, pour que les deux restent cohérentes (voir chapitre 21). La correction reste
possible après la clôture définitive du rapprochement ; une date de valeur corrigée déclenche aussitôt
le recalcul des agios concernés, et un avertissement signale tout agios déjà payé qui n'a pas pu
être recalculé.

**Retour « en cours » d'une opération rapprochée** : aucun type d'opération ne permet de changer son statut à la main (ni interrupteur ni bouton, quel que soit le profil). Une opération devient payée (réglée) uniquement par sa validation, et redevient prévue (en cours) uniquement par l'annulation de sa transaction décrite ci-dessus : l'opération redevient à valider, ses dates de valeur et d'opération sont effacées et elle réapparaît dans le Récapitulatif.

**Ajouter / Éditer** : depuis le Récapitulatif, l'utilisateur peut créer une nouvelle opération
(bouton **Ajouter**) ou corriger une opération en attente (bouton **Éditer** de la ligne) sans repasser
par le menu du module concerné. Ces actions ouvrent l'écran de saisie ou de modification du module
d'origine ; à l'enregistrement comme à l'annulation, l'utilisateur revient au Récapitulatif **dans
l'état exact où il l'a quitté** : même type ouvert, mêmes filtres, même page et même tri du tableau.
Au retour d'une édition, la ligne modifiée est surlignée quelques secondes. Depuis le Récapitulatif d'une
banque, un écran de création qui propose le choix de la banque l'a déjà sélectionnée.

**Récapitulatif global** : version non paginée du même contenu, utilisée pour la génération du rapport
PDF. Depuis le tableau de bord Finance, l'utilisateur choisit la période avant le téléchargement :
**à ce jour** (n'inclut que les encours déjà échus/émis), **fin de mois** ou **fin de trimestre** — le
choix est présélectionné sur l'horizon du tableau de bord. Le titre du rapport rappelle l'horizon et sa
date, et les libellés (« Solde fin du mois », « Solde fin du trimestre », « Disponibilité FC... »)
s'adaptent au choix effectué. Aucune borne basse n'est appliquée : les encours en retard non encore
validés sont toujours inclus.

**Disponibilité FC à l'horizon** (rapport Récapitulatif global) : Solde projeté à l'horizon + Plafond
FC. Positive : marge résiduelle sous la facilité de caisse ; négative : dépassement projeté. Cohérente
avec la « Disponibilité » du jour J affichée dans le Récapitulatif général détaillé.

**Récapitulatif général détaillé** : rapport distinct combinant, pour une banque (ou pour toutes les
banques, colonne par colonne) : la situation du jour (solde actuel, plafond de facilité de caisse,
disponibilité, encours arrivant à échéance jusqu'à aujourd'hui inclus, solde projeté) et les
décaissements/encaissements attendus du lendemain jusqu'à l'horizon (fin du mois ou fin du trimestre,
selon l'horizon choisi sur le tableau de bord), regroupés par catégorie métier — par exemple la catégorie « Règlement Frns » regroupe les Chèques, LCN, Virements
et Mises à disposition d'un même sens. Dans la version consolidée (toutes banques), une catégorie
n'apparaît dans le tableau que si au moins une banque y porte un montant non nul. La dernière ligne
donne le solde prévu à l'horizon (« Solde fin du mois » ou « Solde fin du trimestre »).

**Plan de trésorerie prévisionnel** : tableau qui part du solde actuel d'une banque (ou de la somme des
banques) et lui ajoute, période par période, les encaissements et retire les décaissements encore à
valider, jusqu'à l'horizon. Colonnes :
- **À ce jour** : les encours en retard de validation (date de référence aujourd'hui ou avant) ; ils
  sont comptés comme sortant ou entrant dès aujourd'hui ;
- puis, du lendemain jusqu'à l'horizon, **une colonne par semaine** (lundi au dimanche) pour la fin de
  mois, **une colonne par mois civil** pour la fin de trimestre. La première et la dernière colonne
  peuvent être incomplètes (ex. « Octobre 2026 » du 15 au 31 octobre si le plan est calculé le 14).
Lignes : solde de début de chaque colonne (le solde de fin de la précédente), les encaissements puis
les décaissements par catégorie métier (mêmes catégories et même ordre que le Récapitulatif général
détaillé ; un type d'opération qui n'appartient à aucune catégorie dans ce sens figure sur une ligne
**Autres**, pour que les totaux restent égaux à ceux des cartes du tableau de bord), les totaux, le
**solde de fin**, la **facilité de caisse** et la **disponibilité** (solde de fin + facilité de caisse).
Une catégorie sans aucun montant sur la période n'apparaît pas.

**Solde le plus bas** : premier jour, entre aujourd'hui et l'horizon, où le solde prévu en fin de journée
atteint son minimum. Le solde y est calculé jour par jour à partir de la date de référence de chaque
encours. Pour la vue « toutes les banques », le solde le plus bas est celui du solde consolidé, jour par jour —
pas la somme des points bas de chaque banque, qui ne tombent pas forcément le même jour.

**Besoin** : montant qui manque au solde le plus bas une fois la facilité de caisse
entièrement utilisée, soit −(solde au solde le plus bas + facilité de caisse) quand ce total est négatif ;
zéro sinon.

**Jours à solde négatif** : nombre de jours, entre aujourd'hui et l'horizon, où le solde prévu en fin de
journée est négatif (couvert ou non par la facilité de caisse).

**Devises** : une banque a sa devise (dirham, euro, dollar…). Le plan n'additionne **jamais** des devises
différentes : il présente un total par devise, le dirham en premier, et la grille affiche le code de
devise sur chaque banque quand il y en a plusieurs. Aucune conversion n'est faite : le montant d'une
banque en euros reste en euros.

---

### 3. Parcours utilisateur

```
[1] Tableau de bord Finance
        ↓ clic sur la carte d'une banque
[2] Écran de sélection du rapprochement actif
        → une carte « En cours » toujours présente
        → une carte « Clôture provisoire » si une période est en cours de contrôle
        ↓ choix de la période à consulter
[3] Espace de travail « États des encours » (pour la banque et la période choisies)
        → écran « Récapitulatifs » (ouvert par défaut) : encours à valider, par type d'opération
        → écran « Rapprochement » : transactions déjà validées de la période

[1] Tableau de bord Finance (ou menu latéral « Trésorerie prévisionnelle »)
        ↓ menu latéral « Trésorerie prévisionnelle » (toutes les banques)
[4] Écran « Trésorerie prévisionnelle » : récit ou tableau de toutes les banques, jusqu'à la fin du mois ou du trimestre
        ↓ clic sur une banque (ou icône de courbe d'une carte du tableau de bord)
[5] Plan de trésorerie de la banque : vues Récit et Tableau, filtres
        ↓ clic sur une opération
[3] Récapitulatifs de cette banque, directement sur son mois en cours, déjà filtré (sans l'écran [2])
```

---

### 4. Fonctionnement de l'interface

#### Écran de sélection du rapprochement actif

Affiche, pour la banque choisie, une carte pour la période **En cours** (toujours présente) et, si
elle existe, une carte pour la période en **Clôture provisoire** — chacune avec son solde de début,
son solde de fin, ses totaux débit/crédit et son nombre d'opérations. Le choix d'une carte ouvre
l'espace de travail sur cette période.

#### Espace de travail

Se compose de :
- un **en-tête contextuel** rappelant la banque, le statut de la période (En cours / Clôture
  provisoire), le solde de début, le solde de fin (ou actuel), la variation et la facilité de
  caisse. Les totaux débit/crédit/TVA n'y figurent pas : chaque écran affiche ses propres totaux au-dessus de
  son tableau, pour ne pas mélanger des montants réalisés et des montants prévisionnels ;
- une **pastille de nature** à côté du fil d'Ariane, indiquant si l'écran affiché présente du
  **Prévisionnel** (opérations attendues, pas encore passées en banque — écran Récapitulatifs) ou du
  **Réalisé** (opérations déjà passées sur le compte — écran Rapprochement) ;
- un **bouton de clôture** (Clôture provisoire ou Clôture définitive selon le statut actuel de la
  période affichée) ;
- une **barre latérale** à deux entrées : Récapitulatifs et Rapprochement.

#### Écran Récapitulatifs

*Filtres globaux.* Une barre compacte, toujours visible, réunit trois filtres et les indicateurs globaux :
- **Horizon** (Fin de mois par défaut, Fin de trimestre) : jusqu'à quelle date les opérations à valider
  sont affichées ; au survol, la date de fin est rappelée ;
- **Sens** (Tous par défaut, Encaissement, Décaissement) ;
- **Type de transaction** (un ou plusieurs types, avec recherche) ;
- à droite, les indicateurs globaux (débit, crédit, opérations à valider, échues) puis le bouton vert
  **Ajouter** (voir « Ajouter » ci-dessous).
Le bouton **Effacer** réinitialise le sens et le type ; l'horizon, qui est un réglage de l'écran plutôt
qu'un filtre, est conservé. Lorsqu'aucune opération ne correspond, un message l'indique (« aucun
encaissement ni décaissement d'ici la fin du mois / du trimestre ») et propose d'effacer les filtres.

*Vue d'ensemble.* À l'arrivée sur l'écran, une carte par type d'opération présent, avec son nom, son
nombre d'opérations à valider, son total débit, son total crédit, une **barre de répartition** débit
(rouge) / crédit (vert) et, s'il y en a, un lien **« N échues · voir »**. Un clic sur la carte (ou la
touche Entrée / Espace) ouvre la vue focus du type ; un clic sur « échues · voir » l'ouvre déjà
filtrée sur ses opérations échues (date de référence au plus tard aujourd'hui).

*Vue focus.* Une seule zone, sur toute la largeur de l'écran. Son en-tête réunit, de gauche à droite :
- une **flèche de retour** vers la vue d'ensemble ;
- le **sélecteur de source** : une liste déroulante avec recherche qui permet de passer à un autre type
  sans repasser par les cartes ; chaque entrée rappelle le nombre d'opérations, le repère d'échues et les
  totaux débit et crédit du type ;
- quatre indicateurs (débit, crédit, net crédit − débit, nombre d'opérations) **selon les filtres
  réellement appliqués au tableau**, et une icône rappelant le tri par défaut ;
- les boutons **Ajouter** (seulement pour les types qui peuvent être créés depuis cet écran) et
  **PDF**.
Viennent ensuite la ligne de filtres du type, puis le tableau et la barre de validation en lot.
Changer de type remet le tableau à la première page, avec son tri par défaut, et efface les filtres
du type précédent.

*Filtres d'un type.* Une seule ligne, sous l'en-tête :
- **Libellé / Observation** : un seul champ, qui cherche le terme à la fois dans le libellé et dans
  l'observation, sans tenir compte des majuscules ni des accents. Il cherche aussi le nom de
  l'émetteur (virement, virement international, chèque, LCN, mise à disposition) et celui de
  l'organisme (leasing) ;
- **N° de pièce** : seulement pour les types qui en portent un (leasing, chèque, LCN, virement, mise à
  disposition, préfinancement, factoring, droit constaté, décompte, impayé) — numéro du chèque, du LCN,
  du virement, de la mise à disposition, de l'impayé, du marché ou du contrat ;
- **Montant exact** ;
- **Motif** : seulement pour Commission (**Motif Commission**) et Impôt/Taxe (**Motif Impôt/Taxe**) ;
- **Période** : un bouton qui ouvre, dans la même ligne, les bornes « depuis » et « jusqu'au » de la date
  de référence (échéance pour le leasing, le CMT et les LCN, émission pour les autres types ; sans borne
  haute, l'horizon choisi ; une borne « jusqu'au » saisie ici prime sur l'horizon). Le bouton affiche le
  nombre de bornes actives.
Le bouton **Effacer** réinitialise uniquement cette ligne ; le message « aucune opération » du tableau
propose d'effacer tous les filtres, globaux et du type.

*État de l'écran.* Le type ouvert, les filtres globaux (horizon compris), les filtres du type, la page,
le nombre de lignes et le tri du tableau sont conservés dans l'adresse de la page. Ils sont donc retrouvés au retour
d'un écran d'ajout ou d'édition (ou du bouton « précédent » du navigateur), après un rechargement de la
page, et peuvent être partagés par le lien. Un clic sur « Récapitulatifs » dans la barre latérale
repart d'un écran vierge. Après une validation, le tableau reste sur sa page (il retombe sur la
dernière page si la sienne n'existe plus) ; si le type n'a plus aucune opération à valider, l'écran
revient à la vue d'ensemble.

*Tableau d'un type.* Colonnes : sens (pastille Décaissement/Encaissement), date d'émission, date
d'échéance (« — » si le type n'en porte pas), libellé, observations, débit, crédit, identifiant
source, actions (la colonne Actions reste à l'écran sans défilement horizontal sur un écran courant). Paginé (5, 10, 25 ou 50 lignes, 10 par défaut) et triable ; par défaut,
trié par date de référence, de la plus récente à la plus ancienne (une mention l'indique tant qu'aucun
en-tête n'a été cliqué). Le bouton **Exporter** de l'espace de travail exporte exactement les lignes
filtrées, filtres du type compris, en **PDF** ou en **Excel** (depuis le 30/11/2026), avec les colonnes choisies
(sens, dates d'émission et d'échéance, libellé, observations, débit, crédit, source, identifiant source ; toutes
cochées à chaque ouverture) ; débit et crédit retenus sont totalisés, et l'en-tête du fichier rappelle l'horizon
et sa date (sauf si une borne « jusqu'au » a été saisie, auquel cas c'est elle qui est rappelée).

*Actions sur une ligne.*
- **Valider** (coche verte) : ouvre la fenêtre « Passage au rapprochement bancaire », qui reprend la
  date d'émission (non modifiable à la validation) et demande la TVA, la date de valeur, la date de l'opération, le
  libellé et l'observation (tous obligatoires, la TVA pouvant valoir 0). La validation crée la
  transaction dans le rapprochement affiché et retire l'opération de l'écran.
- **Éditer** (crayon) : ouvre l'écran de modification du module d'origine ; le bouton est grisé, avec une
  explication au survol, quand l'édition n'est pas possible depuis le Récapitulatif (voir règle 10).

*Validation en lot.* Cocher une ou plusieurs lignes (la case d'en-tête coche la page) fait
apparaître une barre indiquant le nombre d'opérations sélectionnées et leur montant total, avec les
boutons **Effacer la sélection** et **Valider en lot**. La fenêtre de lot demande la TVA (taux), la
date de valeur et la date de l'opération, rappelle le type, le sens, le nombre d'opérations et le
montant total, et affiche un récapitulatif à confirmer avant exécution.

*Ajouter.* Deux façons de créer une opération :
- le bouton **Ajouter** de la barre du haut (vue d'ensemble comme vue focus) ouvre la fenêtre
  « Ajouter une opération » : une grille de **toutes** les sources, avec un champ de recherche qui ignore
  majuscules et accents (Entrée ouvre la première source créable de la liste). Les sources dont la
  création n'est pas possible depuis cet écran sont affichées grisées (« Création indisponible ») ;
- le bouton **Ajouter** de l'en-tête de la vue focus ouvre directement l'écran de création du type
  ouvert. Il n'est pas proposé pour les types qui ne se créent pas depuis cet écran (leasing, CMT, mises
  à disposition, cautions).

#### Écran Rapprochement

Liste paginée et filtrable (libellé, source, observation, montant, dates d'opération) des
transactions déjà validées et rattachées à la période affichée, avec ses totaux et un bouton
**Exporter PDF** (les lignes filtrées, sans limite de pagination). Pour chaque transaction :
- **Modifier** (crayon) : fenêtre « Modifier une transaction » — date d'émission (non modifiable),
  TVA, date de valeur, date de l'opération, libellé, observation ; disponible aussi sur une période
  clôturée définitivement ;
- **Supprimer** (corbeille) : annule la transaction (voir section 2). Un message confirme la suppression.

Les règles et leurs limites sont décrites aux chapitres 21 (Transactions) et 30 (Rapprochement).

#### Tableau de bord Finance : horizon des cartes

L'en-tête du tableau de bord porte une liste déroulante d'horizon, **Fin de mois / Fin de trimestre** (fin de
mois par défaut ; une liste plutôt que deux boutons, pour gagner de la place). Il règle, pour toutes les cartes de banque à la fois, la tuile de prévision (« Fin de mois ·
31/10 » ou « Fin de trimestre · 31/12 ») : encours entrées et sorties jusqu'à l'horizon, solde prévu
(solde actuel + encours entrées − encours sorties) et disponibilité prévue (solde prévu + facilité de
caisse). La tuile « Aujourd'hui » ne change pas. La fin de mois est toujours l'horizon à l'ouverture et
après un rechargement de la page (F5) ; la fin de trimestre n'est active que lorsqu'on la choisit
explicitement, et ce choix est conservé par le retour arrière. Il sert aussi aux deux téléchargements « Récap détaillé » et
présélectionne la période du « Récap global ». L'écran Trésorerie prévisionnelle (toutes les banques) est un
élément du menu latéral, plus un bouton du tableau de bord ; l'icône de courbe au pied de chaque carte
l'ouvre directement sur cette banque, avec le même horizon.

**Opérations en cours d'une banque (popup).** Sur la tuile de prévision, les lignes « Encours entrées » et « Encours
sorties » sont cliquables : elles ouvrent une fenêtre qui détaille les opérations qui composent ce montant, jusqu'à
l'horizon de la carte. Les montants sont les mêmes que ceux de la carte. La fenêtre propose trois vues —
**Entrées**, **Sorties** et **Tout** — chacune rappelant son nombre d'opérations et son total ; la vue présélectionnée
est celle de la ligne cliquée. Les opérations sont présentées sur une frise chronologique, d'après leur **date de
référence** — la même que celle qui fixe l'horizon : date d'émission pour la plupart des sources, date d'échéance pour
le leasing, le CMT et les LCN (sauf l'escompte, à sa date d'émission). D'abord les **échues** (date de référence
antérieure à aujourd'hui, signalées « à régulariser »), puis une période par **semaine** (du lundi au dimanche,
la première commençant aujourd'hui) pour la fin de mois, ou par **mois civil** pour la fin de trimestre ; une
période sans opération n'apparaît pas. Dans chaque période, les opérations sont regroupées **par sens** (entrées,
puis sorties) et, dans chaque sens, **par source** (la source au total le plus élevé en premier), chaque source
indiquant son nombre d'opérations et son total ; un clic sur une source replie ou déplie ses opérations (date,
libellé, numéro de pièce, montant). Dans la vue « Tout », chaque période rappelle son solde net (entrées moins
sorties). Un lien en pied de fenêtre ouvre les états des encours de la banque. La fenêtre se ferme par sa croix, la
touche Échap ou un clic à côté. Une opération sans libellé est présentée sous son observation. Pendant le chargement,
les totaux affichent « — » ; si le chargement échoue, un message invite à fermer la fenêtre et à recommencer.

#### Tableau de bord Finance : consommation de la facilité de caisse

Chaque carte de banque a deux tuiles qui portent les mêmes rubriques, pour se lire l'une en face de l'autre :
**Aujourd'hui** (solde actuel, plafond de la facilité de caisse, part de la facilité encore disponible) et la tuile
de l'**horizon** (solde prévu, encours entrées, encours sorties). Chacune se termine par une **barre de
consommation de la facilité de caisse** et par une ligne de total.

- **Consommation** : le découvert (le solde quand il est négatif) rapporté au plafond de la facilité de caisse, en
  pourcentage ; un solde positif ne consomme rien (barre vide, 0 %). Pour la tuile « Aujourd'hui » on prend le solde
  actuel, pour la tuile de l'horizon le solde prévu.
- **Couleur de la barre** : bleue sous 70 % du plafond, orange de 70 % à 100 %, rouge au-delà du plafond (la barre
  est alors pleine). Au-dessus de la barre : le montant utilisé (« FC non utilisée » si rien ne l'est) et le
  pourcentage ; le plafond n'est pas répété, il figure sur la ligne « Facilité caisse ».
- **Découvert inférieur à 1 % du plafond** : le pourcentage est affiché avec une décimale (« 0,2 % »), jamais
  arrondi à 0 % tant que la facilité de caisse est entamée, et la barre garde une largeur minimale visible (2 %).
- **Signe du solde** : un solde actuel ou prévu négatif est affiché en rouge, précédé du signe « − ».
- **Banque sans facilité de caisse** : « Facilité caisse : Aucune », « FC disponible : — » et, à la place de la barre,
  un emplacement en pointillés « Sans facilité de caisse », pour que les deux tuiles gardent les mêmes rubriques à la
  même hauteur.
- **Ligne de total** : **Disponibilité** (solde positif : solde + plafond, en vert) ; **Besoin couvert par FC**
  (solde négatif que le plafond couvre : montant du découvert, en orange) ; **Besoin dépassement** (solde négatif
  au-delà du plafond : part non couverte, en rouge).
- Aucune rubrique antérieure n'est retirée : le plafond (« Facilité caisse »), les encours entrées et sorties, les
  pastilles d'échus et les boutons du pied de carte sont conservés.

#### Téléchargements PDF (depuis le tableau de bord Finance)

- **Récap global** (bouton d'en-tête) : rapport consolidé de trésorerie pour l'ensemble des banques.
  Un choix de période est demandé avant le téléchargement, dans une fenêtre à trois cartes (un seul
  choix, chacune rappelant sa date de fin) — **à ce jour**, **fin de mois** ou **fin de trimestre**
  (présélection : l'horizon du tableau de bord).
- **Récap détaillé** (bouton d'en-tête) : récapitulatif général détaillé pour l'ensemble des
  banques, jusqu'à l'horizon du tableau de bord. Les catégories à 0,00 pour toutes les banques n'y
  figurent pas.
- **Récap détaillé** (bouton sur la carte d'une banque) : récapitulatif général détaillé pour cette
  seule banque, jusqu'à l'horizon du tableau de bord.

#### Écran Trésorerie prévisionnelle

Écran à part, hors de l'espace de travail d'une banque (menu latéral « Trésorerie prévisionnelle »,
bouton « Trésorerie » du tableau de bord). Il répond d'abord à « est-ce que ça va ? » pour l'ensemble des banques, puis
mène à la page de chaque banque. Il suit le même modèle que la page d'une banque : une barre unique et deux vues
séparées, **Récit** et **Tableau**. L'ancienne présentation (carte « Total groupe », cartes par banque, grille
Banque › Source et détail déplié) est supprimée : son contenu est repris dans le récit et dans le tableau. De haut en bas :
- **Barre unique** (elle reste visible au défilement), la même que sur la page d'une banque : **banques**
  (choix multiple, périmètre de la page), **sens**, **sources**, **montant** (comparaison ≥, >, =, ≤, < et montant
  saisi), **recherche** (libellé, observation, numéro), **horizon** (fin de mois ou fin de trimestre), **devise**
  (seulement quand les banques n'ont pas toutes la même devise — les devises ne sont jamais additionnées, une seule
  est affichée à la fois) et **Exporter PDF** (le plan du total de la devise ; une banque s'exporte depuis sa page).
  Les filtres actifs s'affichent en pastilles retirables, avec le nombre d'opérations retenues et leurs totaux, et un
  lien « Effacer les filtres ». **Les filtres d'opération ne changent jamais les soldes** : le solde du groupe est la
  somme des soldes des banques du périmètre, calculés sur toutes leurs opérations ;
- **Vue Récit** :
  - une **phrase** résume l'horizon du groupe (solde de départ, total des sorties et des entrées retenues, solde final)
    et rappelle qu'**une facilité de caisse ne couvre que sa propre banque** : elle nomme les banques en dépassement
    et celles qui utilisent leur facilité, avec leur premier jour ;
  - le bandeau **« À surveiller »** range les banques de la plus urgente (dépassement, plus gros besoin d'abord) à la
    plus sereine : solde final, barre de consommation de la facilité de caisse au solde le plus bas, statut
    (**Disponibilité**, **Besoin · couvert par FC**, **Besoin · dépassement**) et, pour une banque en besoin,
    **depuis combien de jours** (« depuis 3 j », « nouveau ») ; une banque sans facilité de caisse l'indique. Un clic
    ouvre la page de la banque ;
  - la **frise des périodes** (« À ce jour », puis une semaine ou un mois) : pour chaque étape, le solde du groupe à
    l'ouverture et à la clôture, le flux net et le nombre de banques par statut (en dépassement, couvertes par la
    facilité de caisse, sereines). Une étape se déplie d'un clic pour lister **les banques** (solde d'ouverture →
    clôture, flux, barre de facilité de caisse, statut), les plus urgentes d'abord ; un clic sur une banque ouvre sa
    page sur cette période, où se lit le détail des opérations. « Tout ouvrir / Tout fermer » agit sur toutes les
    étapes ; la première période contenant un dépassement est ouverte d'office ; avec un filtre d'opération, les
    étapes qui contiennent des opérations retenues s'ouvrent et les autres sont atténuées ;
  - des **jalons datés par banque** s'intercalent après leur période : « passe sous zéro, la facilité de caisse prend
    le relais » et « facilité de caisse dépassée », chacun citant l'opération qui le provoque (la plus grosse sortie
    du jour). Un clic ouvre la banque sur la période du jalon ;
- **Vue Tableau** : une ligne par banque, une colonne par période (et le solde actuel) ; chaque case donne le solde
  de fin de période, coloré (fond orange : négatif couvert par la facilité de caisse ; fond rouge : plafond dépassé),
  avec sa barre de consommation de la facilité de caisse. Une banque se déplie en entrées et sorties par période (celles
  du plan, ou celles des opérations retenues quand un filtre est actif) ; « Tout déplier / Tout replier » agit sur
  toutes. Un clic sur une case ouvre la page de la banque sur cette période. La dernière ligne est le total du groupe ;
- tout l'état (vue, filtres, horizon, devise, étapes ouvertes) est conservé dans l'adresse : le retour arrière
  retrouve la page telle qu'on l'a quittée. L'ancienne adresse du détail d'une banque (« ?banque=… ») mène à la page de
  la banque.

**Plan de trésorerie d'une banque (page dédiée).** Le bouton « Plan de trésorerie » d'une carte de l'accueil, un clic
sur une carte de banque ou sur une banque de la grille ouvrent la page de la banque (une case de période ou un jalon ouvre
directement cette période). Elle s'adresse aux équipes qui suivent une banque au quotidien et se lit de haut en bas :
- **En-tête** : nom de la banque, devise, plafond de la facilité de caisse, date du calcul, lien « Toutes les
  banques » (retour à l'écran global, avec le même horizon) et la bascule entre deux vues séparées, **Récit** et
  **Tableau** ;
- **Une seule barre** (qui reste visible au défilement) réunit les filtres, l'horizon et l'export : **sens** (tous,
  entrées, sorties), **sources** (choix multiple, avec le nombre d'opérations de chacune), **montant** (comparaison
  ≥, >, =, ≤ ou < et montant saisi), **recherche** (libellé, observation, numéro), **horizon** (fin de mois ou fin
  de trimestre) et **Exporter PDF**. Les filtres actifs s'affichent en pastilles retirables, avec le nombre
  d'opérations retenues et leurs totaux, et un lien « Effacer les filtres ». **Les filtres ne changent jamais les
  soldes** : soldes d'ouverture, de clôture, points bas et consommation de la facilité de caisse restent calculés sur
  toutes les opérations ; les filtres choisissent seulement les opérations montrées. L'export PDF reprend le plan
  complet de la banque à l'horizon choisi, sans les filtres ;
- **Vue Récit** : une phrase résume le mois (solde de départ, nombre et total des sorties et des entrées, jour où
  le compte passe sous zéro, jour où la facilité de caisse ne suffit plus, solde final et besoin non couvert), puis
  une **frise chronologique** :
  - une **étape par période** du plan (« À ce jour » — échues et du jour, comptées dès aujourd'hui —, puis une
    semaine, ou un mois pour la fin de trimestre) : solde d'ouverture et de clôture placés sur une règle à trois
    zones (positif, couvert par la facilité de caisse, au-delà du plafond), flux net, **barre de consommation de la
    facilité de caisse à la clôture** (mêmes paliers que les cartes : bleu sous 70 %, orange de 70 à 100 %, rouge
    au-delà) et une pastille par source avec son total et son nombre d'opérations ;
  - une étape s'ouvre et se ferme d'un clic (ou au clavier) pour détailler ses opérations **par sens, puis par
    source, puis par opération** (date, libellé, numéro, montant) ; « Tout ouvrir / Tout fermer » agit sur toutes
    les étapes. La période du point bas (ou celle demandée) est ouverte d'office ; avec un filtre actif, les
    étapes qui contiennent des opérations retenues s'ouvrent et les autres sont atténuées ;
  - des **jalons datés** s'intercalent après l'étape qui les contient : **Aujourd'hui** (solde actuel), **le solde
    passe sous zéro** (la facilité de caisse prend le relais, ou un besoin sans facilité), **facilité de caisse
    dépassée** et **point bas** (avec le besoin non couvert). Le passage sous zéro et le dépassement citent
    l'opération qui les provoque : la plus grosse sortie du jour. Un clic sur un jalon ouvre son étape, la fait
    défiler à l'écran et surligne cette opération ;
  - un clic sur une opération ouvre le Récapitulatif de la banque sur son mois en cours, filtré sur sa source et
    sur les dates de la période, avec le même horizon ;
- **Vue Tableau** : le plan de trésorerie classique, une colonne par période et une colonne Total ; lignes : solde
  d'ouverture, **entrées** puis **sorties** par catégorie (les mêmes que le PDF et le Récapitulatif général
  détaillé), chaque catégorie se dépliant en ses sources (une catégorie d'une seule source tient sur une ligne), la
  part de chaque source dans les sorties (barre fine), flux net, **solde de clôture avec la barre de facilité de
  caisse**, pourcentage de facilité utilisée et disponibilité ou besoin (« couvert FC » quand la facilité couvre le
  découvert). Les lignes de flux suivent les filtres ; les soldes restent ceux de toutes les opérations. Un clic sur
  un montant de source affiche ses opérations sous le tableau ; un clic sur une opération ouvre le Récapitulatif
  comme dans le récit ;
- tout l'état (vue, filtres, horizon, étapes ouvertes) est conservé dans l'adresse : le retour arrière retrouve la
  page telle qu'on l'a quittée. L'ancienne adresse du détail d'une banque (« ?banque=… ») mène à cette page.

**Familles de catégories.** Chaque catégorie du plan appartient à une famille :
- **Règlements** : règlements fournisseurs (chèques, LCN, virements, mises à disposition) et virements
  internationaux ;
- **Financements** : leasing, crédits moyen terme, préfinancement, factoring, droits constatés, agios ;
- **Charges bancaires** : commissions, prélèvements, frais bancaires, impôts et taxes ;
- **Autres** : décomptes, restitutions, impayées, opérations erronées, provisions, et toute opération qui
  n'entre dans aucune catégorie.
La ligne d'une famille additionne ses catégories.

**Exporter PDF** télécharge le plan du périmètre choisi en A4 paysage : même tableau, titre avec le
périmètre, l'horizon et sa date, la devise, puis le solde le plus bas, la disponibilité la plus basse, le
besoin et le nombre de jours à solde négatif.

---

### 5. Règles métier

1. Un encours est affiché dans le Récapitulatif lorsque sa date de référence est antérieure ou égale à
   l'horizon choisi : la fin du mois en cours par défaut, la fin du trimestre civil en cours sur
   demande. Pour la situation du jour (résumé du Récapitulatif général détaillé, encours à échéance),
   la date de référence retenue est aujourd'hui.
2. Un encours est validé dans le rapprochement de la période affichée à l'écran (En cours ou Clôture
   provisoire selon la période sélectionnée à l'étape 2 du parcours) — jamais sur un rapprochement
   Clôturé définitivement, ce statut n'apparaissant plus dans l'écran de sélection.
3. Une fois validé, un encours n'apparaît plus dans l'écran Récapitulatifs — il devient consultable
   comme transaction dans l'écran Rapprochement.
4. Tous les types d'opération se valident de la même façon et avec les mêmes champs (TVA, date de
   valeur, date de l'opération, libellé, observation) ; chaque type conserve ses propres règles de
   contrôle (champs additionnels requis, contraintes de statut) — voir le module correspondant
   (section 9).
5. La validation en lot applique la même date de valeur, la même date d'opération et le même taux
   de TVA à toutes les opérations sélectionnées ; elle ne porte que sur un seul type et un seul
   sens ; elle est tout-ou-rien. Le libellé, l'observation et la date d'émission restent ceux
   d'origine de chaque opération.
6. La date d'émission d'une opération n'est jamais modifiable au moment de la validation, ni lors de
   la correction d'une transaction validée.
7. Annuler une transaction remet l'opération d'origine dans son statut de départ et efface ses dates
   de valeur et d'opération ; c'est refusé si le rapprochement est clôturé définitivement.
8. Corriger une transaction validée met à jour l'opération d'origine (dates, libellé, observation) ;
   la TVA est recalculée sur le montant de la transaction, qui ne change pas. C'est possible même si
   le rapprochement est clôturé définitivement ; une date de valeur corrigée recalcule aussitôt les
   agios concernés, un agios déjà payé étant signalé sans être recalculé.
9. Retour « en cours » : il n'existe aucune bascule manuelle de statut ; une opération validée redevient « en cours » uniquement par l'annulation de sa transaction (règle 7), avec ses effets et ses refus. Une opération ne devient « réglée » que par sa validation, qui crée toujours une transaction.
10. Édition depuis le Récapitulatif : possible pour tous les types sauf les mises à disposition et
   les LCN en décaissement, avec deux nuances — pour les virements et les chèques, uniquement pour les
   encaissements ; pour les échéances de leasing et de CMT, uniquement par un administrateur système, et
   seulement tant que l'échéance est « prévue ».
11. Création depuis le Récapitulatif : par le bouton **Ajouter** de la barre du haut (toutes les sources)
    ou par celui de la vue focus (le type ouvert), pour tous les types sauf le leasing, le CMT, les mises à
    disposition et les cautions, dont les opérations ne se créent pas depuis cet écran. « Importation »
    n'est jamais proposé : c'est un simple motif de commission, pas un type d'opération.
12. Un type sans opération à valider n'a pas de carte ; si aucun encours ne correspond aux filtres,
    l'écran l'indique.
13. Seuls l'horizon, le sens et le type de transaction sont des filtres globaux ; ils alimentent les cartes
    et le tableau. Libellé / observation, N° de pièce, montant, période et motif sont propres au type ouvert et ne
    touchent que son tableau.
14. Le Récapitulatif retrouve, au retour d'un écran d'ajout ou d'édition, le type ouvert, les filtres, la
    page et le tri qu'il avait au départ ; la ligne éditée est surlignée si elle figure sur la page
    affichée.
15. Depuis le Récapitulatif d'une banque, l'ajout d'une opération présélectionne cette banque dans les
    écrans de création qui proposent le choix de la banque.
16. L'horizon est le même calcul partout : fin de mois = dernier jour du mois en cours ; fin de trimestre =
    dernier jour du trimestre civil en cours (31/03, 30/06, 30/09, 31/12). Il est recalculé à chaque
    consultation à partir de la date du jour. Le dernier jour d'un mois (ou d'un trimestre), l'horizon
    « fin de mois » (ou « fin de trimestre ») est donc ce jour même.
17. Le plan de trésorerie part du **solde actuel** de chaque banque (le même que sur la carte du tableau de
    bord) et ne compte que des opérations **non encore validées** : une opération validée est déjà dans le
    solde actuel. Les cartes du tableau de bord et le plan donnent donc le même solde prévu à l'horizon.
18. Un encours en retard de validation (date de référence aujourd'hui ou avant) est placé dans la colonne
    « À ce jour » et compté dans le solde dès aujourd'hui ; un encours postérieur à l'horizon n'est pas
    compté.
19. Le solde prévu est calculé jour par jour à partir de la date de référence de chaque encours ; le point
    bas est le premier jour où il atteint son minimum. La vue consolidée additionne les soldes, les
    facilités de caisse et les encours de toutes les banques, puis calcule son propre solde le plus bas.
20. Le besoin est −(solde au solde le plus bas + facilité de caisse) quand ce total est négatif,
    zéro sinon. Le verdict de l'écran Trésorerie prévisionnelle passe au rouge dès qu'il est positif pour une banque.
21. Le plan est un calcul de consultation : il n'enregistre rien et ne modifie aucune opération.
22. Les devises ne sont jamais additionnées ni converties : un total par devise, le dirham en premier. Sans
    banque, le plan présente un total en dirham vide.
23. Depuis la Trésorerie prévisionnelle, l'accès aux encours d'une banque ouvre toujours son rapprochement
    « En cours » (le mois en cours), sans demander la période, même s'il existe aussi une clôture
    provisoire. Les filtres de la trésorerie (horizon, type d'opération, dates de la période) sont repris
    par l'écran Récapitulatifs et y sont affichés.
24. Les filtres de l'écran (horizon, devise, banque ouverte, période) sont conservés dans
    l'adresse : le bouton « précédent » les retrouve, et ils sont rappelés en pastilles.
25. **Ancienneté d'un besoin** : chaque nuit à 03h00 (heure de Casablanca), G-Banque enregistre, pour chaque
    banque et pour chacun des deux horizons (fin de mois, fin de trimestre), son besoin du jour (zéro si
    elle est couverte). Une banque en besoin l'est « depuis » le premier jour enregistré après son dernier
    jour sans besoin ; sans historique, ou si elle n'était pas en besoin la veille, elle est « nouveau »
    le jour même. L'historique se constitue à partir de la première nuit suivant la mise en service : il ne
    se reconstitue pas dans le passé.

---

### 6. Droits d'accès

| Action | Admin système | Directeur Finance | Membre Finance |
|---|:---:|:---:|:---:|
| Consulter l'écran de sélection du rapprochement actif | ✅ | ✅ | ✅ |
| Consulter les écrans Récapitulatifs et Rapprochement | ✅ | ✅ | ✅ |
| Valider un encours (individuel ou en lot) | ✅ | ✅ | ✅ |
| Ajouter / Éditer une opération depuis le Récapitulatif | ✅ | ✅ | ✅ |
| Éditer une échéance de leasing ou de CMT | ✅ | ❌ | ❌ |
| Modifier une transaction validée (dates, libellé, observation, TVA — même si le rapprochement est clôturé définitivement ; montant et date d'émission seulement hors clôture définitive) | ✅ | ✅ | ✅ |
| Annuler une transaction validée (rapprochement non clôturé définitivement) | ✅ | ✅ | ✅ |
| Télécharger un récapitulatif ou un récapitulatif général détaillé (PDF) | ✅ | ✅ | ✅ |
| Choisir l'horizon (fin de mois / fin de trimestre) du tableau de bord, du Récapitulatif et des rapports | ✅ | ✅ | ✅ |
| Consulter la Trésorerie prévisionnelle et exporter son plan (PDF) | ✅ | ✅ | ✅ |

> **Statut piloté par la transaction** : aucun statut ne se change à la main, quel que soit le profil. L'opération devient payée (réglée) par sa validation et redevient prévue (en cours) uniquement par l'annulation de sa transaction — voir chapitre 31.

Hors édition des échéances de leasing et de CMT, aucune action de ce module n'est réservée à un rôle en
particulier au-delà de l'appartenance au département Finance (ou `SYSTEM_ADMIN`, qui a un accès
transversal à tous les départements).

---

### 7. Audit

La validation d'un encours (individuelle ou en lot), la modification d'une transaction et son
annulation depuis l'écran Rapprochement sont historisées avec l'auteur et la date — voir le module
source de chaque type d'opération pour le détail de ce qui est tracé. La consultation seule
(écrans Récapitulatifs et Rapprochement, téléchargement PDF) n'est pas historisée.

---

### 8. Logs

Les traitements suivants produisent un événement utile au diagnostic :
- une validation en lot dont au moins une opération échoue (aucune n'est alors validée) ;
- une tentative de validation, de modification ou d'annulation refusée parce que le rapprochement
  concerné n'est plus dans un statut qui l'autorise.

---

### 9. Dépendances fonctionnelles

| Module | Nature de la dépendance |
|---|---|
| **Rapprochement** | Chaque validation d'encours crée une transaction rattachée à la période affichée ; l'écran Rapprochement de cet espace de travail est la même donnée que le détail d'un rapprochement. |
| **Transactions** | Les transactions issues d'une validation sont consultables, corrigeables et annulables selon les règles de ce module. |
| **Comptes bancaires** | Point d'entrée de l'espace de travail (carte d'une banque sur le tableau de bord) ; solde et facilité de caisse affichés dans l'en-tête contextuel et dans le récapitulatif général détaillé. |
| **Leasing, CMT, Chèque, LCN, Virement, Virement international, Mise à disposition, Prélèvement, Préfinancement, Factoring, Droits constatés, Décomptes, Commission, Agios, Frais bancaires, Impôts et taxes, Restitution, Provision, Opérations erronées, Impayées** | Chacun produit les encours affichés sous sa carte, porte les règles de contrôle propres à son type d'opération, et fournit les écrans de création et de modification ouverts par Ajouter / Éditer. |

---

Enfin, deux modules transversaux ne portent aucune donnée métier propre mais servent l'ensemble de l'application : la traçabilité des opérations sensibles, et la diffusion d'informations et d'alertes à tous les utilisateurs.

# Transverse

---

<a id="chap32"></a>

## Chapitre 32 — Module Logs


> Source de vérité métier pour le module Logs (journal d'audit applicatif).

---

### 1. Périmètre du module

Ce module donne accès, en lecture, à l'historique de toutes les opérations sensibles (création,
modification, suppression) réalisées sur les données métier de G-Banque, tous modules confondus. Il
ne modifie aucune donnée métier lui-même : il consulte l'historique déjà constitué par chaque module
lors de ses propres opérations.

---

### 2. Définitions métier

**Journal d'audit** : ensemble des événements historisés, un événement par opération sensible
réalisée sur une donnée métier (qui, quoi, quand, sur quelle entité).

**Entrée de journal** : un événement individuel — date et heure, utilisateur à l'origine de
l'opération, type d'opération (création, modification, suppression), notion métier concernée et son
identifiant.

**Détail champ-par-champ** : pour une entrée de journal donnée, la liste des champs modifiés avec leur
valeur avant et après, disponible à la demande.

---

### 3. Règles métier

1. Chaque opération sensible (création, modification, suppression) réalisée sur une donnée métier
   auditée, dans n'importe quel module de G-Banque, produit une entrée de journal.
2. L'utilisateur enregistré sur une entrée est celui qui a déclenché l'opération ; pour les
   traitements automatiques (batch), c'est le traitement lui-même qui est enregistré comme auteur.
3. Une entrée de journal peut être recherchée par utilisateur, type d'opération, notion métier
   concernée et période.
4. Le détail champ-par-champ (valeurs avant/après) d'une entrée est consultable à la demande, sans
   être chargé systématiquement avec la liste.
5. Seuls les champs réellement modifiés apparaissent dans le détail. Un champ qui n'existait pas
   avant l'opération (création) ou qui n'existe plus après (suppression) est présenté sans valeur.
6. Lorsque le champ modifié désigne une autre notion métier (par exemple la banque ou le marché
   rattaché à une opération), le détail affiche l'identifiant de la notion désignée suivi de son
   libellé — par exemple « 7 — BMCE ». L'identifiant est toujours affiché : c'est la seule valeur
   qui reste exacte si la notion a été renommée ou supprimée depuis. Une notion qui ne porte aucun
   libellé textuel (le rapprochement, par exemple) n'est identifiée que par son identifiant.
7. Les listes rattachées à une notion (par exemple l'ensemble des transactions d'un compte)
   n'apparaissent pas dans le détail : leur modification est journalisée sur la notion qui porte
   effectivement le changement.
8. Une entrée de journal peut être supprimée manuellement. Cette suppression n'est, à ce jour, pas
   elle-même historisée dans le journal.

---

### 4. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter le journal d'audit (liste, détail, noms d'entités) | Administrateur système uniquement |
| Supprimer une entrée de journal | Administrateur système uniquement |

---

### 5. Audit

Ce module est le point de consultation de l'audit des autres modules — il n'audite pas ses propres
opérations. La suppression d'une entrée de journal n'est donc pas elle-même tracée.

---

### 6. Logs

Ce module ne produit pas d'événement journalisé technique propre au-delà de ce qu'il consulte.

---

### 7. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Tous les modules métier** | Chaque création, modification ou suppression auditée dans un module alimente le journal consulté ici. |
| **Utilisateurs** | Les noms d'utilisateurs affichés dans le journal proviennent du module Utilisateurs. |

---

<a id="chap33"></a>

## Chapitre 33 — Module Notifications


> Source de vérité métier pour le module Notifications.

---

### 1. Périmètre du module

Ce module diffuse des notifications applicatives à l'ensemble des utilisateurs de G-Banque :
informations générales déclenchées manuellement par un administrateur, et alertes automatiques
d'échéance à venir générées par les traitements automatiques des modules Leasing, Crédit Moyen Terme
et Lignes Fonctionnelles.

---

### 2. Définitions métier

**Notification** : message diffusé à tous les utilisateurs, composé d'un titre, d'un contenu et d'un
type (Information, Avertissement, Alerte, Succès), horodaté à sa création.

**Statut lu/non-lu** : propre à chaque utilisateur — une même notification peut être lue par un
utilisateur et non lue par un autre.

**Type** : nature de la notification, l'un des suivants :
- **INFO** : information générale.
- **AVERTISSEMENT** : signal à surveiller (ex. échéance approchant, planifier une action).
- **ALERTE** : action requise rapidement (ex. échéance imminente).
- **SUCCES** : confirmation d'un traitement réussi.

---

### 3. Règles métier

1. Une notification est visible par tous les utilisateurs dès sa création.
2. Le statut lu/non-lu est individuel : marquer une notification comme lue ne l'affecte que pour
   l'utilisateur qui l'a fait.
3. Une notification peut être créée manuellement par un administrateur système (diffusion
   d'information générale), ou automatiquement par les traitements hebdomadaires de suivi des
   échéances (Leasing, Crédit Moyen Terme, Lignes Fonctionnelles générales et spécifiques) lorsqu'une
   échéance approche des seuils d'alerte configurés.
4. Le nombre de notifications non lues est affiché en continu dans la barre de navigation.

---

### 4. Droits d'accès

| Action | Qui peut faire |
|--------|----------------|
| Consulter / marquer comme lues ses propres notifications | Tout utilisateur authentifié |
| Déclencher manuellement une notification publique | Administrateur système uniquement |

---

### 5. Audit

Toute notification diffusée (manuelle ou automatique) est historisée : auteur (ou traitement
automatique à l'origine), date et contenu restent consultables ultérieurement. Le statut lu/non-lu
propre à chaque utilisateur est également historisé depuis le 16/07/2026 (auteur, date, valeur
avant/après) — cette information n'étant dérivable d'aucune autre donnée, sa perte serait
irrécupérable, contrairement à une donnée recalculée.

---

### 6. Logs

La diffusion d'une notification (manuelle ou automatique) génère un événement journalisé, utile au
diagnostic.

---

### 7. Dépendances fonctionnelles entre modules

| Module | Nature de la dépendance |
|--------|------------------------|
| **Leasing** | Le traitement hebdomadaire de suivi des échéances de main levée déclenche des notifications automatiques. |
| **Crédit Moyen Terme (CMT)** | Idem, pour les échéances de main levée CMT. |
| **Lignes Fonctionnelles** | Le traitement hebdomadaire de suivi des expirations (générales et spécifiques) déclenche des notifications automatiques, selon les seuils configurés (`docs/guide-utilisateur/admin.md`, section "Configuration Lignes Fonctionnelles"). |
| **Utilisateurs** | Chaque notification a un statut lu/non-lu propre à chaque utilisateur. |

---

---

<a id="chap34"></a>
## Chapitre 34 — Exports PDF et Excel (charte commune)

Depuis le 02/12/2026, tous les documents produits par G-Banque suivent **une seule charte**, et toutes les listes
s'exportent de la même façon.

### Charte des documents

- Fond blanc, texte noir ; chaque cellule de tableau, en-têtes compris, est entourée d'une bordure normale gris foncé (PDF et
  Excel) ; en-têtes de colonnes en gras noir ; ligne de total en gras sous un double filet. **Aucun aplat de couleur** (ni bandeau bleu, ni case remplie).
- Le **vert** et le **rouge** ne colorent que du texte : un montant porteur d'un sens (vert : crédit, déblocage,
  encaissement, disponible ou reste positif ; rouge : débit, remboursement, décaissement, prélèvement, charge, reste
  négatif) et un statut (vert : payé, réglé, actif, terminé, en cours de validité ; rouge : prévu, en cours, archivé,
  expiré, clôturé selon le module). Un montant sans sens particulier (montant d'un marché, plafond, total d'une
  colonne) reste noir.
- Une valeur absente s'affiche « — » en gris.
- En-tête et pied de page Staport sur chaque page, avec « Page n sur N » (le total de pages est exact).
- Un total n'est jamais imprimé seul en haut d'une page : il reste avec la dernière ligne de son tableau ; s'il passe à
  la page suivante, la dernière ligne et les en-têtes de colonnes l'accompagnent.

### Export d'une liste

Chaque liste propose **un seul bouton « Exporter »** : l'utilisateur choisit le format (**PDF** ou **Excel**) et les
colonnes (toutes cochées à l'ouverture, au moins une). Le fichier contient toutes les lignes correspondant aux filtres
de l'écran (pas seulement la page affichée), un rappel des filtres et une ligne de total sous chaque colonne de
montants (sauf un montant répété d'une ligne à l'autre, comme le plafond d'un organisme de leasing).

Le fichier **Excel** garde des montants numériques (additionnables) et de vraies dates (triables) ; la ligne d'en-tête
reste figée au défilement, chaque colonne a un filtre, la largeur des colonnes est bornée (le texte long passe à la
ligne) et l'impression tient sur une page en largeur.

**Moyens de paiement** (chèques, LCN, virements, virements internationaux, mises à disposition et leurs récapitulatifs, ainsi que les prélèvements) : l'export est toujours regroupé par banque de Staport (celle qui paie au décaissement, celle qui encaisse à l'encaissement), un tableau par banque dans le PDF et une feuille par banque dans l'Excel, lignes classées par date d'émission croissante, un total par banque et pas de total général. Les lignes sans banque sont réunies en dernier sous « Banque non renseignée ».

Listes concernées : chèques, LCN, virements, virements internationaux, mises à disposition, récapitulatifs des moyens de
paiement, prélèvements, historique des transactions, transactions d'une banque (rapprochement en cours), marchés,
décomptes, préfinancements, droits constatés, factoring, impayées, impôts et taxes (et TVA sur cautions), opérations
erronées, provisions, restitutions, frais bancaires, commissions (et commissions sur cautions), agios, crédits moyen terme
(actifs, en attente de main levée, archivés), lignes fonctionnelles générales et spécifiques (encours et archivées),
natures de lignes fonctionnelles, organismes de leasing, contrats cadres, contrats de leasing (actifs, en attente de
main levée, archivés), crédits spot, déblocages et remboursements de crédit spot, cautions (Excel).

### Documents à mise en page propre

Ces documents gardent leur structure métier et appliquent la charte : état des cautions (PDF regroupé par banque et
nature), dossier d'un marché et PDF global des marchés actifs, tableaux d'amortissement (CMT, leasing), récapitulatifs
et plan de trésorerie, rapport de rapprochement, document interne des demandes de caution, modèle Excel d'import
des demandes de caution.
