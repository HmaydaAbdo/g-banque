# Guide utilisateur — Département Finance

> Ce guide couvre les fonctionnalités accessibles au profil **Finance** (Membre ou Directeur du département Finance).

---

## Exporter une liste (PDF ou Excel)

Toutes les listes de l'application s'exportent de la même façon (depuis le 02/12/2026 pour celles qui n'avaient qu'un
bouton « Exporter PDF ») :

1. Appliquer les filtres souhaités : l'export reprend **toutes** les lignes filtrées, pas seulement la page affichée.
2. Cliquer sur **Exporter** (survoler le bouton affiche une info-bulle qui rappelle ce qu'il fait) : un panneau s'ouvre
   sous le bouton.
3. Choisir le format, **PDF** (présélectionné) ou **Excel**.
4. Décocher les colonnes à exclure, ou utiliser **Toutes** / **Aucune** (au moins une colonne reste cochée).
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** : le fichier se télécharge.

Présentation des fichiers : noir sur blanc, sans couleur de fond, chaque cellule entourée d'une bordure gris foncé. Seuls certains montants et statuts sont en couleur :
vert pour un crédit, un encaissement, un disponible positif ou un statut payé / réglé / actif ; rouge pour un débit,
un décaissement, un dépassement ou un statut prévu / en cours / archivé. Chaque colonne de montants est totalisée en
bas du tableau, et un total ne se retrouve jamais seul en haut d'une page. Dans l'Excel, les montants et les dates sont
de vraies valeurs (triables, additionnables), la ligne d'en-tête reste visible au défilement et chaque colonne a un
filtre.

## Se connecter

1. Ouvrir G-Banque dans le navigateur.
2. Saisir votre **identifiant** et votre **mot de passe**.
3. Cliquer sur **Se connecter**.

Après connexion, vous êtes redirigé automatiquement vers le **tableau de bord Finance**.

> **Compte verrouillé ?** Après 5 tentatives échouées consécutives, l'accès est bloqué 15 minutes. Aucune action n'est nécessaire — le décompte est automatique.

> **Durée de la session.** Une fois connecté, vous restez connecté jusqu'à **8 heures** (une journée de travail), même si vous rechargez la page ou ouvrez G-Banque dans un autre onglet. Au-delà, le message **« Session expirée — Votre session a expiré, veuillez vous reconnecter. »** s'affiche et vous êtes renvoyé vers la page de connexion : reconnectez-vous pour continuer. Le même message apparaît si votre compte a été désactivé entre-temps.


> **Mode clair ou sombre.** G-Banque s'ouvre toujours en **mode clair**. Le bouton lune/soleil de la barre du haut bascule en mode sombre ; votre choix est mémorisé sur votre navigateur.

---

## Tableau de bord Finance

*Accès : sidebar → Accueil (ou automatiquement à la connexion)*

**Demandes de caution** *(26/11/2026, bandeau compact le 30/11/2026)* : sous la barre d'outils et
au-dessus des cartes banques, un bandeau d'une seule ligne donne le nombre de demandes de caution
dans chaque état du circuit, sous forme de pastilles : **À valider DT**, **À valider DAF**,
**À récupérer par secrétariat**, **À déposer sur le portail** et **Refusée**. Une pastille à zéro est grisée. Survolez une pastille pour voir ce
qui reste à faire ; cliquez dessus pour ouvrir la liste des demandes filtrée sur cet état. Cliquez
sur **Demandes de caution**, au début du bandeau, pour ouvrir la liste complète. Si les nombres ne
peuvent pas être chargés, le bandeau affiche « Indicateurs indisponibles » avec un bouton
**Réessayer**.

Le tableau de bord affiche en temps réel la situation de chaque compte bancaire :

- **Solde disponible** : calculé à la volée depuis les transactions enregistrées.
- **Plafond FC** (Financement Court terme) : encours utilisé vs plafond autorisé.
- **Disponibilité FC** *(nouveau, 31/08/2026)* : Solde actuel + Plafond FC, calculée pour le jour
  même (sans projection de fin de mois). En vert si positive (marge disponible sous le plafond), en
  rouge si négative (plafond dépassé).
- **Échus LCN** : effets de commerce arrivés à échéance.
- **Échus Virements** : virements dont la date d'échéance est passée.

### Choisir l'horizon de la prévision (fin de mois / fin de trimestre)

Chaque carte de banque a deux tuiles : **Aujourd'hui** (situation du jour) et une tuile de **prévision**.
La liste déroulante d'horizon (**Fin de mois** ou **Fin de trimestre**), en haut à droite du tableau de bord,
règle cette tuile pour toutes les cartes à la fois :

1. Ouvrir la liste et choisir **Fin de mois** (choix par défaut) ou **Fin de trimestre**.
2. Les cartes se rechargent. Le titre de la tuile rappelle l'horizon et sa date (ex. « Fin de trimestre
   · 31/12 »). La tuile affiche les **encours entrées** et **encours sorties** encore à valider jusqu'à
   cette date, le **solde prévu** (solde actuel + entrées − sorties) et la **disponibilité** prévue
   (solde prévu + facilité de caisse ; « Besoin » en rouge si elle est négative).

Le trimestre est le trimestre civil en cours (janvier-mars, avril-juin, juillet-septembre,
octobre-décembre). **Fin de mois** est toujours affichée à l'ouverture du tableau de bord et après un
rechargement de la page (F5) ; **Fin de trimestre** n'est active que si vous la choisissez vous-même, et votre
choix est gardé si vous revenez sur le tableau de bord avec le bouton « précédent ». Il sert aussi aux téléchargements **Récap détaillé** et
présélectionne la période du **Récap global** (voir ci-dessous).

### Lire la consommation de la facilité de caisse

Les deux tuiles d'une carte (**Aujourd'hui** et la tuile de l'horizon) se terminent chacune par une **barre** :
elle montre quelle part du plafond de la facilité de caisse est utilisée, d'après le solde actuel ou le solde prévu.

- Barre **vide (0 %)** : le solde est positif, la facilité de caisse n'est pas utilisée.
- Barre **bleue** : moins de 70 % du plafond utilisé. Barre **orange** : de 70 % à 100 %. Barre **rouge et pleine** :
  le plafond est dépassé.
- Au-dessus de la barre : le montant de facilité de caisse utilisé (ou « FC non utilisée ») et le pourcentage du
  plafond. Le plafond lui-même est sur la ligne **Facilité caisse** ; la ligne **FC disponible** indique ce qu'il en
  reste aujourd'hui.
- Quand le découvert est très faible par rapport au plafond (moins de 1 %), le pourcentage s'affiche avec une
  décimale (par exemple « 0,2 % ») et la barre garde une petite largeur visible : tant que la facilité de caisse est
  entamée, l'affichage n'indique jamais « 0 % ».
- Un **solde négatif** (actuel ou prévu) est affiché en rouge, précédé du signe **−**.
- La ligne du bas annonce la situation : **Disponibilité** en vert, **Besoin — couvert par FC** en orange (le solde est
  négatif mais le plafond le couvre ; le montant est le découvert), **Besoin — dépassement** en rouge (le plafond ne
  suffit pas ; le montant est la part non couverte).
- Une banque sans facilité de caisse affiche « Aucune », « FC disponible : — » et un emplacement en pointillés
  « Sans facilité de caisse » à la place de la barre.

### Voir les opérations qui composent les encours d'une banque

Sur la tuile de prévision d'une carte, les lignes **Encours entrées** et **Encours sorties** sont cliquables (une
petite flèche et un survol les signalent).

1. Cliquer sur **Encours entrées** ou **Encours sorties**. Une fenêtre s'ouvre avec les opérations jusqu'à la date
   de l'horizon choisi.
2. En haut de la fenêtre, trois boutons — **Entrées**, **Sorties**, **Tout** — donnent chacun le nombre
   d'opérations et le total. Celui de la ligne cliquée est déjà sélectionné ; cliquer sur un autre pour changer de
   vue.
3. Les opérations sont rangées dans le temps, d'après la date qui sert aussi à l'horizon (date d'émission, ou
   d'échéance pour le leasing, le CMT et les LCN) : **Échues** d'abord (avec la mention « à régulariser »), puis chaque
   semaine (fin de mois) ou chaque mois (fin de trimestre). Les périodes vides n'apparaissent pas.
4. Dans chaque période, les **entrées** puis les **sorties** sont regroupées par **source** (Leasing, LCN, Virements,
   Agios, etc.). Cliquer sur une source pour replier ou déplier ses opérations (date, libellé, numéro, montant).
   Dans la vue **Tout**, chaque période indique aussi son solde **net**.
5. Fermer avec la croix, la touche Échap ou un clic à côté de la fenêtre. Le lien **Ouvrir les états des
   encours** mène à l'écran de la banque.

Si les opérations ne se chargent pas, un message l'indique : fermer la fenêtre et recommencer.

Pour aller plus loin :
- le plan de trésorerie de toutes les banques s'ouvre depuis le menu latéral, rubrique **Trésorerie prévisionnelle** ;
- l'icône de **courbe** au pied d'une carte ouvre le plan de trésorerie de cette banque seulement.
Voir « Trésorerie prévisionnelle » ci-dessous.

### Synchronisation FunPaiement

Pour récupérer les données depuis le système de paiement externe :

1. Cliquer sur le bouton **Synchroniser FunPaiement** dans le tableau de bord.
2. Patienter pendant le traitement — le tableau se rafraîchit automatiquement.

> La synchronisation peut être lancée à tout moment. En cas d'écart entre G-Banque et FunPaiement, relancer une synchronisation avant de saisir des corrections manuelles.

### Télécharger les récapitulatifs PDF

- **Récap global** (toutes banques) : bouton **Récap global** en haut du tableau de bord — rapport
  consolidé de trésorerie pour l'ensemble des banques. La fenêtre « Choisir la période du
  récapitulatif » présente trois grandes cartes, dont une seule peut être choisie : **À ce jour**,
  **Fin de mois** ou **Fin de trimestre**. Chaque carte rappelle la date qu'elle recouvre (ex.
  « Jusqu'au 31 déc. 2026 ») ; la carte choisie se met en évidence avec une coche. Le choix est
  présélectionné sur l'horizon du tableau de bord ; on peut aussi choisir avec les flèches du clavier.
  Cliquer sur **Télécharger** lance ensuite le téléchargement. Le titre et les libellés du
  PDF (soldes, disponibilité FC) rappellent la période et sa date ; les opérations en retard non
  encore validées restent toujours incluses.
- **Récap détaillé** (toutes banques) : bouton **Récap détaillé** en haut du tableau de bord. La partie
  « à venir » va du lendemain jusqu'à l'horizon choisi sur le tableau de bord (fin de mois ou fin de
  trimestre), et la dernière ligne donne le solde prévu à cette date. Une catégorie (Leasing, CMT,
  Agios...) n'apparaît que si au moins une banque y porte un montant non nul.
- **Récap détaillé d'une banque** : bouton **Récap détaillé** (icône de téléchargement) sur la carte de
  la banque concernée — même contenu, même horizon, pour cette banque seulement.

---

## Trésorerie prévisionnelle

*Accès : sidebar → Trésorerie prévisionnelle, ou tableau de bord → bouton **Trésorerie** (toutes les
banques) ou icône de courbe d'une carte (le plan de cette banque s'ouvre directement). Droits : membres et
directeurs Finance, administrateur système.*

Cet écran répond à une question : **« est-ce que ça va ? »** Il part du solde actuel de chaque banque et
y ajoute les encaissements et les décaissements encore à valider, période par période, jusqu'à la fin du
mois ou du trimestre. Il ne modifie aucune opération : c'est une consultation, toujours à jour. Comme la page
d'une banque, il propose une barre de filtres unique et deux vues : **Récit** et **Tableau**.

### La barre de filtres

