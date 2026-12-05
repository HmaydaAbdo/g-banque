# Design Patterns

> Les Design Patterns sont utilisés uniquement lorsqu'ils simplifient réellement le code. Ils ne sont jamais introduits par anticipation.

---

# Principes

* Ne jamais introduire un Design Pattern sans besoin réel.
* Préférer la solution la plus simple qui respecte les conventions du projet.
* Lorsqu'un pattern devient pertinent, l'utiliser de manière complète et cohérente.
* Ne jamais mélanger plusieurs patterns pour résoudre un même problème.
* Toujours privilégier la lisibilité.

---

# Strategy

À utiliser lorsque plusieurs algorithmes réalisent la même opération.

lorsqu'une Strategy rend le code plus extensible.

---

# Factory

À utiliser lorsqu'un objet ou un service doit être créé selon un type métier.

La Factory centralise le choix de l'implémentation.

---

# Template Method

À utiliser lorsque plusieurs traitements suivent les mêmes étapes avec seulement quelques variations.

Les étapes communes restent dans la classe abstraite.

---

# Observer / Event

À utiliser lorsqu'un traitement doit déclencher plusieurs actions indépendantes.

Privilégier les événements Spring plutôt que les appels directs lorsque les traitements sont indépendants.

---

# Decorator

À utiliser pour ajouter un comportement sans modifier l'implémentation existante.
---

# Adapter

À utiliser pour intégrer un système externe sans propager son API dans le domaine métier.

---

# Specification

Toutes les recherches filtrables utilisent le pattern Specification.

---

# Builder

À utiliser pour les objets complexes comportant de nombreux paramètres optionnels.

Éviter les constructeurs de grande taille.

---

# Exports PDF et Excel

* **Une liste s'exporte toujours par le moteur commun** (`reports/export`) : le module déclare le catalogue ordonné de
  ses colonnes (`ColonneExport` : texte, centre, date, montant, montant porteur d'un sens, statut) et une méthode
  `exporter(critères, FormatExport, colonnes)` qui charge les lignes filtrées et appelle `TableauExportService`. Le
  contrôleur expose `/export/pdf` et `/export/excel` (paramètre `colonnes` répétable) avec la même autorisation.
  Aucun module ne met en forme lui-même un tableau PDF ou Excel de liste.
* **Les listes de moyens de paiement et des prélèvements** construisent leur export par `ColonnesMoyenPaiement.parBanque` (lignes chargées
  par date d'émission croissante) : un tableau par banque, jamais de regroupement refait dans un module.
* **Un document à mise en page propre** (dossier, récapitulatif, tableau d'amortissement…) utilise la **charte commune**
  (`reports/charte/Charte` pour le PDF, `CharteExcel` pour l'Excel) : cellules entourées d'une bordure normale gris foncé (`Charte.BORDURE`), jamais de couleur de fond ; vert / rouge
  (`Charte.Ton`) réservés au texte d'un montant porteur d'un sens ou d'un statut ; total sous double filet, ajouté par
  `Charte.ajouterAvecTotal` pour qu'il ne soit jamais seul en haut d'une page.
* Les textes passent par `Charte.lisible` : les polices standard du PDF n'ont pas certains caractères (« → », « − »).

# Patterns interdits

Ne jamais introduire un Design Pattern :

* par anticipation ;
* pour un simple CRUD ;
* lorsqu'une classe suffit ;
* pour "faire du SOLID".

Le pattern doit toujours simplifier le code.

---

# Principes

* KISS avant tout.
* YAGNI avant tout.
* Le meilleur Design Pattern est celui qui supprime la complexité, pas celui qui en ajoute.