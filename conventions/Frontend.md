# Frontend

> Conventions Angular applicables à tout le frontend.

## Technologies

Le frontend est développé avec :

* Angular 17+
* Standalone Components
* PrimeNG
* RxJS

Toute nouvelle fonctionnalité doit respecter cette stack.

---

# Architecture

Le frontend est organisé par domaines métier.

Exemple :

```text
portail/
├── banque/
├── caution/
├── cmt/
├── leasing/
├── rapprochement/
└── ...
```

L'organisation doit refléter les domaines du backend.

Ne jamais créer un dossier technique regroupant plusieurs domaines.

---

# Composants

* Tous les composants sont Standalone.
* Un composant possède une seule responsabilité.
* Les composants contiennent uniquement la logique de présentation.
* Toute logique métier appartient à un Service.

---

# Injection de dépendances

Toujours utiliser :

```ts
inject()
```

Ne jamais utiliser l'injection par constructeur.

Exemple :

```ts
private readonly banqueService = inject(BanqueService);
```

---

# Services

Les Services :

* centralisent les appels HTTP ;
* portent la logique applicative côté frontend ;
* sont l'unique accès au backend.

Un composant ne fait jamais d'appel HTTP directement.

---

# Reactive Forms

Utiliser exclusivement Reactive Forms.

Interdictions :

* ngModel
* Template Driven Forms

## Champs montant

La molette de la souris ne modifie jamais un montant : `shared/saisie/molette-champs-numeriques` retire le focus d’un `<input type="number">` actif avant que le navigateur n’ajoute ou ne retire un pas. La règle est branchée une seule fois (`app.config.ts`) et vaut pour tous les écrans : ne pas la réécrire par composant.

---

# Templates

Utiliser exclusivement le nouveau Control Flow Angular.

Autorisé :

```html
@if (...)

@for (...)

@switch (...)
```

Interdit :

```html
*ngIf

*ngFor

*ngSwitch
```

---

# Gestion de l'état

Utiliser :

* propriétés de classe ;
* RxJS ;
* BehaviorSubject lorsque nécessaire.

Ne pas utiliser Angular Signals.

---

# Lazy Loading

Toute nouvelle page utilise :

* loadComponent
* loadChildren

Ne jamais importer directement une page dans les routes.

Cela vaut aussi pour les pages d'entrée (vitrine, connexion, coquille du portail) : seul l'`AppComponent` est chargé au démarrage. Les animations Angular se déclarent avec `provideAnimationsAsync()` (jamais `provideAnimations()`), pour que leur code ne pèse pas dans le chargement initial.