Une seule ligne, toujours visible quand vous faites défiler la page :
1. **Banques** : cochez une ou plusieurs banques pour restreindre l'écran ;
2. **Sens** : tous, entrées ou sorties ;
3. **Sources** : une ou plusieurs sources (le nombre d'opérations est indiqué) ;
4. **Montant** : choisissez la comparaison (≥, >, =, ≤, <) puis saisissez le montant ;
5. **Recherche** : un mot du libellé, de l'observation ou un numéro de pièce ;
6. **Horizon** : fin de mois (une colonne par semaine, du lundi au dimanche) ou fin de trimestre (une colonne par
   mois) ;
7. **Devise** : seulement si vos banques n'ont pas toutes la même devise ;
8. **Exporter PDF** : le plan du total (« Total groupe », ou « Total MAD » s'il y a plusieurs devises). Le plan
   d'une banque s'exporte depuis sa page.

Les filtres actifs s'affichent en pastilles (une croix pour retirer chacun) avec le nombre d'opérations retenues et
leurs totaux ; **Effacer les filtres** remet tout à zéro. Les soldes ne changent pas : ils comptent toujours toutes
les opérations. Vos choix sont gardés si vous revenez sur l'écran avec « précédent » ou si vous rechargez la page.

### La vue Récit

- **Une phrase** résume le groupe : d'où il part, combien sort et entre, où il termine. Elle rappelle qu'**une
  facilité de caisse ne couvre que sa propre banque** : le groupe peut être positif pendant qu'une banque est en
  besoin. Elle nomme les banques en dépassement et celles qui utilisent leur facilité, avec leur premier jour.
- **À surveiller** : une carte par banque, de la plus urgente à la plus sereine, avec le solde final, la barre de
  facilité de caisse et le statut — **Disponibilité** (vert), **Besoin · couvert par FC** (orange), **Besoin ·
  dépassement** (rouge). Pour une banque en besoin, « depuis N j » indique depuis combien de jours (« nouveau » si
  c'est apparu aujourd'hui). Cliquez sur une carte pour ouvrir le plan de la banque.
- **La frise** : « À ce jour » (les opérations dont la date est atteinte, comptées dès aujourd'hui), puis chaque
  semaine ou chaque mois. Chaque étape montre le solde du groupe et combien de banques sont en dépassement,
  couvertes par la facilité de caisse ou sereines. **Cliquez sur une étape** pour lister ses banques (solde,
  barre de facilité de caisse, flux, statut), les plus urgentes d'abord ; cliquez sur une banque pour ouvrir son
  plan sur cette période et y lire les opérations. **Tout ouvrir / Tout fermer** agit sur toutes les étapes.
- **Les jalons** (losanges datés) signalent, banque par banque, quand le solde passe sous zéro et quand la
  facilité de caisse est dépassée, avec l'opération qui en est la cause. Cliquez sur un jalon pour ouvrir la banque.

### La vue Tableau

Une ligne par banque, une colonne par période. Chaque case donne le **solde à la fin de la période** (abrégé :
« 1,2 M » = 1,2 million ; « 123 k » = 123 mille) avec sa barre de facilité de caisse ; **fond orange** : solde
négatif couvert par la facilité de caisse ; **fond rouge** : même avec la facilité de caisse, il manque de l'argent.
**Cliquez sur le nom d'une banque** pour la déplier en entrées et sorties par période ; **Tout déplier / Tout
replier** agit sur toutes. **Cliquez sur une case** pour ouvrir le plan de la banque sur cette période. La dernière
ligne est le **total du groupe** ; on n'additionne jamais des euros et des dirhams, un seul total de devise s'affiche à
la fois.

### Le plan de trésorerie d'une banque

La page raconte le mois de la banque. En haut : le nom, la devise, le plafond de facilité de caisse, la date du
calcul, le lien **Toutes les banques** et deux boutons pour choisir la vue : **Récit** ou **Tableau**.

**La barre de filtres** (une seule ligne, toujours visible) :
1. **Sens** : tous, entrées ou sorties ;
2. **Sources** : cochez une ou plusieurs sources (le nombre d'opérations est indiqué) ;
3. **Montant** : choisissez la comparaison (≥, >, =, ≤, <) puis saisissez le montant ;
4. **Recherche** : un mot du libellé, de l'observation ou un numéro de pièce ;
5. **Horizon** : fin de mois ou fin de trimestre ;
6. **Exporter PDF** : le plan complet de la banque à cet horizon (sans les filtres).

Les filtres actifs s'affichent dessous en pastilles (une croix pour retirer chacun), avec le nombre d'opérations
retenues et leurs totaux ; **Effacer les filtres** remet tout à zéro. Les soldes, eux, ne changent pas : ils comptent
toujours toutes les opérations.

**La vue Récit**
- Une phrase résume le mois : d'où vous partez, combien sort et entre, quand le compte passe sous zéro, quand la
  facilité de caisse ne suffit plus, et comment le mois se termine.
- La **frise** alterne des **étapes** (une par période : « À ce jour », puis chaque semaine ou chaque mois) et des
  **jalons** (losanges datés : Aujourd'hui, Le solde passe sous zéro, Facilité de caisse dépassée, Point bas).
- Chaque étape montre le solde d'ouverture et de clôture sur une règle colorée (vert : positif ; orange : couvert
  par la facilité de caisse ; rouge : au-delà du plafond), le flux net, la **barre de facilité de caisse utilisée**
  à la fin de la période (bleue, orange au-delà de 70 %, rouge au-delà du plafond) et une pastille par source.
- **Cliquez sur une étape** (ou Entrée / Espace au clavier) pour l'ouvrir : ses opérations apparaissent par sens,
  puis par source. **Tout ouvrir / Tout fermer** ouvre ou ferme toutes les étapes. La période du point bas est
  ouverte d'office.
- **Cliquez sur un jalon** : son étape s'ouvre, la page défile jusqu'à elle et l'opération qui a provoqué
  l'événement est surlignée en rouge.
- **Cliquez sur une opération** : les encours de la banque s'ouvrent sur le mois en cours, filtrés sur sa source et
  sur la période. « Précédent » vous ramène ici.

**La vue Tableau**
- Une colonne par période et une colonne Total. Lignes : solde d'ouverture, **Entrées** puis **Sorties** par
  catégorie (cliquez sur une catégorie pour la déplier en sources), flux net, **solde de clôture** (avec la barre
  de facilité de caisse), pourcentage de facilité utilisée et **disponibilité / besoin**.
- **Cliquez sur un montant de source** : ses opérations s'affichent sous le tableau ; cliquez sur une opération
  pour l'ouvrir dans les encours.

Vos choix (vue, filtres, horizon, étapes ouvertes) sont gardés si vous revenez sur la page avec « précédent ».

### Exporter le plan en PDF

Depuis la barre de l'écran global, **Exporter PDF** télécharge le plan du total ; depuis la page d'une banque, il
télécharge le plan complet de cette banque (sans les filtres). Le fichier est en format paysage, avec en titre le périmètre, l'horizon et sa date, la devise, et en
bas le solde le plus bas, la disponibilité la plus basse, le besoin et le nombre de jours à solde négatif.

> Le plan ne compte que les opérations saisies dans G-Banque et encore à valider. Une opération qui n'est
> pas encore saisie n'y figure pas : pensez à la saisir pour que le plan soit complet.

---

## Gérer les comptes bancaires

*Accès : sidebar → Les Comptes Bancaires*

### Consulter la liste des comptes

La liste affiche tous les comptes bancaires avec le logo, le nom, la devise (badge coloré) et le numéro de compte. Elle est paginée et triable.

**Rechercher** : saisir un nom dans le champ de recherche (résultats mis à jour automatiquement après un court délai).

### Créer un compte bancaire

1. Cliquer sur **Nouveau**.
2. Renseigner les informations :
   - **Nom** de la banque/agence
   - **Numéro de compte** : RIB exact à 24 chiffres
   - **Devise** : sélectionner dans la liste
   - **Adresse** et **Agence**
   - **Solde initial** : montant de départ du compte (obligatoire, positif ou nul)
   - **Logo** : obligatoire — cliquer sur la zone pour téléverser l'image
3. Valider.

> À la création, le premier rapprochement est initialisé automatiquement avec le solde initial saisi comme solde de départ. Ce montant n'est plus modifiable après la création.

### Modifier un compte bancaire

1. Cliquer sur l'icône **Modifier** sur la ligne du compte.
2. Modifier les informations souhaitées. Le logo est conservé si vous n'en téléversez pas un nouveau.
3. Valider.

### Supprimer un compte bancaire

> **Action réservée à l'administrateur système.** Le bouton "Supprimer" n'est visible que pour le profil SYSTEM_ADMIN.

1. Cliquer sur l'icône **Supprimer** sur la ligne du compte.
2. Confirmer la suppression dans la fenêtre d'avertissement.

> **Suppression impossible** dans les cas suivants :
> - Des **lignes fonctionnelles actives** (découvert, ligne de crédit, etc.) sont encore ouvertes sur ce compte — clôturer ou transférer les lignes d'abord.
> - Des **transactions sont en attente** de validation — les traiter avant de supprimer.
> - Le **solde du compte n'est pas nul** — équilibrer le compte avant suppression.
>
> La suppression d'un compte entraîne la suppression en cascade de ses lignes fonctionnelles associées. Cette action est irréversible.

### Consulter l'historique d'un compte

Cliquer sur le nom du compte (ou l'icône de détail) pour accéder à la vue d'historique des transactions.

---

## Module Crédit Moyen Terme (CMT)

*Accès : sidebar → Les Crédits Moyen Terme*

Un crédit à moyen terme (CMT) est un emprunt remboursé par prélèvements périodiques sur une banque. Chaque crédit génère automatiquement son plan de remboursement (les échéances) dès sa création.

Les listes (Crédits encours, en attente de main levées, archivés) affichent pour chaque crédit : ID, désignation, banque, montant nominal, taux, périodicité (ajoutée le 2026-07-27), durée, montant de l'échéance, date de début et statut (Terminé / En cours).

### Créer un crédit CMT

1. Aller dans **Les Crédits Moyen Terme → Les Crédits encours → Nouveau Crédit**.
2. Renseigner : désignation, banque de prélèvement, montant nominal, taux, périodicité (en mois), durée (nombre d'échéances), montant de l'échéance, date de début.
3. Valider → le plan de remboursement complet est généré automatiquement.

### Modifier ou supprimer un crédit CMT

- **Modifier** : depuis la liste des crédits encours, cliquer sur l'icône **Modifier**. Le plan de remboursement est régénéré automatiquement. Bloqué si au moins une échéance est déjà payée.
- **Supprimer** : réservé à l'administrateur système (bouton visible uniquement pour ce profil). Bloqué si au moins une échéance est déjà payée — dans ce cas, clôturer le crédit plutôt que de le supprimer.

> **Suppression d'une opération rapprochée (tous modules).** Si une transaction de rapprochement est liée à l'opération, la suppression est refusée avec le message « Suppression interdite : une transaction de rapprochement est liée à cette opération. Annulez d'abord la transaction depuis le rapprochement. » Annulez la transaction (ou remettez l'opération « en cours »), puis supprimez l'opération.

### Rechercher par période

Sur les écrans **Les Crédits encours**, **Les Crédits en attente de main levées** et **Les Crédits archivés**, un bouton **Période** ouvre un panneau permettant de filtrer les crédits par plage de date de début (du / au). Le bouton affiche le nombre de plages actives dès qu'un filtre est appliqué.

Sur le **Tableau d'amortissement**, le bouton **Période** ouvre un panneau à trois plages de dates indépendantes : date d'échéance, date d'opération, date de valeur. Chaque plage se filtre par date de début et/ou date de fin, sans qu'il soit nécessaire de renseigner les deux bornes.

### Consulter le tableau d'amortissement

Depuis la liste des crédits → cliquer sur l'icône **Tableau d'Amortissement**. Affiche toutes les échéances ainsi que les totaux (endettement, montant déjà payé, montant restant à payer). Filtrable par numéro d'échéance, statut, et plages de dates (échéance, opération, valeur) via le bouton **Période**.

> **Statut d'une échéance** : il ne se change pas à la main. Une échéance passe à **Payé** par sa validation (ou par le paiement de son moyen de paiement) et redevient **Prévu** par l'annulation de sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

> **Modifier une échéance** *(réservé à l'administrateur système)* : tant qu'une échéance est au statut **Prévu**, un bouton crayon de la colonne Actions du tableau d'amortissement ouvre une page dédiée de modification (voir « Modifier une échéance de leasing ou de CMT » dans le guide Administrateur). Les mêmes échéances sont aussi modifiables depuis **États des encours → Récapitulatifs** (bouton **Éditer**).

### Exporter en PDF

Un bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) est disponible sur les écrans **Les Crédits encours**, **Les Crédits en attente de main levées**, **Les Crédits archivés**, ainsi que sur le **Tableau d'amortissement** d'un crédit.

Le PDF généré reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran (désignation, banque, plage de date de début, ou pour le tableau d'amortissement : numéro d'échéance, statut, plages de dates échéance/opération/valeur) — pas seulement la page actuellement affichée. Pour le tableau d'amortissement, le PDF inclut aussi les totaux (endettement, montant déjà payé, montant restant à payer). Le fichier est téléchargé directement dans le navigateur.

### Suivre les encours

**Les Crédits Moyen Terme → Les Crédits encours** puis la vue Encours associée : encours total de CMT restant dû pour une banque, à la fin du mois en cours.

### Clôturer un crédit (main levée)

Quand toutes les échéances sont PAYE, le crédit apparaît dans **Les Crédits Moyen Terme → Les Crédits en attente de main levées**. Ouvrir le crédit → **Archiver**. Irréversible.

> Si des échéances restent PREVU, la clôture est bloquée.

### Alertes automatiques

Un traitement automatique (chaque dimanche à 14h30) détecte les crédits éligibles à la main levée et envoie une notification dans l'application.

---

## Gérer les lignes fonctionnelles

*Accès : sidebar → Les Lignes Fonctionnelles*

Une ligne fonctionnelle est une autorisation de financement accordée par une banque (plafond, taux,
période de validité), rattachée soit à toute l'activité d'une banque, soit à un marché précis.

### Consulter et gérer les natures de lignes fonctionnelles

*Accès : sidebar → Les Lignes Fonctionnelles → Les Natures des lignes Fonctionnelles*

Le référentiel des natures (Facilité de Caisse, Caution Administrative, Escompte, etc.) est
consultable et filtrable par code, libellé, description et portée.

- **Créer** : bouton **Ajouter une nature** → renseigner code, libellé, description et portée
  (Générale, Spécifique, ou les deux). Le code ne pourra plus être modifié après création.
- **Modifier** : icône crayon sur une ligne du tableau. Le champ code est verrouillé.
- **Supprimer** : icône corbeille, réservée à l'administrateur système. Bloquée si la nature est
  encore utilisée par une ligne fonctionnelle générale ou spécifique — un message l'indique.

**Exporter** : le bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) génère un fichier reprenant l'intégralité des
natures correspondant aux filtres actuellement appliqués (code, libellé, description, portée) —
pas seulement la page affichée. Le fichier est téléchargé directement dans le navigateur.

### Consulter et gérer les lignes fonctionnelles générales

*Accès : sidebar → Les Lignes Fonctionnelles → Les Lignes ponctuelles*

- **Les Lignes encours** : lignes générales actives, avec création, modification et gestion des
  sous-lignes (uniquement pour la nature "Caution Administrative").
- **Les Lignes archivées** : lignes désactivées, conservées pour historique.

**Créer / modifier une ligne générale :**

1. Cliquer sur **Nouveau** (ou l'icône **Modifier** sur une ligne existante).
2. Renseigner :
   - **Banque** (obligatoire)
   - **Nature** de ligne fonctionnelle (obligatoire) — seules les natures à portée Générale (ou
     Générale et Spécifique) sont proposées
   - **Marchés** (facultatif) : sélection multiple ; laisser vide pour une ligne couvrant
     l'ensemble de l'activité de la banque
   - **Plafond** (obligatoire, supérieur à zéro)
   - **Taux** (obligatoire, entre 0 et 100)
   - **Date de départ** et **Date de fin** (obligatoires ; la date de fin ne peut pas précéder la
     date de départ)
3. Valider — un message de confirmation est demandé avant l'enregistrement.

> La création est bloquée si une ligne active existe déjà pour la même banque (ou le même marché)
> et la même nature.

**Gérer les sous-lignes (nature "Caution Administrative" uniquement) :**

Lorsque la nature "Caution Administrative" est sélectionnée, une section **Sous-lignes** apparaît
dans le formulaire :

1. Cliquer sur **Ajouter une sous-ligne** : une fenêtre s'ouvre pour saisir sa nature (parmi les
   natures à portée Générale) et son plafond propre.
2. Une sous-ligne créée peut être modifiée ou retirée depuis cette même fenêtre, tant que la ligne
   mère n'est pas encore enregistrée / lors de sa modification ultérieure.
3. Chaque sous-ligne hérite automatiquement de la banque, du taux, des marchés et des dates de la
   ligne mère — seuls son plafond et sa nature sont propres à la sous-ligne.

> Une sous-ligne déjà enregistrée ne peut pas être modifiée, désactivée ou supprimée
> indépendamment : ces actions se font uniquement depuis sa ligne mère et s'appliquent
> automatiquement à toutes ses sous-lignes (par exemple, désactiver la ligne mère désactive toutes
> ses sous-lignes actives).
>
> Le total des plafonds des sous-lignes n'est pas automatiquement plafonné par le plafond de la
> ligne mère — un contrôle visuel du cumul est affiché dans le formulaire.

**Consulter l'historique (graphique)** : depuis la liste des lignes générales, l'icône dédiée
affiche l'évolution du taux et du plafond d'une ligne dans le temps, par banque et par nature.

**Exporter** : un bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) est disponible sur les écrans **Les Lignes
encours** et **Les Lignes archivées**. Le PDF reprend l'intégralité des lignes correspondant aux
filtres actuellement appliqués à l'écran (banque, nature, marché, statut) — pas seulement la page
affichée. Le fichier est téléchargé directement dans le navigateur.

### Consulter et gérer les lignes fonctionnelles spécifiques

*Accès : sidebar → Les Lignes Fonctionnelles → Les Lignes spécifiques*

- **Les lignes encours** : lignes spécifiques actives, rattachées à un marché. Le filtre **Encours au**
  affiche l'encours et le disponible des lignes de caution à une date passée (voir « Module Caution »).
- **Les lignes archivées** : lignes désactivées.
- Depuis une ligne, la vue de **suivi** affiche les opérations imputées sur le marché (droits
  constatés, factoring, préfinancement) avec les totaux débit / crédit / reste disponible.

**Créer / modifier une ligne spécifique :**

1. Cliquer sur **Nouveau** (ou l'icône **Modifier** sur une ligne existante).
2. Renseigner :
   - **Marché** (obligatoire) — recherche par numéro
   - **Nature** de ligne fonctionnelle (obligatoire) — seules les natures à portée Spécifique (ou
     Générale et Spécifique) sont proposées
   - **Plafond** (obligatoire, supérieur à zéro)
   - **Taux** (obligatoire, entre 0 et 100)
   - **Date de départ** et **Date de fin** (obligatoires ; la date de fin ne peut pas précéder la
     date de départ)
3. Valider — un message de confirmation est demandé avant l'enregistrement.

> La création est bloquée si une ligne active (générale ou spécifique) existe déjà pour ce marché
> et cette nature.

**Rechercher / filtrer** : les listes de lignes générales et spécifiques (encours et archivées)
sont paginées, triables, et filtrables selon les colonnes affichées (banque, marché, nature,
statut).

**Exporter** : un bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) est disponible sur les écrans **Les lignes
encours** et **Les lignes archivées**. Le PDF reprend l'intégralité des lignes correspondant aux
filtres actuellement appliqués à l'écran (banque, nature, marché, statut) — pas seulement la page
affichée. Le fichier est téléchargé directement dans le navigateur.

### Alertes d'expiration automatiques

Chaque dimanche, un traitement automatique vérifie la date de fin de chaque ligne active (générale
et spécifique) et envoie une notification dans l'application lorsqu'une échéance approche :

- **Avertissement** : la ligne expire dans un délai proche (3 mois par défaut) — à anticiper.
- **Alerte** : la ligne expire dans un délai très court (1 mois par défaut), ou est déjà expirée —
  action immédiate recommandée.

> Les seuils d'avertissement et d'alerte sont configurables par un administrateur système (voir
> guide Administration, section "Configuration Lignes Fonctionnelles").

---

## Module Leasing

*Accès : sidebar → Leasing*

### Gérer les organismes de leasing

Les organismes (ex. BMCI Leasing, SAHAM) doivent exister dans le référentiel avant de créer un contrat cadre.

- **Créer un organisme** : Leasing → Organismes → Nouveau. Renseigner le nom.
- **Modifier / consulter** : cliquer sur l'organisme dans la liste.
- **Supprimer** : réservé à l'administrateur système. Bloqué si l'organisme est encore lié à un ou plusieurs contrats cadres.

### Gérer les contrats cadres

*Accès : sidebar → Leasing → Contrats cadres*

Un contrat cadre fixe le plafond d'engagement et la période de validité (date de début / date de fin) accordés à un organisme. **Un contrat cadre ACTIF est obligatoire avant de pouvoir signer un contrat de leasing avec cet organisme.**

- **Créer un contrat cadre** : sélectionner l'organisme, renseigner le plafond et les dates. Bloqué si l'organisme possède déjà un contrat cadre ACTIF — archiver l'ancien avant d'en créer un nouveau.
- **Modifier** : le plafond et les dates peuvent être ajustés à tout moment ; l'organisme n'est pas modifiable après création.
- **Archiver** : passe le contrat cadre de ACTIF à ARCHIVÉ. Action irréversible, réservée aux actions habituelles Finance/Admin — aucune suppression n'est possible pour un contrat cadre.
- Un contrat cadre dont la date de fin est dépassée passe automatiquement en **EXPIRÉ** dès qu'un contrat de leasing tente de s'appuyer dessus ; il faut alors en créer un nouveau.

### Créer un contrat de leasing

1. Aller dans **Leasing → Contrats → Nouveau contrat**
2. Renseigner : numéro de contrat, banque de prélèvement, organisme, bien financé, montant TTC, date de début, période en mois, type de contrat, phases.
3. Valider → les échéances et la valeur résiduelle sont calculées automatiquement.

Si le contrat démarre par une **avance**, utilisez la section **Avance (facultative)** de l'étape **Détails Généraux** : choisissez d'abord le **type** (chèque, LCN, virement ou prélèvement), puis le moyen de paiement dans la liste (elle se charge au fil du défilement). La zone de recherche en haut de la liste cherche par **numéro ou par montant** (par exemple « 10680 » ou « 10 680,00 ») ; un prélèvement n'a pas de numéro, il se cherche par **libellé ou par montant**. Seuls apparaissent les décaissements non annulés, **réglés ou en cours**, qui ne règlent pas déjà l'avance d'un autre contrat. **Son montant devient l'avance** : elle fait partie du prix d'achat et de la période, et occupe le **premier mois** du contrat (à la date de début) ; les mensualités commencent un mois plus tard. Le bouton **Retirer l'avance** annule le choix. À l'étape **Phases**, les durées doivent alors totaliser la période **moins 1 mois**. Messages possibles : « L'avance … doit être strictement inférieure au montant d'achat TTC », « Un contrat avec avance doit durer au moins 2 mois », « La durée totale des phases … ne correspond pas à la durée à couvrir ».

La création se fait sous forme d'assistant en six étapes, affichées en haut de l'écran : **Organisme**, **Détails Généraux**, **Banque de prélèvement**, **Type de Contrat**, **Phases**, **Récapitulatif**. La barre de navigation (**Précédent**, **Suivant**, puis **Soumettre** à la dernière étape) reste ancrée en bas de l'écran et donc toujours visible, quelle que soit la longueur de l'étape affichée ; seul le contenu de l'étape défile. Le bouton **Suivant** est désactivé tant que l'étape en cours comporte une erreur ; le bouton **Soumettre** est désactivé tant que le contrat comporte une erreur de validation, quelle que soit l'étape concernée.

La dernière étape, **Récapitulatif**, présente sur un seul écran, sans section à replier :

- un indicateur **Contrat Valide** / **Contrat Invalide** à côté du titre ;
- la liste des erreurs de validation, le cas échéant ;
- les informations du contrat sur deux colonnes : numéro de contrat, immobilisation, date de début, période, organisme de leasing, banque de prélèvement, type de contrat et valeur résiduelle (affichée « Non applicable » pour un contrat autre que LINEAIRE) ;
- deux montants mis en évidence : **Montant Achat TTC** et **Endettement** ;
- le **Détail des Phases** (numéro de phase, durée en mois, mensualité TTC), affiché en totalité sans pagination.

La soumission ouvre une fenêtre de confirmation ; après confirmation, l'application redirige vers la liste des contrats de leasing.

> La valeur résiduelle (1% du montant TTC par défaut) et le taux de TVA (20% par défaut) sont des paramètres administrables par un administrateur système (voir guide Administration). Leur valeur peut donc différer de ces valeurs par défaut.

Les listes (contrats encours, en attente de main levée, archivés) affichent, pour chaque contrat : ID, numéro, banque, organisme, type, montant TTC, plafond du contrat cadre au moment de la signature (ajouté le 2026-07-27), échéances, date de début, durée, date de fin et statut. L'écran de détail d'un contrat (accessible depuis les listes) affiche en plus la valeur résiduelle (pour les contrats LINEAIRE) et ce même plafond.

| Type | Règle |
|---|---|
| LINEAIRE | 1 seule phase, durée = période totale |
| PROGRESSIF | Plusieurs phases, mensualités croissantes ou constantes |
| DEGRESSIF | Plusieurs phases, mensualités décroissantes ou constantes |

### Régler l'avance d'un contrat de leasing

L'avance est réglée par un **chèque, une LCN, un virement national ou un prélèvement** (décaissement) que vous avez déjà saisi dans son module habituel (Chèques, LCN, Virements ou Prélèvements). Il peut être **déjà réglé ou encore en cours**. On le choisit à la création du contrat (voir ci-dessus) ; son montant est celui de l'avance.

Ce que l'application fait ensuite :

- l'avance prend le statut de son moyen de paiement : **Payé** quand le chèque, la LCN ou le virement est réglé, ou quand le prélèvement est payé, **Prévu** sinon ;
- il n'y a qu'**une seule transaction** : celle du moyen de paiement (déjà créée s'il est réglé, ou créée à sa validation dans le rapprochement). Son **libellé** et son **observation** indiquent « Avance … échéance n°1 du contrat N° … » ;
- dans les encours et la trésorerie prévisionnelle, **seul le moyen de paiement apparaît** — l'avance n'est pas comptée deux fois ;
- l'avance ne se valide pas comme une échéance de loyer : c'est le chèque, la LCN, le virement ou le prélèvement que l'on valide dans le rapprochement ;
- si le moyen de paiement est annulé (un prélèvement ne s'annule pas, mais il peut être supprimé tant qu'il est prévu), l'avance redevient une échéance à payer et réapparaît dans les encours de leasing.

Sur le **Tableau d'amortissement** du contrat, une carte **Avance** (lecture seule) rappelle le montant, la date et le moyen de paiement ; la ligne n°1 est repérée par l'étiquette **Avance**.

**Changer de moyen de paiement** : tant que le moyen de paiement n'est pas réglé, modifiez le contrat (Leasing → Contrats → modifier) et choisissez un autre moyen à l'étape **Détails Généraux** ; l'ancien retrouve ses textes d'origine. Une fois le moyen réglé, l'avance est payée et le contrat n'est plus modifiable. Supprimer le contrat retire la mention d'avance du moyen de paiement.

Messages possibles : « Seul un décaissement peut régler l'avance », « Ce moyen de paiement règle déjà l'avance d'un contrat de leasing », « Ce moyen de paiement est annulé », « L'avance du contrat est déjà payée : son moyen de paiement ne peut plus être retiré ».

### Commissions de prélèvement d'un contrat de leasing

Quand une règle existe pour la banque de prélèvement, chaque échéance reçoit sa commission, visible dans la liste des commissions sous le libellé **« Commission Prelevement Leasing »** (le numéro du contrat n'y figure pas). Supprimer ou régénérer le contrat retire les commissions de ses échéances, et seulement celles-là.

### Modifier ou supprimer un contrat de leasing

- **Modifier** : depuis la liste des contrats encours, ouvrir le contrat et ajuster ses informations. Les échéances sont régénérées automatiquement. Bloqué si au moins une échéance est déjà payée.
- **Supprimer** : réservé à l'administrateur système. Bloqué si au moins une échéance est déjà payée — dans ce cas, clôturer le contrat plutôt que de le supprimer.

### Rechercher par période

Sur les écrans **Les contrats leasing encours**, **Les contrats leasing en attente de main levée** et **Les contrats leasing archivés**, un bouton **Période** ouvre un panneau permettant de filtrer les contrats par plage de date de début (du / au). Le bouton affiche le nombre de plages actives dès qu'un filtre est appliqué.

Sur le **Tableau d'amortissement**, le bouton **Période** ouvre un panneau à trois plages de dates indépendantes : date d'échéance, date d'opération, date de valeur. Chaque plage se filtre par date de début et/ou date de fin, sans qu'il soit nécessaire de renseigner les deux bornes.

### Consulter le tableau d'amortissement

Depuis la liste des contrats → cliquer sur un contrat → **Tableau d'amortissement**. Affiche toutes les échéances, les montants HT/TVA/TTC, et les totaux (payé, restant). Filtrable par numéro d'échéance, statut, et plages de dates (échéance, opération, valeur) via le bouton **Période**.

> **Statut d'une échéance** : il ne se change pas à la main. Une échéance passe à **Payé** par sa validation (ou par le paiement de son moyen de paiement) et redevient **Prévu** par l'annulation de sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

> **Modifier une échéance** *(réservé à l'administrateur système)* : tant qu'une échéance est au statut **Prévu**, un bouton crayon de la colonne Actions du tableau d'amortissement ouvre une page dédiée de modification (voir « Modifier une échéance de leasing ou de CMT » dans le guide Administrateur). Les mêmes échéances sont aussi modifiables depuis **États des encours → Récapitulatifs** (bouton **Éditer**).

### Exporter en PDF

Un bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) est disponible sur les écrans **Les organismes de leasing**, **Les contrats cadres**, **Les contrats leasing encours**, **Les contrats leasing en attente de main levée**, **Les contrats leasing archivés**, ainsi que sur le **Tableau d'amortissement** d'un contrat. Le PDF reprend les filtres actuellement appliqués, y compris les plages de dates.

Le PDF généré reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran — pas seulement la page actuellement affichée. Pour le tableau d'amortissement, le PDF inclut aussi les totaux (endettement, montant déjà payé, montant restant à payer). Le fichier est téléchargé directement dans le navigateur.

### Suivre les encours

**Leasing → Encours** : encours total de leasing pour une banque à la fin du mois en cours. Filtrable par organisme et numéro de contrat.

### Suivre l'endettement leasing

*Accès : sidebar → Leasing → Endettement leasing (équipe Finance et administrateur système)*

L'écran montre, mois par mois, l'évolution de l'endettement leasing de Staport, tous contrats confondus, en dirhams TTC. Il s'ouvre sur l'année en cours.

**Choisir la période** : cliquer sur **De l'année** et **À l'année**, puis sur l'année voulue (de 2000 à 2100). Pour une seule année, choisir la même des deux côtés. Le tableau se met à jour aussitôt. Si l'année de début dépasse l'année de fin (ou l'inverse), l'autre champ prend automatiquement la même année. **Réinitialiser**, visible dès que la période n'est pas l'année en cours, y ramène.

**Lire le tableau** :

- la première ligne, **Cumul**, donne la situation au 31 décembre de l'année précédente : échéances déjà réglées, total des contrats commencés, et ce qui restait dû ;
- une ligne par mois :
  - **Prélèvement mensuel leasing** : les échéances du mois, payées ou non ;
  - **Investissement leasing** : le total des contrats qui commencent ce mois-là, avance et valeur résiduelle comprises ;
  - **Endettement leasing** : l'endettement du mois précédent, moins le prélèvement, plus l'investissement ;
- la dernière ligne, **Total**, additionne les prélèvements et les investissements des mois affichés (sans le cumul). La case de l'endettement reste vide.

Survoler l'intitulé d'une colonne rappelle son mode de calcul.

Le cumul ne déduit que les échéances réglées, alors que les mois déduisent toutes les échéances. Pour une période qui commence dans le futur, le cumul est donc plus élevé que l'endettement de décembre lu dans une période qui commence plus tôt.

**Exporter** : le bouton **Exporter** (format **PDF** ou **Excel**, colonnes au choix : voir « Exporter une liste » au début de ce guide) télécharge le tableau de la période affichée. La colonne des mois est toujours présente.

**Messages** :

- « Aucun leasing sur cette période. » : aucun contrat ni échéance avant ou pendant la période choisie.
- « Le tableau n'a pas pu être chargé. » : cliquer sur **Réessayer** ; si le message persiste, contacter l'administrateur.

### Clôturer un contrat (main levée)

Quand toutes les échéances sont PAYE, le contrat apparaît dans **Leasing → En attente de main levée**. Ouvrir le contrat → **Clôturer**. Irréversible.

> Si des échéances restent PREVU, la clôture est bloquée.

### Alertes automatiques

Un traitement automatique (chaque dimanche) détecte les contrats éligibles à la main levée et envoie une notification dans l'application.

---

## Module Marchés

*Accès : sidebar → Les Marchés → La liste des marchés*

### Consulter les marchés

La liste affiche les marchés avec numéro, nom, montant, maître d'ouvrage, banque, dates de travaux
et statut (Actif / Archivé). Elle est filtrable par numéro, nom, maître d'ouvrage, banque et statut.
Le filtre de statut affiche **Tous** par défaut.

Saisissez un numéro, un nom ou un maître d'ouvrage pour filtrer automatiquement après une courte
pause. Choisissez une banque ou un statut dans les listes. Le bouton **Période** ouvre les quatre
bornes de dates (début/achèvement, du/au). Les deux périodes se combinent librement et chaque borne
peut être utilisée seule. **Réinitialiser** efface les filtres et réaffiche les marchés.

Cliquez sur un en-tête de colonne pour trier les résultats. En bas du tableau, utilisez les boutons
de pagination et choisissez d'afficher 3, 5, 10, 25 ou 50 marchés par page. Sur un écran étroit, faites
défiler le tableau horizontalement pour consulter ses colonnes. Si aucun marché ne correspond aux
critères, choisissez **Effacer les filtres** dans le message affiché sous les en-têtes.

Un bouton **Période** ouvre un panneau séparé permettant de filtrer par plage de dates (du/au) sur
la date de début des travaux et sur la date d'achèvement des travaux, indépendamment l'une de
l'autre — chaque borne (du, au) est optionnelle et peut être utilisée seule.

### Créer un marché

Bouton **Ajouter Marché**. Champs requis : banque, numéro (unique), nom, montant (supérieur à
zéro), maître d'ouvrage. Les dates de début et d'achèvement des travaux sont optionnelles ; si les
deux sont renseignées, la date d'achèvement ne peut pas être antérieure à la date de début.

### Modifier un marché

Bouton crayon depuis la liste. Tous les champs sont modifiables, y compris la banque et le numéro
(sous réserve d'unicité).

### Archiver / désarchiver un marché

Bouton d'archivage (icône boîte) sur un marché actif : il sort immédiatement et définitivement des
calculs d'agios et d'encours, sans que l'historique déjà généré ne soit modifié. Un marché archivé
affiche un bouton de désarchivage (icône de reprise) pour redevenir pris en compte dans les
calculs futurs. Ces deux actions sont accessibles à toute l'équipe Finance.

### Consulter les lignes rattachées à un marché

Bouton œil sur un marché : ouvre un écran à deux onglets listant les lignes fonctionnelles
spécifiques et générales rattachées à ce marché, avec accès direct au détail de suivi de chacune.

### Supprimer un marché

Bouton corbeille — **réservé à l'administrateur système**. Refusé si le marché a des décomptes,
préfinancements, droits constatés, factorings ou lignes spécifiques rattachés ; utiliser
l'archivage dans ce cas.

### Exporter la liste des marchés (PDF ou Excel)

1. Appliquer les filtres souhaités sur la liste (le bouton **Réinitialiser** apparaît dès qu'un filtre est posé et les efface tous).
2. Cliquer sur **Exporter** (survoler le bouton affiche une info-bulle rappelant ce qu'il fait) — un panneau s'ouvre juste sous le bouton, proposant d'abord le format (**PDF** ou **Excel** — nouveau, 01/12/2026 ; PDF est présélectionné), puis les huit colonnes disponibles (N° Marché, Nom, Montant, Maître d'ouvrage, Banque, Début des travaux, Fin des travaux, Statut), toutes cochées par défaut.
3. Choisir le format souhaité.
4. Décocher les colonnes à exclure du document, ou utiliser **Toutes** / **Aucune**. Au moins une colonne doit rester cochée (sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export reste grisé).
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé du bouton suit le format choisi) pour lancer le téléchargement. Cliquer en dehors du panneau le referme sans exporter.

> L'export contient l'intégralité des lignes correspondant aux filtres — pas seulement la page affichée à l'écran — avec uniquement les colonnes sélectionnées, dans l'ordre de la liste, un rappel des filtres appliqués et le total de la colonne Montant. Dans le fichier Excel, les montants restent des nombres.

### Export global (dossiers des marchés actifs)

Bouton **Export global**, à côté de **Exporter** (équipe Finance ou administrateur système ; une info-bulle rappelle ce qu'il fait) : ignore les filtres et génère un seul
document PDF. La première page est un **sommaire** : une ligne par marché actif avec son montant et son
  reste à payer en préfinancement, droits constatés et factoring (déblocages − remboursements, tous
  statuts compris), ses décomptes encaissés (statut Payé) et son **reste à encaisser** (montant du
  marché moins les décomptes encaissés ; un décompte encore Prévu compte comme restant à encaisser),
  et le total de chaque colonne. Suit le dossier complet de chaque marché actif (voir
  ci-dessous), chacun commençant sur une nouvelle page. Les marchés archivés n'y figurent pas.

### Télécharger le dossier PDF d'un marché

Dans la liste des marchés, cliquez sur l'icône **PDF** (infobulle « Dossier PDF du marché ») de la
ligne du marché voulu, ou sur le bouton **Dossier PDF** de la page de modification du marché. Le
fichier `dossier_marche_<numéro>_<date>.pdf` se télécharge ; il ignore les filtres de la liste.
Droits requis : équipe Finance ou administrateur système.

Le dossier contient une section par page :

1. **Fiche du marché** (toujours présente) : numéro, nom, maître d'ouvrage, banque, montant, dates de début et d'achèvement des travaux, statut ;
2. **Préfinancements**, 3. **Droits constatés**, 4. **Factoring** : opérations du marché par date de valeur, remboursements en colonne **Débit**, déblocages en colonne **Crédit**, puis une ligne de totaux (somme des débits, somme des crédits, **reste à payer** = crédits − débits, opérations prévues et payées comprises) ;
5. **Décomptes** : libellé, observation, banque d'encaissement, montant, dates, statut, et le total des montants.

Une section sans aucune donnée pour ce marché n'apparaît pas : il n'y a jamais de page vide. Le
message « Échec de l'export du dossier PDF. » s'affiche si le téléchargement échoue ; réessayez, puis
contactez l'administrateur si l'erreur persiste.

---

## Module Caution

*Accès : sidebar → Les Cautions*

Une caution bancaire est une garantie émise par une banque au bénéfice d'un organisme tiers.
Ce module permet de suivre chaque caution de sa prise jusqu'à sa main levée (clôture), avec
génération automatique des commissions bancaires dues.

Le groupe **Les Cautions** du menu latéral contient cinq sous-éléments : **Demandes de caution**,
**Liste des cautions**, **Commissions sur cautions**, **TVA sur cautions** et **Paramètres**.
Les demandes, la liste des cautions et les paramètres sont partagés avec le département Marchés ;
les commissions et la TVA sont réservées à Finance. Les modèles standards se trouvent dans
**Paramètres**, onglet **Modèles standards**.

### Demandes de caution et modèles standards

*Accès : sidebar → Les Cautions → Demandes de caution ; sidebar → Les Cautions → Paramètres → onglet Modèles standards*

Finance dispose des mêmes écrans que Marchés : consulter, déposer (**Nouvelle demande**, y compris une
caution diverse liée à un fournisseur), modifier et imprimer une demande, à tout état, seule ou avec d'autres ; consulter, ajouter (**Ajouter un modèle**), modifier et télécharger un
modèle standard de banque (un seul modèle par banque). Le pas-à-pas de ces écrans, champs et
messages compris, est décrit dans le guide du département Marchés (`marches.md`). La suppression
d'une demande ou d'un modèle est réservée à l'administrateur système.

#### Validation de la Direction financière : banques, validation ou refus

Ces actions sont réservées au **directeur du département Finance** (Direction financière, DAF) et à l'administrateur système. Elles concernent les demandes **À valider DAF**, c'est-à-dire déjà validées par la Direction technique. Aucun document n'est à imprimer ni à signer : tout se fait dans G-Banque.

1. En haut de la liste des demandes, cliquez sur **À valider** (le chiffre indique combien de demandes attendent votre décision). Depuis la liste, l'icône **Choisir la banque et valider (DAF)** d'une ligne, ou le bouton **Banques et validation (DAF)** après avoir coché plusieurs demandes, ouvre le même écran avec ces demandes déjà cochées.
2. Le tableau présente les demandes « À valider DAF », l'ouverture la plus proche en premier : numéro et objet, nature, qui a validé pour la DT, montant. Choisissez la **Banque** sur chaque ligne : la demande se coche toute seule.
3. La colonne **Ligne de caution après la demande** affiche aussitôt le **disponible après** et le plafond, avec une barre : encours en gris, cette demande en bleu, dépassement en orange. Cliquez dessus pour le détail : plafond, encours actuel, **disponible avant**, cette caution, **disponible après** (ligne du marché si elle existe, sinon ligne générale ; une caution diverse utilise la ligne « cautions diverses » de la banque). Les demandes cochées qui consomment la même ligne s'additionnent. Un **dépassement** n'empêche pas de valider. Si aucune ligne n'existe pour cette banque et cette nature, un message l'indique. La ligne n'est calculée que pour les demandes cochées ; si le calcul échoue, cliquez sur **Réessayer**.
4. La barre du bas indique le nombre de demandes cochées, leur montant total, les dépassements et les banques manquantes. **Valider** reste grisé tant qu'une demande cochée n'a pas de banque (« N banque(s) à choisir avant de valider »).
5. Cliquez sur **Valider la demande** (ou **Valider les N demandes**), puis confirmez : le message « N demande(s) validée(s) par la Direction financière » s'affiche et les demandes quittent l'écran. Chacune passe à **À récupérer par secrétariat** (dépôt physique) ou **À déposer sur le portail** (dépôt électronique). La banque n'est plus modifiable ensuite.

**Refuser.** Sur une ligne, cliquez sur l'icône **Refuser** ; pour plusieurs demandes, cochez-les puis cliquez sur **Refuser** dans la barre du bas (la banque n'est pas nécessaire). Saisissez le **motif** (obligatoire, 500 caractères au plus) puis cliquez sur **Refuser** : la demande passe à **Refusée**, c'est définitif.

**Autres actions de l'écran.** L'icône d'impression d'une ligne, ou **Imprimer (PDF)** dans la barre du bas, télécharge le document interne. Si vous êtes à la fois directeur Marchés et directeur Finance (ou administrateur), les boutons **Direction technique** / **Direction financière** passent d'une liste à l'autre. « Rien à valider » signifie qu'aucune demande ne vous attend. Au-delà de 50 demandes, les 50 plus urgentes sont affichées. Si une demande a été validée ou refusée entre-temps par quelqu'un d'autre, rien n'est enregistré et un message cite les demandes en cause.

#### Courrier à la banque

Une fois la demande validée par la DAF (**À récupérer par secrétariat** ou **À déposer sur le portail**), un membre Finance peut envoyer **le courrier de cette demande** à sa banque : sur la ligne, cliquez sur l'icône **Courrier à la banque** (enveloppe).
1. La fenêtre rappelle la banque et la demande, et la liste des courriers déjà envoyés s'il y en a. Les **destinataires** sont préremplis avec les adresses de la banque et les **copies** (secrétariat, Finance, Marchés) avec les adresses en copie, toutes deux réglées dans « Les Cautions › Paramètres », onglet **Courrier aux banques** ; vous pouvez les modifier pour cet envoi (adresses séparées par des virgules ou des points-virgules). Si aucun destinataire n'apparaît, saisissez-les pour cet envoi ou enregistrez-les pour la banque (voir ci-dessous).
2. Contrôlez l'**aperçu** : objet, corps standard et **pièce jointe** : le modèle standard de la banque ou l'exemple spécifique de la demande. Le document interne de la demande n'est jamais joint.
3. Cliquez sur **Envoyer le courrier** (ou **Renvoyer le courrier** s'il est déjà parti). Le message « Courrier envoyé » confirme.

**Renseigner les e-mails d'une banque** : *Les Cautions → Paramètres* → onglet **Courrier aux banques** → section **Adresses des banques** → icône **crayon** (« Modifier les adresses ») de la banque → saisir les adresses (facultatives, séparées par une virgule ou un point-virgule, 500 caractères au plus) → **Enregistrer**. Le message « Adresses de … enregistrées. » confirme ; « Adresses invalides : séparez-les par une virgule ou un point-virgule (500 caractères au plus). » apparaît si une adresse est mal écrite. Ces adresses ne se saisissent plus dans la fiche de la banque (Comptes bancaires).

**Banque qui exige une demande remplie à la main (CIH).** Pour une demande au modèle standard de cette banque, le courrier **ne peut pas partir sans la demande signée** : Marchés ou Finance imprime le formulaire vierge depuis la fiche, le fait remplir et signer, puis joint le scan (voir le guide Marchés, « Demande à remplir à la main »). L'aperçu du courrier joint alors ce scan à la place du modèle standard. Une fois le courrier parti, le scan ne peut plus être modifié.

Messages courants : « Joignez d'abord la demande … signée avant d'envoyer le courrier » ; « Aucun modèle standard n'est enregistré pour la banque … » (ajoutez-le dans **Modèles standards**) ; « Choisissez la banque de chaque caution avant de valider » ; « Le courrier à la banque se prépare une fois la demande validée par la DAF » ; échec d'envoi (le message d'erreur du serveur de messagerie est affiché, rien n'est enregistré comme envoyé). Le courrier est réservé à Finance et à l'administrateur ; la validation et le refus DAF au directeur Finance et à l'administrateur.

### Paramètres des cautions

*Accès : sidebar → Les Cautions → Paramètres*

Cette page réunit les réglages du domaine Caution en quatre onglets ; cliquez sur un onglet pour l'afficher (le premier s'ouvre par défaut). Les valeurs que vous ne pouvez pas modifier portent la mention « Lecture seule : modifiable par l'administrateur système ».

- **Délai et jours fériés** (lecture seule) : le **délai avant l'ouverture** (nombre de jours ouvrés retiré de la date d'ouverture pour proposer la date souhaitée d'une demande ; 3 par défaut, samedis, dimanches et jours fériés exclus) ; les **jours non ouvrés** de l'année en cours ou de l'année suivante (boutons d'année en haut de la section), enregistrés automatiquement chaque 1er janvier : une ligne indique la date d'enregistrement, le nombre de samedis et dimanches et le nombre de jours fériés, puis le tableau des jours fériés (fêtes civiles « Automatique », fêtes religieuses « Estimée » d'après le calendrier hégirien ou « Confirmée » par l'administrateur, jours « Ajouté » ; un jour férié qui tombe un samedi ou un dimanche est grisé, avec une icône **i** expliquant qu'il n'est pas reporté) ; les **fêtes de chaque année** avec leur nombre de jours et si elles sont appliquées. Quand l'administrateur modifie les jours fériés, la date souhaitée des demandes « À valider DT » dont l'ouverture est à venir est recalculée automatiquement ; une demande déjà validée (ou refusée) par la DT garde sa date.
- **Commissions** (lecture seule) : le **taux de TVA des commissions** (10 % au départ) et les **règles par banque** (montant minimum et diviseur du prorata) utilisés pour calculer les commissions sur cautions.
- **Courrier aux banques** : les **adresses en copie** des courriers (lecture seule) et les **adresses des banques**, que Finance peut modifier (voir « Renseigner les e-mails d'une banque » ci-dessus).
- **Modèles standards** : le référentiel des modèles de caution des banques (voir « Demandes de caution et modèles standards »).

Si une section ne peut pas être chargée, un message l'indique : cliquez sur **Réessayer**.

### Consulter la liste des cautions

*Accès : sidebar → Les Cautions → Liste des cautions*

La liste affiche toutes les cautions, paginée et triable. La colonne **N° AO** donne le numéro d'appel d'offres des cautions provisoires qui en portent un (« — » sinon) ; elle est triable. Elle est filtrable par numéro de
caution, banque, nature, marché, organisme, montant et statut (active / clôturée).

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour la date de prise (du/au) et la date de main levée (du/au).

### Créer une caution

1. Cliquer sur **Nouveau**.
2. Renseigner :
   - **Banque** (obligatoire)
   - **Nature** de ligne fonctionnelle (obligatoire)
   - **Marché** (obligatoire pour toutes les natures sauf **Cautions Provisoires**, pour lesquelles
     il reste facultatif ; le champ affiche une étoile dès que le choix de la nature le rend
     obligatoire)
   - **N° de l'appel d'offres** (facultatif, **uniquement pour une caution provisoire** — le champ
     n'apparaît que pour cette nature ; permet de retrouver les demandes et cautions d'un même appel d'offres)
   - **Numéro de caution** (obligatoire, unique)
   - **Désignation** et **Organisme** bénéficiaire (obligatoires)
   - **Date de prise** (obligatoire, ne peut pas être dans le futur)
   - **Montant** (obligatoire, strictement positif)
   - **Taux** de commission (obligatoire, entre 0 et 100 %)
3. Valider.

> Aucune commission n'est créée à la validation du formulaire. Si la banque choisie applique un
> prorata d'entrée (voir guide Administration pour la liste des banques concernées), il est généré
> automatiquement **à la fin de la période de prise** (fin du mois, 1er du mois suivant pour CDM,
> fin du trimestre pour BP), avec **la date de prise comme date d'émission**.
>
> **BP** : facturée **par trimestre civil**. Le 31 mars, 30 juin, 30 septembre et 31 décembre, une
> commission « Trimestrielle » est générée pour le trimestre qui s'achève ; une caution prise
> pendant le trimestre reçoit à la place son prorata d'entrée, du jour de prise (inclus) à la fin du
> trimestre. À la clôture, la commission court du début du trimestre (ou du jour de prise) jusqu'à
> la date de main levée incluse. BP n'applique aucun minimum. La première génération a lieu le
> 31/12/2026.
>
> **Cas AWB** : aucune commission n'est générée à la création ; la commission du premier mois
> est calculée par la génération de fin de mois. AWB ne facturant pas le jour de délivrance, elle
> couvre les jours allant du **lendemain** de la date de prise jusqu'à la fin du mois (exemple :
> prise le 19/05 → 12 jours facturés, du 20/05 au 31/05). Le libellé de la commission indique le
> nombre de jours retenu (ex. « Prorata entrée : 12 j »).

### Modifier une caution

1. Cliquer sur l'icône **Modifier** sur la ligne de la caution — active ou déjà clôturée.
2. Tous les champs sont modifiables, y compris le numéro, la banque, la nature et le marché. Le
   marché reste obligatoire sauf pour une caution provisoire : une ancienne caution d'une autre
   nature enregistrée sans marché ne peut être corrigée qu'après avoir renseigné son marché.
   - Pour une caution **déjà clôturée**, un champ supplémentaire **Date de main levée**
     apparaît, pour corriger une erreur de saisie — il reste obligatoire.
3. Valider.

> Pour une caution déjà clôturée, modifier un champ qui influence le calcul de la commission de
> clôture (banque, montant, taux, date de prise, date de main levée) **recalcule
> automatiquement** cette commission. La modification est refusée si cette commission est déjà
> réglée (payée), ou si aucune commission de clôture n'est identifiable sur cette caution (cas
> d'une clôture antérieure à cette fonctionnalité) — contacter un administrateur système dans ces
> deux cas.

### Supprimer une caution

> **Action réservée à l'administrateur système.** Le bouton "Supprimer" n'est visible que pour le
> profil SYSTEM_ADMIN.

1. Cliquer sur l'icône **Supprimer** sur la ligne de la caution.
2. Confirmer la suppression.

> **Suppression impossible** si la caution est déjà clôturée — dans ce cas, elle reste conservée
> pour l'historique.

### Clôturer une caution (main levée)

1. Depuis la liste, cliquer sur l'action **Clôturer** sur la ligne de la caution active (une caution
   non provisoire sans marché doit d'abord être rattachée à son marché via **Modifier**).
2. Renseigner la **date de main levée**.
3. Confirmer.

> La clôture génère automatiquement la commission finale due (calculée au prorata jusqu'à la date
> de main levée) et, selon la banque, la TVA correspondante. Pour une caution AWB prise et
> clôturée dans le même mois, le jour de prise n'est pas facturé et le jour de main levée l'est
> (exemple : prise le 10/05, main levée le 20/05 → 10 jours facturés). La caution passe alors au statut
> **clôturée** et n'est plus modifiable.

> Une caution clôturée **par erreur** ne peut être rouverte que par un administrateur système (motif obligatoire) : contacter l'administrateur.
>
> La clôture est bloquée si la caution est déjà clôturée, ou si aucune règle de calcul de
> commission n'est enregistrée pour sa banque — contacter un administrateur système dans ce cas.

### Exporter les cautions en PDF ou en Excel

1. Appliquer les filtres souhaités sur la liste (numéro, banque, nature, marché, organisme, plages
   de dates, montant, statut).
2. Cliquer sur **Exporter** (l'info-bulle du bouton rappelle que le PDF présente les cautions actives par banque et
   par nature, et l'Excel toutes les cautions filtrées) — un panneau s'ouvre juste sous le bouton, proposant d'abord le format
   (**PDF** ou **Excel** — nouveau, 20/09/2026 ; PDF est présélectionné), puis les douze colonnes
   disponibles (N° Caution, Banque, Nature, N° Marché, N° AO, Organisme, Désignation, Date de prise, Main
   levée, Montant, Taux, Statut), toutes cochées par défaut.
3. Choisir le format souhaité.
4. Décocher les colonnes à exclure du document, ou utiliser **Toutes** / **Aucune**. Au moins une
   colonne doit rester cochée.
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé du bouton suit le format choisi)
   pour lancer le téléchargement. Cliquer en dehors du panneau le referme sans exporter.

> L'export contient l'intégralité des cautions correspondant aux filtres — pas seulement la page
> actuellement affichée à l'écran — avec uniquement les colonnes sélectionnées, dans le format
> choisi.

**Lire le PDF des cautions** (nouveau, 20/11/2026) — il sert aussi à savoir où diriger une nouvelle
demande de caution :

- **Seules les cautions actives** figurent dans le PDF, quel que soit le filtre de statut choisi. Les
  colonnes **Statut** et **Main levée** n'y sont donc jamais reprises (ni Banque et Nature, déjà dans les
  titres) ; elles restent disponibles dans l'export Excel.
- **Première page — « Où diriger une nouvelle demande de caution »** : un seul tableau compact, avec une
  bande par nature de caution. Les banques y sont classées de la plus disponible à la moins disponible.
  Pour chacune : plafond, encours, **disponible** (vert ; rouge s'il est négatif, donc en dépassement),
  taux et fin de la ligne fonctionnelle active. Une banque sans ligne active pour une nature n'apparaît
  pas dans sa bande. Si vous avez filtré sur une banque, seule cette banque est présentée.
- **Encours et disponible** : ils sont calculés par G-Banque à partir des cautions actives à la date du
  jour (voir « Encours et disponible d'une ligne de caution » ci-dessous). Si une banque dépend d'une
  ligne mère, ce sont le plafond et le disponible de la ligne mère qui sont indiqués.
- **Détail** : chaque banque commence sur une nouvelle page, sauf la première, qui suit la synthèse sur la
  même page (si vous filtrez sur une seule banque, tout tient à la suite, sans page vide) ; pour chaque
  banque, un tableau par nature avec les cautions actives correspondantes. Le titre (banque › nature, nombre de cautions) se répète en haut de chaque page si le
  tableau en occupe plusieurs. La dernière ligne de cautions est le **TOTAL** (nombre de cautions et
  montant), qui n'apparaît que si la colonne **Montant** est cochée.
- **Dernière ligne de chaque tableau** : elle rappelle la ligne fonctionnelle active de la banque pour
  cette nature (plafond, encours, disponible, taux, fin), ou indique « aucune ligne active pour cette
  banque et cette nature ». Elle est rouge si le disponible est négatif.

Les montants du PDF sont exprimés sans devise (tout est en dirhams) et les taux sans zéros inutiles
(0,60). Le disponible reflète la ligne fonctionnelle, quels que soient les filtres appliqués aux cautions.
L'export Excel garde son format habituel (un seul tableau, toutes les cautions filtrées).

**Encours et disponible d'une ligne de caution** (nouveau) — l'encours d'une ligne est la somme des
montants des cautions qui la consomment ; le disponible est le plafond moins l'encours. Vous n'avez rien
à saisir : le calcul se met à jour dès qu'une caution est créée, corrigée ou levée.

- **Une caution compte** à partir de sa date de prise, et jusqu'à sa date de main levée : le jour de la
  main levée, elle libère le plafond. Une caution dont la date de prise est dans le futur ne compte pas
  encore.
- **Voir l'encours à une date passée** : sur l'écran **Lignes fonctionnelles** (en cours), le filtre
  **Encours au** propose un calendrier. Laissez-le vide pour voir la situation d'aujourd'hui ; choisissez une
  date passée pour voir l'encours et le disponible des lignes de caution, de préfinancement, de droit constaté,
  d'escompte commercial (LCN réglés de leur date de valeur à leur échéance incluse ; LCN en cours de leur émission à leur échéance en vue Prévisionnel), de factoring et de facilité de caisse (solde de la banque à cette date ; vide si la banque n'a pas de rapprochement ce mois-là) tels qu'ils étaient ce jour-là
  (ce même filtre **Encours au** existe sur l'écran **Les Lignes spécifiques** ; il n'existe pas sur les écrans
  des lignes archivées)
  (la croix du champ revient à aujourd'hui, ainsi que le bouton de remise à zéro des filtres, qui remet aussi le statut sur « Tous »). Le calendrier ne propose
  pas de date future ni de date antérieure au 01/01/2026 (début de l'historique de l'application). Le PDF exporté suit cette date et la rappelle sous le titre. Cette date ne change que
  ces quatre familles de lignes : les autres natures s'affichent toujours à aujourd'hui, et le plafond, le taux et
  les dates de la ligne restent ceux d'aujourd'hui.
- **Choisir la vue des opérations** : le filtre **Opérations** (écrans **Lignes fonctionnelles** et **Lignes
  spécifiques** en cours) concerne le préfinancement, le droit constaté et le factoring. **Prévisionnel (Payé +
  Prévu)**, choisi par défaut, compte les opérations payées et prévues datées au plus tard de la date choisie ;
  **Payé uniquement** ne compte que les opérations déjà passées en banque. Une opération payée compte à sa date de
  valeur, une opération prévue à sa date d'émission. L'**encours** est la somme des déblocages moins la somme des
  remboursements ; le **Disponible** est le plafond moins l'encours (en rouge s'il est négatif). Le bouton de
  remise à zéro des filtres revient à la vue Prévisionnel. Le PDF exporté suit ce choix et le rappelle sous le
  titre. Les en-têtes de colonnes **Encours** et **Disponible** affichent une infobulle d'explication au survol.
- **Voir les cautions d'une ligne** : sur une ligne de caution (écrans **Lignes fonctionnelles** et **Lignes
  spécifiques**, en cours comme archivées), cliquez sur le bouton **les encours** (œil) de la ligne. L'écran
  affiche la banque, le marché (ligne spécifique), le plafond, l'encours et le disponible, puis le tableau des
  cautions comptées dans l'encours : N° caution, marché, désignation, montant, date de prise, main levée. La ligne
  « Total = encours » en bas confirme le chiffre. Le champ **Encours au** en haut permet de choisir une date passée
  (vide = aujourd'hui) ; si vous veniez d'une liste dont la date était choisie, elle est reprise. Les cautions pas
  encore prises ou déjà levées à cette date n'apparaissent pas. Le bouton **Retour** ramène à la liste. Droits
  requis : équipe Finance ou administrateur.
- **Ligne mère** : si la banque a une ligne mère « Caution Administrative », c'est elle qui porte le
  disponible affiché ; les sous-lignes ne servent qu'à répartir son plafond.
- **Plafond dépassé** : vous pouvez quand même enregistrer la caution. Un message orange vous indique
  le plafond, l'encours et le dépassement ; le disponible devient négatif et s'affiche en rouge.

**À la création ou à la modification d'une caution**, l'application refuse l'enregistrement et vous
explique pourquoi dans les cas suivants :

- **Caution provisoire avec un marché** : une caution provisoire n'a pas de marché. Le champ Marché est
  grisé quand vous choisissez cette nature ; retirez le marché si le message apparaît.
- **Marché d'une autre banque** : le message indique le marché et les deux banques. Choisissez un marché de
  la banque de la caution, ou changez la banque.
- **Aucune ligne active** : le message indique la nature et la banque. Créez d'abord la ligne dans
  « Lignes fonctionnelles », puis enregistrez la caution. Une caution déjà clôturée reste corrigeable.
- **Date de main levée dans le futur** (à la clôture ou en correction) : saisissez la date effective de la
  main levée, ou celle du jour. Le calendrier ne propose pas de date future.

### Consulter les commissions sur cautions

*Accès : sidebar → Les Cautions → Commissions sur cautions*

Liste de toutes les commissions générées pour les cautions (prorata d'entrée, commissions
mensuelles, commissions de clôture), avec leur date d'émission et leur montant.

Un bouton de rattrapage est visible uniquement pour l'administrateur système. Il ouvre un assistant
qui demande le mois de référence, le lot début/fin de mois et éventuellement les banques, puis
présente les commissions calculées et les lignes déjà présentes. Le mois de référence est le cycle
de génération : pour BMCI, une émission au 31 octobre couvre novembre. Les anciennes fusions dont
les cautions sources ne peuvent pas être identifiées avec certitude sont signalées pour contrôle
manuel et ne sont pas régénérées automatiquement. Seules les lignes manquantes sélectionnées sont
créées.

### Fusionner des commissions sur cautions

Depuis cette même liste, sélectionner au moins deux commissions (cases à cocher) affiche le total
HT et TTC de la sélection et un bouton **Fusionner**. La fusion :

- n'est possible que si toutes les commissions sélectionnées sont au statut Prévu, de type Caution,
  rattachées à la même banque et à la même date d'émission ;
- est **désactivée pour la banque BMCI** (sa TVA étant gérée séparément, une infobulle l'indique) ;
- demande un libellé pour la commission fusionnée, puis remplace les commissions sources (et leur
  TVA éventuelle) par une commission unique, montant TTC = somme des montants HT × 1,10.

Les fusions créées maintenant conservent leurs cautions sources pour éviter qu'un rattrapage ne
recrée une commission déjà comprise dans la fusion. Une commission historique sans rattachement à
sa caution source (fusion ancienne ou saisie sans lien) est signalée dans l'assistant et doit être
vérifiée manuellement.

### Consulter la TVA sur cautions

*Accès : sidebar → Les Cautions → TVA sur cautions*

Liste des montants de TVA générés automatiquement sur les commissions, pour les banques dont la
règle de calcul l'exige.

### Exporter la TVA sur cautions en PDF

1. Appliquer les filtres souhaités sur la liste (banque, libellé, montant).
2. Cliquer sur **Exporter**, choisir le format (PDF ou Excel) et les colonnes, puis lancer l'export.

> L'export contient l'intégralité des TVA sur cautions correspondant aux filtres — pas seulement
> la page actuellement affichée à l'écran.

### Génération mensuelle des commissions

Les commissions sur cautions sont générées **automatiquement chaque mois** — aucune action n'est
requise en fonctionnement normal :

- **Fin de mois** (dernier jour à 20h00) : banques facturant en fin de mois.
- **Début de mois** (1er jour à 03h00) : banques facturant en début de mois.

> Une génération manuelle reste possible depuis l'écran approprié en cas de besoin exceptionnel
> (rattrapage), mais n'est pas nécessaire en usage courant.

---

## Module Décomptes

*Accès : sidebar → Les Marchés → Les décomptes*

### Consulter les décomptes

La liste affiche tous les décomptes avec marché, banque d'encaissement, montant, observation,
dates d'émission/opération/valeur et statut (Prévu / Payé). Elle est filtrable par marché, banque
d'encaissement, statut, montant exact, ainsi que par période sur chacune des trois dates (émission,
opération, valeur) indépendamment — chaque plage se saisit avec une date de début et/ou une date de
fin, les deux étant facultatives.

### Créer un décompte

Bouton **Ajouter Décompte**. Champs requis : marché, banque d'encaissement, montant (supérieur à
zéro), date d'émission, libellé.

### Modifier un décompte

Bouton crayon depuis la liste. Tous les champs sont modifiables.

### Statut d'un décompte

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un décompte

Bouton corbeille — **réservé à l'administrateur système**. Il n'apparaît pas sur une ligne déjà Payée : la suppression est refusée dans ce cas.

### Valider les décomptes en attente

Les décomptes « Prévu » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Décomptes** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Exporter en PDF

Bouton **Exporter**, disponible sur la liste des décomptes :

1. Appliquer les filtres souhaités sur la liste (le bouton **Réinitialiser** apparaît dès qu'un filtre est posé et les efface tous).
2. Cliquer sur **Exporter** (survoler le bouton affiche une info-bulle rappelant ce qu'il fait) — un panneau s'ouvre juste sous le bouton, proposant d'abord le format (**PDF** ou **Excel** — nouveau, 01/12/2026 ; PDF est présélectionné), puis les neuf colonnes disponibles (ID, Marché, Banque d'encaissement, Montant, Observation, Date d'émission, Date d'opération, Date de valeur, Statut), toutes cochées par défaut.
3. Choisir le format souhaité.
4. Décocher les colonnes à exclure du document, ou utiliser **Toutes** / **Aucune**. Au moins une colonne doit rester cochée (sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export reste grisé).
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé du bouton suit le format choisi) pour lancer le téléchargement. Cliquer en dehors du panneau le referme sans exporter.

> L'export contient l'intégralité des lignes correspondant aux filtres — pas seulement la page affichée à l'écran — avec uniquement les colonnes sélectionnées, dans l'ordre de la liste, un rappel des filtres appliqués et le total de la colonne Montant. Dans le fichier Excel, les montants restent des nombres.
>
> Les lignes sont **regroupées par marché** : seuls les marchés actifs figurent dans le fichier, du plus ancien créé au plus récent. Chaque marché a **son propre tableau** — dans le PDF : l'intitulé « Marché N° — nom », les en-têtes de colonnes, ses opérations de la plus ancienne à la plus récente (date d'émission), puis une ligne **Total** ; dans l'Excel : **une feuille par marché** (onglet au numéro du marché), présentée de la même façon. Il n'y a pas de total général.

 L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail).

---

## Module Préfinancements

*Accès : sidebar → Les Marchés → Les préfinancements*

### Consulter les préfinancements

La liste affiche tous les préfinancements avec marché, banque, montant, date d'émission, type
(Déblocage / Remboursement) et statut (Prévu / Payé). Elle est filtrable par marché, banque, type,
statut, ainsi que par période sur chacune des dates d'émission, d'opération et de valeur
indépendamment (nouveau, 2026-07-24) — le bouton **Période** ouvre un panneau dédié avec, pour
chaque date, un champ « du » et un champ « au », tous deux facultatifs.

### Créer un préfinancement

Bouton **Ajouter Préfinancement**. Champs requis : marché, montant (supérieur à zéro), date
d'émission, type (Déblocage ou Remboursement). Le libellé est généré automatiquement selon le
type — il n'est pas saisi manuellement.

Le marché sélectionné doit être couvert par une ligne fonctionnelle Préfinancement active
(spécifique ou générale) ; à défaut, la création est refusée avec un message d'erreur explicite.

### Modifier un préfinancement

Bouton crayon depuis la liste. Tous les champs sont modifiables. Un changement de marché déclenche
une nouvelle recherche de la ligne fonctionnelle Préfinancement active du nouveau marché.

### Statut d'un préfinancement

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un préfinancement

Bouton corbeille — **réservé à l'administrateur système**. Il n'apparaît pas sur une ligne déjà Payée : la suppression est refusée dans ce cas.

### Valider les mouvements en attente

Les mouvements « Prévu » (remboursements et déblocages) dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Préfinancement** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Consulter le suivi de ligne fonctionnelle

Depuis une ligne fonctionnelle (générale ou spécifique), un écran affiche le récapitulatif agrégé
(banque, marché(s), total débit, total crédit, reste) et le détail de tous les mouvements de
préfinancement rattachés à cette ligne.

### Exporter en PDF

Un seul bouton d'export, **Exporter** (liste filtrée, PDF ou Excel, regroupée par marché) ; l'ancien bouton **Export global** a été retiré le 01/12/2026.

1. Appliquer les filtres souhaités sur la liste (le bouton **Réinitialiser** apparaît dès qu'un filtre est posé et les efface tous).
2. Cliquer sur **Exporter** (survoler le bouton affiche une info-bulle rappelant ce qu'il fait) — un panneau s'ouvre juste sous le bouton, proposant d'abord le format (**PDF** ou **Excel** — nouveau, 01/12/2026 ; PDF est présélectionné), puis les dix colonnes disponibles (ID, Marché, Banque, Montant, Observation, Date d'émission, Date d'opération, Date de valeur, Type, Statut), toutes cochées par défaut.
3. Choisir le format souhaité.
4. Décocher les colonnes à exclure du document, ou utiliser **Toutes** / **Aucune**. Au moins une colonne doit rester cochée (sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export reste grisé).
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé du bouton suit le format choisi) pour lancer le téléchargement. Cliquer en dehors du panneau le referme sans exporter.

> L'export contient l'intégralité des lignes correspondant aux filtres — pas seulement la page affichée à l'écran — avec uniquement les colonnes sélectionnées, dans l'ordre de la liste, un rappel des filtres appliqués et le total de la colonne Montant. Dans le fichier Excel, les montants restent des nombres.
>
> Les lignes sont **regroupées par marché** : seuls les marchés actifs figurent dans le fichier, du plus ancien créé au plus récent. Chaque marché a **son propre tableau** — dans le PDF : l'intitulé « Marché N° — nom », les en-têtes de colonnes, ses opérations de la plus ancienne à la plus récente (date d'émission), puis une ligne **Total** ; dans l'Excel : **une feuille par marché** (onglet au numéro du marché), présentée de la même façon. Il n'y a pas de total général.


---

### Remboursement supérieur aux déblocages

Quand vous validez un remboursement, ou que vous modifiez le montant, le type ou le marché d'une ligne déjà payée, l'application compare, pour le marché, le total des remboursements payés au total des déblocages payés. S'il y a un dépassement, une fenêtre **Confirmation requise** affiche le montant en trop. Cliquez sur **Annuler** pour ne rien enregistrer, ou sur **Confirmer** pour poursuivre ; le surplus n'est pas saisi ensuite comme agios ou frais. Cette fenêtre ne s'affiche que s'il y a dépassement. Tant qu'il subsiste, un avertissement orange **« Dépassement : X DH »** s'affiche sous le montant de la ligne de remboursement concernée (sa part du dépassement), sur la ligne du marché (dépassement total) et, dans le Récapitulatif, sous un remboursement prévu (**« Dépassement prévu »** : ce que sa validation provoquerait). Il est recalculé à chaque affichage et n'est jamais enregistré.

## Module Factoring

*Accès : sidebar → Les Marchés → Factoring*

### Consulter les factorings

La liste affiche tous les factorings avec marché, banque, montant, date d'émission, type
(Déblocage / Remboursement) et statut (Prévu / Payé). Elle est filtrable par marché, banque, type,
statut, ainsi que par période sur chacune des dates d'émission, d'opération et de valeur
indépendamment (nouveau, 2026-07-24) — le bouton **Période** ouvre un panneau dédié avec, pour
chaque date, un champ « du » et un champ « au », tous deux facultatifs.

### Créer un factoring

Bouton **Ajouter**. Champs requis : marché, montant (supérieur à zéro), date d'émission, type
(Déblocage ou Remboursement). Le libellé est généré automatiquement selon le type — il n'est pas
saisi manuellement.

Le marché sélectionné doit être couvert par une ligne fonctionnelle Factoring active (spécifique ou
générale) ; à défaut, la création est refusée avec un message d'erreur explicite.

### Modifier un factoring

Bouton crayon depuis la liste. Tous les champs sont modifiables. Un changement de marché déclenche
une nouvelle recherche de la ligne fonctionnelle Factoring active du nouveau marché.

### Statut d'un factoring

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un factoring

Bouton corbeille — **réservé à l'administrateur système**. Il n'apparaît pas sur une ligne déjà Payée : la suppression est refusée dans ce cas.

### Valider les mouvements en attente

Les mouvements « Prévu » (remboursements et déblocages) dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Factoring** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Consulter le suivi de ligne fonctionnelle

Depuis une ligne fonctionnelle (générale ou spécifique), un écran affiche le récapitulatif agrégé
(banque, marché(s), total débit, total crédit, reste) et le détail de tous les mouvements de
factoring rattachés à cette ligne.

### Exporter en PDF

Un seul bouton d'export, **Exporter** (liste filtrée, PDF ou Excel, regroupée par marché) ; l'ancien bouton **Export global** a été retiré le 01/12/2026.

1. Appliquer les filtres souhaités sur la liste (le bouton **Réinitialiser** apparaît dès qu'un filtre est posé et les efface tous).
2. Cliquer sur **Exporter** (survoler le bouton affiche une info-bulle rappelant ce qu'il fait) — un panneau s'ouvre juste sous le bouton, proposant d'abord le format (**PDF** ou **Excel** — nouveau, 01/12/2026 ; PDF est présélectionné), puis les dix colonnes disponibles (ID, Marché, Banque, Montant, Observation, Date d'émission, Date d'opération, Date de valeur, Type, Statut), toutes cochées par défaut.
3. Choisir le format souhaité.
4. Décocher les colonnes à exclure du document, ou utiliser **Toutes** / **Aucune**. Au moins une colonne doit rester cochée (sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export reste grisé).
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé du bouton suit le format choisi) pour lancer le téléchargement. Cliquer en dehors du panneau le referme sans exporter.

> L'export contient l'intégralité des lignes correspondant aux filtres — pas seulement la page affichée à l'écran — avec uniquement les colonnes sélectionnées, dans l'ordre de la liste, un rappel des filtres appliqués et le total de la colonne Montant. Dans le fichier Excel, les montants restent des nombres.
>
> Les lignes sont **regroupées par marché** : seuls les marchés actifs figurent dans le fichier, du plus ancien créé au plus récent. Chaque marché a **son propre tableau** — dans le PDF : l'intitulé « Marché N° — nom », les en-têtes de colonnes, ses opérations de la plus ancienne à la plus récente (date d'émission), puis une ligne **Total** ; dans l'Excel : **une feuille par marché** (onglet au numéro du marché), présentée de la même façon. Il n'y a pas de total général.


---

### Remboursement supérieur aux déblocages

Quand vous validez un remboursement, ou que vous modifiez le montant, le type ou le marché d'une ligne déjà payée, l'application compare, pour le marché, le total des remboursements payés au total des déblocages payés. S'il y a un dépassement, une fenêtre **Confirmation requise** affiche le montant en trop. Cliquez sur **Annuler** pour ne rien enregistrer, ou sur **Confirmer** pour poursuivre ; le surplus n'est pas saisi ensuite comme agios ou frais. Cette fenêtre ne s'affiche que s'il y a dépassement. Tant qu'il subsiste, un avertissement orange **« Dépassement : X DH »** s'affiche sous le montant de la ligne de remboursement concernée (sa part du dépassement), sur la ligne du marché (dépassement total) et, dans le Récapitulatif, sous un remboursement prévu (**« Dépassement prévu »** : ce que sa validation provoquerait). Il est recalculé à chaque affichage et n'est jamais enregistré.

## Module Droits Constatés

*Accès : sidebar → Les Marchés → Les droits constatés*

### Consulter les droits constatés

La liste affiche tous les droits constatés avec marché, banque, montant, date d'émission, type
(Déblocage / Remboursement) et statut (Prévu / Payé). Elle est filtrable par marché, banque, type,
statut, ainsi que par période sur chacune des dates d'émission, d'opération et de valeur
indépendamment (nouveau, 2026-07-24) — le bouton **Période** ouvre un panneau dédié avec, pour
chaque date, un champ « du » et un champ « au », tous deux facultatifs.

### Créer un droit constaté

Bouton **Ajouter**. Champs requis : marché, banque, montant (supérieur à zéro), date d'émission,
type (Déblocage ou Remboursement). Dès que le marché est sélectionné, le champ banque est
pré-rempli automatiquement avec la banque de ce marché — vous pouvez le remplacer par une autre
banque si les fonds transitent par un compte différent. Le libellé est généré automatiquement selon
le type — il n'est pas saisi manuellement.

Le marché sélectionné doit être couvert par une ligne fonctionnelle Droit Constaté active
(spécifique ou générale) ; à défaut, la création est refusée avec un message d'erreur explicite.

### Modifier un droit constaté

Bouton crayon depuis la liste. Tous les champs sont modifiables, y compris la banque
indépendamment du marché. Un changement de marché déclenche une nouvelle recherche de la ligne
fonctionnelle Droit Constaté active du nouveau marché.

### Statut d'un droit constaté

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un droit constaté

Bouton corbeille — **réservé à l'administrateur système**. Il n'apparaît pas sur une ligne déjà Payée : la suppression est refusée dans ce cas.

### Valider les mouvements en attente

Les mouvements « Prévu » (remboursements et déblocages) dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Droit constaté** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Consulter le suivi de ligne fonctionnelle

Depuis une ligne fonctionnelle (générale ou spécifique), un écran affiche le récapitulatif agrégé
(banque, marché(s), total débit, total crédit, reste) et le détail de tous les mouvements de droit
constaté rattachés à cette ligne.

### Exporter en PDF

Un seul bouton d'export, **Exporter** (liste filtrée, PDF ou Excel, regroupée par marché) ; l'ancien bouton **Export global** a été retiré le 01/12/2026.

1. Appliquer les filtres souhaités sur la liste (le bouton **Réinitialiser** apparaît dès qu'un filtre est posé et les efface tous).
2. Cliquer sur **Exporter** (survoler le bouton affiche une info-bulle rappelant ce qu'il fait) — un panneau s'ouvre juste sous le bouton, proposant d'abord le format (**PDF** ou **Excel** — nouveau, 01/12/2026 ; PDF est présélectionné), puis les dix colonnes disponibles (ID, Marché, Banque, Montant, Observation, Date d'émission, Date d'opération, Date de valeur, Type, Statut), toutes cochées par défaut.
3. Choisir le format souhaité.
4. Décocher les colonnes à exclure du document, ou utiliser **Toutes** / **Aucune**. Au moins une colonne doit rester cochée (sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export reste grisé).
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé du bouton suit le format choisi) pour lancer le téléchargement. Cliquer en dehors du panneau le referme sans exporter.

> L'export contient l'intégralité des lignes correspondant aux filtres — pas seulement la page affichée à l'écran — avec uniquement les colonnes sélectionnées, dans l'ordre de la liste, un rappel des filtres appliqués et le total de la colonne Montant. Dans le fichier Excel, les montants restent des nombres.
>
> Les lignes sont **regroupées par marché** : seuls les marchés actifs figurent dans le fichier, du plus ancien créé au plus récent. Chaque marché a **son propre tableau** — dans le PDF : l'intitulé « Marché N° — nom », les en-têtes de colonnes, ses opérations de la plus ancienne à la plus récente (date d'émission), puis une ligne **Total** ; dans l'Excel : **une feuille par marché** (onglet au numéro du marché), présentée de la même façon. Il n'y a pas de total général.


---

### Remboursement supérieur aux déblocages

Quand vous validez un remboursement, ou que vous modifiez le montant, le type ou le marché d'une ligne déjà payée, l'application compare, pour le marché, le total des remboursements payés au total des déblocages payés. S'il y a un dépassement, une fenêtre **Confirmation requise** affiche le montant en trop. Cliquez sur **Annuler** pour ne rien enregistrer, ou sur **Confirmer** pour poursuivre ; le surplus n'est pas saisi ensuite comme agios ou frais. Cette fenêtre ne s'affiche que s'il y a dépassement. Tant qu'il subsiste, un avertissement orange **« Dépassement : X DH »** s'affiche sous le montant de la ligne de remboursement concernée (sa part du dépassement), sur la ligne du marché (dépassement total) et, dans le Récapitulatif, sous un remboursement prévu (**« Dépassement prévu »** : ce que sa validation provoquerait). Il est recalculé à chaque affichage et n'est jamais enregistré.

## Module Crédit spot

*Accès : sidebar → Crédit spot (rubrique de premier niveau, avec les Crédits Moyen Terme et le Leasing)*

Un crédit spot est une ligne de crédit à court terme accordée par une banque : un plafond, un taux annuel et une période de validité. Cet écran sert à les enregistrer et à les suivre.

### Consulter les crédits

La liste affiche, pour chaque crédit : la banque, le plafond (DH), l'**encours (DH)**, le **disponible (DH)**, le taux annuel (%), la date de début, la date de fin et le statut (Actif / Archivé). À l'ouverture, le filtre **Statut** est sur **Actif** : seuls les crédits actifs sont affichés. Le nombre de crédits trouvés est rappelé à côté du titre.

L'**encours** est ce qui est utilisé sur le crédit à la date consultée : les déblocages moins les remboursements. Un déblocage ou un remboursement **payé** compte à partir de sa date de valeur ; un **prévu**, à partir de sa date d'émission. Le **disponible** est le plafond moins l'encours ; s'il est **négatif** (affiché en rouge), l'encours dépasse le plafond à cette date. Survolez les en-têtes de colonnes pour revoir ces définitions.

Filtres :
- **Banque** et **Statut**. Pour voir les crédits archivés, choisissez « Archivé » dans le filtre Statut ; pour tout voir, effacez le filtre Statut.
- **Encours au** : la date à laquelle l'encours et le disponible sont calculés. Vide, c'est aujourd'hui. Seules les dates passées (depuis le 1er janvier 2026) et la date du jour peuvent être choisies ; la croix vide le champ et revient à aujourd'hui.
- **Opérations** : **Prévisionnel (Payé + Prévu)** (par défaut) compte les déblocages et remboursements payés et prévus ; **Payé uniquement** ignore les prévus.

Le bouton **Réinitialiser** n'apparaît que si un filtre s'écarte de l'affichage par défaut ; il remet le statut sur Actif, la date de l'encours à aujourd'hui et les opérations sur Prévisionnel.

### Détail de l'encours d'un crédit

Bouton **œil** (« Détail de l'encours ») sur la ligne d'un crédit, actif ou archivé. La page s'ouvre à la date et dans la vue choisies dans la liste ; vous pouvez les changer en haut de la page (**Encours au**, **Opérations**), la page se recharge aussitôt et l'adresse les garde (un rafraîchissement conserve la consultation).

En haut : la banque, la période, le plafond, l'encours et le disponible du crédit. Dessous, le tableau **Opérations comptées** liste les déblocages et remboursements qui forment l'encours : opération (Déblocage / Remboursement), libellé, statut (Payé / Prévu), date d'émission, date de valeur, date à partir de laquelle l'opération compte (« Comptée le »), montant (+ pour un déblocage, − pour un remboursement). La ligne **Total = encours** fait la somme : elle est égale à l'encours affiché en haut. Les opérations datées après la date consultée n'apparaissent pas.

Liste vide : « Aucun déblocage ni remboursement ne compte dans l'encours » (suivi de « à cette date » pour une date passée). Si la page ne peut pas se charger, le message « Impossible de charger l'encours de ce crédit. » s'affiche avec un bouton **Réessayer**. Bouton **Retour** (ou le fil d'Ariane « Crédit spot ») pour revenir à la liste.

### Créer un crédit

Bouton **Ajouter un crédit**. Champs obligatoires :
- **Banque** : choisie dans la liste des banques.
- **Plafond (DH)** : montant maximum du crédit, strictement supérieur à zéro, au centime près (deux décimales au plus).
- **Taux annuel (%)** : entre 0 et 100.
- **Date de début** et **Date de fin** : la date de fin ne peut pas être antérieure à la date de début.

Une confirmation est demandée avant l'enregistrement. Le crédit créé est **Actif**. Une banque peut avoir plusieurs crédits actifs en même temps.

Messages d'erreur courants : « La banque est obligatoire », « Le plafond doit être supérieur à zéro », « Le taux annuel doit être compris entre 0 et 100 % », « Le plafond admet au plus deux décimales », « Le taux annuel admet au plus quatre décimales », « La date de fin ne peut pas précéder la date de début ».

### Modifier un crédit

Bouton crayon sur la ligne d'un crédit **actif**. Les mêmes champs et contrôles qu'à la création s'appliquent. Un crédit archivé n'a pas de bouton de modification.

Dès que le crédit porte un déblocage ou un remboursement (prévu ou payé), l'enregistrement est refusé, avec un message, dans les cas suivants :
- la **banque** a été changée : elle est figée dès la première opération ;
- le **plafond** baisse sous l'encours prévisionnel le plus haut que le crédit atteint : le message donne cet encours et sa date (« Le plafond ne peut pas descendre sous l'encours prévisionnel du crédit spot, qui atteint … DH le jj/mm/aaaa… ») ; garder ou relever le plafond n'est jamais refusé pour cette raison ;
- la **période** ne contient plus la date d'émission d'un déblocage : le message nomme le déblocage et sa date (« La période doit contenir la date d'émission de chaque déblocage… ») ;
- la **date de début** dépasse la date d'émission d'un remboursement : le message nomme le remboursement et sa date (« La date de début ne peut pas dépasser la date d'émission d'un remboursement… »).

Le taux annuel reste modifiable à tout moment.

### Archiver un crédit

Bouton boîte d'archive sur la ligne d'un crédit actif, puis confirmation. **L'archivage est définitif** : le crédit reste consultable mais ne peut plus être modifié ni réactivé. Pour reprendre une activité avec la banque, créez une nouvelle ligne.

### Supprimer un crédit

Bouton corbeille — **réservé à l'administrateur système**. Une confirmation est demandée.

### Exporter

Bouton **Exporter**, puis **PDF** ou **Excel**. Le fichier reprend tous les crédits correspondant aux filtres appliqués (banque, statut), pas seulement la page affichée, avec l'encours et le disponible calculés à la date et dans la vue des filtres **Encours au** et **Opérations**. Le sous-titre du fichier le rappelle : « Encours au … » pour une date passée, « Opérations payées uniquement » pour cette vue.

### Alertes d'expiration

Chaque dimanche, G-Banque examine les crédits **actifs** et publie une notification (cloche de notifications) pour ceux qui arrivent à leur date de fin, avec les mêmes seuils que les lignes fonctionnelles (réglés dans la configuration des lignes fonctionnelles : 1 mois et 3 mois par défaut) :
- « **Crédit spot - Expiration prochaine** » (avertissement) quand il reste peu de mois : planifiez le renouvellement ;
- « **Crédit spot - Expiration imminente** » (alerte) quand l'échéance est très proche ;
- « **Crédit spot expiré** » (alerte) quand la date de fin est passée : archivez le crédit une fois ses mouvements soldés.

Le message rappelle le numéro du crédit, la banque, le plafond et la date de fin. Un crédit archivé n'est plus signalé : l'archiver arrête les alertes.

### Droits requis

| Action | Qui peut faire |
|--------|----------------|
| Consulter (y compris l'encours et son détail), créer, modifier, archiver, exporter | Équipe Finance, administrateur |
| Supprimer | Administrateur système |

Un crédit qui porte un déblocage ou un remboursement ne peut pas être supprimé. Tant qu'il porte un déblocage ou un remboursement **prévu**, il ne peut pas être archivé : payez ou supprimez d'abord cette opération.

### Les déblocages

*Accès : sidebar → Crédit spot → Les déblocages*

Un déblocage est une somme que la banque verse à Staport sur un crédit. La liste affiche : banque, crédit (plafond et période), libellé, montant, date d'émission, date d'échéance, statut (**Prévu** / **Payé**), date d'opération, date de valeur, observation. Filtres : banque, libellé, observation, statut, montant min./max. et une plage pour chaque date ; **Réinitialiser** les efface. Bouton **Exporter** : PDF ou Excel de tous les déblocages filtrés.

**Ajouter un déblocage** (bouton en haut de la liste). Champs obligatoires : crédit (seuls les crédits actifs sont proposés, la liste se complète en défilant), libellé, observation, montant (supérieur à zéro), date d'émission (dans la période du crédit) et date d'échéance (après l'émission). Le formulaire rappelle le plafond du crédit : l'encours prévisionnel ne doit le dépasser à aucune date. Une confirmation est demandée avant l'enregistrement.

À l'enregistrement, un **remboursement prévu** du même montant est créé automatiquement à la date d'échéance, avec le libellé « Remboursement – » suivi du libellé du déblocage (le formulaire le rappelle sous la date d'échéance). Retrouvez-le dans **Les remboursements** pour l'ajuster si besoin.

Messages d'erreur courants : « Le crédit spot … est archivé : il ne reçoit plus de déblocage », « La date d'échéance doit être postérieure à la date d'émission », « La date d'émission doit être comprise dans la période du crédit spot (jj/mm/aaaa au jj/mm/aaaa) », message de **plafond** : « Le plafond du crédit spot (… DH) serait dépassé le jj/mm/aaaa : l'encours prévisionnel atteindrait … DH à cette date … ». Le plafond se contrôle **date par date** : un déblocage occupe le plafond de sa date d'émission jusqu'au remboursement créé à son échéance. Deux déblocages qui se chevauchent au-delà du plafond sont donc refusés, alors qu'un déblocage émis le jour où le précédent est remboursé passe. Exemple : crédit de 300 000 DH, déblocage de 300 000 DH du 10/12 au 10/01 ; un second de 300 000 DH émis le 20/12 est refusé, émis le 10/01 il est accepté. Un dépassement du plafond est toujours refusé.

**Modifier** : crayon sur un déblocage **prévu** (tous les champs, crédit compris). Le remboursement créé avec lui n'est **pas** modifié : le formulaire le rappelle sous la date d'échéance ; ajustez-le dans « Les remboursements ». Un déblocage **payé** n'a pas de crayon : modifiez sa transaction dans le rapprochement (montant, date d'émission) ; le déblocage suit.

Baisser le montant d'un déblocage, le changer de crédit, le supprimer ou annuler sa transaction est refusé si les remboursements du crédit dépasseraient alors ses déblocages : « Opération impossible : les remboursements du crédit spot (…) dépasseraient ses déblocages (…). Réduisez ou supprimez d'abord un remboursement prévu. » Pour supprimer un déblocage, supprimez ou réduisez donc d'abord son remboursement prévu.

**Payer un déblocage** : dans **États des encours → Récapitulatif**, source « Crédit spot – Déblocage », bouton vert de validation sur la ligne. Renseignez la date de valeur, la date d'opération et la TVA déductible, puis confirmez : une transaction d'encaissement est créée et le déblocage passe à **Payé**. La date de valeur ne peut pas précéder la date d'émission du déblocage : « La date de valeur (…) ne peut pas précéder la date d'émission de l'opération (…) ». Ce contrôle vaut aussi quand vous modifiez la transaction dans le rapprochement.

**Remettre à « prévu »** : il n'y a pas de bouton dans la liste. Annulez la transaction du déblocage dans l'écran **Rapprochement** (corbeille de la transaction) : le déblocage redevient prévu et ses dates d'opération et de valeur sont effacées. Impossible si le crédit est archivé ou si le rapprochement est définitivement clôturé. Le refus « Chronologie impossible … » signifie qu'un remboursement payé du crédit dépasserait alors ce qui était débloqué et payé à sa date de valeur : annulez d'abord la transaction de ce remboursement.

**Supprimer** (corbeille, **administrateur système**) : seulement un déblocage prévu.

| Action | Qui peut faire |
|--------|----------------|
| Consulter, ajouter, modifier un déblocage prévu, payer, exporter | Équipe Finance, administrateur |
| Annuler la transaction (retour à prévu) | Équipe Finance, administrateur (écran Rapprochement) |
| Supprimer | Administrateur système |

### Les remboursements

*Accès : sidebar → Crédit spot → Les remboursements*

Un remboursement est une somme que Staport rend à la banque sur un crédit. Il est rattaché au **crédit**, pas à un déblocage : un remboursement peut couvrir plusieurs déblocages. La liste affiche : banque, crédit (plafond et période), libellé, montant, **agios TTC**, date d'émission, statut (**Prévu** / **Payé**), date d'opération, date de valeur, observation. Filtres : banque, libellé, observation, statut, montant min./max. et une plage pour chaque date ; **Réinitialiser** les efface. Bouton **Exporter** : PDF ou Excel de tous les remboursements filtrés. Liste vide : « Aucun remboursement de crédit spot trouvé ».

Les remboursements créés automatiquement avec un déblocage figurent dans cette liste comme les autres.

**Ajouter un remboursement** (bouton en haut de la liste). Champs obligatoires : crédit (seuls les crédits actifs sont proposés), libellé, observation, montant (supérieur à zéro) et date d'émission (jour prévu du remboursement : pas avant la date de début du crédit, mais possible après sa date de fin). Il n'y a pas de date d'échéance. Une confirmation est demandée avant l'enregistrement.

Règle : le total des remboursements d'un crédit ne peut jamais dépasser le total de ses déblocages. Un dépassement est refusé : « Les remboursements du crédit spot atteindraient … DH, au-delà de ses déblocages (… DH). » Cette règle vaut aussi **à chaque date** : un remboursement ne peut pas être émis avant les déblocages qui le couvrent. Exemple : déblocage de 300 000 DH émis le 10/12 ; un remboursement anticipé émis le 05/12 est refusé, émis le 10/12 il est accepté. Message : « Opération impossible : le jj/mm/aaaa, les remboursements du crédit spot dépasseraient ses déblocages de … DH (…). Un remboursement ne peut pas précéder les déblocages qui le couvrent. » Le même refus s'applique si vous reportez l'émission d'un déblocage prévu, ou le supprimez, alors qu'un remboursement en dépend à cette date. Le paiement, lui, n'est jamais refusé pour cette raison : la date de valeur saisie est celle de la banque. Autres messages courants : « Le crédit spot … est archivé : il ne reçoit plus de remboursement », « La date d'émission du remboursement (…) ne peut pas précéder la date de début du crédit spot (…) ».

**Modifier** : crayon sur un remboursement **prévu** (tous les champs, crédit compris). Un remboursement **payé** n'a pas de crayon : modifiez sa transaction dans le rapprochement ; le remboursement suit.

**Plafond** : un remboursement, prévu ou payé, libère du plafond du crédit à partir de sa date (date d'émission s'il est prévu, date de valeur s'il est payé). Le réduire, le reporter à plus tard, le changer de crédit, le supprimer, ou réduire le montant ou reporter la date d'émission de sa transaction, est donc refusé si l'encours du crédit dépasserait alors son plafond à une date : « Opération impossible : l'encours prévisionnel du crédit spot atteindrait … DH le jj/mm/aaaa, au-delà de son plafond de … DH … Réduisez ou supprimez d'abord un déblocage prévu. » Augmenter ou avancer un remboursement est toujours possible.

**Payer un remboursement** : dans **États des encours → Récapitulatif**, source « Crédit spot – Remboursement », bouton vert de validation sur la ligne. Renseignez la date de valeur, la date d'opération et la TVA déductible, puis confirmez : une transaction de **décaissement** est créée et le remboursement passe à **Payé**. La date de valeur ne peut pas précéder la date d'émission du remboursement (même message que pour un déblocage). Le paiement est refusé si les remboursements payés du crédit dépasseraient ses déblocages payés (« Les remboursements payés du crédit spot atteindraient … ») : payez d'abord le déblocage.

**Agios du remboursement** : dès qu'un remboursement existe, même prévu, son agios est créé automatiquement dans **Agios** (type **Crédit spot**, statut **À payer**), au taux annuel du crédit. Tant que le remboursement est **prévu**, c'est un **agios prévisionnel** : il est calculé jusqu'à la date d'émission du remboursement (pour un remboursement automatique, jusqu'à l'échéance du déblocage) et apparaît à cette date dans le Récapitulatif et la trésorerie prévisionnelle. Exemple à 6 % : déblocage de 200 000 DH émis le 10/12, échéance le 10/01 : 31 jours, 1 033,33 DH HT, 1 136,66 DH TTC. Une fois le remboursement payé, l'agios est recalculé sur les dates de valeur. Le remboursement solde les déblocages payés du crédit du plus ancien au plus récent, d'après leurs dates de valeur ; chaque part compte ses jours de la date de valeur du déblocage (non comptée) à celle du remboursement (comptée) : intérêts HT = somme des (part × jours) × taux ÷ 36 000, arrondis au centime, plus la TVA (10 % par défaut, modifiable au rapprochement de l'agios). La colonne **Agios TTC (DH)** de la liste affiche ce montant, suivi de « prévisionnel » tant que le remboursement est prévu, puis de « calculé » tant que l'agios n'est pas rapproché ; une fois rapproché, elle affiche le montant facturé par la banque. Si un déblocage a été payé à une date de valeur postérieure à l'émission d'un remboursement prévu, la part de ce remboursement qui n'est pas encore couverte ne compte pas d'intérêts dans le prévisionnel.

Les agios non rapprochés du crédit sont recalculés automatiquement à chaque changement : ajout, modification ou suppression d'un déblocage ou d'un remboursement prévu, paiement ou annulation d'un déblocage ou d'un remboursement, modification de leur transaction (montant, dates), modification du taux du crédit. Un agios rapproché ne change plus. Un paiement ou une correction qui ferait rembourser plus que ce qui était débloqué et payé à la date de valeur est refusé : « Chronologie impossible : le remboursement du … dépasse de … ce qui a été débloqué et payé à cette date de valeur … ».

Cet agios ne se modifie pas et ne se supprime pas depuis la liste des agios : il suit son remboursement. Rapprochez-le comme tout agios (**États des encours → Récapitulatif**, carte **Agios**) en saisissant le montant facturé, une fois le remboursement payé. Tant que le remboursement est prévu, le rapprochement de son agios est refusé : « Cet agios est prévisionnel : son remboursement de crédit spot est encore prévu. Payez d'abord le remboursement, puis rapprochez son agios. »

**Remettre à « prévu »** : il n'y a pas de bouton dans la liste. Annulez la transaction du remboursement dans l'écran **Rapprochement** (corbeille de la transaction) : le remboursement redevient prévu et ses dates d'opération et de valeur sont effacées. Impossible si le crédit est archivé ou si le rapprochement est définitivement clôturé. L'agios du remboursement redevient prévisionnel (recalculé jusqu'à sa date d'émission). Si cet agios est déjà rapproché, l'annulation est refusée : « Ce remboursement possède un agios déjà rapproché. Annulez d'abord la transaction de l'agios …, puis annulez la transaction du remboursement. »

**Supprimer** (corbeille, **administrateur système**) : seulement un remboursement prévu. Son agios prévisionnel est supprimé avec lui.

| Action | Qui peut faire |
|--------|----------------|
| Consulter, ajouter, modifier un remboursement prévu, payer, exporter | Équipe Finance, administrateur |
| Annuler la transaction (retour à prévu) | Équipe Finance, administrateur (écran Rapprochement) |
| Supprimer | Administrateur système |

---

## Module Chèques

*Accès : sidebar → Les moyens de paiement → Chèques*

### Consulter les chèques

Deux listes distinctes, paginées et triables :

- **Encaissements** (*sidebar → Chèques → Encaissements*) : chèques reçus par Staport, bénéficiaire
  toujours "STAPORT". Colonnes : ID, date d'émission, date d'échéance, date d'opération, date de
  valeur, montant, émetteur, bénéficiaire, banque d'encaissement, libellé, observation, statut.
  Filtres : numéro, montant, émetteur, banque, statut.
- **Décaissements** (*sidebar → Chèques → Décaissements*) : chèques émis par Staport. Colonnes : ID,
  date d'émission, date d'échéance, date d'opération, date de valeur, bénéficiaire, banque, montant,
  libellé, observation, statut. Filtres : numéro, bénéficiaire, banque, statut.

> Le numéro du chèque n'est pas affiché en colonne (retiré le 2026-07-25) mais reste utilisable
> comme critère de recherche (filtre numéro). L'identifiant technique de synchronisation FunPaiement
> n'est ni affiché ni filtrable — champ interne.

Les colonnes libellé et observation (ajoutées le 2026-07-25) sont des libellés calculés, toujours
renseignés : le libellé reprend le bénéficiaire (encaissement) ou l'émetteur (décaissement) du
chèque, l'observation reprend son numéro ("CHQ N°..."). Les colonnes date d'opération et date de
valeur (également ajoutées le 2026-07-25) ne sont en revanche renseignées qu'une fois le chèque
rapproché — vides tant que le chèque est En cours.

Sur les deux écrans, un bouton **Période** ouvre un panneau séparé permettant de filtrer par plage
de dates (du/au, nouveau 2026-07-25) sur la date d'émission, la date d'échéance, la date
d'opération et la date de valeur (ces deux dernières renseignées uniquement une fois le chèque
rapproché) — chacune des quatre plages est indépendante et chaque borne (du, au) est optionnelle.

Statuts possibles : **En cours**, **Réglé**, **Annulé**.

### Créer un chèque

Bouton **Ajouter Chèque**, accessible uniquement depuis la liste **Encaissements** — la création
manuelle ne concerne que les chèques d'encaissement (bénéficiaire "STAPORT" fixe, non modifiable).
Champs requis : numéro, banque, date d'émission, montant (strictement positif), émetteur. La date
d'échéance est optionnelle.

Il n'existe pas de création manuelle pour les chèques de décaissement — ceux-ci sont intégrés
automatiquement depuis FunPaiement (synchronisation externe).

### Modifier un chèque

Bouton crayon depuis l'une ou l'autre liste. **Désactivé si le chèque est déjà Réglé** — un chèque
réglé n'est plus modifiable.

### Statut d'un chèque

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un chèque

Bouton corbeille — **réservé à l'administrateur système**. Désactivé si le chèque est déjà Réglé.

> **Seuls les chèques saisis manuellement peuvent être supprimés.** Un chèque provenant de la
> synchronisation FunPaiement est refusé, avec un message invitant à l'annuler plutôt qu'à le
> supprimer. La raison : la synchronisation relit tout l'historique des paiements à chaque
> exécution, et une ligne supprimée est recréée à l'identique le lendemain. **L'annulation, elle,
> est stable** — une ligne déjà présente n'est jamais recréée ni modifiée par la synchronisation.

### Valider les chèques en cours

Les chèques « En cours » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Chèque** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Exporter (PDF ou Excel)

Un bouton **Exporter** est disponible sur les listes **Encaissements** et **Décaissements** des chèques. Pour exporter :

1. Appliquer les filtres voulus : l'export reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée.
2. Cliquer sur **Exporter** : un panneau s'ouvre sous le bouton.
3. Choisir le format : **PDF** (par défaut) ou **Excel**.
4. Choisir les colonnes : elles sont toutes cochées à chaque ouverture du panneau (le choix précédent n'est pas conservé). Le lien **Aucune** les décoche toutes, **Toutes** les recoche. Au moins une colonne doit rester cochée, sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export est désactivé.
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé suit le format choisi). Le fichier est téléchargé directement dans le navigateur ; son nom reprend la liste et la date du jour.

Le fichier rappelle la date d'export, le nombre de lignes et les filtres appliqués ; les colonnes sont dans l'ordre de la liste et chaque colonne de montant retenue est totalisée en bas du tableau. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

## Module LCN

*Accès : sidebar → Les moyens de paiement → LCN*

### Consulter les LCN

Deux listes distinctes, paginées et triables :

- **Encaissements** (*sidebar → LCN → Encaissements*) : LCN reçus par Staport, bénéficiaire toujours
  "STAPORT". Colonnes : ID, banque, montant, date d'émission, date d'échéance, émetteur, nature
  (Encaissement / Escompte), libellé, observation, statut. Filtres : numéro, banque, nature, statut.
- **Décaissements** (*sidebar → LCN → Décaissements*) : LCN émis par Staport, intégrés
  automatiquement depuis FunPaiement. Colonnes : ID, banque, montant, date d'émission, date
  d'échéance, libellé, observation, statut. Filtres : numéro, banque, statut.

Les colonnes libellé et observation (ajoutées le 2026-07-25) sont des libellés calculés, toujours
renseignés (même logique que pour les Chèques).

> Le numéro du LCN n'est pas affiché en colonne mais reste utilisable comme critère de recherche
> (filtre numéro). L'identifiant technique de synchronisation FunPaiement et la ligne fonctionnelle
> d'escompte associée ne sont ni affichés ni filtrables sur ces deux listes.

Sur les deux écrans, un bouton **Période** ouvre un panneau séparé permettant de filtrer par plage
de dates (du/au, nouveau 2026-07-25) sur la date d'émission, la date d'échéance, la date
d'opération et la date de valeur (ces deux dernières renseignées uniquement une fois le LCN
rapproché) — chacune des quatre plages est indépendante et chaque borne (du, au) est optionnelle.

Statuts possibles : **En cours**, **Réglé**, **Annulé**.

### Créer un LCN

Bouton **Ajouter LCN**, accessible uniquement depuis la liste **Encaissements** — il n'existe pas de création manuelle pour les LCN de décaissement, intégrés automatiquement depuis FunPaiement.

Champs requis : banque, montant (strictement positif), date d'émission, nature (**Encaissement** ou **Escompte**). La date d'échéance est optionnelle.

> Sélectionner la nature **Escompte** associe automatiquement le LCN à la ligne fonctionnelle d'escompte commercial active de la banque choisie. La nature Escompte n'est possible que pour un LCN d'Encaissement.

### Modifier un LCN

Bouton crayon depuis l'une ou l'autre liste. **Désactivé si le LCN est déjà Réglé.** Seul un LCN d'encaissement peut être modifié — un LCN de décaissement (issu de FunPaiement) ne l'est jamais manuellement.

> Changer la nature vers Escompte associe la ligne fonctionnelle d'escompte commercial de la banque ; changer la nature depuis Escompte dissocie cette ligne.

### Statut d'un LCN

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un LCN

Bouton corbeille — **réservé à l'administrateur système**. Désactivé si le LCN est déjà Réglé.

> **Seuls les LCN saisis manuellement peuvent être supprimés.** Un LCN provenant de la
> synchronisation FunPaiement est refusé, avec un message invitant à l'annuler plutôt qu'à le
> supprimer. La raison : la synchronisation relit tout l'historique des paiements à chaque
> exécution, et une ligne supprimée est recréée à l'identique le lendemain. **L'annulation, elle,
> est stable** — une ligne déjà présente n'est jamais recréée ni modifiée par la synchronisation.

### Valider les LCN en cours

Les LCN « En cours » arrivés à leur date de référence (échéance, ou émission pour un escompte) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **LCN Décaissement**, **LCN Encaissement** ou **LCN Escompte** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Suivre les LCN Escompte d'une ligne fonctionnelle

Depuis la fiche d'une ligne fonctionnelle d'escompte commercial, un écran de suivi dédié liste tous les LCN de nature Escompte qui lui sont rattachés, avec le montant total cumulé. Colonnes : ID, date d'émission, date d'échéance, émetteur, date d'opération, date de valeur, montant, nature, type, libellé, observation, statut.

### Exporter (PDF ou Excel)

Un bouton **Exporter** est disponible sur les listes **Encaissements**, **Escompte** et **Décaissements** des LCN. Pour exporter :

1. Appliquer les filtres voulus : l'export reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée.
2. Cliquer sur **Exporter** : un panneau s'ouvre sous le bouton.
3. Choisir le format : **PDF** (par défaut) ou **Excel**.
4. Choisir les colonnes : elles sont toutes cochées à chaque ouverture du panneau (le choix précédent n'est pas conservé). Le lien **Aucune** les décoche toutes, **Toutes** les recoche. Au moins une colonne doit rester cochée, sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export est désactivé.
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé suit le format choisi). Le fichier est téléchargé directement dans le navigateur ; son nom reprend la liste et la date du jour.

Le fichier rappelle la date d'export, le nombre de lignes et les filtres appliqués ; les colonnes sont dans l'ordre de la liste et chaque colonne de montant retenue est totalisée en bas du tableau. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

## Module Virement

*Accès : sidebar → Les moyens de paiement → Virements*

### Consulter les virements

Deux listes distinctes, paginées et triables :

- **Encaissements** : virements reçus par Staport, bénéficiaire toujours "STAPORT". Colonnes : ID,
  date de réception, date d'opération, date de valeur, bénéficiaire, banque bénéficiaire (banque
  d'encaissement), émetteur, montant, type, libellé, observation, statut. Filtres : montant, banque,
  bénéficiaire, émetteur, statut.
- **Décaissements** : virements émis par Staport, intégrés automatiquement depuis FunPaiement.
  Colonnes : ID, date d'émission, date d'opération, date de valeur, bénéficiaire, banque
  bénéficiaire, banque émettrice, montant, type, libellé, observation, statut. Filtres : montant,
  banque bénéficiaire, bénéficiaire, banque émettrice, statut.

Les colonnes libellé et observation (ajoutées le 2026-07-25) sont des libellés calculés, toujours
renseignés (même logique que pour les Chèques, LCN et Mises à disposition). Les colonnes date
d'opération et date de valeur (également ajoutées le 2026-07-25) ne sont renseignées qu'une fois le
virement rapproché.

Sur les deux écrans, un bouton **Période** ouvre un panneau séparé permettant de filtrer par plage
de dates (du/au, nouveau 2026-07-25) sur la date d'émission, la date d'opération et la date de
valeur (ces deux dernières renseignées uniquement une fois le virement rapproché) — chacune des
trois plages est indépendante et chaque borne (du, au) est optionnelle.

Statuts possibles : **En cours**, **Réglé**, **Annulé**.

### Créer un virement

Bouton **Ajouter virement**, accessible uniquement depuis la liste **Encaissements** — il n'existe pas de création manuelle pour les virements de décaissement, intégrés automatiquement depuis FunPaiement.

Champs requis : banque bénéficiaire, montant (strictement positif), date d'émission. La banque bénéficiaire peut être choisie parmi les banques connues de G-Banque, ou saisie en texte libre si la banque du tiers n'est pas répertoriée.

### Modifier un virement

Bouton crayon depuis la liste Encaissements. **Désactivé si le virement est déjà Réglé.** Seul un virement d'encaissement peut être modifié.

### Statut d'un virement

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un virement

Bouton corbeille — **réservé à l'administrateur système**. Désactivé si le virement est déjà Réglé.

> **Seuls les virements saisis manuellement peuvent être supprimés.** Un virement provenant de la
> synchronisation FunPaiement est refusé à la suppression, avec le message : *« Suppression
> interdite : le virement provient de la synchronisation FunPaiement et serait recréé à la prochaine
> synchronisation. Annulez-le plutôt que de le supprimer. »*
>
> La raison : la synchronisation relit tout l'historique des paiements à chaque exécution. Une ligne
> supprimée n'est plus reconnue comme déjà connue, et elle est recréée à l'identique — le lendemain,
> le doublon est de retour. **Pour retirer un tel virement des encours, annulez-le** : une ligne déjà
> présente n'est jamais recréée ni modifiée par la synchronisation, l'annulation est donc stable.
>
> La suppression d'un virement saisi manuellement est en revanche définitive.

### Valider les virements en cours

Les virements « En cours » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Virement** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

> Si la banque retenue pour la transaction (émettrice pour un décaissement, bénéficiaire pour un encaissement) n'est pas renseignée sur le virement, la validation reste possible mais le recalcul de solde en cascade n'est pas déclenché pour cette opération.

### Exporter (PDF ou Excel)

Un bouton **Exporter** est disponible sur les listes **Encaissements** et **Décaissements** des virements. Pour exporter :

1. Appliquer les filtres voulus : l'export reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée.
2. Cliquer sur **Exporter** : un panneau s'ouvre sous le bouton.
3. Choisir le format : **PDF** (par défaut) ou **Excel**.
4. Choisir les colonnes : elles sont toutes cochées à chaque ouverture du panneau (le choix précédent n'est pas conservé). Le lien **Aucune** les décoche toutes, **Toutes** les recoche. Au moins une colonne doit rester cochée, sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export est désactivé.
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé suit le format choisi). Le fichier est téléchargé directement dans le navigateur ; son nom reprend la liste et la date du jour.

Le fichier rappelle la date d'export, le nombre de lignes et les filtres appliqués ; les colonnes sont dans l'ordre de la liste et chaque colonne de montant retenue est totalisée en bas du tableau. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

## Module Virement International

*Accès : sidebar → Les moyens de paiement → Virements internationaux*

> **Particularité** : contrairement aux Chèques, LCN, Virements et Mises à disposition, ce module n'est alimenté par **aucune synchronisation automatique** avec FunPaiement. Encaissements et décaissements sont **tous deux saisis et modifiés manuellement**, via le même formulaire.

### Consulter les virements internationaux

Liste unique, paginée et triable, des encaissements et décaissements confondus. Colonnes : ID, date
d'émission, date d'opération, date de valeur, bénéficiaire, émetteur, banque, montant, type
(Encaissement / Décaissement), libellé, observation, statut. Filtrable par banque, type et statut.

Les colonnes libellé et observation (ajoutées le 2026-07-25) sont générées automatiquement à la
création (voir ci-dessous), toujours renseignées. Les colonnes date d'opération et date de valeur
(également ajoutées le 2026-07-25) ne sont renseignées qu'une fois le virement international
rapproché.

Un bouton **Période** ouvre un panneau séparé permettant de filtrer par plage de dates (du/au,
nouveau 2026-07-25) sur la date d'émission, la date d'opération et la date de valeur (ces deux
dernières renseignées uniquement une fois le virement international rapproché) — chacune des trois
plages est indépendante et chaque borne (du, au) est optionnelle.

Statuts possibles : **En cours**, **Réglé**, **Annulé**.

### Créer un virement international

Bouton **Ajouter**. Champs requis : banque, émetteur, bénéficiaire, montant (strictement positif), date d'émission, type (**Encaissement** ou **Décaissement**) — le sens est choisi librement à la saisie. Le libellé et l'observation sont générés automatiquement à partir du type, de l'émetteur ou du bénéficiaire, et du montant.

### Modifier un virement international

Bouton crayon depuis la liste. **Désactivé si déjà Réglé.** Contrairement aux autres moyens de paiement, la modification reste possible aussi bien pour un encaissement que pour un décaissement, puisque les deux sont saisis manuellement.

### Statut d'un virement international

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un virement international

Bouton corbeille — **réservé à l'administrateur système**. Désactivé si déjà Réglé.

### Valider les virements internationaux en cours

Les virements internationaux « En cours » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Virement international** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Exporter (PDF ou Excel)

Un bouton **Exporter** est disponible sur la liste combinée des virements internationaux (encaissements et décaissements confondus). Pour exporter :

1. Appliquer les filtres voulus : l'export reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée.
2. Cliquer sur **Exporter** : un panneau s'ouvre sous le bouton.
3. Choisir le format : **PDF** (par défaut) ou **Excel**.
4. Choisir les colonnes : elles sont toutes cochées à chaque ouverture du panneau (le choix précédent n'est pas conservé). Le lien **Aucune** les décoche toutes, **Toutes** les recoche. Au moins une colonne doit rester cochée, sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export est désactivé.
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé suit le format choisi). Le fichier est téléchargé directement dans le navigateur ; son nom reprend la liste et la date du jour.

Le fichier rappelle la date d'export, le nombre de lignes et les filtres appliqués ; les colonnes sont dans l'ordre de la liste et chaque colonne de montant retenue est totalisée en bas du tableau. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

## Module Mise à disposition

*Accès : sidebar → Les moyens de paiement → Mises à disposition*

### Consulter les mises à disposition

Une seule liste, paginée et triable (écran "Décaissements" de la sidebar). Les mises à disposition sont des décaissements
alimentés automatiquement par la synchronisation FunPaiement : elles ne se saisissent ni ne se modifient à la main. Colonnes : ID, banque, date
d'émission, date d'opération, date de valeur, bénéficiaire, CIN du bénéficiaire, montant, libellé,
observation, statut. Filtres : numéro, bénéficiaire, CIN du bénéficiaire, banque, statut.

Les colonnes libellé et observation (ajoutées le 2026-07-25) sont des libellés calculés, toujours
renseignés (même logique que pour les Chèques et LCN). Les colonnes date d'opération et date de
valeur (également ajoutées le 2026-07-25) ne sont renseignées qu'une fois la mise à disposition
rapprochée.

> Le numéro de la mise à disposition n'est pas affiché en colonne mais reste utilisable comme
> critère de recherche (filtre numéro).

Un bouton **Période** ouvre un panneau séparé permettant de filtrer par plage de dates (du/au,
nouveau 2026-07-25) sur la date d'émission, la date d'opération et la date de valeur — chacune des
trois plages est indépendante et chaque borne (du, au) est optionnelle.

Statuts possibles : **En cours**, **Réglé**, **Annulé**.

### Statut d'une mise à disposition

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer une mise à disposition

Une mise à disposition ne se supprime pas : la synchronisation relit tout l'historique des paiements à chaque exécution et la recréerait à l'identique le lendemain. Pour la retirer des encours, elle est **annulée** côté FunPaiement — une ligne annulée n'est jamais recréée ni modifiée par la synchronisation.

### Valider les mises à disposition en cours

Les mises à disposition « En cours » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Mise à disposition** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Exporter (PDF ou Excel)

Un bouton **Exporter** est disponible sur la liste **Décaissements** des mises à disposition. Pour exporter :

1. Appliquer les filtres voulus : l'export reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée.
2. Cliquer sur **Exporter** : un panneau s'ouvre sous le bouton.
3. Choisir le format : **PDF** (par défaut) ou **Excel**.
4. Choisir les colonnes : elles sont toutes cochées à chaque ouverture du panneau (le choix précédent n'est pas conservé). Le lien **Aucune** les décoche toutes, **Toutes** les recoche. Au moins une colonne doit rester cochée, sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export est désactivé.
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé suit le format choisi). Le fichier est téléchargé directement dans le navigateur ; son nom reprend la liste et la date du jour.

Le fichier rappelle la date d'export, le nombre de lignes et les filtres appliqués ; les colonnes sont dans l'ordre de la liste et chaque colonne de montant retenue est totalisée en bas du tableau. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

## Module Recap Encaissement / Recap Décaissement

*Accès : sidebar → Les moyens de paiement → Recap Encaissement / Recap Décaissement*

### Consulter le recap

Deux écrans, l'un pour les encaissements, l'autre pour les décaissements, regroupant dans un seul
tableau les opérations des 5 moyens de paiement (Chèques, LCN, Virements nationaux, Virements
internationaux, Mises à disposition), tous statuts confondus, toutes banques confondues.

Colonnes : moyen de paiement, banque, numéro, émetteur (sur l'écran Encaissement) ou bénéficiaire
(sur l'écran Décaissement), montant, date d'émission, date d'opération, date de valeur, date d'échéance (« — » pour
les moyens de paiement qui n'en portent pas), statut, libellé.

Le montant total des lignes actuellement filtrées s'affiche en haut de l'écran, à côté du bouton
d'export.

### Filtrer

Filtres disponibles, tous combinables : banque, moyen de paiement (plusieurs choix possibles),
statut (plusieurs choix possibles), numéro (contient), libellé (contient), montant (de/à) et
période — date d'émission, date d'opération et date de valeur, chacune avec sa propre plage du/au
(bouton **Période**, bornes incluses ; le chiffre sur le bouton indique le nombre de périodes posées). Le tri par défaut se fait sur la date de valeur, du plus récent au plus ancien ;
cliquer sur l'en-tête d'une colonne permet de changer le tri.

Le bouton **Réinitialiser** remet tous les filtres à vide ; il n'apparaît que lorsqu'au moins un filtre est posé.

### Ce que l'écran ne permet pas

Ces deux écrans sont strictement consultatifs : aucune création, modification, suppression ou
changement de statut n'est possible ici. Pour agir sur une opération, il faut se rendre sur l'écran
de son moyen de paiement d'origine (par exemple "Chèques → Encaissements" pour un chèque).

### Exporter (PDF ou Excel)

Un bouton **Exporter** est disponible sur chacun des deux écrans **Recap Encaissement** et **Recap Décaissement** (la colonne du tiers s'intitule « Émetteur » sur le premier et « Bénéficiaire » sur le second). Pour exporter :

1. Appliquer les filtres voulus : l'export reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée.
2. Cliquer sur **Exporter** : un panneau s'ouvre sous le bouton.
3. Choisir le format : **PDF** (par défaut) ou **Excel**.
4. Choisir les colonnes : elles sont toutes cochées à chaque ouverture du panneau (le choix précédent n'est pas conservé). Le lien **Aucune** les décoche toutes, **Toutes** les recoche. Au moins une colonne doit rester cochée, sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export est désactivé.
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé suit le format choisi). Le fichier est téléchargé directement dans le navigateur ; son nom reprend la liste et la date du jour.

Le fichier rappelle la date d'export, le nombre de lignes et les filtres appliqués ; les colonnes sont dans l'ordre de la liste et chaque colonne de montant retenue est totalisée en bas du tableau. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). **Un tableau par banque** (depuis le 05/12/2026) : les banques se suivent par ordre alphabétique et, dans chaque tableau, les lignes sont classées par date d'émission, de la plus ancienne à la plus récente. Chaque banque a sa propre ligne **Total** ; il n'y a pas de total général. Dans le PDF, le nom de la banque précède son tableau ; dans l'Excel, **une feuille par banque**.

---

## Module Prélèvement

*Accès : sidebar → Les moyens de paiement → Prélèvements*

Un prélèvement est un débit initié par un tiers sur un compte de Staport (ex. prélèvement d'assurance, cotisation CNSS). Contrairement aux autres moyens de paiement, il n'existe **aucune synchronisation FunPaiement** pour ce module ; certains prélèvements récurrents (charges fixes) sont en revanche générés automatiquement chaque mois par un mécanisme interne à G-Banque.

### Consulter les prélèvements

La liste affiche tous les prélèvements avec libellé, banque, montant, date d'émission, date d'opération, date de valeur (ces deux dernières ajoutées le 2026-07-25, renseignées uniquement une fois le prélèvement rapproché) et statut (Prévu / Payé). Elle est paginée, triable et filtrable par banque, statut, libellé et date d'émission.

Pour filtrer par date d'émission, cliquez sur **Période** puis renseignez **Émission — du** et/ou **Émission — au** (les deux dates sont incluses). Le bouton affiche **Période (1)** tant qu'une date est posée ; **Réinitialiser** efface tous les filtres.

> L'observation n'est pas affichée en colonne de liste — elle reste consultable et modifiable depuis le formulaire.

Une partie des prélèvements est créée automatiquement le dernier jour de chaque mois à 07h00, pour les charges fixes connues à l'avance (ex. cotisation CNSS) : ces prélèvements apparaissent directement dans la liste, sans action de l'équipe Finance.

### Créer un prélèvement

Bouton **Ajouter prélèvement**. Champs requis : banque, montant, date d'émission, libellé, observation.

### Modifier un prélèvement

Bouton crayon depuis la liste. **Désactivé si le prélèvement est déjà Payé.**

### Statut d'un prélèvement

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un prélèvement

Bouton corbeille — **réservé à l'administrateur système**. Désactivé si le prélèvement est déjà Payé.

### Valider les prélèvements en attente

Les prélèvements « Prévu » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Prélèvement** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Exporter (PDF ou Excel)

Un bouton **Exporter** est disponible sur la liste des prélèvements. Pour exporter :

1. Appliquer les filtres voulus : l'export reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée.
2. Cliquer sur **Exporter** : un panneau s'ouvre sous le bouton.
3. Choisir le format : **PDF** (par défaut) ou **Excel**.
4. Choisir les colonnes : elles sont toutes cochées à chaque ouverture du panneau (le choix précédent n'est pas conservé). Le lien **Aucune** les décoche toutes, **Toutes** les recoche. Au moins une colonne doit rester cochée, sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export est désactivé.
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé suit le format choisi). Le fichier est téléchargé directement dans le navigateur ; son nom reprend la liste et la date du jour.

Le fichier rappelle la date d'export, le nombre de lignes et les filtres appliqués ; les colonnes sont dans l'ordre de la liste. Il est toujours **groupé par banque** : un tableau par banque en PDF, une feuille par banque en Excel, chacun trié par date d'émission (la plus ancienne d'abord) avec son propre total, sans total général. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés). L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail).

---

## Historique des transactions

*Accès : sidebar → Historique des transactions*

### Consulter l'historique

Cet écran centralise tous les mouvements bancaires produits par les autres modules (leasing, crédit
moyen terme, chèques, LCN, virements, virements internationaux, mises à disposition, prélèvements,
préfinancements, factoring, droits constatés, décomptes, commissions, agios, cautions, impôts et
taxes, frais bancaires, restitutions, opérations erronées, impayées). Chaque validation d'opération
dans l'un de ces modules crée automatiquement une transaction ici — cet écran ne permet ni création
ni suppression directe.

Colonnes affichées : ID, banque, date d'émission, date d'opération, date de valeur, débit, crédit,
TVA déductible, TVA collectée, source, statut du rapprochement, libellé, observation (nouveau
2026-07-25) et référent (nouveau 2026-07-25 — identifiant technique de l'opération source ayant
généré la transaction, ex. l'ID du chèque ou du LCN ; vide si la transaction n'est pas synchronisée
avec une entité source).

La liste est paginée et filtrable par libellé, banque, source (module d'origine), montant et statut
du rapprochement (en cours, clôture provisoire, clôturé définitivement).

> Le rapprochement auquel appartient chaque transaction est identifiable en base (`rapprochementId`)
> mais n'est pas affiché sur cet écran ni exposé comme lien de navigation — consulter le module
> Rapprochement séparément pour ce niveau de détail.

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates de la transaction : date d'émission (du/au), date d'opération (du/au)
et date de valeur (du/au). Chaque plage peut être ouverte (une seule borne renseignée), fermée
(les deux bornes) ou laissée vide (pas de filtre sur cette date). Le bouton affiche le nombre de
plages actives une fois au moins un filtre de date appliqué.

### Exporter (PDF ou Excel)

Un bouton **Exporter** est disponible dans la barre d'outils de l'écran **Historique des transactions** ; colonnes proposées : identifiant, banque, dates d'émission, d'opération et de valeur, débit, crédit, TVA déductible, TVA collectée, source, statut du rapprochement, libellé, observation et référent. Pour exporter :

1. Appliquer les filtres voulus : l'export reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran, pas seulement la page affichée.
2. Cliquer sur **Exporter** : un panneau s'ouvre sous le bouton.
3. Choisir le format : **PDF** (par défaut) ou **Excel**.
4. Choisir les colonnes : elles sont toutes cochées à chaque ouverture du panneau (le choix précédent n'est pas conservé). Le lien **Aucune** les décoche toutes, **Toutes** les recoche. Au moins une colonne doit rester cochée, sinon le message « Cochez au moins une colonne. » s'affiche et le bouton d'export est désactivé.
5. Cliquer sur **Exporter en PDF** ou **Exporter en Excel** (le libellé suit le format choisi). Le fichier est téléchargé directement dans le navigateur ; son nom reprend la liste et la date du jour.

Le fichier rappelle la date d'export, le nombre de lignes et les filtres appliqués ; les colonnes sont dans l'ordre de la liste et chaque colonne de montant retenue est totalisée en bas du tableau. Dans le fichier Excel, les montants restent des nombres (ils peuvent être additionnés et triés).

### Modifier une transaction

Depuis l'écran de détail d'un rapprochement (module Rapprochement) ou l'écran **Rapprochement** des États des encours, une transaction peut être corrigée avec les mêmes champs que lors de sa validation : date de valeur, date d'opération, libellé, observation et TVA (un taux ou un montant). Le **montant TTC** et la **date d'émission** sont aussi modifiables, tant que le rapprochement est **en cours** ou en **clôture provisoire** ; la banque ne l'est jamais. La date d'émission d'une échéance de leasing ou de crédit moyen terme est sa date d'échéance : elle ne se modifie pas ici. Quand vous changez le montant, la TVA est recalculée avec le même taux effectif que l'opération ; vous pouvez la corriger avant d'enregistrer. Cette correction est automatiquement répercutée sur l'opération source correspondante — pas d'action supplémentaire requise.

> **Rapprochement clôturé définitivement** : la correction reste possible (dates, libellé, observation,
> TVA), mais le montant et la date d'émission ne changent plus (les champs sont grisés et un message l'explique), les soldes restent identiques. Seule l'annulation est impossible.
>
> **Montant modifié** : en clôture provisoire, les soldes des rapprochements suivants sont recalculés. Pour un remboursement de préfinancement, de droit constaté ou de factoring, si le nouveau montant fait dépasser les déblocages payés du marché, une fenêtre **Confirmation requise** affiche le montant en trop ; **Confirmer** enregistre quand même, **Annuler** ne change rien.
>
> **Correction d'une date de valeur** : les agios concernés (celui qui portait l'ancienne date et celui
> qui porte la nouvelle) sont recalculés immédiatement. Si l'un d'eux est déjà payé, la modification est
> enregistrée mais cet agios n'est pas recalculé : un message orange **« Agios à vérifier »** reste
> affiché jusqu'à ce que vous le fermiez — cet agios est alors à contrôler avec la comptabilité.
>
> **TVA** : modifier la TVA d'une transaction d'un mois clos change la TVA nette de ce mois ; prévenez
> la comptabilité si elle a déjà été déclarée.

---

## Module Frais bancaires

*Accès : sidebar → Les Frais bancaires*

### Consulter les frais bancaires

La liste affiche tous les frais bancaires avec libellé, banque, montant, date d'émission, date
d'opération, date de valeur, observation (ces trois derniers ajoutés le 2026-07-25) et statut
(Prévu / Payé). Elle est filtrable par banque, libellé et statut.

Une partie des frais bancaires est créée automatiquement chaque mois par un traitement récurrent
(charges fixes connues à l'avance — abonnements, commissions de tenue de compte, etc.) : ces frais
apparaissent directement dans la liste, sans action de l'équipe Finance.

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates du frais bancaire : date d'émission (du/au), date d'opération (du/au)
et date de valeur (du/au).

### Exporter les frais bancaires

Bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) dans la barre d'outils de l'écran. Génère un fichier reprenant tous
les frais bancaires correspondant aux filtres actuellement appliqués (banque, libellé, statut,
plages de dates), sans limite de pagination : libellé, banque, montant, date d'émission et statut
de chaque frais, ainsi que le montant total de l'ensemble exporté. Le fichier est téléchargé
automatiquement.

### Créer un frais bancaire

Bouton **Ajouter frais bancaire**. Champs requis : banque, montant, date d'émission, libellé,
observation.

### Modifier un frais bancaire

Bouton crayon depuis la liste, accessible quel que soit le statut du frais bancaire.

### Statut d'un frais bancaire

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un frais bancaire

Bouton corbeille — **réservé à l'administrateur système**. Refusé si le frais bancaire est déjà Payé :
un frais bancaire réglé ne peut plus être supprimé.

### Valider les frais bancaires en attente

Les frais bancaires « Prévu » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Frais bancaire** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

---

## Module Agios

**Reprise T4 2025.** Dans la liste Agios et le détail du rapprochement, les ventilations font apparaître trois agios pour le débit CDM de 105 370,74 DH, et trois agios ainsi qu'une commission consultable dans Commissions pour le débit BP de 178 458,60 DH. Chaque ligne payée possède sa transaction propre ; additionnez les composantes pour retrouver le débit du relevé. Les dates de paiement restent celles de janvier 2026, tandis que la période des charges est 2025. Aucun détail journalier 2025 n'est ajouté pour ces reprises.

Le factoring BMCI de janvier 2026 apparaît avec le calculé et le facturé confirmés par Finance ; son détail journalier se consulte depuis la liste des agios, par le bouton calendrier de la ligne.

La liste présente les colonnes Type, Période, Facturé, Calculé et Écart lorsqu'elles sont renseignées. L'écart signé en DH est le facturé moins le calculé : « Réclamation » s'il est positif, « Bénéfique » s'il est négatif. Un écart d'au plus 1 DH (dans un sens comme dans l'autre) est accepté et affiché « Aucun écart ». Si un montant manque, l'écart n'est pas disponible. Le détail des calculs journaliers se consulte depuis la ligne de l'agios (voir « Consulter le détail journalier d'un agios »).

**Agios d'escompte LCN.** Rapprochez la LCN d'escompte comme indiqué dans le module LCN : un agios lié apparaît automatiquement dans Agios. Il affiche dès le départ son calcul TTC (TVA de 10 % tant que le taux réel n'est pas saisi) ; les prévisions des encours incluent ce montant TTC. Une ligne ou un taux d'escompte manquant, ou une date de valeur après l'échéance, bloque le rapprochement : corrigez l'information indiquée par le message. Si vous modifiez ensuite la TVA de la transaction de cet agios (écran de modification de la transaction), le calcul théorique TTC est mis à jour ; si vous saisissez la TVA en montant, renseignez aussi le champ « Taux de TVA théorique (%) ».

Pour enregistrer la facture, dans **États des encours → Récapitulatif**, ouvrez la carte Agios et rapprochez la ligne : consultez le calcul HT, saisissez le montant facturé TTC, les dates et la TVA, puis confirmez. Cette saisie se fait ligne par ligne ; choisissez un rapprochement de la même banque. Si vous saisissez directement un montant de TVA, indiquez aussi le taux à appliquer au calcul théorique. La liste Agios affiche ensuite le calcul TTC, le facturé et leur écart.

Si vous corrigez la transaction LCN, son agios est recalculé au taux initial. Pour annuler la transaction LCN, l'agios non facturé est supprimé automatiquement. Si son agios est déjà rapproché, annulez d'abord sa transaction dans son rapprochement, puis celle de la LCN ; un rapprochement définitivement clôturé ne permet pas cette annulation. Un agios lié à une LCN ne se modifie ni ne se supprime directement depuis sa liste.

**Agios de préfinancement par remboursement (BMCI).** Lorsque vous validez un remboursement de préfinancement d'une banque facturée par remboursement, un agios lié apparaît automatiquement dans Agios, avec son calcul HT (montant remboursé × taux ÷ 360 × jours, du jour suivant la dernière opération du marché jusqu'au jour du remboursement inclus). Une ligne de préfinancement active et une opération payée antérieure sur le marché sont nécessaires ; sinon la validation est refusée avec un message. Rapprochez ensuite l'agios depuis **États des encours → Récapitulatif**, carte Agios : saisissez le montant facturé TTC, les dates et la TVA. Si vous modifiez la date du remboursement, l'agios est recalculé ; pour annuler le remboursement, annulez d'abord la transaction de son agios s'il est déjà rapproché. Cet agios ne se modifie ni ne se supprime depuis la liste.

*Accès : sidebar → Agios*

Les agios sont des charges facturées par la banque (pénalités de découvert, commissions sur facilité de caisse, etc.). Chaque agios est rattaché à une banque et passe par deux états : **À payer (PREVU)** et **Payé (PAYE)**.

**Un agios par marché (préfinancement, droits constatés, factoring).** Pour ces trois types, la liste contient un agios par banque, par marché et par période : par exemple « AGIOS / DROITS CONSTATÉS T4 2026 – HZ/18/2025 » pour le marché HZ/18/2025 d'AWB au 4e trimestre 2026. Chaque agios de marché se consulte, se rapproche et se paie séparément ; son détail journalier ne contient que son marché. Sous le type, la ligne indique **Marché : …**. Un marché sans encours sur la période n'a pas d'agios. Les agios payés avant cette organisation (un seul agios pour tous les marchés de la période) restent affichés tels quels. La facilité de caisse reste un agios par banque et par période.

### Consulter la liste des agios

La liste affiche tous les agios avec leur banque, leur type, leur période, leur **libellé** et, en avant-dernière colonne (avant Actions), leur **observation** (sur une ligne, tronqués par « … » s'ils sont longs : survolez la cellule pour lire le texte complet), leur facturé, leur calculé TTC et leur écart (les montants sont alignés à droite, l'unité DH est dans l'en-tête de colonne), leurs dates d'opération (**D.OP**) et de valeur (**D.V**), et leur statut. Elle tient à l'écran sans défilement horizontal. À côté du titre, le nombre d'agios correspondant aux filtres est affiché. Les actions de la ligne sont des boutons-icônes plats, alignés à droite, avec infobulle ; **une action qui n'est pas utilisable n'est pas affichée** (par exemple, pas de crayon sur un agios payé). Pour un agios calculé depuis une opération (LCN, remboursement…), survolez son type : l'infobulle indique comment le modifier. Les boutons d'une ligne sont toujours centrés dans la colonne Actions, qu'il y en ait un ou plusieurs. La date d'émission s'affiche en survolant la colonne **Période**. La liste est paginée (10, 25 ou 50 lignes), triable (banque, D.OP, D.V, statut) et filtrable.

**Filtrer les agios :**
- Sélectionner une **banque** dans le premier menu déroulant.
- Sélectionner un **statut** (À payer / Payé) dans le second menu déroulant.
- Saisir un **libellé** dans le champ texte pour une recherche partielle.
- Sélectionner un **type** dans la liste **Tous les types** (Facilité de Caisse, Préfinancement, Droits Constatés, Factoring, Escompte LCN, Crédit spot). Une fusion apparaît sous le type de ses agios de marché. L'export PDF ou Excel suit ce filtre.
- La liste se met à jour dès que vous changez un filtre.
- Le bouton **Réinitialiser** apparaît dès qu'un filtre est posé ; il remet tous les filtres à zéro.

**Observation d'un agios de marché.** Elle indique le type, le marché et la période, par exemple « Droits Constatés – Marché HZ/18/2025 – T4 2026 » (ou « Factoring – Marché M-C – 11/2026 » pour un agios mensuel). Celle d'une fusion cite tous ses marchés : « Droits Constatés – Marchés HZ/18/2025, M-B – T4 2026 ».

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates de l'agios : date d'émission (du/au), date d'opération (du/au) et date
de valeur (du/au).

**Exporter la liste.** Le bouton **Exporter**, en haut à droite de l'écran, propose **PDF** ou **Excel** et télécharge
tous les agios correspondant aux filtres appliqués (pas seulement la page affichée). Chaque ligne reprend le libellé,
la banque, le type, le marché (agios de marché), la période, le facturé, le calculé TTC, l'écart, la nature de l'écart (Réclamation, Bénéfique ou
Aucun écart) et le statut ; une ligne de totaux clôt le document (facturé, calculé, écart). Le PDF est en format paysage ;
le fichier Excel contient des montants numériques que vous pouvez trier ou additionner. Quand un montant n'existe pas
(par exemple pas encore de facturé), la case reste vide ou affiche « — » et l'écart n'est pas calculé. Droits requis :
équipe Finance ou administrateur.

### Consulter le détail journalier d'un agios

Sur chaque ligne d'agios calculé jour par jour (facilité de caisse, droit constaté, préfinancement trimestriel, factoring mensuel), un bouton en forme de calendrier **Détail journalier** apparaît dans la colonne Actions, avant le crayon. Il n'existe pas pour les compléments. Pour un agios d'escompte LCN, de préfinancement facturé par remboursement ou de crédit spot, le même bouton ouvre une **fiche de calcul** (voir plus bas).

1. Cliquer sur le bouton calendrier de la ligne voulue.
2. La page affiche en haut le type et la période, le statut, la banque, le marché (agios de marché), le libellé, le montant calculé (TTC) et le montant facturé.
3. Le tableau liste un jour par ligne : date, marché (uniquement si l'agios en porte), solde, base de calcul, taux, agios hors taxes, TVA et agios TTC. Le total figure en bas ; au-delà de 31 lignes, le tableau est paginé.
4. **Filtrer par marché** (préfinancement, droit constaté, factoring) : lorsque l'agios couvre au moins deux marchés, une barre **Filtres** apparaît au-dessus du tableau avec la liste **Tous les marchés**. Choisir un marché (la liste se recherche en tapant son numéro) n'affiche plus que ses lignes : le nombre de lignes en haut du tableau et les totaux hors taxes, TVA et TTC portent alors sur ce seul marché. Le bouton **Réinitialiser** (ou la croix de la liste) revient à tous les marchés. Le filtre ne change ni le montant calculé ni le montant facturé affichés en haut de la page, qui restent ceux de l'agios entier.
5. Le bouton **Retour** (ou le fil d'Ariane **Agios**) ramène à la liste.

**Fiche de calcul (agios LCN et remboursement).** Ces agios ne se calculent pas jour par jour : la page affiche à la place la période couverte (du … au …), le nombre de jours, le montant de la LCN ou du remboursement, le taux annuel, les intérêts hors taxes, la TVA et le total TTC, avec la formule utilisée (montant × taux × jours ÷ 36 000). Pour une LCN, la date de valeur et la date d'échéance sont comptées. Pour un remboursement de préfinancement, le jour de la dernière opération payée du marché n'est pas compté, celui du remboursement l'est. Pour un remboursement de crédit spot, la fiche ajoute un tableau **Déblocage du / Montant remboursé (DH) / Jours** : le remboursement solde les déblocages du crédit du plus ancien au plus récent, et chaque part compte ses jours depuis la date de valeur de son déblocage (jour du déblocage non compté, jour du remboursement compté). La période affichée est alors celle de la part la plus ancienne, et le montant est le montant remboursé. Pour un agios **prévisionnel** (remboursement encore prévu), l'origine affichée est « Remboursement prévu du … » et les dates sont les dates d'émission prévues (date de valeur pour un déblocage déjà payé).

Si l'agios n'a pas de calcul journalier (par exemple un agios saisi à la main), le tableau indique « Aucun détail journalier pour cet agios ». Cet écran est en lecture seule : aucune modification n'y est possible. Droits requis : équipe Finance ou administrateur.

### Exporter les agios

Bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) dans la barre d'outils de l'écran. Génère un fichier reprenant tous
les agios correspondant aux filtres actuellement appliqués (banque, statut, libellé, plages de
dates), sans limite de pagination : libellé, banque, montant, date d'émission et statut de chaque
agios, ainsi que le montant total de l'ensemble exporté. Le fichier est téléchargé automatiquement.

### Créer un agios

Il n'y a plus de saisie manuelle d'un agios principal : les agios sont calculés automatiquement par G-Banque et le montant facturé par la banque se précise au moment du rapprochement. Ce que l'on saisit à la main, c'est un **complément** (voir ci-dessous).

### Fusionner des agios de marché (payer en une fois)

Quand la banque débite en une seule fois les intérêts de plusieurs marchés d'une même période (par exemple les droits constatés BP du 4e trimestre 2026), fusionnez leurs agios de marché pour les rapprocher ensemble.

1. En haut de la liste des agios, cliquez sur **Fusionner des agios** (icône de lien). Une fenêtre s'ouvre et recherche les agios fusionnables.
2. À gauche, la fenêtre liste les **groupes possibles** : chacun réunit au moins deux agios de marché **à payer** de la même banque, du même type et de la même période. Chaque groupe affiche la banque, « Type · période » (par exemple « Droits Constatés · T4 2026 » ou « Factoring · 11/2026 »), le nombre de marchés et la somme de leurs calculés. Le groupe le plus récent est ouvert d'office ; cliquez sur un autre groupe pour l'ouvrir.
3. À droite, tous les marchés du groupe sont cochés. Décochez un marché pour le laisser hors de la fusion : il s'efface et son montant sort du **Calculé de la fusion (DH TTC)** affiché en bas. Il faut garder au moins deux marchés ; sinon le bouton est grisé et la fenêtre indique « Gardez au moins deux marchés. ». Changer de groupe recoche tous ses marchés.
4. Cliquez sur **Fusionner n agios** (ou **Annuler** pour fermer sans rien changer). Si aucun groupe n'existe, la fenêtre l'indique (« Aucun agios à fusionner pour le moment ») ; si la recherche échoue, cliquez sur **Réessayer**. Si un agios a changé entre-temps (payé, déjà fusionné), un message d'erreur en donne la raison et les groupes sont mis à jour.
5. La fenêtre se ferme et un message « Agios fusionnés » affiche le libellé de la fusion, par exemple « AGIOS / DROITS CONSTATÉS T4 2026 – FUSION 23/DPAR-ANP/2024, TA46/2025 ». La liste montre la fusion (sous le type : « Fusion d'agios de marché ») ; son calculé est la somme des agios fusionnés.
6. Le chevron de la fusion déplie ses agios de marché (marqués d'une icône de lien). Le bouton calendrier de la fusion ouvre le détail journalier de tous ses marchés, filtrable par marché.
7. Rapprochez la fusion comme un agios, depuis **États des encours → Récapitulatif**, carte Agios : un seul montant facturé, une seule transaction ; ses agios de marché passent payés avec elle. Ils n'apparaissent pas seuls dans le Récapitulatif.

**Défaire une fusion.** Sur une fusion à payer, le bouton **Défusionner** (flèche de retour) demande confirmation puis libère ses agios de marché, qui se rapprochent de nouveau séparément. Une fusion payée ne se défait pas : annulez d'abord son rapprochement. Un agios fusionné ne se modifie pas, ne se supprime pas et ne reçoit pas de complément seul (« défusionnez-le d'abord », « ajoutez le complément à sa fusion »).

**Filtrer par marché.** Dans la barre de filtres, la liste **Tous les marchés** propose les marchés actifs (recherche par numéro, nom ou maître d'ouvrage). Choisir un marché affiche ses agios et la fusion qui en contient un ; l'export suit ce filtre. **Réinitialiser** revient à tous les marchés.

Droits requis : équipe Finance ou administrateur.

### Ajouter un complément

*Droits requis : équipe Finance ou administrateur.*

Quand la banque débite un montant supplémentaire pour un agios qu'elle a déjà facturé, saisissez ce montant comme **complément** de l'agios concerné. Trois entrées mènent au même écran :

- le bouton **Ajouter un complément** en haut de la liste des agios ;
- le bouton **Ajouter** du Récapitulatif (États des encours → Récapitulatif), source **Agios** ;
- le bouton **Ajouter un complément** de la ligne de l'agios concerné (icône « plus » dans un cercle, colonne Actions, avant le crayon) : l'agios est alors déjà choisi.

1. Si l'agios n'est pas déjà choisi : sélectionner éventuellement la **banque** (elle sert seulement à filtrer), puis choisir l'**agios principal** dans la liste (seuls les agios calculés déjà payés sont proposés ; la zone de recherche filtre par libellé).
2. Renseigner :
   - **Montant facturé TTC** : montant en MAD débité par la banque (strictement positif, deux décimales au plus, obligatoire)
   - **Date d'émission** : préremplie à la date du jour, modifiable (obligatoire)
   - **Libellé** : prérempli « Complément – » suivi du libellé de l'agios, 150 caractères au plus (obligatoire)
   - **Observation** : commentaire ou contexte, 500 caractères au plus (obligatoire)
3. Cliquer sur **Ajouter le complément**, puis confirmer.

> Le bouton n'apparaît que sur un agios **calculé** (quel que soit son type) déjà **Payé**. Il n'existe pas sur un agios à payer, sur un complément, ni sur un agios saisi à la main sans type.

Le complément apparaît dans la liste, sous son agios, avec le statut **À payer** et le même type et la même période que lui : sur la ligne de l'agios, un chevron permet de **déplier ou replier** ses compléments. Un filtre (statut, libellé, dates) qui ne trouve qu'un complément fait apparaître son agios, qu'il suffit de déplier. Rapprochez-le ensuite comme n'importe quel agios (**États des encours → Récapitulatif**, carte **Agios** : le montant facturé est déjà renseigné). Dans la liste, l'écart de l'agios d'origine tient compte de ses compléments : (facturé + compléments) − calculé.

> Tant qu'un agios a des compléments, il ne peut ni être supprimé, ni voir son rapprochement annulé, et sa banque, son type et sa période ne se modifient plus : supprimez ou annulez d'abord ses compléments. Un complément déjà payé ne se supprime pas : annulez d'abord sa transaction. Pour annuler la transaction d'une LCN, d'un remboursement de préfinancement ou d'un remboursement de crédit spot dont l'agios a des compléments, supprimez d'abord ces compléments, puis annulez l'opération.

### Modifier un agios

1. Cliquer sur l'icône **Modifier** sur la ligne de l'agios.
2. Modifier les informations souhaitées.
3. Confirmer la modification.

> Pour un agios de marché (préfinancement, droits constatés, factoring), la banque, le type, la période et le calculé ne se modifient pas : le message « Cet agios est calculé pour le marché … » s'affiche. Seuls le libellé, l'observation, le facturé et la date d'émission se modifient.

> La modification n'est possible que si l'agios est encore **À payer (PREVU)**. Sur un agios **Payé**, le bouton **Modifier** n'est pas affiché et le serveur refuse la modification : annulez d'abord son rapprochement (il revient alors « À payer »), puis modifiez-le.

### Statut d'un agios

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un agios

> **Action réservée à l'administrateur système.** Le bouton "Supprimer" n'est visible que pour le profil SYSTEM_ADMIN. Le bouton n'est pas affiché si l'agios est déjà Payé ou calculé automatiquement — un agios réglé ne peut plus être supprimé.

1. Cliquer sur l'icône **Supprimer** sur la ligne de l'agios.
2. Confirmer la suppression dans la fenêtre d'avertissement.

### Valider un agios

*Accès : tableau de bord Finance → carte d'une banque → États des encours → Récapitulatifs → carte **Agios***

Les agios en attente de paiement (statut Prévu) se valident depuis le récapitulatif de la banque, comme
toute autre opération (voir « Module États des encours » ci-dessous). Pour un agios :

1. Ouvrir la carte **Agios**. Les filtres **Libellé / Observation** et **Montant exact** permettent de
   retrouver une ligne ; **Exporter PDF** génère un état des lignes filtrées, avec le total.
2. Cliquer sur le bouton **Valider** de la ligne. La fenêtre « Passage au rapprochement bancaire »
   s'ouvre : le **calculé TTC** est rappelé, puis saisissez le **Montant facturé TTC** (obligatoire pour tout agios, sauf pour un agios saisi à la main dont le montant est déjà renseigné), la **Date d'émission** (non modifiable), la **TVA** (taux ou montant), **Date de valeur**,
   **Date de l'opération**, **Libellé** et **Observation** (tous obligatoires).
3. Cliquer sur **Valider**.

> La validation crée automatiquement une transaction dans le rapprochement affiché et l'agios passe au
> statut **Payé** ; il n'apparaît plus dans les encours.

> **Attention :** la validation n'est possible que si un rapprochement mensuel est ouvert (En cours ou
> Clôture provisoire) pour cette banque.

### Agios générés automatiquement

Les agios récurrents (facilité de caisse, préfinancement, droits constatés, factoring) sont créés **automatiquement chaque nuit** par le calcul, avec le statut **À payer (PREVU)** — voir « Calcul automatique des agios » ci-dessous. Les charges fixes ne génèrent plus d'agios.

### Frais d'arrêté de compte générés automatiquement

Le dernier jour de chaque trimestre (20h00), un frais bancaire **À payer** est créé pour chaque type d'agios trimestriel existant d'une banque configurée (facilité de caisse, droit constaté, préfinancement), par exemple « Frais arrêté de compte AWB – Facilité de caisse – T4 2026 » de 110,00 DH. Vous les retrouvez dans le module Frais bancaires, où ils se traitent comme les autres frais. Un type sans agios, ou dont l'agios est à zéro, ne génère rien. Le montant se règle dans Administration → Frais d'arrêté de compte (administrateur).

### Calcul automatique des agios (Facilité de Caisse, Préfinancement, Droits Constatés, Factoring)

*Accès : sidebar → Les Agios*

Il n'y a plus d'écran « Calcul des Agios » : la **liste des agios** est l'unique endroit du module. Chaque période des quatre types de charges — **Facilité de Caisse**, **Préfinancement**, **Droits Constatés** et **Factoring** — y apparaît comme un agios, avec son montant **calculé**, son **facturé** (une fois saisi au rapprochement) et l'**écart**.

> **Agios prévus créés automatiquement.** Pour une période qui a de l'encours, le calcul de nuit crée directement dans la liste des agios une ligne **prévue** (« AGIOS / DROITS CONSTATÉS T4 2026 », « AGIOS / FACTORING 11/2026 »…), sans montant facturé. Son montant calculé est mis à jour chaque nuit, et seul ce calculé évolue tant que l'agios n'est pas payé. Sa date d'émission est sa date de création. Vous n'avez rien à saisir : au rapprochement, indiquez le montant facturé ; l'agios passe en **payé** et n'est plus recalculé. Une période sans aucun encours ne crée pas de ligne.

> Pour le Préfinancement, les Droits Constatés et le Factoring, une banque n'apparaît dans la liste qu'à partir de sa **première opération payée** de ce type : tant qu'elle n'en a aucune, aucun agios n'est créé.

> **Jour d'un remboursement (Préfinancement, Droits Constatés, Factoring).** L'encours sur lequel les agios sont calculés est le total des déblocages payés moins le total des remboursements payés, à leur **date de valeur**. Un **déblocage** compte dès le jour de sa date de valeur. Un **remboursement** ne réduit l'encours que **le lendemain** de sa date de valeur : le jour du remboursement lui-même est encore facturé sur l'ancien encours. La Facilité de Caisse n'est pas concernée. Les agios **non payés** appliquent cette règle à leur prochain recalcul (bouton **Recalculer**) ; un agios **payé** ne change pas.

> Pour la Facilité de Caisse, le Préfinancement et les Droits Constatés, la période est un **trimestre** (T1 à T4). Pour le Factoring, la période est un **mois** — elle s'écrit alors « M1 » à « M12 ».

**Consulter le détail d'un agios calculé :**
Depuis la liste des agios, l'action **Détail** d'une ligne ouvre le détail jour par jour (solde ou encours selon le type, base de calcul, taux appliqué, agios HT/TVA/TTC, avec les totaux en pied de tableau). Pour le Préfinancement, les Droits Constatés et le Factoring, une colonne **Marché** identifie l'origine de chaque ligne. Les filtres de la liste (banque, statut, libellé, dates) et les exports PDF et Excel de la liste restent ceux de la liste des agios.

**Recalculer :**

Le bouton **Recalculer**, en haut de la liste des agios, relance le calcul pour toutes les banques et tous les types : période en cours, puis périodes passées de l'année en cours. Les agios **payés** ne sont pas modifiés ; une période qui n'a pas encore d'agios en reçoit un si elle a de l'encours. Si une période ne peut pas être calculée (par exemple parce que le rapprochement d'un mois n'existe pas), les autres sont tout de même recalculées. Le bouton est accessible à toute l'équipe Finance ; un message **« Calcul des agios relancé »** confirme la fin du calcul et la liste se recharge.

> Le calcul automatique s'exécute chaque nuit à 02h00 heure de Casablanca. Il n'est généralement pas nécessaire de le déclencher manuellement.

---

## Module Impôts et Taxes

*Accès : sidebar → Impôts et Taxes*

### Consulter les impôts et taxes

La liste affiche tous les impôts et taxes avec libellé, banque, montant, motif, date d'émission,
date d'opération, date de valeur, observation (ces trois derniers ajoutés le 2026-07-27) et statut
(Prévu / Payé). Elle est filtrable par banque, motif, statut et libellé.

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates de l'impôt/taxe : date d'émission (du/au), date d'opération (du/au) et
date de valeur (du/au).

### Créer un impôt/taxe

Bouton **Ajouter impôt/taxe**. Champs requis : banque, motif, montant (supérieur à zéro), date
d'émission, libellé, observation.

### Modifier un impôt/taxe

Bouton crayon depuis la liste. **Désactivé si l'impôt/taxe est déjà Payé** — un impôt/taxe payé
n'est plus modifiable.

### Statut d'un impôt/taxe

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer un impôt/taxe

Bouton corbeille — **réservé à l'administrateur système**. **Désactivé si l'impôt/taxe est déjà
Payé.**

### Valider les impôts et taxes en attente

Les impôts et taxes « Prévu » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Impôt / Taxe** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA). Un filtre **Motif Impôt/Taxe** est disponible dans les filtres de ce type.

### Exporter en PDF

Un bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) est disponible sur l'écran liste des impôts et taxes. Le fichier reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran (banque, motif, statut, libellé, plages de dates) — pas seulement la page actuellement affichée. L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). Le fichier
est téléchargé directement dans le navigateur.

### Génération automatique

Certains impôts et taxes récurrents (ex. TVA mensuelle, IS trimestriel) sont générés
automatiquement chaque mois pour les banques concernées, sans action de l'utilisateur. Un impôt/taxe
émis par SAHAM BANK génère aussi automatiquement une commission associée.

### TVA générée depuis le module Cautions

Quand une caution est clôturée et génère une commission, une TVA correspondante apparaît
automatiquement dans ce module — aucune saisie n'est nécessaire. La fusion de plusieurs lignes de
TVA se fait depuis l'écran "TVA sur cautions" du module Cautions.

---

## Module Commissions

*Accès : sidebar → Les Commissions*

Ce module rassemble toutes les commissions bancaires, qu'elles aient été saisies manuellement ou
générées automatiquement par un autre module (Leasing, Virements, LCN, Mises à disposition,
Cautions, Impôts et Taxes).

### Consulter les commissions

La liste affiche toutes les commissions avec libellé, banque, montant, motif (type d'opération),
date d'émission, date d'opération, date de valeur, observation (ces trois derniers ajoutés le
2026-07-27) et statut (Prévu / Payé). Elle est filtrable par banque, motif, statut, libellé et
montant.

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates de la commission : date d'émission (du/au), date d'opération (du/au)
et date de valeur (du/au).

### Créer une commission

Bouton **Ajouter commission**. Champs requis : banque, motif (type d'opération), montant
(strictement positif), date d'émission, libellé, observation.

### Modifier une commission

Bouton crayon depuis la liste. Tous les champs sont modifiables, y compris pour une commission déjà
payée. Si la commission modifiée est de type Caution, la TVA associée (le cas échéant) est
recalculée automatiquement sur le nouveau montant.

### Statut d'une commission

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer une commission

Bouton corbeille — **réservé à l'administrateur système**. Refusé si la commission est déjà Payée :
une commission réglée ne peut plus être supprimée. Si la commission supprimée est de type Caution,
la TVA associée (le cas échéant) est supprimée avec elle.

### Valider les commissions en attente

Les commissions « Prévu » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Commission** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA). Un filtre **Motif Commission** est disponible dans les filtres de ce type.

### Exporter en PDF

Un bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) est disponible sur l'écran liste des commissions ainsi que sur l'écran
d'encours d'une banque. Le fichier reprend l'intégralité des lignes correspondant aux filtres
actuellement appliqués à l'écran (banque, motif, statut, libellé, montant, plages de dates pour la
liste ; motif, libellé, montant pour l'encours) — pas seulement la page actuellement affichée. Le
fichier est téléchargé directement dans le navigateur.

### Génération automatique

Une commission est générée automatiquement, selon les règles configurées par l'administrateur (voir
guide Administration), lors de :

- la validation d'une échéance de loyer leasing ;
- l'émission d'un virement (sauf mouvement interne entre banques Staport, avec une exception pour
  les décaissements BMCI) ;
- l'émission d'un LCN de décaissement ;
- l'émission d'une mise à disposition de décaissement ;
- la prise, l'échéance mensuelle ou la clôture d'une caution (voir module Caution).

Un impôt/taxe émis par la banque SAHAM BANK génère systématiquement une commission fixe de 5,50 DH,
indépendamment de toute règle configurée (voir module Impôts et Taxes).

Si aucune règle de commission n'est configurée pour la banque et le type d'opération concernés,
aucune commission n'est générée — ce n'est pas une erreur.

---

## Module Impayées

*Accès : sidebar → Impayées*

### Consulter les impayées

La liste affiche toutes les impayées avec banque, date d'émission, date d'opération, date de valeur
(ces deux dernières ajoutées le 2026-07-27), motif, numéro (numéro de chèque ou de LCN d'origine,
ajouté le 2026-08-03), montant, libellé, observation, type (encaissement/décaissement) et statut
(Prévu / Payé). Elle est filtrable par banque, motif, statut, type et libellé.

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates de l'impayée : date d'émission (du/au), date d'opération (du/au) et
date de valeur (du/au).

### Créer une impayée

Bouton **Ajouter** (icône +). Champs requis : banque, type (encaissement/décaissement), motif,
montant (strictement positif), date d'émission, libellé, observation. Le champ **numéro** (numéro
de chèque ou de LCN d'origine) devient obligatoire lorsque le motif sélectionné est Chèque, LCN
Encaissement, LCN Décaissement ou LCN Escompte — il reste facultatif pour tous les autres motifs.

### Modifier une impayée

Bouton crayon depuis la liste, accessible quel que soit le statut de l'impayée. Le champ numéro
suit la même règle qu'à la création (obligatoire selon le motif choisi).

### Statut d'une impayée

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer une impayée

Bouton corbeille — **réservé à l'administrateur système**. Refusé si l'impayée est déjà Payée : une
impayée régularisée ne peut plus être supprimée.

### Valider les impayées en attente

Les impayées « Prévu » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Impayé** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA). Les encaissements et les décaissements se trouvent sous la même carte (filtre **Sens**).

### Exporter en PDF

Un bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) est disponible sur l'écran liste des impayées. Le fichier reprend l'intégralité des lignes correspondant aux filtres actuellement appliqués à l'écran (banque, motif, type, statut, libellé, plages de dates) — pas seulement la page actuellement affichée. L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). Chaque ligne inclut désormais la colonne **numéro** (2026-08-03). Le fichier
est téléchargé directement dans le navigateur.

---

## Module Opérations Erronées

*Accès : sidebar → Opérations Erronées*

### Consulter les opérations erronées

La liste affiche toutes les opérations erronées avec libellé, banque, motif, montant, date
d'émission, date d'opération, date de valeur, observation (ces trois derniers ajoutés le
2026-07-27) et statut (Prévu / Payé). Elle est filtrable par banque, motif, statut et libellé.

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates de l'opération erronée : date d'émission (du/au), date d'opération
(du/au) et date de valeur (du/au).

### Créer une opération erronée

Bouton **Ajouter opération erronée**. Champs requis : banque, motif, montant, date d'émission,
libellé, observation.

### Modifier une opération erronée

Bouton crayon depuis la liste, accessible quel que soit le statut de l'opération erronée.

### Statut d'une opération erronée

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer une opération erronée

Bouton corbeille — **réservé à l'administrateur système**. Refusé si l'opération erronée est déjà
Payée : une opération erronée régularisée ne peut plus être supprimée.

### Valider les opérations erronées en attente

Les opérations erronées « Prévu » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Opération erronée** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Exporter en PDF

Bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) disponible sur l'écran liste. Le fichier généré reprend l'intégralité des opérations erronées correspondant aux filtres actuellement appliqués à l'écran (banque, statut, motif, libellé, plages de dates) — pas seulement la page affichée. L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). Il inclut le libellé, la banque, le motif, le montant,
la date d'émission, le statut de chaque ligne, ainsi qu'un total général.

