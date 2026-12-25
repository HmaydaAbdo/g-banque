# G-Banque — Synthèse direction

Ce document est la synthèse direction complète de G-Banque, le système de gestion et de suivi des
opérations bancaires internes de Staport. Il consolide en un seul récit les notes de valeur de
chaque module de l'application, organisées pour montrer comment G-Banque construit, module après
module, une maîtrise complète des opérations bancaires de l'entreprise — des accès qui la
protègent jusqu'aux rapports qui l'éclairent.

---

## Sommaire

**Socle d'accès**
- [Chapitre 1 — Authentification](#chapitre-1--authentification)
- [Chapitre 2 — Gestion des départements](#chapitre-2--gestion-des-départements)
- [Chapitre 3 — Gestion des utilisateurs](#chapitre-3--gestion-des-utilisateurs)

**Comptes bancaires**
- [Chapitre 4 — Comptes bancaires](#chapitre-4--comptes-bancaires)

**Produits financiers rattachés au compte**
- [Chapitre 5 — Crédit Moyen Terme (CMT)](#chapitre-5--crédit-moyen-terme-cmt)
- [Chapitre 6 — Lignes Fonctionnelles](#chapitre-6--lignes-fonctionnelles)
- [Chapitre 7 — Leasing](#chapitre-7--leasing)

**Marchés et satellites**
- [Chapitre 8 — Marchés](#chapitre-8--marchés)
- [Chapitre 9 — Caution](#chapitre-9--caution)
- [Chapitre 10 — Décomptes](#chapitre-10--décomptes)
- [Chapitre 11 — Préfinancements](#chapitre-11--préfinancements)
- [Chapitre 12 — Factoring](#chapitre-12--factoring)
- [Chapitre 13 — Droits Constatés](#chapitre-13--droits-constatés)
- [Chapitre 13 bis — Crédit spot](#chapitre-13-bis--crédit-spot)

**Moyens de paiement**
- [Chapitre 14 — Chèques](#chapitre-14--chèques)
- [Chapitre 15 — LCN](#chapitre-15--lcn)
- [Chapitre 16 — Virements](#chapitre-16--virements)
- [Chapitre 17 — Virements Internationaux](#chapitre-17--virements-internationaux)
- [Chapitre 18 — Mises à Disposition](#chapitre-18--mises-à-disposition)
- [Chapitre 19 — Recap Encaissement / Recap Décaissement](#chapitre-19--recap-encaissement--recap-décaissement)
- [Chapitre 20 — Prélèvements](#chapitre-20--prélèvements)

**Transactions**
- [Chapitre 21 — Transactions](#chapitre-21--transactions)

**Charges appliquées**
- [Chapitre 22 — Frais bancaires](#chapitre-22--frais-bancaires)
- [Chapitre 23 — Agios bancaires](#chapitre-23--agios-bancaires)
- [Chapitre 24 — Impôts et Taxes](#chapitre-24--impôts-et-taxes)
- [Chapitre 25 — Commissions bancaires](#chapitre-25--commissions-bancaires)

**Anomalies**
- [Chapitre 26 — Impayées](#chapitre-26--impayées)
- [Chapitre 27 — Opérations Erronées](#chapitre-27--opérations-erronées)
- [Chapitre 28 — Provision](#chapitre-28--provision)
- [Chapitre 29 — Restitution](#chapitre-29--restitution)

**Rapprochement**
- [Chapitre 30 — Rapprochement](#chapitre-30--rapprochement)

**États des encours / Récapitulatif**
- [Chapitre 31 — États des encours et Récapitulatif](#chapitre-31--états-des-encours-et-récapitulatif)

**Transverse**
- [Chapitre 32 — Logs](#chapitre-32--logs)
- [Chapitre 33 — Notifications](#chapitre-33--notifications)
- [Chapitre 34 — Exports PDF et Excel](#chapitre-34--exports-pdf-et-excel)

---

## Chapitre 1 — Authentification

### Ce que ce module résout

G-Banque centralise et protège l'accès à l'ensemble des données financières de Staport derrière un
point d'entrée unique et sécurisé. Chaque collaborateur est identifié, chaque accès est contrôlé
selon son profil, et chaque action réalisée dans l'application est tracée — un socle de confiance
indispensable pour un système qui pilote les comptes bancaires, les crédits et les paiements de
l'entreprise.

### Ce que le système apporte

- **Contrôle d'accès automatique par profil** : chaque collaborateur ne voit que ce que son profil
  autorise  . Périmètre protégé : l'intégralité de
  G-Banque, aucune page accessible sans authentification.
- **Révocation effective** : un accès peut être désactivé en quelques secondes depuis l'interface
  (départ, changement de poste) ; la session encore ouverte du collaborateur se ferme d'elle-même
  dans les 15 minutes, et un changement de droits s'applique dans le même délai, sans reconnexion.
- **Sessions protégées contre le vol** : les titres de connexion sont inaccessibles aux pages web
  (une faille ou un script malveillant ne peut pas les dérober), renouvelés toutes les 15 minutes,
  et toute tentative de réutilisation d'un titre copié ferme immédiatement la session. Les sessions
  sont limitées à une journée de travail (8 heures) et la déconnexion les ferme réellement côté
  serveur — un niveau de protection aligné sur les recommandations de sécurité (OWASP) pour une
  application financière.
- **Traçabilité complète** : chaque action réalisée dans G-Banque est associée à un utilisateur
  identifié, consultable à tout moment — élimine l'impossibilité de savoir qui a modifié une donnée
  en cas de litige.
- **Profils et droits** : administrateur système (transversal) et profils métier organisés par
  département, avec deux rôles cumulables par département (Membre, Directeur).

## Chapitre 2 — Gestion des départements

### Ce que ce module résout

La structure organisationnelle de Staport évolue avec le temps : nouvelles fonctions,
réorganisations, création de pôles. G-Banque rend cette structure entièrement pilotable depuis
l'interface d'administration, sans aucune intervention technique — les droits d'accès de chaque
collaborateur suivent automatiquement l'organisation réelle de l'entreprise.

### Ce que le système apporte

- **Création en autonomie** : ajouter un département  prend moins d'une minute depuis l'interface.
- **Droits automatiquement liés à l'organisation** : dès qu'un collaborateur est rattaché à un
  département, ses droits sont configurés selon son rôle (Membre  ou Directeur ) 
- **Aucune limite** : le nombre de départements n'est pas limité ; la structure organisationnelle
  reste entièrement modifiable depuis l'administration, réservée à l'administrateur système.

## Chapitre 3 — Gestion des utilisateurs

### Ce que ce module résout

G-Banque donne à l'administrateur système un contrôle complet et instantané sur les accès de
chaque collaborateur de Staport, directement depuis l'interface — création de compte, attribution
de droits, désactivation en cas de départ, sans passer par une intervention IT séparée.

### Ce que le système apporte

- **Contrôle total en temps réel** : modification des droits d'un collaborateur en quelques
  secondes ; désactivation immédiate et visible d'un compte au départ de l'entreprise — élimine
  tout accès conservé après un départ ou un changement de poste, sans dépendre de l'équipe IT.
- **Sécurité par défaut** : tout nouveau compte est créé sans aucun droit d'accès, à accorder
  explicitement — élimine le risque qu'un nouveau collaborateur accède par inadvertance à des
  données sensibles.
- **Traçabilité complète** : chaque création, modification, activation ou désactivation de compte
  est historisée avec auteur et horodatage — élimine l'impossibilité de savoir qui avait accès à
  quoi en cas de litige.
- **Couverture** : tous les collaborateurs ayant accès à G-Banque, gérés par l'administrateur
  système uniquement.

---

Une fois les accès sécurisés et la structure organisationnelle de Staport pilotable depuis
l'application, G-Banque peut s'appuyer sur cette base de confiance pour donner à l'équipe Finance
une vue fiable et consolidée de l'ensemble des comptes bancaires de l'entreprise.

---

## Chapitre 4 — Comptes bancaires

### Ce que ce module résout

G-Banque centralise l'ensemble des comptes bancaires de Staport en un seul endroit et offre à
l'équipe Finance une vue consolidée et en temps réel de leur situation, sans avoir à consulter
chaque banque séparément.

### Ce que le système apporte

- **Risque de liquidité lisible d'un coup d'œil** : chaque carte de banque montre, aujourd'hui et à l'horizon
  choisi, la part de la facilité de caisse consommée et distingue le besoin couvert par la facilité de celui qui la
  dépasse — la direction voit immédiatement quelle banque approche de son plafond.
- **Du chiffre à l'opération en un clic** : depuis chaque carte de banque, un clic sur les encours entrées ou
  sorties ouvre la frise des opérations qui les composent, rangées par période, par sens et par source — la
  direction comprend d'où vient un montant sans quitter le tableau de bord.
- **Vue consolidée instantanée** : le tableau de bord Finance affiche en un seul écran la situation
  de tous les comptes bancaires actifs (solde actuel , plafond de facilité de caisse utilisé, effets et virements
  échus à venir).
- **Synchronisation FunPaiement en un clic** : la récupération des données depuis le système de
  paiement externe se déclenche depuis le tableau de bord, sans intervention technique — élimine
  la double saisie entre les deux systèmes.
- **Récapitulatif PDF** : téléchargeable à tout moment, global (toutes banques) ou par banque, sans
  préparation manuelle.
- **Traçabilité et garde-fous** : toute création ou modification de compte est auditée (auteur,
  horodatage) ; la suppression d'un compte est bloquée tant que son solde n'est pas nul ou que des
  transactions restent en attente — élimine la suppression accidentelle d'un compte encore actif.
- **Module central** : tous les autres modules se réfèrent aux comptes définis ici, garantissant une seule source de vérité pour
  l'état réel des comptes en cours de journée.

### Portefeuille bancaire actuel

G-Banque centralise aujourd'hui **7 comptes bancaires actifs**, répartis sur 7 établissements
différents, chacun rattaché à une agence identifiée et suivi en temps réel.

| Banque | Agence | Devise |
|---|---|---|
| AWB | Agence Guéliz | MAD |
| BMCE | Agence Liberté | MAD |
| BMCI | Agence Majorelle | MAD |
| CDM | Agence Yacoub El Mansour | MAD |
| SAHAM BANK | Agence Semlalia | MAD |
| BP | Agence Princesse | MAD |
| CIH | Agence Massira | MAD |

---

Les comptes bancaires étant centralisés, G-Banque peut ensuite suivre automatiquement les produits
financiers qui leur sont rattachés — crédits, lignes fonctionnelles et contrats de leasing — avec
le même niveau de fiabilité et de traçabilité.

---

## Chapitre 5 — Crédit Moyen Terme (CMT)

### Ce que ce module résout

G-Banque automatise l'intégralité du cycle de vie des crédits à moyen terme de Staport, de la
souscription à la main levée : plan de remboursement, suivi des paiements et alertes d'échéance
sont pris en charge automatiquement par le système.

### Ce que le système apporte

- **Plan de remboursement automatique** : dès la saisie d'un crédit (banque, nominal, taux,
  périodicité, durée, montant d'échéance), l'ensemble des échéances est généré automatiquement —
  aucun calcul manuel, aucune feuille Excel, aucun risque d'erreur de formule.
- **Suivi intégré au rapprochement** : chaque échéance est validée directement dans le
  rapprochement bancaire mensuel, transaction créée automatiquement — aucune double saisie, aucun
  oubli d'échéance.
- **Alerte main levée automatique** : chaque dimanche à 14h30, le système identifie les crédits
  entièrement soldés et notifie l'équipe — élimine le risque de crédit terminé non clôturé.
- **Vue encours par banque** : l'encours total de CMT restant dû est consultable en temps réel,
  par banque.
- **Recherche par période** : les crédits se filtrent par plage de date de début, et les échéances
  du tableau d'amortissement par plages de dates d'échéance, d'opération et de valeur — retrouver
  un crédit ou une échéance précise sans parcourir toute la liste.
- **Garde-fous automatiques** : modification ou suppression bloquée dès qu'une échéance est payée ;
  clôture bloquée tant qu'une échéance reste due — évite les erreurs de manipulation.
- **Traçabilité complète** : chaque modification de crédit (qui, quand, quoi) est historisée,
  consultable à tout moment en cas de litige.
- **Export PDF à la demande** : chaque liste de crédits et chaque tableau d'amortissement peut être
  exporté en PDF en un clic, prêt à être partagé ou archivé — plus besoin de ressaisir les données
  dans un autre outil pour produire un document présentable.

## Chapitre 6 — Lignes Fonctionnelles

### Ce que ce module résout

Les lignes fonctionnelles matérialisent les autorisations de financement accordées à Staport par
chaque banque . G-Banque centralise ce référentiel et automatise les contrôles de cohérence.

### Ce que le système apporte

- **Référentiel unique des natures** : G-Banque gère aujourd'hui **16 natures de lignes
  fonctionnelles** (Facilité de Caisse, Escompte Commercial, Cautions, Avances sur marchés nantis,
  CREDOC, AVAL, Refinancement, Préfinancement, Droit constaté, Factoring, Confirming, etc.), chacune
  définie une seule fois avec un code stable non modifiable — création et modification réservées à
  l'équipe Finance, suppression réservée à l'administrateur système et bloquée tant qu'une ligne
  existante l'utilise encore.
- **Ligne générale ou ligne spécifique, selon le besoin** : une ligne générale couvre l'activité
  d'une banque dans son ensemble, ou un ensemble de marchés ciblés ; une ligne spécifique est
  dédiée à un seul marché. Un marché ne peut jamais avoir simultanément une ligne générale et une
  ligne spécifique actives pour la même nature — élimine les autorisations en double ou
  contradictoires.
- **Suivi de la consommation en temps réel** : chaque ligne spécifique agrège automatiquement les
  opérations imputéeset affiche le débit cumulé, le
  crédit cumulé et le solde disponible — visibilité immédiate sur ce qui reste mobilisable, sans
  reconstitution manuelle.
- **Cautions structurées en sous-lignes** : une caution administrative peut être décomposée en
  sous-lignes qui héritent automatiquement des conditions de la ligne mère — pas de ressaisie, pas
  d'incohérence possible.
- **Surveillance automatique des échéances** : chaque semaine, les lignes (générales et
  spécifiques) approchant de leur fin ou déjà expirées déclenchent une alerte à l'équipe Finance,
  avec des seuils d'avertissement ajustables par un administrateur — plus besoin de suivi manuel
  dans un tableur.
- **Export PDF à la demande** : le référentiel des natures, ainsi que chaque liste de lignes
  générales et spécifiques (en cours ou archivées), peut être exporté en PDF en un clic, prêt à
  être partagé ou archivé — plus besoin de ressaisir les données dans un autre outil pour produire
  un document présentable.
- **Cycle couvert** : définition du référentiel → création et gestion des lignes → suivi des
  opérations imputées → surveillance des échéances → désactivation ou archivage.

### Natures de lignes fonctionnelles actuellement supportées

| Nature | Portée |
|---|---|
| Facilité de Caisse | Générale |
| Escompte Commercial | Générale |
| Cautions Provisoires | Générale et Spécifique |
| Cautions Définitives | Générale et Spécifique |
| Cautions Retenue de Garantie | Générale et Spécifique |
| Cautions Diverses | Générale et Spécifique |
| Avance sur Marchés Nantis | Générale et Spécifique |
| CREDOC | Générale |
| AVAL | Générale |
| Refinancement | Générale |
| Préfinancement | Générale et Spécifique |
| Droit constaté | Générale et Spécifique |
| Factoring | Spécifique |
| Caution restitution d'acompte | Générale et Spécifique |
| Confirming | Générale |
| Caution Administrative | Générale et Spécifique |

## Chapitre 7 — Leasing

### Ce que ce module résout

G-Banque automatise l'intégralité du cycle de vie des contrats de crédit-bail (leasing) de
Staport, de la signature à la main levée : calcul du tableau d'amortissement, suivi des paiements,
commissions et alertes d'échéance sont pris en charge automatiquement par le système.

### Ce que le système apporte

- **Tableau d'amortissement automatique** : dès la saisie d'un contrat (organisme, montant, durée,
  type de loyer), le système génère les mensualités et la valeur résiduelle finale — aucun calcul manuel. Trois structures supportées : loyer constant (linéaire), croissant
  (progressif), décroissant (dégressif), avec un tableau adapté automatiquement à chacune.
- **Suivi intégré au rapprochement** : chaque échéance est validée directement dans le
  rapprochement mensuel, transaction créée automatiquement — aucune double saisie.
- **Contrats avec avance pris en charge** : un contrat peut démarrer par une avance. On choisit
  simplement le chèque, la LCN, le virement ou le prélèvement qui la règle parmi ceux déjà saisis, réglés ou en
  cours : le plan se construit tout seul (avance au premier mois, mensualités ensuite, valeur
  résiduelle en fin de contrat), le statut de l'avance suit celui de son règlement, et une seule
  transaction existe — celle du moyen de paiement, qui porte la mention de l'avance. L'avance
  n'est jamais comptée deux fois dans les encours ni dans la trésorerie prévisionnelle.
- **Commissions automatiques** : pour chaque contrat, les commissions bancaires dues sur les loyers
  sont calculées et enregistrées automatiquement selon les règles configurées (voir module
  Commission) — aucun risque d'omission. Chaque commission est rattachée à l'échéance qui l'a produite. Lorsqu'une règle de commission est ajoutée ou revue
  après coup, une action d'administration l'étend aux échéances déjà prévues, sans doublon et sans
  toucher aux échéances payées : les commissions attendues restent complètes dans la durée.
- **Alerte main levée automatique** : chaque dimanche à 14h00, les contrats entièrement soldés
  déclenchent une notification — élimine le risque de contrat terminé non clôturé.
- **Vue encours par banque** : l'encours total de leasing est consultable en temps réel, filtrable
  par organisme (BMCI Leasing, CIH Leasing, Wafabail, etc.) ou numéro de contrat.
- **Endettement leasing mois par mois** : un seul tableau montre, pour une année ou plusieurs, ce qui
  est prélevé chaque mois, ce qui est engagé par les nouveaux contrats et ce que Staport doit encore.
  La direction voit l'évolution de l'endettement et peut se projeter sur les années à venir, à partir
  des contrats eux-mêmes, avec un document PDF ou Excel prêt à partager.
- **Recherche par période** : les contrats se filtrent par plage de date de début, et les échéances
  du tableau d'amortissement par plages de dates d'échéance, d'opération et de valeur — retrouver
  un contrat ou une échéance précise sans parcourir toute la liste.
- **Traçabilité complète** : chaque modification de contrat (qui, quand, quoi) est historisée,
  consultable à tout moment en cas de litige.
- **Export PDF prêt à partager** : chaque liste (organismes, contrats cadres, contrats encours, en
  attente de main levée, archivés) et le tableau d'amortissement peuvent être exportés en un clic,
  filtres appliqués — un document prêt à transmettre sans ressaisie.

---

Ce suivi des financements se prolonge naturellement vers les marchés de Staport eux-mêmes :
G-Banque centralise chaque marché et l'ensemble des opérations financières qui s'y rattachent —
cautions, décomptes, préfinancements, factoring et droits constatés — dans un même référentiel
cohérent.

---

## Chapitre 8 — Marchés

### Ce que ce module résout

G-Banque centralise la gestion de tous les marchés de Staport et de leur
rattachement bancaire, et garantit que chaque marché est pris en compte — ou exclu, une fois
archivé — de manière fiable et systématique dans l'ensemble des calculs financiers qui en
dépendent : agios, encours des lignes fonctionnelles, préfinancements, droits constatés,
factoring, décomptes et cautions.

### Ce que le système apporte

- **Numérotation contrôlée** : aucun marché ne peut porter le même numéro qu'un autre, à la
  création comme à la modification.
- **Archivage réversible sans perte d'historique** : un marché terminé peut être archivé en un
  clic — il sort immédiatement et définitivement des calculs financiers futurs (agios, encours)
  sans altérer l'historique déjà généré ; l'opération reste réversible à tout moment.
- **Protection contre la perte de données** : la suppression définitive est bloquée dès qu'un
  marché porte des données financières (décomptes, préfinancements, droits constatés, factorings,
  lignes spécifiques) — le système oriente alors vers l'archivage, éliminant tout risque de perte
  accidentelle d'historique.
- **Visibilité consolidée** : chaque marché donne un accès direct à l'ensemble de ses lignes
  fonctionnelles (générales et spécifiques), sans recherche module par module.
- **Traçabilité complète** : chaque création, modification, suppression, archivage ou désarchivage
  est historisé avec auteur et date.
- **Recherche par période** : filtrage par plage de dates sur le début et l'achèvement des travaux,
  indépendamment l'un de l'autre, pour retrouver rapidement les marchés d'une période donnée.
- **Export PDF ou Excel** : état complet des marchés (avec filtres) exportable en un clic pour le reporting, avec le choix des colonnes à inclure ; en Excel, les montants restent exploitables (sommes, tris, tableaux croisés). Un **PDF global** réunit un sommaire (reste à payer de chaque marché actif, décomptes encaissés et reste à encaisser sur le montant du marché) et le dossier de tous les marchés actifs. Le **dossier PDF d'un marché** réunit en un seul document la fiche du marché, ses préfinancements, droits constatés, factorings et décomptes, une section par page : un document complet, prêt à être transmis à la direction, à la banque ou au maître d'ouvrage.
- **Lecture plus claire de la liste** : les contrats, montants, dates et statuts occupent des colonnes lisibles ; la recherche, les filtres et les actions restent accessibles sans agrandir inutilement les lignes, y compris sur un écran étroit.

## Chapitre 9 — Caution

### Un espace Cautions commun à Marchés et Finance

Tout ce qui touche à la caution est réuni dans un seul espace du menu, **Les Cautions** : demandes,
cautions et modèles standards des banques y sont partagés entre Marchés et Finance, membres comme
directeurs. Les deux équipes travaillent ainsi sur les mêmes informations, sans ressaisie ni échange
de fichiers en parallèle, tandis que les commissions et la TVA sur cautions restent l'affaire de
Finance. Demandes et modèles se gèrent entièrement dans G-Banque (ajout, modification, consultation,
impression ou téléchargement), avec les mêmes contrôles de saisie qu'à la création ; seule la
suppression définitive est réservée à l'administrateur système, ce qui protège l'historique.

### Les demandes en cours, visibles dès l'accueil

Marchés dispose désormais de son propre tableau de bord, et Finance retrouve sur le sien, dans un
bandeau d'une ligne qui laisse la première place aux cartes banques, la même information : le nombre de demandes de caution à chaque étape du circuit (validation DT, validation
DAF, remise par le secrétariat, dépôt sur le portail, refus). Chaque équipe voit en arrivant dans G-Banque où les demandes
attendent, et un clic ouvre la liste de celles qui restent à traiter. Les blocages se repèrent
sans recherche, ce qui aide à tenir les délais des appels d'offres.

### Dépôt d'une demande

Un membre de Marchés ou de Finance peut enregistrer une demande de caution liée à un appel d'offres (caution provisoire), à un fournisseur (caution diverse) ou à un marché actif déjà acquis (autres natures de caution) ; cette règle garantit que chaque garantie de marché est rattachée à son marché, comme les cautions elles-mêmes, et que les garanties demandées pour un fournisseur suivent le même circuit. Pour un appel d'offres, la demande précise l'objet, le budget, la ville d'exécution et la date d'ouverture (date limite d'acceptation des candidatures) ; la date à laquelle Marchés souhaite recevoir la caution est proposée un nombre de jours ouvrés avant cette ouverture (trois par défaut, réglable par l'administrateur), toujours avant l'ouverture ; les jours ouvrés tiennent compte des jours fériés marocains, connus d'office pour les fêtes civiles et estimés d'après le calendrier hégirien pour les fêtes religieuses, puis confirmés par l'administrateur dès l'annonce officielle, ce qui recalcule aussitôt et automatiquement les dates des demandes en attente de validation, sans étape de validation supplémentaire ; le calendrier des jours non ouvrés (samedis, dimanches et jours fériés) de l'année en cours et de la suivante est enregistré automatiquement chaque 1er janvier, si bien que chaque date proposée s'appuie sur un calendrier connu et consultable : la caution arrive à temps pour que le dossier soit soumis, et la Finance dispose d'un délai connu pour émettre la garantie. Quand ce délai ne peut plus être tenu, G-Banque propose la date la plus proche possible et signale la demande comme urgente, pour qu'elle soit traitée en priorité. Tous les réglages des cautions sont réunis sur une seule page « Paramètres » du module, organisée en quatre onglets (délai et jours fériés, commissions, courrier aux banques, modèles standards) et consultable par les équipes Finance et Marchés : chacun sait sur quelles règles le circuit et les commissions s'appuient, et chaque réglage se trouve à un seul endroit. Chaque demande précise aussi son **mode de dépôt** : électronique, quand Marchés la dépose sur le portail des marchés publics, ou physique, quand le coursier la remet à la banque ; ce choix, fait pour chaque demande, donne à tous la même information sur le chemin que suivra la caution et oriente automatiquement la demande, après la Direction financière, vers le secrétariat ou vers le dépôt sur le portail. G-Banque conserve les données de la demande, l'auteur et l'heure, puis lui attribue un numéro et le statut **À valider DT**. Le tableau et le Kanban classent les demandes par date d'ouverture, la plus proche en premier, avec un compte à rebours qui signale en orange les appels d'offres à quelques jours ouvrés de l'ouverture et en rouge ceux dont l'ouverture est passée : Marchés et Finance voient d'emblée quelles cautions traiter en priorité, pour qu'aucun dossier ne soit déposé sans sa caution. Toute demande peut être imprimée à tout moment, seule ou avec d'autres, sous la forme d'un document interne professionnel à l'en-tête de Staport, qui montre où en est chaque validation.

### Un circuit de validation sans papier

Le circuit se déroule entièrement dans G-Banque, sans impression, signature manuscrite ni scan : la **Direction technique** valide (ou refuse) chaque demande, puis la **Direction financière** choisit la banque de chaque caution et valide à son tour (ou refuse). Une demande validée par la DAF part automatiquement vers le secrétariat pour un dépôt physique, ou attend son dépôt sur le portail des marchés publics pour un dépôt électronique. Chaque direction peut valider ou refuser plusieurs demandes en une seule fois ; un refus porte toujours son motif, que Marchés retrouve immédiatement. Les demandes avancent dès que la direction concernée les valide, où qu’elle se trouve, sans document à faire circuler entre les bureaux, et aucune ne se perd en chemin.

Chaque direction dispose d'un écran **À valider** qui réunit ses seules décisions en attente, les plus urgentes en premier : la direction technique valide un lot en une fois, la direction financière choisit les banques en voyant immédiatement l'effet de chaque caution sur la ligne disponible. En haut de la liste, le circuit se lit d'un coup d'œil avec le nombre de demandes à chaque étape.

Chaque validation porte le nom de son auteur, sa date et son heure : le document interne imprimé les reprend sous forme de cachet électronique, et la liste affiche à tout moment qui a validé, refusé et pourquoi. Le Kanban présente l'avancement sans déplacement manuel : le statut change avec chaque décision prise dans l'application. Trois comptes dédiés (agent Marchés, Direction technique, Direction financière) ont été créés pour démarrer le circuit.

### De la validation à la banque

Le circuit s'adapte aux exigences de chaque banque : lorsqu'une banque, comme **CIH**, refuse les demandes préremplies, G-Banque guide Marchés et Finance pas à pas : impression du formulaire vierge de la banque, remplissage à la main et signature, puis **dépôt du scan dans l'application**. Le courrier à la banque n'est alors envoyé qu'avec ce scan joint, ce qui garantit qu'aucune demande ne part sans le document que la banque impose, avec le nom de la personne et la date de la jonction. Le réglage se fait banque par banque : étendre cette règle à une autre banque ne demande qu'un changement de paramètre.

Au moment de choisir la banque, la Direction financière voit, caution par caution, la **ligne de caution de la banque choisie** : plafond, encours, disponible avant et après la nouvelle caution, avec une alerte claire en cas de dépassement (sans bloquer, la décision restant à la direction). L'agent Finance peut ensuite envoyer à la banque un **courrier standard** prérempli, avec le modèle de caution en pièce jointe, après aperçu, avec le secrétariat, Marchés et Finance en copie ; le document interne, lui, reste interne. Moins de saisie, moins d'oublis, un historique des envois consultable à tout moment.

### Tout le dossier d'une demande en un clic

Un clic sur une demande, dans le tableau comme dans le Kanban, ouvre sa fiche complète : l'appel d'offres, les échéances avec le compte à rebours avant l'ouverture, la caution demandée et chaque étape du circuit avec son auteur et sa date. La même fiche, modifiable, sert à compléter les lignes d'un import avant leur création. Ces écrans adoptent un style épuré et moderne, pensé pour une lecture rapide et agréable au quotidien.

### Dépôt de plusieurs demandes en une fois

Marchés peut déposer des dizaines de demandes de caution provisoire à partir d'un simple fichier Excel : G-Banque fournit un modèle, lit le fichier colonne par colonne dans un ordre fixe (peu importent les intitulés choisis par Marchés), refuse tout fichier dont le nombre de colonnes diffère de celui attendu, lit le fichier, nettoie les saisies (dates, montants, espaces) et présente toutes les lignes dans un seul tableau, classé par date d'ouverture la plus proche, avec le compte à rebours de chaque appel d'offres et les demandes urgentes signalées : Marchés voit d'un coup d'œil quoi traiter en premier, complète ce que le fichier ne contient pas (date souhaitée, modèle bancaire, mode de dépôt) et corrige une donnée du fichier dans un panneau dédié, sans retoucher le fichier. Les contrôles sont ceux du dépôt unitaire, et la création est « tout ou rien » : aucune demande partielle ne peut apparaître en cas d'erreur. G-Banque signale aussi les appels d'offres déjà traités, en listant les demandes et cautions existantes, ce qui évite les doublons et les cautions demandées deux fois. Le gain de temps est direct sur les campagnes d'appels d'offres, avec une fiabilité de saisie accrue et des demandes immédiatement prêtes à imprimer pour signature DT.

### Ce que ce module résout

G-Banque automatise la gestion complète des cautions bancaires de Staport, de leur émission à leur
main levée : calcul des commissions dues à chaque banque partenaire, génération automatique
mensuelle, et suivi du statut de chaque caution sont pris en charge directement par le système.

### Ce que le système apporte

- **Commissions calculées automatiquement** : chaque banque partenaire (AWB, BMCI, CDM, SAHAM
  BANK, BP) applique sa propre formule et son propre calendrier de facturation — génération
  automatique chaque fin de mois (AWB, BMCI, SAHAM BANK), début de mois (CDM) ou fin de trimestre
  civil (BP), y compris les cas
  particuliers de prorata (caution ouverte et clôturée dans le même mois, premier mois d'une
  caution) et les règles propres à chaque banque, comme la non-facturation du jour de délivrance
  chez AWB — les commissions prévues correspondent ainsi au montant réellement prélevé par la
  banque.
- **TVA automatique** : calculée et enregistrée en même temps que la commission pour les banques
  qui l'exigent.
- **Paramètres administrables** : seuils de commission minimum, mode de calcul du prorata
  journalier par banque et taux de TVA des commissions se règlent dans l'onglet « Commissions »
  des paramètres des cautions, sans intervention technique ; Finance et Marchés les consultent,
  l'administrateur système les modifie, et chaque changement de taux est tracé sans toucher aux
  commissions déjà calculées.
- **Traçabilité complète** : chaque création, modification, suppression et clôture de caution est
  historisée (auteur, date), consultable à tout moment.
- **Correction fiabilisée après clôture** : une erreur de saisie sur une caution déjà clôturée
  (date de main levée, montant, taux…) reste corrigeable, avec recalcul automatique de la
  commission de clôture concernée — sans double saisie ni risque d'écart entre la caution et la
  commission facturée.
- **Réouverture maîtrisée** : une caution clôturée par erreur peut être rouverte par l'administrateur système, avec motif obligatoire ; la commission de clôture est supprimée si elle n'est pas payée et jamais effacée si elle l'est.
- **Recherche par période** : la date de prise et la date de main levée peuvent chacune être
  filtrées indépendamment sur une plage précise.
- **Export PDF ou Excel** : état complet des cautions (avec filtres) exportable en un clic, au
  format PDF pour le partage externe ou Excel pour le retraitement et l'analyse en interne.
- **Aide à la décision pour les nouvelles demandes** : le PDF s'ouvre sur une synthèse qui, pour
  chaque type de caution, classe les banques par disponibilité décroissante de leur ligne
  fonctionnelle active (plafond, encours, disponible, taux, échéance). Le financier voit d'un
  coup d'œil vers quelle banque orienter une nouvelle demande, puis retrouve le détail par banque et
  par type de caution (cautions actives uniquement), avec le total de chaque tableau. La synthèse
  tient sur une page.
- **Disponible réel des lignes de caution** : pour chaque ligne fonctionnelle de caution, G-Banque
  calcule en continu l'encours (cautions en cours) et le disponible (plafond moins encours), sans aucune
  saisie. Le disponible se met à jour dès qu'une caution est prise, corrigée ou levée, et peut être
  consulté à une date passée, sur les lignes générales comme sur les lignes spécifiques. Chaque ligne de caution
  ouvre un détail qui liste les cautions comptées dans son encours à la date choisie : on voit d'où vient le
  chiffre, et la somme de la liste est l'encours. Un dépassement de plafond n'est jamais bloquant mais déclenche un
  avertissement clair et apparaît en rouge, ce qui permet de décider en connaissance de cause.
- **Même lecture pour les financements adossés aux marchés** : le préfinancement, le droit constaté et le
  factoring suivent la même logique que les cautions — encours (déblocages moins remboursements) et disponible
  (plafond moins encours), consultables à une date passée. Un filtre propose la vue **Prévisionnel** (opérations
  payées et prévues) ou **Payé uniquement** (ce qui est déjà passé en banque), ce qui permet à la direction de
  distinguer la situation réelle de la situation attendue. Les infobulles des colonnes expliquent chaque chiffre.
- **Cohérence des cautions** : le rattachement d'une caution à sa banque, son marché et sa ligne est
  contrôlé à la saisie (marché de la bonne banque, ligne active existante, pas de marché pour une
  caution provisoire, pas de main levée à une date future), avec des messages explicites pour
  l'utilisateur.
- **Couverture** : prise → suivi mensuel des commissions → main levée, pour les quatre banques
  partenaires citées.

## Chapitre 10 — Décomptes

### Ce que ce module résout

G-Banque centralise le suivi des décomptes de travaux facturés dans le cadre des marchés de
Staport : saisie, suivi du règlement et consultation de l'encours par banque sont pris en charge
directement par le système, avec une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Suivi automatique de l'encours par banque** : les décomptes non réglés à échéance de fin de
  mois sont identifiés et totalisés automatiquement, sans recensement manuel.
- **Traçabilité complète** : chaque création, modification et suppression est historisée (auteur,
  date), consultable à tout moment.
- **Recherche par période** : les décomptes se retrouvent instantanément sur une plage de dates
  d'émission, d'opération ou de valeur, au choix — utile pour tout rapprochement ou reporting
  périodique.
- **Export PDF ou Excel** : état complet des décomptes (avec filtres) exportable en un clic, avec le choix des colonnes à inclure ; en Excel, les montants restent exploitables, regroupé par marché actif : un tableau (une feuille Excel) et un total par marché.


## Chapitre 11 — Préfinancements

### Ce que ce module résout

G-Banque centralise le suivi des préfinancements liés aux marchés de Staport : déblocages et
remboursements de fonds sont saisis, rattachés automatiquement à la bonne ligne fonctionnelle du
marché, et consultables en encours par banque, avec une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Cohérence remboursements / déblocages** : une validation ou une modification qui ferait dépasser, pour un marché, les remboursements payés sur les déblocages payés est signalée avec le montant en trop, et ne passe qu'après confirmation ; le surplus est à saisir comme agios ou frais. Un encours négatif ne se crée plus par inadvertance.
- **Rattachement automatique fiabilisé** : le système identifie la ligne fonctionnelle
  Préfinancement active du marché (spécifique en priorité, sinon générale) et refuse toute saisie
  si aucune ligne valide n'existe — élimine le risque d'un préfinancement mal imputé.
- **Suivi séparé déblocage/remboursement** : déblocages et remboursements non réglés à échéance de
  fin de mois sont distingués et totalisés automatiquement, par banque.
- **Vue agrégée par ligne fonctionnelle** : total débit, total crédit et reste disponible, avec le
  détail des mouvements, directement depuis chaque ligne.
- **Traçabilité complète** : chaque création, modification et suppression est historisée (auteur,
  date).
- **Recherche par période** : les préfinancements se retrouvent instantanément sur une plage de
  dates d'émission, d'opération ou de valeur, au choix (nouveau, 2026-07-24) — utile pour tout
  rapprochement ou reporting périodique.
- **Exports** : la liste filtrée s'exporte en PDF ou en Excel avec le choix des colonnes (montants exploitables en Excel), **regroupée par marché actif** : un tableau par marché (une feuille par marché dans l'Excel), avec ses opérations dans l'ordre chronologique et son total. La direction lit ainsi d'un coup d'œil ce que pèse chaque marché, présenté de la même façon pour les trois produits.
.

## Chapitre 12 — Factoring

### Ce que ce module résout

G-Banque centralise le suivi des opérations de factoring liées aux marchés de Staport : déblocages
et remboursements de fonds sont saisis, rattachés automatiquement à la bonne ligne fonctionnelle du
marché, et consultables en encours par banque, avec une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Cohérence remboursements / déblocages** : une validation ou une modification qui ferait dépasser, pour un marché, les remboursements payés sur les déblocages payés est signalée avec le montant en trop, et ne passe qu'après confirmation ; le surplus est à saisir comme agios ou frais. Un encours négatif ne se crée plus par inadvertance.
- **Rattachement automatique fiabilisé** : le système identifie la ligne fonctionnelle Factoring
  active du marché (spécifique en priorité, sinon générale) et refuse toute saisie si aucune ligne
  valide n'existe — élimine le risque d'un factoring mal imputé.
- **Suivi séparé déblocage/remboursement** : déblocages et remboursements non réglés à échéance de
  fin de mois sont distingués et totalisés automatiquement, par banque.
- **Vue agrégée par ligne fonctionnelle** : total débit, total crédit et reste disponible, avec le
  détail des mouvements, directement depuis chaque ligne.
- **Traçabilité complète** : chaque création, modification et suppression est historisée (auteur,
  date).
- **Recherche par période** : les opérations de factoring se retrouvent instantanément sur une
  plage de dates d'émission, d'opération ou de valeur, au choix (nouveau, 2026-07-24) — utile pour
  tout rapprochement ou reporting périodique.
- **Exports** : la liste filtrée s'exporte en PDF ou en Excel avec le choix des colonnes (montants exploitables en Excel), **regroupée par marché actif** : un tableau par marché (une feuille par marché dans l'Excel), avec ses opérations dans l'ordre chronologique et son total. La direction lit ainsi d'un coup d'œil ce que pèse chaque marché, présenté de la même façon pour les trois produits.


## Chapitre 13 — Droits Constatés

### Ce que ce module résout

G-Banque centralise le suivi des droits constatés liés aux marchés de Staport : déblocages et
remboursements de fonds sont saisis, rattachés automatiquement à la bonne ligne fonctionnelle du
marché, et consultables en encours par banque, avec une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Cohérence remboursements / déblocages** : une validation ou une modification qui ferait dépasser, pour un marché, les remboursements payés sur les déblocages payés est signalée avec le montant en trop, et ne passe qu'après confirmation ; le surplus est à saisir comme agios ou frais. Un encours négatif ne se crée plus par inadvertance.
- **Rattachement automatique fiabilisé** : le système identifie la ligne fonctionnelle Droit
  Constaté active du marché (spécifique en priorité, sinon générale) et refuse toute saisie si
  aucune ligne valide n'existe — élimine le risque d'un droit constaté mal imputé.
- **Pré-remplissage intelligent de la banque** : dès la sélection du marché, la banque du mouvement
  est proposée automatiquement, tout en restant modifiable si les fonds transitent par un autre
  compte.
- **Suivi séparé déblocage/remboursement** : déblocages et remboursements non réglés à échéance de
  fin de mois sont distingués et totalisés automatiquement, par banque.
- **Vue agrégée par ligne fonctionnelle** : total débit, total crédit et reste disponible, avec le
  détail des mouvements, directement depuis chaque ligne.
- **Traçabilité complète** : chaque création, modification et suppression est historisée (auteur,
  date).
- **Recherche par période** : les droits constatés se retrouvent instantanément sur une plage de
  dates d'émission, d'opération ou de valeur, au choix (nouveau, 2026-07-24) — utile pour tout
  rapprochement ou reporting périodique.
- **Exports** : la liste filtrée s'exporte en PDF ou en Excel avec le choix des colonnes (montants exploitables en Excel), **regroupée par marché actif** : un tableau par marché (une feuille par marché dans l'Excel), avec ses opérations dans l'ordre chronologique et son total. La direction lit ainsi d'un coup d'œil ce que pèse chaque marché, présenté de la même façon pour les trois produits.


---

## Chapitre 13 bis — Crédit spot

### Ce que ce module résout

G-Banque dispose désormais d'un registre fiable des lignes de crédit à court terme accordées par les banques à Staport : plafond, taux annuel et période de validité sont enregistrés une fois, consultables à tout moment, et portent le suivi complet des déblocages, des remboursements, des agios, de l'encours et de l'expiration de chaque ligne.

### Ce que le système apporte

- **Une vue unique des lignes de crédit** : banque, plafond, taux, dates de début et de fin et statut, filtrables par banque et par statut.
- **Plusieurs lignes par banque** : plusieurs crédits peuvent coexister chez une même banque, sans contrainte artificielle.
- **Historique propre** : une ligne terminée s'archive au lieu de disparaître ; elle reste consultable mais ne peut plus être modifiée, et l'activité reprend sur une nouvelle ligne.
- **Contrôles à la saisie** : plafond strictement positif (au centime), taux entre 0 et 100 %, dates cohérentes — les erreurs de saisie sont arrêtées avant enregistrement.
- **Exports prêts à partager** : PDF et Excel de la liste filtrée, en un clic.
- **Maîtrise des accès** : réservé à l'équipe Finance ; la suppression est réservée à l'administrateur système.
- **Traçabilité complète** : chaque création, modification, archivage ou suppression est historisé (auteur, horodatage).
- **Les déblocages suivis ligne par ligne** : chaque somme tirée sur un crédit est enregistrée (montant, date d'émission, échéance), prévue puis payée, et apparaît dans le récapitulatif des encours comme dans le rapprochement bancaire.
- **Plafond garanti jour par jour** : l'encours prévisionnel du crédit ne peut dépasser le plafond à aucune date ; deux tirages qui se chevaucheraient au-delà du plafond sont refusés, alors qu'un tirage émis le jour où le précédent est remboursé passe. Réduire, reporter ou supprimer un remboursement qui ferait dépasser le plafond est refusé, si bien que la dérive est impossible, pas seulement signalée.
- **Les remboursements suivis au même niveau** : chaque somme rendue à la banque est enregistrée sur le crédit, prévue puis payée, et apparaît en décaissement dans le récapitulatif des encours comme dans le rapprochement bancaire.
- **Aucun oubli d'échéance** : chaque déblocage crée de lui-même son remboursement prévu à l'échéance ; la trésorerie à venir montre dès la saisie la sortie de fonds correspondante.
- **Remboursements jamais supérieurs aux déblocages** : la règle est tenue à la saisie comme au paiement, et dans les deux sens (un déblocage ne peut pas être réduit ou supprimé sous ses remboursements).
- **Une chronologie tenue date par date** : un remboursement ne peut pas être prévu avant les déblocages qui le couvrent ; les prévisions restent cohérentes à chaque date, sans jamais bloquer l'enregistrement d'un fait bancaire.
- **Une ligne de crédit protégée** : dès qu'elle porte des opérations, sa banque est figée, son plafond ne descend pas sous l'encours le plus haut qu'elle atteint, sa période couvre toujours les déblocages enregistrés et ne commence jamais après un remboursement.
- **Une seule vérité chiffrée** : une fois payés, déblocage et remboursement suivent la transaction du rapprochement ; corriger la transaction les met à jour.
- **Agios calculés automatiquement** : dès qu'un remboursement est payé, G-Banque calcule son agios au taux du crédit, en suivant la règle « premier débloqué, premier remboursé » et les dates de valeur de la banque ; le montant toutes taxes est visible directement dans la liste des remboursements.
- **Le coût d'un tirage connu dès sa saisie** : chaque remboursement prévu porte un agios prévisionnel, calculé jusqu'à l'échéance du déblocage ; il apparaît à sa date dans le récapitulatif et la trésorerie prévisionnelle, se met à jour à chaque changement et ne peut être rapproché qu'une fois le remboursement payé.
- **Toujours à jour, jamais réécrit après coup** : toute correction d'un déblocage, d'un remboursement ou du taux recalcule les agios non encore rapprochés ; un agios rapproché reste figé sur le montant facturé par la banque.
- **Chronologie impossible arrêtée** : un remboursement qui dépasserait ce qui était débloqué à sa date de valeur est refusé, une date de valeur antérieure à la date d'émission de l'opération l'est aussi, ce qui protège la justesse de l'encours et des agios.
- **Fiche de calcul lisible** : pour chaque agios, la part de chaque déblocage remboursé et son nombre de jours sont détaillés, pour contrôler la facture de la banque.
- **Encours et disponible en un coup d'œil** : la liste des crédits montre, pour chacun, ce qui est utilisé et ce qui reste disponible, aujourd'hui ou à toute date passée, en prévisionnel (payé + prévu) ou sur le seul payé ; un dépassement ressort en rouge.
- **Un détail qui se justifie** : pour chaque crédit, une page liste les déblocages et remboursements qui composent l'encours à la date choisie, et leur total retombe exactement sur l'encours affiché.
- **Exports alignés sur l'écran** : les exports PDF et Excel reprennent l'encours et le disponible à la date et dans la vue choisies, mentionnées en sous-titre.
- **Aucune échéance de ligne manquée** : chaque dimanche, G-Banque signale les crédits actifs qui arrivent à leur terme ou l'ont dépassé, avec les mêmes seuils que les lignes fonctionnelles, pour anticiper le renouvellement ou l'archivage.

Au-delà du suivi des marchés, G-Banque couvre également l'ensemble des moyens de paiement
quotidiens de Staport — chèques, LCN, virements nationaux et internationaux, mises à disposition
et prélèvements — avec la même exigence de traçabilité et de fiabilité.

---

## Chapitre 14 — Chèques

### Ce que ce module résout

G-Banque centralise le suivi des chèques de Staport, qu'ils soient reçus (encaissements) ou émis
(décaissements), avec un état à jour en permanence et une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Suivi centralisé des deux sens** : chèques reçus et émis par Staport suivis dans les mêmes
  écrans, avec un état (en cours, réglé, annulé) toujours à jour.
- **Alimentation automatique des décaissements** : les chèques émis sont récupérés automatiquement
  depuis le système de paiement externe (FunPaiement) — aucune ressaisie, aucune double saisie.
- **Vue des encours par banque** : montant total des chèques non encore réglés consultable
  instantanément, par banque et par sens.
- **Rapprochement bancaire intégré** : la validation d'un chèque le rattache directement au
  rapprochement du mois, sans ressaisie.
- **Protection contre les erreurs** : un chèque déjà réglé ne peut plus être modifié, supprimé ou
  altéré ; toute création, modification ou suppression est auditée (auteur, horodatage).
- **Recherche par période** : les chèques (encaissements et décaissements) se retrouvent
  instantanément sur une plage de dates d'émission, d'échéance, d'opération ou de valeur, au choix,
  utile pour tout rapprochement ou reporting périodique.
- **Export PDF ou Excel, colonnes au choix** : chaque liste (encaissements, décaissements) s'exporte en un clic, filtres appliqués, en PDF prêt à partager ou en Excel prêt à retraiter, avec seulement les colonnes utiles au destinataire ; les encours s'exportent de la même façon depuis le Récapitulatif des États des encours.

## Chapitre 15 — LCN

### Ce que ce module résout

G-Banque centralise le suivi des LCN (lettres de change normalisées) de Staport, qu'ils soient reçus (encaissements, y compris escomptés) ou émis (décaissements), avec un état à jour en permanence et une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Suivi centralisé des deux sens** : LCN reçus (standards ou escomptés) et émis par Staport
  suivis dans les mêmes écrans, avec un état (en cours, réglé, annulé) toujours à jour.
- **Alimentation automatique des décaissements** : les LCN émis sont récupérés automatiquement
  depuis le système de paiement externe — aucune ressaisie.
- **Suivi de l'escompte commercial par ligne** : chaque ligne fonctionnelle d'escompte dispose d'un
  suivi dédié des LCN qui lui sont rattachés, avec le montant total cumulé — visibilité immédiate
  sur l'utilisation de chaque ligne.
- **Vue des encours par banque** : montant total des LCN non encore réglés consultable
  instantanément, par banque et par sens.
- **Rapprochement bancaire intégré** : la validation d'un LCN le rattache directement au
  rapprochement du mois, sans ressaisie.
- **Protection contre les erreurs** : un LCN déjà réglé ne peut plus être modifié, supprimé ou
  altéré ; un escompte ne peut être créé que dans les conditions prévues (LCN d'encaissement
  uniquement).
- **Recherche par période** : les LCN (encaissements et décaissements) se retrouvent
  instantanément sur une plage de dates d'émission, d'échéance, d'opération ou de valeur, au choix,
  utile pour tout rapprochement ou reporting périodique.
- **Export PDF ou Excel, colonnes au choix** : chaque liste (encaissements, décaissements) s'exporte en un clic, filtres appliqués, en PDF prêt à partager ou en Excel prêt à retraiter, avec seulement les colonnes utiles au destinataire ; les encours s'exportent de la même façon depuis le Récapitulatif des États des encours.

## Chapitre 16 — Virements

### Ce que ce module résout

G-Banque centralise le suivi des virements nationaux de Staport, qu'ils soient reçus
(encaissements) ou émis (décaissements), avec un état à jour en permanence et une traçabilité
complète de chaque opération.

### Ce que le système apporte

- **Suivi centralisé des deux sens** : virements reçus et émis par Staport suivis dans les mêmes
  écrans, avec un état (en cours, réglé, annulé) toujours à jour.
- **Alimentation automatique des décaissements** : les virements émis sont récupérés
  automatiquement depuis le système de paiement externe — aucune ressaisie.

- **Vue des encours par banque** : montant total des virements non encore réglés consultable
  instantanément, par banque et par sens.
- **Rapprochement bancaire intégré** : la validation d'un virement le rattache directement au
  rapprochement du mois, sans ressaisie.
- **Protection contre les erreurs** : un virement déjà réglé ne peut plus être modifié, supprimé ou
  altéré ; toute création, modification ou suppression est auditée.
- **Recherche par période** : les virements (encaissements et décaissements) se retrouvent
  instantanément sur une plage de dates d'émission, d'opération ou de valeur, au choix, utile pour
  tout rapprochement ou reporting périodique.
- **Export PDF ou Excel, colonnes au choix** : chaque liste (encaissements, décaissements) s'exporte en un clic, filtres appliqués, en PDF prêt à partager ou en Excel prêt à retraiter, avec seulement les colonnes utiles au destinataire ; les encours s'exportent de la même façon depuis le Récapitulatif des États des encours.

## Chapitre 17 — Virements Internationaux

### Ce que ce module résout

G-Banque centralise le suivi des virements internationaux de Staport, reçus comme émis, avec un
état à jour en permanence et une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Suivi centralisé des deux sens** : virements internationaux reçus et émis par Staport suivis
  dans le même écran, avec un état (en cours, réglé, annulé) toujours à jour — les deux sens sont
  saisis manuellement (aucune synchronisation FunPaiement pour ce module).
- **Vue des encours par banque** : montant total non encore réglé consultable instantanément, par
  banque et par sens.
- **Rapprochement bancaire intégré** : la validation rattache directement l'opération au
  rapprochement du mois, sans ressaisie.
- **Protection contre les erreurs** : un virement international déjà réglé ne peut plus être
  modifié, supprimé ou altéré ; toute création, modification ou suppression est auditée.
- **Recherche par période** : les virements internationaux se retrouvent instantanément sur une
  plage de dates d'émission, d'opération ou de valeur, au choix, utile pour tout rapprochement ou
  reporting périodique.
- **Export PDF ou Excel, colonnes au choix** : la liste (encaissements et décaissements confondus) s'exporte en un clic, filtres appliqués, en PDF prêt à partager ou en Excel prêt à retraiter, avec seulement les colonnes utiles ; les encours s'exportent de la même façon depuis le Récapitulatif des États des encours.

## Chapitre 18 — Mises à Disposition

### Ce que ce module résout

G-Banque centralise le suivi des mises à disposition de fonds émises par Staport, avec un état à jour
en permanence et une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Alimentation automatique** : les mises à disposition sont récupérées automatiquement depuis le
  système de paiement externe — aucune ressaisie, donc aucun risque d'erreur de saisie.
- **Suivi de l'état** : en cours, réglé, annulé — toujours à jour.
- **Vue des encours par banque** : montant total non encore réglé consultable instantanément, par
  banque.
- **Rapprochement bancaire intégré** : la validation rattache directement l'opération au
  rapprochement du mois, sans ressaisie.
- **Protection contre les erreurs** : une mise à disposition ne se supprime pas (la synchronisation la
  recréerait) ; elle s'annule, et une mise à disposition déjà réglée ne peut plus être altérée ;
  les changements de statut sont audités.
- **Recherche par période** : les mises à disposition se retrouvent instantanément sur une plage de
  dates d'émission, d'opération ou de valeur, au choix, utile pour tout rapprochement ou reporting
  périodique.
- **Export PDF ou Excel, colonnes au choix** : la liste s'exporte en un clic, filtres appliqués, en PDF prêt à partager ou en Excel prêt à retraiter, avec seulement les colonnes utiles ; les encours s'exportent de la même façon depuis le Récapitulatif des États des encours.

## Chapitre 19 — Recap Encaissement / Recap Décaissement

### Ce que ce module résout

G-Banque offre une vision consolidée de tous les encaissements d'une part, et de tous les
décaissements d'autre part, tous moyens de paiement confondus (chèques, LCN, virements nationaux,
virements internationaux, mises à disposition), sans avoir à ouvrir chaque écran de moyen de
paiement un par un.

### Ce que le système apporte

- **Une vue unique par sens** : deux écrans — Recap Encaissement et Recap Décaissement — qui
  regroupent automatiquement les opérations des 5 moyens de paiement, quel que soit leur statut ou
  leur banque.
- **Filtrage riche et immédiat** : par banque, par moyen de paiement, par statut, par numéro, par
  libellé, par montant ou par période (date d'émission, d'opération ou de valeur), combinables librement.
- **Total instantané** : le montant total filtré s'affiche en continu, sans calcul manuel.
- **Export PDF ou Excel, colonnes au choix** : chaque recap s'exporte en un clic, filtres appliqués, en PDF prêt à partager avec la direction ou en Excel prêt à retraiter, avec seulement les colonnes utiles.
- **Lecture banque par banque** : les exports des moyens de paiement et des prélèvements présentent un tableau par banque, dans l'ordre des dates d'émission, avec son total — la situation de chaque banque se lit sans retraitement.

## Chapitre 20 — Prélèvements

### Ce que ce module résout

G-Banque centralise le suivi des prélèvements bancaires de Staport, avec un état à jour en
permanence et une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Suivi centralisé** : tous les prélèvements suivis dans un écran unique, avec un état (prévu,
  réglé) toujours à jour.
- **Génération automatique des charges récurrentes** : les prélèvements connus à l'avance (ex.
  cotisation CNSS) sont créés automatiquement chaque mois, pour chaque banque concernée, sans
  intervention de l'équipe Finance.
- **Vue des encours par banque** : montant total non encore réglé consultable instantanément, par
  banque.
- **Rapprochement bancaire intégré** : la validation rattache directement l'opération au
  rapprochement du mois, sans ressaisie.
- **Traçabilité complète** : toute création, modification ou suppression est auditée (auteur,
  horodatage).
- **Recherche par période d'émission** : les prélèvements émis entre deux dates s'affichent en deux saisies.
- **Export PDF ou Excel groupé par banque, colonnes au choix** : la liste des prélèvements s'exporte en un clic, filtres appliqués, avec un tableau par banque (une feuille par banque en Excel), trié par date d'émission et totalisé, avec seulement les colonnes utiles ; les encours s'exportent de la même façon depuis le Récapitulatif des États des encours.

---

Toutes ces opérations, quel que soit le module qui les produit, convergent ensuite vers un
historique unique : le module Transactions, qui donne une vue consolidée de chaque
mouvement bancaire de l'entreprise.

---

## Chapitre 21 — Transactions

### Ce que ce module résout

G-Banque centralise en un seul historique consultable tous les mouvements bancaires produits par
l'ensemble des modules financiers de Staport (leasing, crédits, moyens de paiement, agios,
commissions, cautions, impôts et taxes, et plus généralement toute opération validée dans un
rapprochement). Ceci nous permet une vue unique et fiable de chaque mouvement, sans
avoir à consulter chaque module séparément.

### Ce que le système apporte

- **Une seule vérité pour les dates** : la transaction fait foi. Toute correction de ses dates
  se répercute sur l'opération d'origine, pour tous les types d'opération, et les dates de
  toutes les opérations déjà rapprochées ont été alignées sur celles de leur transaction : les
  encours et les agios s'appuient sur des dates cohérentes.
- **Historique protégé** : une opération rapprochée ne peut plus être supprimée par erreur et ne
  peut jamais être comptée deux fois — le lien entre l'opération et sa transaction est garanti
  par le système, pour tous les types d'opération.
- **Traçabilité unifiée** : chaque opération validée dans n'importe quel module (leasing, crédit
  moyen terme, chèques, LCN, virements, virements internationaux, mises à disposition,
  prélèvements, préfinancements, factoring, droits constatés, décomptes, commissions, agios,
  cautions, impôts et taxes, frais bancaires, restitutions, opérations erronées, impayées) produit
  automatiquement une transaction dans un historique commun, avec sa source clairement identifiée.
- **Cohérence garantie** : toute correction ponctuelle (date de valeur, date d'opération, TVA) est
  automatiquement répercutée sur l'opération source — impossible que les deux divergent
  silencieusement.
- **La transaction fait foi pour le montant** : tant que le rapprochement est en cours ou en clôture provisoire,
  le montant et la date d'émission d'une opération payée se corrigent depuis sa transaction, et la correction
  se répercute sur l'opération d'origine, les soldes et les agios concernés.
- **Verrouillage après clôture définitive** : le montant et la date d'émission ne changent plus,
  garantissant l'intégrité des soldes arrêtés ; les dates, libellés et la TVA restent corrigeables pour
  rattraper une erreur découverte après coup, avec historique complet.
- **Dépassement des remboursements visible** : quand les remboursements d'un marché excèdent ses déblocages,
  un avertissement « Dépassement » le signale sur la ligne concernée, sur le marché et, par anticipation,
  dans le récapitulatif avant validation.
- **Le statut piloté par la transaction, partout** : dans toutes les sources sans exception, une opération
  devient payée uniquement par le rapprochement et redevient prévue uniquement par l'annulation de sa
  transaction ; aucun statut ne se change à la main, ce qui garantit qu'un statut payé correspond toujours
  à un mouvement réel du relevé.
- **Recherche et filtrage transverses** : l'historique est consultable par banque, libellé,
  montant, source ou statut de rapprochement, tous modules confondus, sans naviguer module par
  module.
- **Recherche par période** : chacune des trois dates d'une transaction (émission, opération,
  valeur) peut être filtrée indépendamment sur une plage précise, pour isoler rapidement les
  mouvements d'un intervalle donné.
- **Export PDF ou Excel à la demande** : l'historique filtré s'exporte en un clic, en PDF prêt à être
  partagé ou archivé, ou en Excel prêt à retraiter, avec les colonnes choisies et les totaux des montants —
  sans ressaisie ni outil externe.

---

Cette vue consolidée des mouvements s'enrichit ensuite du suivi automatique des charges appliquées
par les banques — frais bancaires, agios, impôts et taxes, commissions — que G-Banque calcule et
rattache directement aux comptes concernés.

---

## Chapitre 22 — Frais bancaires

### Ce que ce module résout

G-Banque centralise le suivi de tous les frais bancaires de Staport — commissions, abonnements et
charges diverses facturées par les banques — avec un état à jour en permanence et une génération
automatique des charges récurrentes connues à l'avance.

### Ce que le système apporte

- **Suivi centralisé** : tous les frais bancaires suivis dans un écran unique, avec un état (prévu,
  réglé) toujours à jour, filtrable par banque et libellé.
- **Recherche par période** : chacune des trois dates d'un frais bancaire (émission, opération,
  valeur) peut être filtrée indépendamment sur une plage précise.
- **Génération automatique des charges récurrentes** : les charges fixes connues à l'avance
  (abonnements, commissions de tenue de compte, etc.) sont créées automatiquement chaque mois, par
  banque, sans ressaisie ni risque de doublon.
- **Rattrapage contrôlé** : l'administrateur système peut prévisualiser les charges mensuelles
  manquantes et les sélectionner avant création; les charges trimestrielles restent hors de ce
  parcours.
- **Paramétrage centralisé** : la liste des charges récurrentes est administrable directement dans
  l'application, sans intervention technique pour ajuster un montant ou ajouter une charge.
- **Vue des encours par banque** : montant total non encore réglé consultable instantanément.
- **Rapprochement bancaire intégré** : le règlement rattache directement le frais au rapprochement
  du mois, sans ressaisie.
- **Protection contre les erreurs** : un frais bancaire déjà réglé ne peut plus être supprimé ;
  toute création, modification ou suppression est auditée.
- **Export PDF à la demande** : la liste des frais bancaires filtrée est exportable en un clic en
  document PDF prêt à être partagé ou archivé, avec le montant total des frais exportés.

## Chapitre 23 — Agios bancaires

La reprise du quatrième trimestre 2025 individualise les natures d'agios et les commissions sur caution, en préservant les totaux bancaires et leur rapprochement. Les montants calculés et facturés disponibles permettent d'identifier les écarts ; pour le préfinancement BMCE repris, le calculé communiqué par Finance diffère du facturé. Aucun calcul journalier historique artificiel n'est créé. La reprise du factoring BMCI de janvier 2026 rend également lisibles les montants calculé et facturé confirmés par Finance. Le détail journalier de chaque agios calculé est consultable directement depuis la liste des agios, d'un clic, avec le rappel de son montant calculé et de son montant facturé, et se filtre par marché pour lire en un instant ce que chaque chantier coûte en intérêts sur la période ; pour les agios sur LCN et sur remboursement de préfinancement, une fiche de calcul montre la période couverte, le nombre de jours et la formule, pour que l'agent financier puisse vérifier le montant d'un coup d'œil.

Les agios d'escompte sont calculés pour chaque LCN rapprochée, puis comparés au montant facturé par la banque. Le lien avec la LCN et le contrôle des annulations facilitent le suivi des écarts. Dès sa création, la prévision est calculée toutes taxes comprises, comme pour tous les autres agios ; le taux de TVA réel est confirmé au rapprochement.

Pour la facilité de caisse, le préfinancement, les droits constatés et le factoring, G-Banque fait apparaître chaque nuit, dans la liste des agios, l'agios prévu de chaque période en cours, avec son montant calculé à jour : la direction voit en continu ce que les banques devraient facturer, sans saisie préalable. Un agios n'a que deux montants, tous deux TTC : le calculé, qui nourrit les prévisions, et le facturé, saisi au rapprochement ; l'écart s'en déduit toujours, sans troisième chiffre à réconcilier. Au rapprochement, le montant facturé fait apparaître l'écart.

Les frais d'arrêté de compte que facturent les banques en fin de trimestre sont créés automatiquement, au dernier jour du trimestre : un frais par type d'agios existant, au montant configuré pour la banque (110 DH pour AWB), sans doublon possible. Ils apparaissent dans les prévisions et les encours dès leur création, sans saisie ni oubli ; un administrateur peut relancer un trimestre manqué en un clic.

Quand une banque débite un montant supplémentaire pour un agios déjà facturé, Finance l'enregistre en quelques secondes comme complément, directement depuis la ligne de cet agios, quel que soit son type : le complément suit le rapprochement comme tout agios et son montant s'ajoute au facturé de l'agios d'origine, de sorte que l'écart avec le calcul de G-Banque reste exact et que rien n'échappe au suivi. Le complément est la seule saisie manuelle du module : les agios principaux restent calculés par G-Banque, ce qui garantit une base de comparaison unique avec les factures. Dans la liste, les compléments se déplient d'un clic sous leur agios, et le principal est protégé : tant qu'il porte des compléments, on ne peut ni l'annuler ni le supprimer par erreur.

Les agios de préfinancement s'adaptent à la façon dont chaque banque facture : par trimestre, ou par remboursement pour BMCI. Chaque remboursement produit son agios, calculé au jour près et comparé au montant réellement facturé ; l'écart est visible immédiatement, ligne par ligne.

### Ce que ce module résout

G-Banque automatise l'intégralité du suivi des agios bancaires de Staport : calcul quotidien
de chaque période (trimestre ou mois selon le type), regroupé dans une seule liste des agios, et intégration au
rapprochement bancaire, sans calcul manuel ni fichier de suivi isolé.

### Ce que le système apporte

- **Calcul automatique chaque nuit** : le système reconstruit le solde de chaque compte et calcule
  les agios dus pour la journée, sur quatre types de charges :
  - **Facilité de Caisse** : charge calculée chaque jour de découvert, selon le taux négocié avec
    la banque.
  - **Préfinancement** : encours reconstitué par marché (déblocages reçus moins remboursements
    effectués), intérêts journaliers calculés marché par marché, banque par banque, avec une vue
    détaillée par marché dans le détail de chaque agios.
  - **Droits Constatés** : même logique de reconstitution que le Préfinancement, taux Droits
    Constatés configuré ; un marché sans ligne active est automatiquement exclu, sans erreur ni
    agios fantôme.
  - **Factoring** : même logique, taux Factoring configuré, mais agrégation **mensuelle** plutôt
    que trimestrielle — un suivi plus fin pour cette charge.
  - **Un agios par chantier** : pour le préfinancement, les droits constatés et le factoring, chaque
    marché a son propre agios par période (« AGIOS / DROITS CONSTATÉS T4 2026 – HZ/18/2025 »), avec son
    calcul, sa facture et son rapprochement. Le coût financier de chaque chantier se lit directement,
    marché par marché, et une contestation auprès de la banque porte sur un montant précis.
  - **Fusion pour payer en une fois** : quand la banque débite plusieurs marchés d'un seul montant,
    leurs agios se fusionnent et se rapprochent en une seule opération, sans perdre le suivi par
    chantier. G-Banque propose lui-même les regroupements possibles (même banque, même type, même
    période) : l'équipe Finance choisit et fusionne en quelques clics, sans risque d'erreur. La liste
    des agios se filtre sur n'importe quel marché actif et sur le type d'agios, et chaque observation
    dit en clair le type, le marché et la période concernés.
  - Pour les trois charges liées aux marchés (Préfinancement, Droits Constatés, Factoring), le taux
    appliqué est résolu selon une règle de priorité : ligne spécifique au marché en premier, sinon
    ligne générale de la banque.
- **Une seule source de vérité pour les agios** : chaque période calculée est un agios de la liste, avec
  son calculé, son facturé, son écart et son détail jour par jour. Le calcul de nuit crée et tient à jour
  ces agios, un bouton **Recalculer** le relance à la demande, et un agios payé est figé : plus aucun
  écran parallèle à rapprocher de la liste.
- **Intégration au rapprochement** : les agios validés créent automatiquement la transaction dans
  le rapprochement mensuel, sans double saisie ; une annulation reste possible et remet le système
  dans un état cohérent.
- **Traçabilité de bout en bout** : chaque agios est traçable — qui l'a créé et quand, qui l'a
  validé et dans quel rapprochement, et en cas d'annulation, par qui et pour quel motif. La
  direction peut à tout moment consulter les agios en attente par banque, le détail journalier du
  calcul (solde du jour, base de calcul, montant) et l'historique par trimestre (HT, TVA, TTC).
- **Maîtrise des écarts avec la banque** : chaque agios payé compare le montant calculé par G-Banque au montant facturé ; un écart d'au plus 1 DH est accepté, au-delà il est signalé comme réclamation ou écart bénéfique, pour contester ou vérifier les factures bancaires.
- **Recherche par période** : chacune des trois dates d'un agios ponctuel (émission, opération,
  valeur) peut être filtrée indépendamment sur une plage précise.
- **Couverture** : toutes les banques actives dans G-Banque ; quatre types calculés automatiquement
  (Facilité de Caisse, Préfinancement, Droits Constatés, Factoring) sans aucune intervention
  manuelle ; calcul chaque nuit, 7j/7 ; horizon de suivi = période courante (trimestre pour
  FC/PREFI/DC, mois pour Factoring) avec détail jour par jour ; tous les marchés avec une ligne de
  préfinancement active sont suivis.
- **Export PDF à chaque niveau de consultation** (et Excel pour la liste des agios, avec facturé, calculé, écart et
  nature de l'écart, prêt pour un traitement dans un tableur) : la liste des agios ponctuels, la vue des
  encours par banque, le tableau de bord des périodes calculées et le détail journalier d'une
  période peuvent chacun être exportés en PDF, reprenant exactement les filtres appliqués à
  l'écran — un document prêt à partager ou archiver sans ressaisie.


## Chapitre 24 — Impôts et Taxes

### Ce que ce module résout

G-Banque centralise le suivi des impôts et taxes de Staport auprès de ses banques — TVA, IR, IS,
retenue à la source et prélèvements fiscaux ou parafiscaux — avec un état à jour en permanence et
une traçabilité complète de chaque opération.

### Ce que le système apporte

- **Suivi centralisé** : tous les impôts et taxes suivis dans un écran unique, avec un état (prévu,
  réglé) toujours à jour.
- **Génération automatique des charges récurrentes** : impôts et taxes périodiques connus (TVA
  mensuelle, IS trimestriel, etc.) générés automatiquement chaque mois, avec protection intégrée
  contre les doublons.
- **Rattachement automatique aux commissions et cautions** : la TVA générée par une commission sur
  caution est créée, mise à jour et supprimée automatiquement, en cohérence permanente avec sa
  source.
- **Fusion de TVA** : plusieurs lignes de TVA d'une même banque, même date et même motif peuvent
  être regroupées en une seule écriture, simplifiant le suivi et le rapprochement.
- **Recherche par période** : chacune des trois dates d'un impôt/taxe (émission, opération, valeur)
  peut être filtrée indépendamment sur une plage précise.
- **Vue des encours par banque** : montant total non encore réglé consultable instantanément.
- **Rapprochement bancaire intégré** : la validation rattache directement l'opération au
  rapprochement du mois, sans ressaisie.
- **Export PDF à la demande** : la liste des impôts et taxes peut être exportée en PDF en un clic, filtres appliqués — un document prêt à partager ou archiver sans ressaisie ; les encours par banque s'exportent depuis le Récapitulatif des États des encours.

## Chapitre 25 — Commissions bancaires

### Ce que ce module résout

Chaque opération financière de Staport (paiement d'un loyer leasing, émission d'un virement, etc.)
peut entraîner une commission bancaire. G-Banque automatise entièrement la génération et le suivi
de ces commissions, en appliquant des règles configurables selon la banque et le type d'opération.

### Ce que le système apporte

- **Génération automatique** : à chaque opération éligible (échéance leasing, virement, LCN de
  décaissement, mise à disposition de décaissement, prise/échéance/clôture de caution), la
  commission due est calculée et enregistrée automatiquement selon les règles configurées — aucune
  saisie manuelle en fin de mois.
- **Règles flexibles par banque et organisme** : les montants varient selon la banque et parfois
  l'organisme (ex. BMCI Leasing ≠ CIH Leasing) ; logique de résolution : règle spécifique à
  l'organisme > règle pour les autres organismes > règle générale par défaut.
- **Suivi jusqu'au paiement** : les commissions générées sont intégrées au circuit de validation et
  de rapprochement mensuel, visibles jusqu'à leur règlement effectif.
- **Recherche par période** : chacune des trois dates d'une commission (émission, opération, valeur)
  peut être filtrée indépendamment sur une plage précise.
- **Configuration sans intervention technique** : montants et règles modifiables depuis
  l'interface d'administration .
- **Export PDF à la demande** : la liste des commissions peut être exportée en PDF en un clic, filtres appliqués — un document prêt à partager ou archiver sans ressaisie ; les encours par banque s'exportent depuis le Récapitulatif des États des encours.

---

G-Banque prend également en charge les situations qui s'écartent du cours normal des opérations —
impayées, opérations erronées et restitutions — avec la même traçabilité que les opérations
standards.

---

## Chapitre 26 — Impayées

### Ce que ce module résout

G-Banque centralise le suivi des chèques, effets et autres moyens de paiement rejetés par les
banques de Staport — encaissements comme décaissements — avec un état à jour en permanence et une
traçabilité complète de chaque régularisation.

### Ce que le système apporte

- **Suivi centralisé** : toutes les impayées suivies dans un écran unique, avec un état (prévue,
  réglée) toujours à jour, filtrable par banque, motif, type (encaissement/décaissement) et statut.
- **Recherche par période** : chacune des trois dates d'une impayée (émission, opération, valeur)
  peut être filtrée indépendamment sur une plage précise.
- **Vue des encours par banque** : montant total non encore régularisé consultable instantanément,
  par banque et par type.
- **Rapprochement bancaire intégré** : la régularisation rattache directement l'impayée au
  rapprochement du mois, avec calcul automatique de la TVA associée, sans ressaisie.
- **Protection contre les erreurs** : une impayée déjà régularisée ne peut plus être supprimée.
- **Traçabilité complète** : chaque impayée reste reliée au moyen de paiement d'origine qui l'a
  générée ; toute création, modification ou suppression est auditée.
- **Export PDF à la demande** : la liste des impayées peut être exportée en PDF en un clic, filtres appliqués — un document prêt à partager ou archiver sans ressaisie ; les encours s'exportent depuis le Récapitulatif des États des encours.

## Chapitre 27 — Opérations Erronées

### Ce que ce module résout

G-Banque centralise le suivi des opérations bancaires enregistrées par erreur et devant être
régularisées, avec un état à jour en permanence et une traçabilité complète de chaque correction.

### Ce que le système apporte

- **Suivi centralisé** : toutes les opérations erronées suivies dans un écran unique, avec un état
  (prévue, réglée) toujours à jour, filtrable par banque, motif, statut et libellé.
- **Recherche par période** : chacune des trois dates d'une opération erronée (émission, opération,
  valeur) peut être filtrée indépendamment sur une plage précise.
- **Vue des encours par banque** : montant total non encore régularisé consultable instantanément.
- **Rapprochement bancaire intégré** : la régularisation rattache directement l'opération au
  rapprochement du mois, avec calcul automatique de la TVA associée, sans ressaisie.
- **Protection contre les erreurs** : une opération erronée déjà régularisée ne peut plus être
  supprimée.
- **Traçabilité complète** : chaque opération erronée reste reliée au moyen de paiement d'origine
  concerné ; toute création, modification ou suppression est auditée.
- **Export PDF à la demande** : la liste des opérations erronées peut être exportée en PDF en un clic, filtres appliqués — un document prêt à partager ou archiver sans ressaisie ; les encours par banque s'exportent depuis le Récapitulatif des États des encours.

## Chapitre 28 — Provision

### Ce que ce module résout

G-Banque permet désormais d'anticiper les mouvements de trésorerie à venir — encaissements comme
décaissements — via des provisions manuelles rattachées à une banque, avant même que l'opération ne
soit constatée sur le relevé bancaire, avec une traçabilité complète de chaque régularisation.

### Ce que le système apporte

- **Anticipation des deux sens de trésorerie** : contrairement aux autres écritures manuelles
  ponctuelles (opérations erronées, restitutions), une même provision peut représenter aussi bien un
  encaissement qu'un décaissement à venir, selon le sens choisi à la création.
- **Suivi centralisé** : toutes les provisions suivies dans un écran unique, avec un état (prévue,
  réglée) toujours à jour, filtrable par banque, motif, sens et libellé.
- **Catégorisation complète** : les motifs disponibles incluent les opérations d'importation.
- **Recherche par période** : chacune des trois dates d'une provision (émission, opération, valeur)
  peut être filtrée indépendamment sur une plage précise.
- **Vue des encours par banque, par sens** : montant total non encore régularisé consultable
  instantanément, décaissements et encaissements présentés séparément.
- **Rapprochement bancaire intégré** : la régularisation rattache directement la provision au
  rapprochement du mois, avec calcul automatique de la TVA associée (déductible pour un
  décaissement, collectée pour un encaissement), sans ressaisie.
- **Protection contre les erreurs** : une provision déjà régularisée ne peut plus être supprimée.
- **Traçabilité complète** : toute création, modification ou suppression est auditée (auteur,
  horodatage).
- **Export PDF à la demande** : la liste des provisions peut être exportée en PDF en un clic, filtres appliqués — un document prêt à partager ou archiver sans ressaisie ; les encours par banque s'exportent depuis le Récapitulatif des États des encours.

## Chapitre 29 — Restitution

### Ce que ce module résout

G-Banque centralise le suivi des sommes que les banques doivent reverser à Staport (restitutions),
avec un état à jour en permanence et une traçabilité complète de chaque régularisation.

### Ce que le système apporte

- **Suivi centralisé** : toutes les restitutions suivies dans un écran unique, avec un état
  (prévue, réglée) toujours à jour, filtrable par banque, statut et libellé.
- **Recherche par période** : chacune des trois dates d'une restitution (émission, opération,
  valeur) peut être filtrée indépendamment sur une plage précise.
- **Vue des encours par banque** : montant total non encore encaissé consultable instantanément.
- **Rapprochement bancaire intégré** : la régularisation rattache directement la restitution au
  rapprochement du mois, avec calcul automatique de la TVA associée, sans ressaisie.
- **Traçabilité complète** : toute création, modification ou suppression est auditée (auteur,
  horodatage).
- **Export PDF à la demande** : la liste des restitutions peut être exportée en PDF en un clic, filtres appliqués — un document prêt à partager ou archiver sans ressaisie ; les encours par banque s'exportent depuis le Récapitulatif des États des encours.

---

L'ensemble de ces opérations, standards comme anomalies, converge chaque mois vers le
rapprochement bancaire, où G-Banque garantit la cohérence entre la comptabilité de Staport et la
réalité de chaque compte.

---

## Chapitre 30 — Rapprochement

### Ce que ce module résout

Le rapprochement bancaire mensuel est l'opération qui garantit que la comptabilité de Staport
reflète fidèlement la réalité de chaque compte bancaire. G-Banque structure cette opération pour
chaque banque autour d'un cycle mensuel clair : une période En cours qui accueille les mouvements,
une Clôture provisoire qui fige les chiffres en vue d'un contrôle, et une Clôture définitive qui
verrouille la période de façon permanente.

### Ce que le système apporte

- **Ouverture automatique de chaque période** : dès qu'une banque est créée ou qu'une période est
  clôturée provisoirement, le mois suivant s'ouvre automatiquement avec le bon solde de départ —
  aucun report manuel.
- **Calcul continu et fiable** : solde de fin, total débit, total crédit et TVA due sont toujours
  calculés à partir des mouvements réels de chaque banque suivie, jamais saisis ni approximés.
- **Cohérence garantie entre périodes** : toute correction apportée pendant la Clôture provisoire
  répercute automatiquement le nouveau solde sur la période suivante — aucun décalage de solde ne
  peut se glisser sans être corrigé.
- **Verrouillage définitif fiable** : une fois une période clôturée définitivement (auteur et date
  historisés), les soldes et les montants ne bougent plus — protège l'intégrité des chiffres remis à
  la comptabilité ou à l'administration fiscale. Seules les corrections de dates, de libellé et de TVA
  restent possibles, toutes historisées.
- **Rapports prêts à l'emploi, filtrables à la demande** : un rapport PDF de chaque période est
  généré en un clic, en version Finance (avec TVA) ou Comptabilité (sans TVA), sans mise en forme
  manuelle — soit sur l'ensemble de la période, soit restreint aux transactions correspondant aux
  filtres appliqués par l'équipe Finance, pour ne partager que l'information pertinente.
- **Recherche par période** : sur l'écran de détail d'un rapprochement, chacune des trois dates
  d'une transaction (émission, opération, valeur) peut être filtrée indépendamment sur une plage
  précise.
- **Couverture** : l'ensemble des banques suivies dans G-Banque, quel que soit le module d'origine
  des mouvements qui leur sont rattachés.

---

En amont de ce rapprochement mensuel, G-Banque offre à l'équipe Finance un point d'entrée unique
pour visualiser et valider l'ensemble des opérations en attente d'une banque, tous types confondus,
avant qu'elles n'alimentent le rapprochement.

---

## Chapitre 31 — États des encours et Récapitulatif

### Ce que ce module résout

Chaque mois, Staport traite des dizaines d'opérations bancaires de nature très différente —
échéances de crédit, chèques, virements, LCN, préfinancement, agios, impôts et taxes, et bien
d'autres. Avant qu'une opération ne devienne une écriture bancaire officielle, elle doit être
vérifiée puis validée contre le relevé réel de la banque. États des encours donne à l'équipe Finance
un point d'entrée unique pour voir, filtrer et valider — une par une ou en lot — toutes les
opérations en attente d'une banque donnée, quel que soit leur type d'origine.

### Ce que le système apporte

- **Un seul écran pour toutes les opérations en attente** : une vingtaine de types d'opérations
  (crédits leasing et CMT, moyens de paiement, préfinancement, factoring, droits constatés,
  décomptes, commissions, agios, prélèvements, frais bancaires, impôts et taxes, restitutions,
  opérations erronées, impayées, provisions) regroupés par type sous forme de cartes, avec pour chacune
  le nombre d'opérations, les totaux débit et crédit et le nombre d'opérations échues. Encaissements
  et décaissements figurent dans le **même** tableau : la lecture de la position du mois se fait
  d'un seul coup d'œil, avec les totaux côte à côte.
- **Une vue d'ensemble, puis un espace de travail concentré sur chaque type** : à l'arrivée, une carte
  par type d'opération (nombre, débit, crédit, répartition, échues) ; un clic ouvre le type, sur toute la
  largeur de l'écran, avec ses propres filtres et ses boutons d'action toujours visibles. Un lien « échues »
  ouvre directement un type limité à ses opérations échues, et un sélecteur permet de passer d'un type à
  l'autre sans repasser par les cartes.
- **Un écran qui retient où l'on en était** : après avoir créé ou corrigé une opération, l'utilisateur
  retrouve l'écran exactement comme il l'a quitté — même type, mêmes filtres, même page — et la ligne
  modifiée est mise en évidence. Plus de refiltrage à chaque aller-retour : un gain de temps direct sur
  les mois chargés, et moins de risques d'erreur d'attention. La banque est aussi présélectionnée à la
  création.
- **Des filtres à deux niveaux, sans surcharge** : deux filtres globaux seulement (sens et type de
  transaction) pour la vue d'ensemble, et des filtres propres à chaque type (libellé, numéro de pièce,
  montant, période, motif) pour aller droit à l'opération cherchée. L'ajout d'une opération se fait depuis
  la barre du haut (toutes les sources, avec recherche) ou directement depuis l'écran du type.
- **Les mêmes gestes pour tous les types** : valider une opération, valider un lot, créer une
  opération, corriger une opération en attente — la démarche et les champs sont identiques quel que
  soit le type, ce qui réduit le temps de prise en main, les erreurs de saisie et la dépendance à une
  personne en particulier. Une nouvelle famille d'opérations s'intègre ensuite sans rien changer au
  parcours des utilisateurs.
- **Recherche transversale** : un seul champ « Libellé / Observation » (qui couvre aussi émetteur et
  organisme), le numéro de pièce, le montant, le motif, la période et le sens permettent de retrouver
  une opération parmi toutes les autres en quelques secondes ; un lien vers l'écran tel qu'il est
  affiché peut être partagé avec un collègue.
- **Alerte sur les échéances** : les opérations arrivées à échéance sont signalées directement sur
  chaque carte et dans les indicateurs globaux, pour qu'aucune échéance ne passe inaperçue.
- **Corrections maîtrisées après validation** : une transaction validée peut être corrigée (dates,
  libellé, TVA) même après la clôture définitive du mois, et annulée tant que le mois n'est pas
  définitivement clôturé ; une date de valeur corrigée relance aussitôt le calcul des agios concernés
  et un avertissement signale tout agios déjà payé à revoir. L'opération d'origine reste
  toujours cohérente avec la transaction, sans ressaisie. Le retour « en cours » manuel d'une opération rapprochée (réservé à l'administrateur système)
  supprime proprement sa transaction : plus aucune opération « en cours » ne reste liée à une écriture bancaire.
- **Prévisionnel et réalisé jamais confondus** : chaque écran indique explicitement s'il présente
  des opérations *attendues* (pas encore passées en banque) ou *réalisées* (déjà passées sur le
  compte). Les totaux de chaque nature sont affichés là où ils sont produits, et nulle part
  ailleurs — ce qui évite de lire un montant prévisionnel comme s'il était acquis.
- **Validation en lot fiable** : plusieurs opérations similaires validées en une seule action, avec
  un contrôle tout-ou-rien qui élimine tout risque de validation partielle et toute erreur de
  saisie répétée.
- **Cohérence garantie avec le rapprochement** : chaque validation alimente automatiquement la
  bonne période de rapprochement de la banque concernée, sans ressaisie ni erreur d'affectation.
- **Rapports prêts à l'emploi** : récapitulatif global, récapitulatif détaillé par catégorie et
  projection du solde jusqu'à la fin du mois ou du trimestre, générés en PDF à la demande, pour une
  banque donnée ou pour l'ensemble du groupe ; export PDF des lignes filtrées depuis le Récapitulatif.
- **Visibilité en temps réel, au mois comme au trimestre** : à tout moment, projection du solde de
  chaque banque à la fin du mois ou à la fin du trimestre, au choix, sans attendre la clôture de la
  période — élimine le risque d'opération oubliée. Le même horizon s'applique d'un clic au tableau de
  bord, au Récapitulatif et aux rapports : tous les chiffres d'une même lecture sont cohérents entre eux.
- **Un plan de trésorerie prévisionnel trimestriel, sans tableur** : l'écran Trésorerie prévisionnelle
  construit automatiquement, pour le groupe ou pour une banque, le plan de trésorerie semaine par semaine
  jusqu'à la fin du mois, ou mois par mois jusqu'à la fin du trimestre, à partir des opérations déjà
  saisies dans G-Banque. Il est toujours à jour, sans consolidation manuelle.
- **Une réponse immédiate : « est-ce que ça va ? »** : dès l'ouverture, le total du groupe et une carte
  par banque, classées par urgence, montrent qui est en besoin, de combien, pour quel jour et depuis
  combien de jours, et quelle banque a un excédent pour y répondre. La direction sait, plusieurs semaines
  à l'avance, quand et de combien solliciter une banque, au lieu de le découvrir sur le relevé.
- **Le plan de trésorerie de chaque banque raconté comme une histoire** : une page par banque relate le mois
  période par période — solde de départ, sorties et entrées, jour où la facilité de caisse prend le relais, jour où
  elle est dépassée et opération qui le provoque, point bas — avec la consommation de la facilité de caisse suivie
  à chaque étape. Les équipes voient d'un coup d'œil quand agir et pourquoi, filtrent par source, sens ou montant
  sans jamais fausser les soldes, et retrouvent le plan classique en vue tableau.
- **Une vue de position par banque** : un tableau banques × périodes, coloré en vert, orange ou rouge et doté de la
  consommation de la facilité de caisse, qui permet de repérer le compte en difficulté d'un coup d'œil, avec le
  total du groupe — et un récit du groupe, du plus urgent au plus serein, qui rappelle qu'une facilité de caisse ne
  couvre que sa propre banque. Les devises ne sont jamais additionnées : un total par devise, pour
  qu'aucun chiffre ne soit faux.
- **Une console unique et une grille Banque › Source** : tous les filtres (horizon, devise, banque, période)
  et l'export PDF sont réunis dans une seule barre toujours visible ; la grille montre d'un coup d'œil qui
  est en difficulté, et chaque banque se déplie sur ses sources (leasing, CMT, chèques…) pour voir ce qui
  pèse le plus. L'export suit ce que l'on regarde, sans réglage supplémentaire.
- **De l'alerte à la cause en deux clics** : un clic sur une banque ou sur une case ouvre son détail — le
  solde le plus bas et son jour, le besoin au-delà de la facilité de caisse, les opérations qui
  composent la période et les plus grosses opérations à venir, dont celui qui crée le solde le plus bas. Les flux
  sont regroupés en quatre familles lisibles (règlements, financements, charges bancaires, autres) ; le
  plan s'exporte en PDF pour les comités et les échanges avec les banques. D'un clic sur une opération, on
  arrive dans les encours du mois en cours, déjà filtrés sur ce qu'on regardait : plus de ressaisie ni de
  choix de période, et les réglages de l'écran sont rappelés et conservés.

---

Enfin, deux fonctions transverses soutiennent l'ensemble de ces modules au quotidien : la
traçabilité complète de chaque action via les Logs, et l'information automatique des équipes via
les Notifications.

---

## Chapitre 32 — Logs

### Ce que ce module résout

G-Banque conserve la trace de chaque création, modification et suppression réalisée sur les données
financières de Staport, tous modules confondus, et met cette traçabilité à disposition dans un écran
de consultation dédié.

### Ce que le système apporte

- **Traçabilité complète** : chaque opération sensible sur une donnée financière est historisée
  avec son auteur et sa date, sans configuration supplémentaire, sur l'ensemble des modules métier
  de G-Banque.
- **Recherche ciblée** : le journal est consultable par utilisateur, type d'opération, notion
  métier et période.
- **Détail avant/après** : pour toute modification, les valeurs exactes avant et après restent
  consultables, champ par champ — renforce le contrôle interne et la capacité d'audit de Staport.
- **Accès** : réservé à l'administrateur système.

## Chapitre 33 — Notifications

### Ce que ce module résout

G-Banque tient chaque utilisateur informé, en temps réel et sans action de sa part, des échéances
importantes qui approchent (contrats de leasing, crédits moyen terme, lignes fonctionnelles), et
permet à l'administration de diffuser une information générale à toute l'équipe en un clic.

### Ce que le système apporte

- **Alerte automatique des échéances** : chaque semaine, les échéances de leasing, crédit moyen
  terme et lignes fonctionnelles approchant de leur expiration génèrent automatiquement une
  notification, sans surveillance manuelle — réduit le risque d'oubli sur ces échéances.
- **Diffusion d'information générale** : l'administration peut informer instantanément tous les
  utilisateurs connectés d'un message important, avec un historique complet (auteur, date) des
  diffusions.
- **Visibilité immédiate** : un compteur de notifications non lues, visible en permanence, garantit
  qu'aucune alerte importante ne passe inaperçue.
- **Accès** : consultation ouverte à tous les utilisateurs authentifiés ; déclenchement automatique
  sur Leasing, Crédit Moyen Terme et Lignes Fonctionnelles ; déclenchement manuel réservé à
  l'administrateur système.

---

## Chapitre 34 — Exports PDF et Excel

### Ce que ce chantier résout

Les états remis à la direction, aux banques et aux auditeurs ont désormais une présentation unique, sobre et
professionnelle, quel que soit le module qui les produit.

### Ce que le système apporte

- **Une charte unique** pour tous les documents : noir sur blanc, filets fins, total sous double filet ; le vert et le
  rouge ne servent qu'à signaler un montant ou un statut qui compte (crédit / débit, payé / prévu, disponible /
  dépassement). Un état se lit d'un coup d'œil et s'imprime proprement.
- **Toutes les listes exportables en PDF et en Excel**, avec le choix des colonnes et le rappel des filtres : plus de
  trente listes (moyens de paiement, marchés et opérations, charges bancaires, anomalies, financements, cautions,
  leasing, crédit spot) partagent le même bouton « Exporter ».
- **Des fichiers Excel directement exploitables** : montants et dates réels (sommes, tris, tableaux croisés), en-tête
  figé, filtres posés, impression sur une page en largeur.
- **Des documents fiables** : pagination exacte (« Page n sur N »), aucun total isolé en haut d'une page, dossier d'un
  marché sans page vide et deux fois plus compact, sommaire des marchés actifs complété des décomptes encaissés.
