# Guide utilisateur — Département Marchés

> Le département Marchés partage avec Finance le module **Cautions** : demandes de caution, liste des
> cautions et modèles standards des banques. Les écrans des commissions et de la TVA sur cautions
> restent réservés à Finance.

## Accès requis

Votre compte doit être rattaché au département `MARCHES`, avec le rôle **Membre** ou **Directeur**.
L'administrateur système conserve son accès transversal.

À la connexion, vous arrivez sur le **tableau de bord Marchés** (menu latéral → **Accueil**). Trois
cartes y donnent le nombre de demandes de caution dans chaque état du circuit : **À signer DT**,
**À signer DAF** et **À récupérer par secrétariat**, avec ce qui reste à faire. Cliquer sur une carte
ouvre la liste des demandes filtrée sur cet état ; **Voir toutes les demandes** ouvre la liste
complète. Si les nombres ne peuvent pas être chargés, un message s'affiche avec un bouton
**Réessayer**.

Ouvrez ensuite **Les Cautions** dans le menu latéral. Ce groupe contient :

| Sous-élément | Ce que vous y faites |
|---|---|
| **Demandes de caution** | Consulter, déposer, modifier, imprimer les demandes internes et déposer le scan signé par la DT |
| **Liste des cautions** | Consulter, créer, modifier, clôturer et exporter les cautions (fonctionnement décrit dans le guide Finance, section Module Caution) |
| **Paramètres** | Consulter les réglages du domaine Caution (délai, jours fériés, commissions, courrier aux banques) ; consulter, ajouter, modifier et télécharger le modèle de caution de chaque banque (onglet **Modèles standards**) |

Les sous-éléments **Commissions sur cautions** et **TVA sur cautions** n'apparaissent pas pour le
département Marchés.

## Demandes de caution

### Consulter les demandes

L'écran **Demandes de caution** propose deux vues :

- **Tableau** : date d'ouverture avec son compte à rebours, numéro, numéro et objet de l'appel d'offres ou du marché, nature, **mode de dépôt**
  (« Électronique (portail) » ou « Physique (banque) »), montant de la caution, date souhaitée,
  état et actions. Le champ **Rechercher** filtre sur le numéro, l'objet ou le nom du marché ou le maître
  d'ouvrage ; la liste **État** filtre par état.
- **Kanban** : trois colonnes, une par état du circuit (**À signer DT**, **À signer DAF**, **À récupérer par secrétariat**). Chaque carte rappelle le mode de dépôt et propose les mêmes actions que le tableau. Les cartes ne peuvent pas être déplacées : l'état change tout seul. Une carte d'appel d'offres rappelle aussi sa date d'ouverture et son compte à rebours.

Les demandes sont **triées par date d'ouverture, la plus proche en premier** (celles sans date d'ouverture viennent en dernier). Sous chaque date d'ouverture, une étiquette indique les jours restants ; la légende sous les onglets **Tableau** / **Kanban** la rappelle :

- **J-12** (gris) : l'ouverture est dans les délais ;
- **J-2 · urgent** (orange) : il reste le délai des paramètres des cautions ou moins (3 jours ouvrés par défaut) : à traiter en priorité ;
- **Dépassée** (rouge) : la date d'ouverture est passée.

Le jour de l'ouverture, l'étiquette indique **Aujourd'hui · urgent**. Les jours sont comptés en jours calendaires (samedis et dimanches compris) ; seul le seuil « urgent » se compte en jours ouvrés.

Le nombre de demandes de chaque état est sur votre tableau de bord (voir « Accès requis ») ; dans la liste, filtrez par état avec la liste **État**. Dans le tableau, **cliquez sur une ligne** pour afficher l'objet de la demande (et la banque une fois choisie) ; cliquez de nouveau pour le masquer. Les actions de la ligne sont des icônes avec infobulle : modifier, télécharger le PDF (ou **suivre la signature** une fois le PDF téléchargé) et supprimer. Le tableau se pagine (10, 20 ou 50 lignes).

### Déposer une demande