---

## Module Provision

*Accès : sidebar → Provisions*

### Consulter les provisions

La liste affiche toutes les provisions avec libellé, banque, motif, sens (Encaissement /
Décaissement), montant, date d'émission, date d'opération, date de valeur, observation et statut
(Prévu / Payé). Elle est filtrable par banque, motif, sens, statut et libellé.

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates de la provision : date d'émission (du/au), date d'opération (du/au) et
date de valeur (du/au).

### Créer une provision

Bouton **Ajouter provision**. Champs requis : banque, motif, sens (Encaissement ou Décaissement),
montant (toujours positif — c'est le sens qui détermine si la provision augmente ou diminue le
solde une fois validée), date d'émission, libellé, observation. Le champ Motif propose toutes les
origines disponibles dans G-Banque, dont Importation.

### Modifier une provision

Bouton crayon depuis la liste, accessible quel que soit le statut de la provision.

### Statut d'une provision

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer une provision

Bouton corbeille — **réservé à l'administrateur système**. Refusé si la provision est déjà Payée :
une provision régularisée ne peut plus être supprimée.

### Valider les provisions en attente

Les provisions « Prévu » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Provision** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA). Les encaissements et les décaissements se trouvent sous la même carte (filtre **Sens**) ; la TVA est déductible pour un décaissement, collectée pour un encaissement.