Budget du chargement initial (`angular.json`) : avertissement à 1 Mo, erreur à 3 Mo. Le CSS global (thème PrimeNG, PrimeFlex, icônes, `styles.scss`, ~550 ko non compressés) en représente plus de la moitié ; le JavaScript initial est ~430 ko (Angular, PrimeNG utilisé par la page d'accueil). Mesure du 10/10/2026 : 0,99 Mo (164 ko transférés).

---

# Gestion des erreurs

Toutes les erreurs HTTP sont gérées par l'intercepteur global.

Les composants :

* ne montrent jamais les erreurs HTTP ;
* ne créent jamais de Toast d'erreur.

Un callback `error` est autorisé uniquement pour :

* arrêter un loading ;
* remettre un formulaire dans un état cohérent ;
* effectuer un traitement local.

---

# Notifications

Les messages de succès sont gérés localement.

Les messages d'erreur sont gérés uniquement par l'intercepteur HTTP.

---

# RBAC

Les autorisations proviennent du JWT.

Les guards utilisent :

* systemAdminGuard
* departmentGuard()

Les éléments de navigation utilisent :

```ts
requiredAuthority
```

Toute nouvelle fonctionnalité définit explicitement ses autorisations.

---

# Sécurité

Ne jamais construire du HTML contenant une donnée utilisateur.

Interdiction :

```ts
`<strong>${username}</strong>`
```

Utiliser un template Angular lorsque du contenu formaté est nécessaire.

---

# Design System

Toutes les couleurs, espacements et tailles proviennent des Design Tokens.

Utiliser :

```scss
var(--...)
```

Ne jamais écrire directement :

* couleurs hexadécimales ;
* tailles ;
* espacements ;
* rayons ;
* ombres

lorsqu'un token existe déjà.

Si un token manque, l'ajouter dans `_tokens.scss`.

## Budget de style par composant

* Budget `anyComponentStyle` (`angular.json`) : avertissement à 6 ko, erreur à 10 ko. Le seuil de 6 ko couvre la page vitrine (`landing`, ~5 ko de styles propres, entièrement utilisés).
* Un composant qui dépasse 6 ko est d'abord allégé : styles morts supprimés, règles communes déplacées dans `styles.scss` ou les tokens. On ne relève le seuil qu'avec une justification écrite ici.
* Aucun nouvel avertissement de build n'est introduit. Les avertissements existants sont suivis dans un ticket Jira (projet GBAN) jusqu'à leur correction (objectif : build sans avertissement).

---

# Communication avec le backend

Le frontend consomme uniquement les DTO exposés par l'API.

Ne jamais dépendre :

* des entités JPA ;
* des structures internes du backend.

Toute évolution d'un contrat API doit être répercutée sur le frontend.

---

# Documentation

Après toute évolution d'un module frontend, mettre à jour la documentation concernée.

Voir :

* docs/modules/
* docs/direction/
* docs/guide-utilisateur/

---

# Principes

* Architecture par domaine métier.
* Composants Standalone.
* inject() uniquement.
* Reactive Forms uniquement.
* Nouveau Control Flow Angular uniquement.
* Pas de Signals.
* Les Services centralisent les appels HTTP.
* Les composants restent centrés sur la présentation.
* Les erreurs HTTP sont gérées de manière centralisée.
* Toute nouvelle route est chargée en Lazy Loading.
* Les autorisations sont explicites.
* Les Design Tokens sont la source de vérité du style.
* Le frontend reste synchronisé avec les contrats du backend.
* Toute fonctionnalité est documentée.
* Aucun code mort ne doit être conservé.
* Toute nouvelle fonctionnalité CRUD doit fournir une expérience utilisateur complète : liste paginée et triable, recherche, filtres si disponibles, création, consultation, modification, suppression (si autorisée), validations, gestion des erreurs, états de chargement et messages de succès.
---

# Référence UI/UX : ERP RH

Le projet ERP RH (`rh-erp-frontend`) est la **référence de style et d'ergonomie** du frontend G-Banque : mêmes tokens, mêmes motifs d'écran, même vocabulaire visuel. Toute page créée ou retouchée l'adopte ; les pages existantes migrent au fil des modifications (jamais de refonte massive sans ticket).

**Exception assumée : les Demandes de caution** (décision HMAYDA du 05/12/2026). La liste des demandes, l'assistant d'import et la fiche d'une demande suivent le style « Apple-esque / Linear-tier » (skill `high-end-visual-design`) à la place de la référence ERP RH. Ce style est défini une seule fois dans `src/styles/_demandes-caution.scss`, sous la classe `.dc-pro` posée sur la racine de chaque page concernée (et `.dc-fiche` pour la fenêtre de la fiche, ajoutée à `<body>`) : conteneurs « double-bezel » (classe `.dc-bezel` : cœur et coque fine), filets à la place des bordures grises, ombres très diffusées, boutons en pilule (`.dc-bouton`, `.dc-secondaire`) qui gardent les couleurs de l'application : le bleu des boutons PrimeNG pour l'action principale et les états actifs, jamais de noir (précision HMAYDA du 05/12/2026), onglets en contrôle segmenté, petit badge au-dessus des titres (`.dc-surtitre`), transitions à ressort sur `transform` et `opacity` seulement, entrée des blocs en fondu montant (désactivée si l'utilisateur réduit les animations). Il ne repose que sur les tokens, donc suit le thème sombre ; les seules règles sombres propres corrigent les textes que le portail force (texte blanc des pilules bleues, en-têtes de tableau). Les boutons icône des lignes restent plats et ronds (« Boutons d'action de ligne »). Étendre ce style à un autre module demande une nouvelle décision.

## Pages de liste

* En-tête : titre (fil d'Ariane) suivi du **nombre d'éléments**, boutons d'action à droite. Un seul bouton primaire ; les exports passent par **un seul bouton « Exporter »**, le composant commun `app-export-liste` (format PDF ou Excel, choix des colonnes, info-bulle optionnelle) : jamais de bouton « Exporter PDF » ni de panneau d'export propre à un écran. Le catalogue des colonnes (`*-colonnes-export.ts`) reprend les clés du catalogue backend.
* Filtres : une seule barre. Le bouton « Réinitialiser » n'apparaît **que si un filtre est posé**. Aucune icône décorative sur une liste déroulante.
* Tableau : lignes horizontales seulement (pas de grille), en-têtes en petites capitales teintées, survol de ligne teinté.
* Montants : alignés à droite, chiffres de largeur fixe (`tabular-nums`), **unité dans l'en-tête** (jamais répétée dans chaque cellule) ; valeur absente = « — ».
* Statut : `p-tag` avec sévérité. Pas d'étiquette technique (« Auto »…) : l'explication d'une donnée non modifiable passe par une infobulle.

* États du tableau : une liste affiche toujours ses **quatre états** (chargement, vide, erreur, rempli). Les gabarits PrimeNG 17 s'écrivent `pTemplate="emptymessage"` et `pTemplate="loadingbody"` **en minuscules** : `emptyMessage` est silencieusement ignoré et la liste vide reste blanche. Un test de spec de chaque nouvelle liste vérifie que le message de liste vide s'affiche.
* Formulaires : un champ date se choisit dans le calendrier (`p-calendar`) ; une date de fin reçoit `[minDate]` et `[defaultDate]` de la date de début. Sous chaque champ non évident, une aide courte (`small.text-color-secondary`) remplacée par le message d'erreur quand le champ est invalide.

## Thème et navigation

* Le **mode clair est le thème par défaut** ; le mode sombre n'est activé que par le choix explicite de l'utilisateur (conservé dans `localStorage`). Le thème du système d'exploitation n'est jamais pris en compte (`ThemeService`).
* Les modules de **financement** (Lignes fonctionnelles, Crédits Moyen Terme, Leasing, Crédit spot) sont des rubriques de **premier niveau** de la barre latérale, regroupées ensemble.
* Une liste qui distingue des états (actif / archivé) n'a **qu'une entrée de menu** et un **filtre de statut** dont la valeur par défaut est l'état courant (« Actif ») ; « Réinitialiser » rétablit ce défaut et n'apparaît que si un filtre s'en écarte.

## Vérification visuelle d'un écran

Un écran créé ou retouché n'est terminé qu'après une vérification **dans le navigateur**, sur de vraies données :

* les quatre états du tableau (chargement, vide, rempli, erreur) et les messages de validation du formulaire ;
* largeur de bureau **et** largeur étroite (la colonne Actions reste atteignable) ;
* thème clair **et** sombre ;
* le parcours complet (création → liste → modification → action de statut) et les exports (type et taille de fichier) ;
* la console du navigateur sans erreur nouvelle.

Un motif copié depuis une page existante est vérifié avant d'être reproduit : copier un motif, c'est aussi copier ses défauts.

## Boutons d'action de ligne

* Boutons **plats et ronds**, toujours centrés dans la colonne Actions (un ou plusieurs) : `pButton [rounded]="true" [text]="true"` avec la sévérité sémantique (`secondary` neutre, `success` valider, `danger` supprimer). Jamais `outlined`.
* Chaque bouton icône porte un `pTooltip` **et** un `aria-label`.
* Une action **non utilisable n'est pas affichée** (pas de bouton grisé) ; la raison est donnée par le statut ou une étiquette. Cette règle complète le contrôle du backend, qui reste l'autorité.
* Pas de `ngModel` dans une ligne de tableau : un changement d'état se fait par un bouton d'action, pas par un `p-inputSwitch`.
* N'utiliser que des icônes qui existent dans la version de PrimeIcons installée (vérifié par un test de spec).

## Où vit le style

* Les tokens (`_tokens.scss`) sont la seule source de couleurs, espacements, rayons.
* Un style de tableau propre à une page reste dans ses `styles` de composant tant qu'une seule page l'utilise (budget `anyComponentStyle`). Dès que deux pages de liste partagent la même règle, elle est déplacée dans `styles.scss` (classe commune) — jamais copiée.