1. Dans l'écran **Demandes de caution**, cliquez sur **Nouvelle demande** (en haut à droite).
2. Dans l'étape **Nature & marché**, choisissez la nature de la caution : provisoire, définitive,
   restitution d'avance ou retenue de garantie. Le formulaire s'adapte automatiquement :
   - **Caution provisoire** (appel d'offres) : saisissez manuellement le numéro de l'appel
     d'offres, sa **date d'ouverture** (date limite d'acceptation des candidatures), son objet,
     son budget, la ville d'exécution et le maître d'ouvrage ;
   - **Autre nature** (marché déjà acquis) : sélectionnez un marché actif. Son numéro, son nom,
     son montant et son maître d'ouvrage sont repris dans les champs affichés en dessous : gardez-les
     ou modifiez-les, la modification ne s'applique qu'à la demande et le marché n'est pas changé ;
     indiquez la ville d'exécution.
   Si vous changez de nature en cours de saisie, la saisie du marché est effacée.
3. Cliquez sur **Continuer**.
4. Dans **Caution & modèle**, saisissez le montant de la caution et la date à laquelle vous
   souhaitez la recevoir (aujourd'hui ou une date future, **avant la date d'ouverture** pour un appel
   d'offres). Pour un appel d'offres, dès que vous saisissez la date d'ouverture, G-Banque propose la
   date souhaitée : la date d'ouverture moins le délai en jours ouvrés fixé dans « Les Cautions ›
   Paramètres » (3 jours ouvrés par défaut, samedis, dimanches et jours fériés exclus). Le message « Proposée N jours
   ouvrés avant l'ouverture ; modifiable. » le rappelle ; vous pouvez la modifier, et une date que vous
   avez saisie vous-même n'est jamais remplacée. Si le délai ne peut plus être tenu, G-Banque propose le
   prochain jour ouvré et affiche « Délai de N jours ouvrés impossible : demande urgente. » : la demande
   peut être créée, traitez-la en priorité. Une date le jour de l'ouverture ou après affiche « La date
   souhaitée doit être antérieure à la date d'ouverture. »
5. Choisissez le **mode de dépôt** de la demande en cliquant sur l'une des deux cartes (aucune n'est
   cochée d'avance) :
   - **Dépôt électronique** : Marchés déposera la demande sur le portail des marchés publics ;
   - **Dépôt physique** : le coursier déposera la demande papier à la banque.
   Si vous oubliez ce choix, le message « Choisissez le mode de dépôt de cette demande. » apparaît
   et la demande n'est pas déposée.
6. Indiquez si la banque utilisera son modèle standard ou un modèle spécifique. Pour un modèle
   spécifique, joignez l'exemple. La banque émettrice n'est pas choisie à cette étape ; le DF la
   choisira ultérieurement.
7. Cliquez sur **Déposer la demande**. G-Banque l'enregistre à l'état **À signer DT**, télécharge le
   formulaire en PDF et ouvre la page de suivi.
8. Imprimez le PDF téléchargé pour obtenir la signature DT. Le PDF comporte aussi un emplacement de
   signature DF et un champ banque à compléter pendant l'étape Finance.

Tous les champs sont obligatoires, mode de dépôt compris (la date d'ouverture ne concerne que les appels d'offres). Les montants doivent être supérieurs à zéro. Si une valeur manque
ou n'est pas valide, le formulaire signale l'information à corriger et la demande n'est pas déposée.

### Importer plusieurs demandes depuis Excel

Cette fonction crée plusieurs demandes de **caution provisoire** d'un coup à partir d'un fichier Excel. Les autres natures (définitive, restitution d'avance, retenue de garantie) se déposent une par une avec **Nouvelle demande** : retirez ces lignes de votre fichier avant l'import, sinon la création est refusée avec le message « L'import Excel ne crée que des demandes de caution provisoire. ».

**Préparer le fichier**

1. Dans l'écran **Demandes de caution**, cliquez sur la flèche à droite du bouton **Importer un fichier Excel**, puis sur **Télécharger le modèle Excel**.
2. Ouvrez le fichier. La feuille **Demandes** contient les colonnes à remplir : *AO N°*, *Objet*, *Ville d'exécution*, *Montant de la Caution*, *Date d'ouverture*, *Maître d'Ouvrage*, *Budget* (intitulés de votre fichier de référence) et, facultativement, en huitième colonne, *Date souhaitée de réception*. La feuille **Mode d'emploi** rappelle ces règles.
3. Collez vos lignes sous les intitulés (vous pouvez supprimer la ligne « EXEMPLE — à supprimer »). **Seul l'ordre des colonnes compte** : les intitulés de votre fichier ne sont pas interprétés, vous pouvez garder les vôtres. Le fichier doit comporter exactement **7 colonnes** (8 avec la date souhaitée), à partir de la colonne A, dans l'ordre ci-dessus, sans colonne vide entre elles. Une colonne en trop (même avec une seule donnée) fait refuser le fichier : supprimez-la. Une ligne de titre peut précéder la ligne des intitulés.
4. Enregistrez au format **Classeur Excel (.xlsx)** : 500 lignes et 30 Mo au maximum. Si le fichier est très lourd, supprimez les lignes vides sous vos données.

**Importer**

1. Cliquez sur **Importer un fichier Excel**.
2. **Étape 1 – Importer** : glissez le fichier dans la zone, ou cliquez sur **Parcourir**. Rien n'est enregistré à ce stade. Si le fichier est refusé (format, nombre de colonnes différent de 7 ou 8, donnée dans une colonne en trop, trop de lignes…), un message vous dit quoi corriger.
3. **Étape 2 – Contrôler** : G-Banque résume ce qu'il a lu : lignes lues, lignes avec anomalie, doublons possibles. Les nettoyages automatiques (espaces superflus, ville mise en forme, dates et montants convertis) sont appliqués sans être détaillés. Si une valeur ne correspond pas à son champ (un montant dans une colonne de date, par exemple), la ligne est signalée comme anomalie. La case **Afficher seulement les lignes à examiner** limite la liste aux lignes avec anomalie ou doublon. Pour chaque ligne à examiner, vous pouvez cliquer sur **Exclure** (la ligne ne sera pas créée) ou **Réintégrer**. Pour chaque **doublon possible** (numéro déjà utilisé par une demande, une caution ou une autre ligne du fichier), G-Banque liste les demandes et cautions déjà enregistrées ; cliquez sur **Créer quand même** ou **Exclure cette ligne**. Vous ne pouvez pas continuer tant que tous les doublons ne sont pas tranchés.
4. **Étape 3 – Compléter** : un tableau présente toutes les lignes, **la date d'ouverture la plus proche en premier**. Sous chaque date d'ouverture, le même compte à rebours que dans la liste indique le nombre de jours restants (« J-5 » en gris, « J-2 · urgent » en orange, « Dépassée » en rouge). Pour chaque ligne :
   - vérifiez la **date souhaitée** : si votre fichier n'en contient pas, G-Banque la propose selon le délai en jours ouvrés des paramètres des cautions. La note sous la date l'explique (« Ouverture − 3 jours ouvrés », ou « demande urgente » si le délai ne peut plus être tenu ou si vous choisissez une date trop proche de l'ouverture). Elle est obligatoire, ne peut pas être passée et doit être antérieure à l'ouverture ;
   - choisissez le **modèle** : **Standard** (modèle de la banque) ou **Spécifique**. Pour un modèle spécifique, cliquez sur **Joindre l'exemple** dans la colonne Exemple ;
   - choisissez le **mode de dépôt** : **Électronique** (dépôt sur le portail des marchés publics) ou **Physique** (dépôt à la banque par le coursier). Aucun modèle ni mode n'est choisi d'avance : faites ce choix pour chaque ligne. Survolez une option pour voir son explication.
   La colonne **État** indique ce qui reste à faire : « Anomalie à corriger », « Date souhaitée à revoir », « Modèle à choisir », « Mode de dépôt à choisir », « Exemple à joindre » ou « Complète » ; les cases à renseigner sont surlignées.
   - **Corriger une donnée du fichier** : sur une ligne en anomalie (une ville manquante, par exemple), cliquez sur l'icône crayon **Corriger** dans la colonne Actions. Un panneau s'ouvre à droite avec les informations du fichier (numéro, objet, ville, date d'ouverture, budget, montant de la caution, maître d'ouvrage) et l'erreur à résoudre. Corrigez puis cliquez sur **Appliquer** ; **Annuler** ferme le panneau sans rien changer. Si vous changez la date d'ouverture, la date souhaitée est de nouveau proposée. Le fichier Excel lui-même n'est pas modifié.
   - **Exclure une ligne** : cliquez sur l'icône d'exclusion dans la colonne Actions ; la ligne ne sera pas créée. Cliquez de nouveau pour la **réintégrer**.
   Le compteur en haut du tableau indique le nombre de lignes complètes ; la case **Afficher seulement les lignes à compléter** masque les lignes déjà complètes. Le bouton **Récapitulatif** s'active quand toutes les lignes sont complètes.
5. **Étape 4 – Créer** : vérifiez le récapitulatif (nombre de demandes, montant total ; le tableau rappelle le montant, la date souhaitée, le mode de dépôt et le modèle de chaque ligne) puis cliquez sur **Créer N demandes**. G-Banque contrôle une dernière fois ; s'il trouve un problème, il liste les lignes concernées avec un lien **Corriger**.
6. Une fois les demandes créées, l'écran de fin affiche chacune avec un bouton **Télécharger seule**, et un bouton **Télécharger le PDF de toutes les demandes**.

**À savoir**

- **Tout ou rien** : si une seule ligne est refusée, aucune demande n'est créée ; vous corrigez puis relancez la création.
- Votre avancement est conservé dans le navigateur : si vous actualisez la page ou quittez l'écran, vous reprenez où vous étiez. **Recommencer avec un autre fichier** efface ce brouillon. Les exemples de modèles spécifiques ne sont pas conservés : joignez-les de nouveau.
- Les demandes créées ont le même état (**À signer DT**) et les mêmes droits que celles déposées une à une.

### Modifier une demande

1. Dans le tableau, cliquez sur **Modifier** sur la ligne de la demande.
2. Le formulaire s'ouvre pré-rempli, avec les mêmes deux étapes qu'au dépôt. Modifiez les
   informations souhaitées.
3. Pour un modèle spécifique, l'exemple déjà joint est rappelé sous le champ fichier : il est
   conservé si vous ne choisissez pas de nouveau fichier, et remplacé si vous en choisissez un. Si
   vous passez à un modèle standard, l'exemple joint est retiré.
4. Cliquez sur **Enregistrer les modifications**. Vous revenez à la liste des demandes.

Les contrôles sont les mêmes qu'au dépôt : en particulier, la date souhaitée ne peut pas être passée
au moment de l'enregistrement et doit être antérieure à la date d'ouverture ; elle n'est pas
recalculée en modification. L'état de la demande, son auteur et sa date de dépôt ne changent pas.

### Télécharger le PDF d'une demande

Cliquez sur **Télécharger** sur la ligne de la demande (ou sur sa carte du Kanban) : G-Banque ouvre le suivi de cette demande, télécharge le formulaire en PDF et ouvre la page de suivi du document. Si la demande a déjà un document, le bouton est remplacé par **Document**, qui ouvre la page de suivi.

### Télécharger plusieurs demandes dans un seul PDF

1. Dans le **Tableau** ou dans le **Kanban**, cochez les demandes à inclure (la case en tête de colonne coche toute la page ou toute la colonne ; votre sélection est conservée quand vous changez de page). Seules les demandes **À signer DT** qui ne sont pas encore dans un document peuvent être cochées ; une case grisée indique, au survol, pourquoi.
2. Une barre apparaît en bas : elle indique le nombre de demandes sélectionnées. **Tout désélectionner** vide la sélection.
3. Cliquez sur **Télécharger le PDF des demandes sélectionnées** : G-Banque télécharge un PDF unique avec le tableau des demandes (une colonne par information : N°, objet, ville, nature, montant, date d'ouverture, date souhaitée), le total, une colonne **Banque** que la DAF remplit pour chaque caution, et un seul bloc de signature DT et DAF. Imprimez-le pour les signatures.

Vous pouvez inclure 50 demandes au maximum. Après un import Excel, l'écran de fin propose **Télécharger le PDF de toutes les demandes**.

### Suivre la signature et déposer le scan signé par la DT

Ouvrez la page de suivi avec le lien **Suivi**. Elle montre les étapes du circuit, les demandes concernées et les scans déposés.

1. Faites signer le PDF imprimé par la Direction technique.
2. À l'état **À signer DT**, cliquez sur **Déposer le scan signé par la DT** et choisissez le fichier (PDF, PNG, JPG ou JPEG). Toutes les demandes concernées passent à **À signer DAF**.
3. Tant que le document est à l'état **À signer DAF**, vous pouvez **Remplacer le scan de la DT** (la dernière version fait foi).
4. **Défaire le regroupement** (état À signer DT uniquement) libère les demandes, qui pourront être regroupées autrement.

Une demande n'est plus modifiable ni supprimable une fois le scan de la DT déposé. La suite du circuit (banques, signature de la DAF, courriers) est faite par le service Finance : voir son guide.

### Supprimer une demande

Seul l'administrateur système voit le bouton **Supprimer**. Une confirmation est demandée ; la
suppression est définitive.

### Limites de cette étape

Le dépôt ne fait pas encore le téléversement du scan signé. Après signature DT, l'étape suivante
permettra de rattacher le scan à cette demande ; Finance traitera ensuite la demande, DF choisira la
banque et signera, puis Finance importera le scan final pour faire évoluer l'état vers **Prête pour
émission**. La demande interne ne crée pas à elle seule une caution bancaire dans la liste des cautions.

## Paramètres des cautions

*Accès : sidebar → Les Cautions → Paramètres*

Cette page réunit les réglages du domaine Caution en quatre onglets ; cliquez sur un onglet pour l'afficher (le premier s'ouvre par défaut). Hormis les modèles standards, tout y est en **lecture seule** (mention « Lecture seule : modifiable par l'administrateur système ») ; pour un changement, adressez-vous à l'administrateur système.

- **Délai et jours fériés** : le **délai avant l'ouverture** (nombre de jours ouvrés retiré de la date d'ouverture pour proposer la date souhaitée ; samedis, dimanches et jours fériés exclus) ; les **jours non ouvrés** de l'année en cours ou de l'année suivante (boutons d'année en haut de la section), enregistrés automatiquement chaque 1er janvier : une ligne indique la date d'enregistrement, le nombre de samedis et dimanches et le nombre de jours fériés, puis le tableau des jours fériés (fêtes civiles « Automatique », fêtes religieuses « Estimée » d'après le calendrier hégirien ou « Confirmée » par l'administrateur, jours « Ajouté » ; un jour férié qui tombe un samedi ou un dimanche est grisé, avec une icône **i** expliquant qu'il n'est pas reporté) ; les **fêtes de chaque année** avec leur nombre de jours et si elles sont appliquées. Quand l'administrateur modifie les jours fériés, la date souhaitée de vos demandes « À signer DT » dont l'ouverture est à venir est recalculée automatiquement, même si vous l'aviez saisie vous-même ; une demande déjà signée par la DT garde la date imprimée sur le document signé.
- **Commissions** : le taux de TVA des commissions et les règles de commission par banque.
- **Courrier aux banques** : les adresses mises en copie et les adresses e-mail de chaque banque utilisées pour le courrier d'une demande de caution.
- **Modèles standards** : voir ci-dessous.

Si une section ne peut pas être chargée, un message l'indique : cliquez sur **Réessayer**.

## Modèles standards des banques

Chaque banque peut avoir **un seul** modèle standard de caution.

### Consulter les modèles

*Accès : sidebar → Les Cautions → Paramètres → onglet Modèles standards* (l'ancienne entrée de menu
« Modèles standards » n'existe plus ; son ancienne adresse ouvre directement cet onglet).

L'onglet liste les modèles enregistrés : banque, nom du fichier et date d'enregistrement. Cliquez sur
l'icône **Télécharger** de la ligne pour ouvrir le fichier d'un modèle. Quand aucun modèle n'existe,
la liste affiche « Aucun modèle standard enregistré ».

### Ajouter un modèle

1. Cliquez sur **Ajouter un modèle** (en haut à droite de la liste).
2. Choisissez la banque : seules les banques qui n'ont pas encore de modèle sont proposées. Si toutes
   les banques en ont déjà un, un message vous invite à modifier le modèle existant.
3. Sélectionnez le fichier transmis par la banque.
4. Cliquez sur **Enregistrer le modèle**. Vous revenez à l'onglet **Modèles standards**.

La banque et le fichier sont obligatoires.

### Modifier un modèle

1. Cliquez sur l'icône **crayon** (« Modifier ») de la ligne du modèle.
2. Vous pouvez changer la banque (seules les banques sans autre modèle sont proposées) et/ou
   choisir un nouveau fichier. Le fichier actuel est rappelé sous le champ : sans nouveau fichier,
   il est conservé.
3. Cliquez sur **Enregistrer les modifications**.

Message d'erreur possible : « Un modèle standard existe déjà pour cette banque » — la banque choisie
a reçu un modèle entre-temps ; choisissez-en une autre ou modifiez le modèle existant.

### Supprimer un modèle

Seul l'administrateur système voit l'icône **corbeille** (« Supprimer »). Une confirmation est
demandée ; la suppression est définitive.