### Exporter en PDF

Bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) disponible sur l'écran liste. Le fichier généré reprend l'intégralité des provisions correspondant aux filtres actuellement appliqués à l'écran (banque, statut, motif, sens, libellé, plages de dates) — pas seulement la page affichée. L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). Il inclut le libellé, la banque, le motif, le
sens, le montant, la date d'émission, le statut de chaque ligne, ainsi qu'un total général.

---

## Module Restitution

*Accès : sidebar → Les Restitutions*

### Consulter les restitutions

La liste affiche toutes les restitutions avec libellé, banque, montant, date d'émission, date
d'opération, date de valeur, observation (ces trois derniers ajoutés le 2026-07-27) et statut
(Prévu / Payé). Elle est filtrable par banque, statut et libellé.

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates de la restitution : date d'émission (du/au), date d'opération (du/au)
et date de valeur (du/au).

### Créer une restitution

Bouton **Ajouter restitution**. Champs requis : banque, montant, date d'émission, libellé,
observation.

### Modifier une restitution

Bouton crayon depuis la liste, accessible quel que soit le statut de la restitution.

### Statut d'une restitution

Le statut ne se change jamais à la main, quel que soit votre profil. L'opération passe à **Payé** (ou **Réglé**) quand vous la validez dans **États des encours → Récapitulatifs**, ce qui crée sa transaction. Pour la remettre à **Prévu** (ou **En cours**), annulez sa transaction : voir « Remettre une opération rapprochée « en cours » » dans le « Module États des encours ».

### Supprimer une restitution

Bouton corbeille — **réservé à l'administrateur système**. Refusé si la restitution est déjà Payée :
une restitution régularisée ne peut plus être supprimée.

### Valider les restitutions en attente

Les restitutions « Prévu » dont la date d'émission est antérieure ou égale à l'horizon du Récapitulatif (fin du mois en cours par défaut, ou fin du trimestre) ne se traitent plus dans un écran propre à ce module : ils se consultent, s'exportent en PDF et se valident (un par un ou en lot) depuis **États des encours → Récapitulatifs**, sous la carte **Restitution** — voir « Module États des encours » ci-dessous pour le pas-à-pas (champs demandés : date de valeur, date de l'opération, libellé, observation, TVA).

### Exporter en PDF

Bouton **Exporter** (format **PDF** ou **Excel** et colonnes au choix : voir « Exporter une liste » au début de ce guide) disponible sur l'écran liste. Le fichier généré reprend l'intégralité des restitutions correspondant aux filtres actuellement appliqués à l'écran (banque, statut, libellé, plages de dates) — pas seulement la page affichée. L'export des encours se fait depuis **États des encours → Récapitulatifs** (bouton **Exporter** de l'espace de travail). Il inclut le libellé, la banque, le montant, la date d'émission, le
statut de chaque ligne, ainsi qu'un total général.

---

## Module Rapprochement

*Accès : sidebar → Historique des Rapprochements*

### Comprendre le rapprochement

Chaque banque possède, à tout instant, une période de rapprochement **En cours** qui accueille au
fil de l'eau toutes les transactions produites par les autres modules. Lorsque le mois se termine,
cette période est **clôturée provisoirement** en vue d'un contrôle, puis **clôturée définitivement**
une fois le contrôle terminé. Une nouvelle période En cours est ouverte automatiquement dès la
clôture provisoire de la précédente — aucune action manuelle n'est nécessaire pour démarrer le mois
suivant.

### Consulter l'historique des rapprochements

Écran principal, accessible depuis la sidebar. Liste paginée de tous les rapprochements, toutes
banques confondues, avec pour chaque ligne : la date (mois/année), la banque, le solde de début, le
solde de fin, le total débit, le total crédit, la TVA déductible, la TVA collectée, la TVA due et le
statut (En cours / Clôture provisoire / Clôturé définitivement, affiché sous forme de badge —
ajoutés le 2026-07-27). La liste est filtrable par banque, par date (au format MM/AAAA) et par
statut (En cours, Clôture provisoire, Clôturé définitivement), et triable sur les colonnes date,
solde de début, solde de fin, total débit, total crédit, TVA déductible et TVA collectée.

### Consulter le détail d'un rapprochement

Bouton œil sur une ligne de l'historique. Affiche les soldes et totaux de la période, ainsi que la
liste paginée et filtrable (libellé, observation, montant, source) des transactions qui lui sont
rattachées. Depuis cet écran, une transaction peut être corrigée (voir "Modifier une transaction"
ci-dessus), même si le rapprochement est clôturé définitivement.

Le bouton **Période** ouvre un panneau de recherche par plage de dates, avec un filtre indépendant
pour chacune des trois dates de la transaction : date d'émission (du/au), date d'opération (du/au)
et date de valeur (du/au) — même comportement que sur l'écran Historique des transactions.

### Clôturer provisoirement un rapprochement

Action déclenchée depuis le bouton de clôture en haut de l'espace de travail **États des encours**
(voir « Module États des encours » ci-dessous), une fois la période En cours sélectionnée pour la banque concernée.
Fige le solde de fin et les totaux de la période En cours, et ouvre automatiquement le mois suivant
avec le solde de fin qui vient d'être calculé comme solde de départ. Refusée si une clôture
provisoire existe déjà pour cette banque — un message l'indique.

### Clôturer définitivement un rapprochement

Action disponible uniquement sur un rapprochement en Clôture provisoire. **Irréversible** : une
fois confirmée, plus aucune transaction de la période ne peut être ajoutée, modifiée ou annulée.
Refusée si le rapprochement n'est pas en Clôture provisoire — un message l'indique.

### Télécharger le rapport PDF d'un rapprochement

Bouton PDF sur une ligne de l'historique, ou bouton **Exporter PDF** sur l'écran de détail d'un
rapprochement (nouveau, 23/07/2026). Dans les deux cas, ouvre une fenêtre de choix entre deux
versions du rapport :
- **Finance** — inclut la TVA et la date d'émission de chaque transaction.
- **Comptabilité** — sans TVA ni date d'émission.

Depuis l'écran de détail, le rapport ne reprend que les transactions correspondant aux filtres
actuellement appliqués sur cet écran (libellé, observation, montant, source, dates d'émission,
d'opération et de valeur) ; les soldes et totaux en en-tête du rapport restent ceux de la période
entière. Depuis l'écran historique, le rapport reprend toujours l'intégralité des transactions de
la période, sans filtre.

Le fichier téléchargé est nommé `Rapport_Rapprochement_<Banque>_<MM/AAAA>.pdf`.

### Droits requis

Toutes les actions du module (consultation, clôture provisoire, clôture définitive,
téléchargement du rapport) sont accessibles à l'équipe Finance (membre ou directeur) et à
l'administrateur système — aucune action n'est réservée à un sous-ensemble de ces profils.

---

## Module États des encours

*Accès : tableau de bord Finance → cliquer sur la carte d'une banque (logo ou corps de la carte)*

### Comprendre les encours

Un encours est une opération bancaire (échéance de crédit ou de leasing, chèque, virement, LCN,
préfinancement, agios, impôt, etc.) qui n'a pas encore été validée contre le relevé bancaire réel.
Cet espace de travail regroupe, pour une banque donnée, l'ensemble des encours en attente et permet
de les consulter, de les valider, d'en créer ou d'en corriger, puis — une fois validés — de corriger
ou d'annuler les transactions qui en résultent.

C'est le **seul** endroit où l'on valide une opération : aucun module (Chèques, Virements, Agios,
etc.) n'a plus son propre écran d'encours.

### Choisir la période à travailler

Cliquer sur la carte d'une banque ouvre l'écran de sélection du rapprochement actif : une carte
**En cours** est toujours proposée, et une carte **Clôture provisoire** apparaît en plus si une
période est en cours de contrôle. Choisir une carte ouvre l'espace de travail sur cette période.

### Naviguer dans l'espace de travail

L'écran affiche en haut le contexte de la banque et de la période (solde de début, solde de fin,
variation, facilité de caisse), avec le bouton de clôture (voir « Module Rapprochement » ci-dessus).
À côté du fil d'Ariane, une pastille indique la nature de l'écran affiché — **Prévisionnel** (des
opérations attendues, pas encore passées en banque) ou **Réalisé** (des opérations déjà passées sur
le compte). Chaque écran affiche ses propres totaux, au-dessus de son tableau, pour qu'un total
prévisionnel ne puisse pas être lu comme un montant acquis. Une barre latérale à gauche donne accès à
deux écrans :
- **Récapitulatifs** (ouvert par défaut) : toutes les opérations en attente, regroupées par type.
- **Rapprochement** : les transactions déjà validées de la période affichée, avec leurs totaux
  réalisés (débit, crédit, TVA déductible, TVA collectée, TVA due).

### Lire l'écran Récapitulatifs

L'écran a deux états : la **vue d'ensemble** (à l'arrivée) et la **vue d'une source** (quand vous avez
ouvert un type d'opération).

**La barre du haut** est la même dans les deux cas. Elle contient trois filtres — **Fin de mois | Fin de
trimestre** (l'horizon), **Sens** (Tous, Encaissement, Décaissement) et **Type de transaction** (un ou
plusieurs types, avec recherche) — et, à
droite, quatre indicateurs présentés en petites cartes colorées qui suivent ces filtres : **Débit** (rouge), **Crédit** (vert), **À valider** (nombre
d'opérations) et **Échues** (la carte passe en orange dès qu'au moins une opération est arrivée à échéance), puis le bouton
vert **Ajouter** (voir « Ajouter une opération »). Le bouton **Effacer** apparaît dès qu'un sens ou un type
est choisi.

#### La vue d'ensemble

Une **carte par type d'opération** (Leasing, Crédit Moyen Terme, Chèque, LCN, Virement, Virement
international, Mise à disposition, Préfinancement, Factoring, Droit constaté, Décomptes, Commission,
Agios, Frais bancaire, Prélèvement, Impôt / Taxe, Restitution, Opération erronée, Impayé, Provision…).
Chaque carte indique le nombre d'opérations à valider, le total **Débit**, le total **Crédit**, une
barre de répartition (rouge = part du débit, vert = part du crédit) et, s'il y a des opérations échues,
un lien **« N échues · voir »**. Un type sans opération n'a pas de carte.

Quand aucune opération ne correspond, le message **« Aucune opération à valider »** s'affiche ; si
des filtres sont actifs, il propose **Effacer les filtres**.

- **Cliquer sur une carte** (ou, au clavier, Entrée ou Espace quand elle a le focus) ouvre la vue de ce
  type.
- **Cliquer sur « N échues · voir »** ouvre la vue de ce type déjà limitée aux opérations échues (la
  période est préremplie jusqu'à aujourd'hui).

#### La vue d'une source

Le type ouvert occupe toute la largeur de l'écran. Son en-tête contient, de gauche à droite :

- la **flèche de retour** : elle ramène à la vue d'ensemble ;
- le **sélecteur de source** (« Virement ▾ ») : une liste déroulante, avec recherche, pour passer à un
  autre type sans repasser par les cartes. Chaque entrée rappelle le nombre d'opérations du type, le
  repère d'échues et ses totaux **D** (débit) et **C** (crédit) ;
- quatre indicateurs en petites cartes — **Débit**, **Crédit**, **Net** (crédit − débit, vert ou rouge selon son signe) et **Opérations** — qui suivent
  les filtres réellement appliqués au tableau. Une petite icône de tri rappelle que le tableau est trié
  par date de référence (survol : explication) ;
- le bouton **Ajouter** (voir « Ajouter une opération ») et le bouton **Exporter** (PDF ou Excel, colonnes au choix) ;

puis une ligne de filtres propres au type (voir « Filtrer les opérations ») et le **tableau** de ses
opérations.

**Le tableau** présente une ligne par opération : **Sens** (pastille Décaissement ou Encaissement),
**Date d'émission**, **Date d'échéance** (« — » si le type n'en a pas), **Libellé**, **Observations**,
**Débit**, **Crédit**, **ID source** et **Actions** (les boutons Éditer et Valider restent visibles sans
faire défiler le tableau sur un écran courant). Il est paginé (5, 10, 25 ou 50 lignes ; 10 par défaut) et
triable en cliquant sur un en-tête. Tant que vous n'avez cliqué sur aucun en-tête, il est trié par date de
référence, de la plus récente à la plus ancienne (la date de référence est l'échéance pour le leasing, le
CMT et les LCN, l'émission pour les autres types).

**Votre place est gardée.** Le type ouvert, les filtres, la page et le tri sont retenus dans l'adresse
de la page : quand vous revenez d'un écran d'ajout ou d'édition (enregistrer, annuler ou bouton
« précédent » du navigateur), vous retrouvez le Récapitulatif exactement comme vous l'avez laissé, sans
avoir à refiltrer ni à rouvrir le type. Après une édition, la ligne modifiée est surlignée quelques
secondes. Un rechargement de la page (F5) garde aussi votre place, et vous pouvez copier l'adresse
pour partager la vue. Un clic sur **Récapitulatifs** dans la barre latérale repart d'un écran vierge.

### Filtrer les opérations

Il y a deux niveaux de filtres.

#### Filtres globaux (barre du haut)

Seulement trois, communs à toutes les sources, qui s'appliquent aux indicateurs, aux cartes et au tableau :

- **Fin de mois | Fin de trimestre** : jusqu'à quelle date les opérations à valider sont affichées. Par
  défaut, la fin du mois en cours ; choisissez **Fin de trimestre** pour voir aussi celles prévues
  jusqu'à la fin du trimestre (survolez le sélecteur pour lire la date exacte). Les opérations en retard
  restent toujours affichées.
- **Sens** : Tous (par défaut), Encaissement ou Décaissement. Quand un sens est choisi, le total de
  l'autre tombe à zéro.
- **Type de transaction** : un ou plusieurs types (liste avec recherche) ; vide = tous les types.

Le bouton **Effacer** (visible dès qu'un sens ou un type est choisi) réinitialise le sens et le type ;
l'horizon reste celui que vous avez choisi.

#### Filtres du type ouvert (une seule ligne sous l'en-tête)

Ils ne concernent que le tableau du type ouvert (les cartes et les autres types ne changent pas) :

- **Libellé / observation** : un seul champ ; le terme est cherché à la fois dans le libellé et dans
  l'observation, sans tenir compte des majuscules ni des accents. Il cherche aussi le nom de
  l'émetteur (virements, virements internationaux, chèques, LCN, mises à disposition) et de
  l'organisme (leasing).
- **N° de pièce** : seulement pour les types qui portent un numéro (leasing, chèque, LCN, virement, mise à
  disposition, préfinancement, factoring, droit constaté, décompte, impayé) : numéro du chèque, du LCN, du
  virement, de la mise à disposition, de l'impayé, du marché ou du contrat. Une bulle d'aide explique ce
  champ.
- **Montant exact**.
- **Motif Commission** (type Commission) ou **Motif Impôt/Taxe** (type Impôt / Taxe) : liste déroulante avec
  recherche.
- **Période** (bouton qui affiche le nombre de bornes actives) : ouvre dans la même ligne deux champs de
  date, **Depuis** et **Jusqu'au**. Chaque opération est comparée à sa propre date de référence (une bulle
  d'aide le rappelle) ; si vous ne saisissez pas de borne haute, l'horizon de la barre du haut (fin de
  mois ou fin de trimestre) reste utilisé. Une borne **Jusqu'au** saisie ici prime sur l'horizon.

Le bouton **Effacer** de cette ligne (visible dès qu'un filtre du type est actif) ne réinitialise que ces
filtres. Quand le tableau est vide à cause des filtres, son message propose **Effacer les filtres**, qui
efface les filtres globaux **et** ceux du type. Changer de type efface les filtres du type précédent.

### Valider une opération en attente

1. Ouvrir le type d'opération concerné (clic sur sa carte, ou depuis le sélecteur de source).
2. Cliquer sur le bouton rond vert **Valider** (coche) de la ligne. Une fenêtre **« Passage au
   rapprochement bancaire »** s'ouvre après un bref chargement.
3. Compléter la fenêtre :
   - **Date d'émission** : reprise de l'opération, non modifiable ;
   - **TVA** : soit un **taux**, soit un **montant** de TVA (jamais les deux) ; le montant ne peut
     pas dépasser le montant de l'opération. Pour le leasing et le CMT, la TVA est facultative ;
   - **Date de valeur** (obligatoire) ;
   - **Date de l'opération** (obligatoire) ;
   - **Libellé** (obligatoire) ;
   - **Observation** (obligatoire).
4. Cliquer sur **Valider**. Le bouton reste grisé tant que le formulaire est incomplet ou invalide ;
   si une erreur subsiste, le message **« Veuillez remplir tous les champs obligatoires et corriger
   les erreurs. »** s'affiche. **Annuler** referme la fenêtre sans rien enregistrer.
5. Un message de confirmation s'affiche : l'opération disparaît du récapitulatif, les indicateurs se
   mettent à jour et la transaction apparaît dans l'écran **Rapprochement** de la période affichée.
   Le tableau reste sur sa page (il passe à la dernière page si la vôtre n'existe plus) ; quand le type
   n'a plus aucune opération à valider, l'écran revient à la vue d'ensemble.

Le sens de la TVA découle du sens de l'opération (déductible pour un décaissement, collectée pour un
encaissement). Si une ligne affiche un tiret à la place du bouton **Valider**, cette opération ne
peut pas être validée depuis le récapitulatif. Voir la section du guide dédiée au type d'opération
concerné pour ses cas particuliers.

### Valider plusieurs opérations en lot

1. Ouvrir le type d'opération concerné.
2. Cocher les lignes à valider (la case d'en-tête coche toutes les lignes de la page). Une barre
   apparaît au-dessus du tableau : **« n opération(s) sélectionnée(s) — montant total MAD »**, avec
   les boutons **Effacer la sélection** et **Valider en lot (n)**.
3. Cliquer sur **Valider en lot**. La fenêtre **« Validation en lot »** rappelle le type, le sens, le
   nombre d'opérations et le montant total, et demande :
   - **TVA** : un **taux** (le montant libre n'est pas offert en lot) ;
   - **Date de valeur** (obligatoire) ;
   - **Date de l'opération** (obligatoire).
   Le libellé, l'observation et la date d'émission de chaque opération sont conservés tels quels.
4. Cliquer sur **Valider le lot**, puis confirmer dans la fenêtre de confirmation qui rappelle les
   valeurs saisies.
5. Le message **« n opération(s) validée(s) avec succès. »** s'affiche. Le traitement est
   **tout-ou-rien** : si une opération échoue, aucune n'est validée et le message d'erreur le précise.

> **Sélection hétérogène.** Un lot ne peut porter que sur des opérations **du même type et du même
> sens**. Si la sélection en mélange plusieurs, le message **« La validation en lot ne peut porter
> que sur des opérations d'un même type et d'un même sens… »** s'affiche : videz la sélection et
> recommencez avec une seule combinaison type/sens à la fois.

### Ajouter une opération

Il y a deux façons de créer une opération depuis le récapitulatif :

- **Pour n'importe quelle source** : le bouton vert **Ajouter** de la barre du haut (présent dans la vue
  d'ensemble comme dans la vue d'une source) ouvre la fenêtre **« Ajouter une opération »** : une grille de
  toutes les sources avec un champ de recherche (les majuscules et les accents sont ignorés : « cheque »
  trouve « Chèque » ; Entrée ouvre la première source de la liste). Cliquer sur une source ouvre son écran
  de création. Les sources dont la création n'est pas possible depuis ici sont grisées, avec la mention
  « Création indisponible » (c'est le cas du leasing, du CMT, des mises à disposition et des cautions). « Importation » n'apparaît pas
  dans la liste : c'est un simple motif de commission, pas un type d'opération.
- **Pour la source ouverte** : le bouton vert **Ajouter** de l'en-tête de la vue d'une source ouvre
  directement l'écran de création de ce type. Il n'est pas proposé pour les types qui ne se créent pas
  d'ici.

Dans les deux cas, la banque dont vous consultez le récapitulatif est déjà sélectionnée dans les écrans de
création qui demandent une banque. À l'enregistrement — comme à l'annulation — vous revenez au récapitulatif,
sur le même type, avec les mêmes filtres et la même page.

### Éditer une opération en attente

Le bouton rond bleu **Éditer** (crayon) de chaque ligne ouvre l'écran de modification de l'opération
dans son module d'origine ; à l'enregistrement ou à l'annulation, vous revenez au récapitulatif dans
le même état (même type ouvert, mêmes filtres, même page), la ligne modifiée surlignée quelques secondes.
Le bouton est grisé (survol : « Édition non disponible pour cette source depuis le récapitulatif »)
dans les cas suivants :
- mises à disposition et LCN en décaissement : jamais éditables depuis le récapitulatif ;
- virements et chèques : éditables uniquement en encaissement ;
- échéances de leasing et de CMT : éditables uniquement par l'**administrateur système**, et
  seulement tant que l'échéance est « prévue ».

### Exporter (PDF ou Excel)

Le bouton **Exporter** de l'en-tête d'un type exporte les lignes correspondant exactement aux filtres appliqués
(globaux et du type), sans limite de pagination :

1. Cliquer sur **Exporter** : un panneau s'ouvre sous le bouton.
2. Choisir le format : **PDF** (par défaut) ou **Excel**.
3. Choisir les colonnes parmi sens, date d'émission, date d'échéance, libellé, observations, débit, crédit, source et
   identifiant source : toutes sont cochées à chaque ouverture ; **Aucune** les décoche, **Toutes** les recoche ; au
   moins une doit rester cochée.
4. Cliquer sur **Exporter en PDF** ou **Exporter en Excel**. Le fichier se télécharge directement dans le navigateur.

Le fichier rappelle la banque, les filtres et l'horizon ; le débit et le crédit retenus sont totalisés. L'écran
**Rapprochement** garde son bouton **PDF**, pour les transactions filtrées de la période.

### Corriger ou annuler une transaction validée

Dans l'écran **Rapprochement**, deux boutons existent à la fin de chaque transaction :

- **Modifier** (crayon) : ouvre la fenêtre **« Modifier une transaction »** avec les mêmes champs que
  lors de la validation — montant TTC, date d'émission (grisés en clôture définitive ; date d'émission aussi grisée pour le leasing et le crédit moyen terme), TVA (taux ou montant), date de valeur,
  date de l'opération, libellé, observation. La banque ne peut pas être modifiée.
  Cliquer sur **Enregistrer** : la correction est répercutée automatiquement sur l'opération d'origine.
  Si la date de valeur change, les agios concernés sont recalculés ; un message **« Agios à vérifier »**
  signale un agios déjà payé, non recalculé (voir « Modifier une transaction »).
- **Supprimer** (corbeille) : annule la transaction. Le message **« Transaction supprimé avec
  success »** s'affiche ; l'opération d'origine redevient « à valider » (ses dates de valeur et
  d'opération sont effacées) et réapparaît dans l'écran **Récapitulatifs** ; les soldes du
  rapprochement sont recalculés.

> **Rapprochement clôturé définitivement** : l'annulation est impossible (un message d'erreur
> l'indique) ; la modification reste possible, sans jamais changer le montant. Tant que la période est
> En cours ou en Clôture provisoire, les deux actions sont possibles.

### Remettre une opération rapprochée « en cours »

Aucune liste ne permet de changer un statut à la main : ni interrupteur ni bouton, pour aucun type d'opération (chèques, virements, agios, commissions, crédit spot, échéances de leasing et de CMT, etc.), quel que soit votre profil. Une opération devient **payée** (ou **réglée**) uniquement par sa validation, et redevient **prévue** (ou **en cours**) uniquement par l'annulation de sa transaction :

1. Ouvrir l'écran **Rapprochement** de la banque et de la période de l'opération.
2. Sur la ligne de sa transaction, cliquer sur **Supprimer** (corbeille) et confirmer.
3. L'opération redevient à valider (ses dates de valeur et d'opération sont effacées), réapparaît dans **Récapitulatifs**, et les soldes du rapprochement sont recalculés.

> **Refusé** avec un message d'erreur si le rapprochement est **clôturé définitivement**. Une opération qui porte un agios déjà rapproché (LCN escomptée, remboursement de préfinancement ou de crédit spot) demande d'annuler d'abord la transaction de cet agios.

### Consulter et corriger le rapprochement en cours

L'écran **Rapprochement** liste, de façon paginée et filtrable (libellé, source, observation,
montant, dates), les transactions déjà rattachées à la période affichée — même contenu que
« Consulter le détail d'un rapprochement » (voir « Module Rapprochement » ci-dessus).

### Droits requis

Toutes les actions de cet espace (consulter, valider, valider en lot, ajouter, éditer, corriger ou
annuler une transaction, exporter) sont accessibles à l'équipe Finance (membre ou directeur) et à
l'administrateur système. Seule exception : l'édition d'une échéance de leasing ou de CMT, réservée à
l'administrateur système.

---

## Consulter mes notifications

*Accès : icône cloche dans la barre de navigation, en haut de l'écran — disponible pour tout utilisateur connecté*

Une pastille rouge sur la cloche indique le nombre de notifications non lues. Cliquer sur la cloche
ouvre la liste de vos notifications (échéances à venir sur les lignes fonctionnelles, contrats de
leasing ou crédits moyen terme, et autres informations diffusées par G-Banque).

### Marquer une notification comme lue

Cliquer sur une notification dans la liste, puis confirmer. Le compteur de notifications non lues se
met à jour.
