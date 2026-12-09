# Guide utilisateur — Département Marchés

> Le département Marchés partage avec Finance le module **Cautions** : demandes de caution, liste des
> cautions et modèles standards des banques. Les écrans des commissions et de la TVA sur cautions
> restent réservés à Finance.

## Accès requis

Votre compte doit être rattaché au département `MARCHES`, avec le rôle **Membre** ou **Directeur**.
L'administrateur système conserve son accès transversal.

À la connexion, vous arrivez sur le **tableau de bord Marchés** (menu latéral → **Accueil**). Cinq
cartes y donnent le nombre de demandes de caution dans chaque état du circuit : **À valider DT**,
**À valider DAF**, **À récupérer par secrétariat**, **À déposer sur le portail** et **Refusée**, avec ce
qui reste à faire. Cliquer sur une carte
ouvre la liste des demandes filtrée sur cet état ; **Voir toutes les demandes** ouvre la liste
complète. Si les nombres ne peuvent pas être chargés, un message s'affiche avec un bouton
**Réessayer**.

Ouvrez ensuite **Les Cautions** dans le menu latéral. Ce groupe contient :

| Sous-élément | Ce que vous y faites |
|---|---|
| **Demandes de caution** | Consulter, déposer, modifier et imprimer les demandes internes ; pour le directeur Marchés (Direction technique), les valider ou les refuser |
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
  d'ouvrage ; la **frise du circuit**, en haut de page, filtre par état.
- **Kanban** : cinq colonnes, une par état du circuit (**À valider DT**, **À valider DAF**, **À récupérer par secrétariat**, **À déposer sur le portail**, **Refusée**). Chaque carte rappelle le mode de dépôt et propose **Modifier** (tant que la demande est « À valider DT ») et **Imprimer** ; une demande refusée affiche son motif. Les cartes ne peuvent pas être déplacées : l'état change à chaque validation ou refus. Une carte d'appel d'offres rappelle aussi sa date d'ouverture et son compte à rebours.

Si la liste ne peut pas être chargée, le Tableau comme le Kanban affichent « Les demandes n’ont pas pu être chargées » avec un lien **Réessayer**.

Les demandes sont **triées par date d'ouverture, la plus proche en premier** (celles sans date d'ouverture viennent en dernier). Sous chaque date d'ouverture, une étiquette indique les jours restants :

- **J-12** (gris) : l'ouverture est dans les délais ;
- **J-2 · urgent** (orange) : il reste le délai des paramètres des cautions ou moins (3 jours ouvrés par défaut) : à traiter en priorité ;
- **Dépassée** (rouge) : la date d'ouverture est passée.

Le jour de l'ouverture, l'étiquette indique **Aujourd'hui · urgent**. Les jours sont comptés en jours calendaires (samedis et dimanches compris) ; seul le seuil « urgent » se compte en jours ouvrés.

Le nombre de demandes de chaque état est sur votre tableau de bord (voir « Accès requis ») ; il est aussi affiché sur la **frise du circuit**, en haut de la liste : **Toutes**, **1 À valider DT**, **2 À valider DAF**, **3 À récupérer par secrétariat** ou **À déposer sur le portail**, et **Refusées**. Cliquez sur une étape pour n'afficher que les demandes de cet état, sur **Toutes** pour tout revoir. Un tiret « – » à la place d'un nombre signifie qu'il n'a pas pu être chargé. **Cliquez sur une ligne du tableau, ou sur une carte du Kanban**, pour ouvrir la **fiche de la demande** dans une fenêtre : appel d'offres (maître d'ouvrage, ville, budget), échéances (date d'ouverture avec son compte à rebours, date souhaitée), caution (nature, montant, mode de dépôt, modèle et exemple joint) et circuit (dépôt, validation DT, validation DAF avec la banque choisie, ou refus avec son motif ; qui et quand pour chaque étape). La fiche se lit seulement ; elle propose **Imprimer (PDF)**, **Modifier** tant que la demande est « À valider DT » (le formulaire s'ouvre), et **Fermer** (ou la touche Échap, ou un clic à côté). Cocher une case, ou cliquer sur une icône d'action, n'ouvre pas la fiche. Survolez l'état d'une demande refusée pour lire son motif. Les actions de la ligne sont des icônes avec infobulle : **Modifier** (état « À valider DT »), **Imprimer la demande (PDF)** (toujours), **Valider (DT)** et **Refuser (DT)** (directeur Marchés, état « À valider DT ») et **Supprimer** (administrateur). Le tableau se pagine (10, 20 ou 50 lignes).

### Déposer une demande

1. Dans l'écran **Demandes de caution**, cliquez sur **Nouvelle demande** (en haut à droite).
2. Dans l'étape **Nature & contexte**, choisissez la nature de la caution : provisoire, définitive,
   restitution d'avance, retenue de garantie ou **caution diverse (fournisseur)**. Le formulaire s'adapte automatiquement :
   - **Caution provisoire** (appel d'offres) : saisissez manuellement le numéro de l'appel
     d'offres, sa **date d'ouverture** (date limite d'acceptation des candidatures), son objet,
     son budget, la ville d'exécution et le maître d'ouvrage ;
   - **Autre nature** (marché déjà acquis) : sélectionnez un marché actif. Son numéro, son nom,
     son montant et son maître d'ouvrage sont repris dans les champs affichés en dessous : gardez-les
     ou modifiez-les, la modification ne s'applique qu'à la demande et le marché n'est pas changé ;
     indiquez la ville d'exécution ;
   - **Caution diverse** (fournisseur) : saisissez le **fournisseur** (texte libre), la référence, l'objet,
     la ville d'exécution et le **bénéficiaire**. Il n'y a ni marché à choisir, ni montant de marché, ni
     date d'ouverture.
   Si vous changez de nature en cours de saisie, la saisie du marché (ou du fournisseur) est effacée.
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
   spécifique, joignez l'exemple. La banque émettrice n'est pas choisie à cette étape : la Direction
   financière la choisira au moment de sa validation.
7. Cliquez sur **Déposer la demande**. G-Banque l'enregistre à l'état **À valider DT**, affiche
   « Demande enregistrée » et vous ramène à la liste. Vous n'avez rien à imprimer ni à faire signer :
   la Direction technique valide la demande dans G-Banque. Vous pouvez toutefois l'imprimer à tout moment.

Tous les champs sont obligatoires, mode de dépôt compris (la date d'ouverture ne concerne que les appels d'offres, le fournisseur que les cautions diverses, et une caution diverse n'a pas de montant du marché). Les montants doivent être supérieurs à zéro. Si une valeur manque
ou n'est pas valide, le formulaire signale l'information à corriger et la demande n'est pas déposée.

### Importer plusieurs demandes depuis Excel

Cette fonction crée plusieurs demandes de **caution provisoire** d'un coup à partir d'un fichier Excel. Les autres natures (définitive, restitution d'avance, retenue de garantie, diverse) se déposent une par une avec **Nouvelle demande** : retirez ces lignes de votre fichier avant l'import, sinon la création est refusée avec le message « L'import Excel ne crée que des demandes de caution provisoire. ».

**Préparer le fichier**

1. Dans l'écran **Demandes de caution**, cliquez sur la flèche à droite du bouton **Importer des appels d’offres**, puis sur **Télécharger le modèle d’appels d’offres**.
2. Ouvrez le fichier. La feuille **Demandes** contient les colonnes à remplir : *AO N°*, *Objet*, *Ville d'exécution*, *Montant de la Caution*, *Date d'ouverture*, *Maître d'Ouvrage*, *Budget* (intitulés de votre fichier de référence) et, facultativement, en huitième colonne, *Date souhaitée de réception*. La feuille **Mode d'emploi** rappelle ces règles.
3. Collez vos lignes sous les intitulés (vous pouvez supprimer la ligne « EXEMPLE — à supprimer »). **Seul l'ordre des colonnes compte** : les intitulés de votre fichier ne sont pas interprétés, vous pouvez garder les vôtres. Le fichier doit comporter exactement **7 colonnes** (8 avec la date souhaitée), à partir de la colonne A, dans l'ordre ci-dessus, sans colonne vide entre elles. Une colonne en trop (même avec une seule donnée) fait refuser le fichier : supprimez-la. Une ligne de titre peut précéder la ligne des intitulés.
4. Enregistrez au format **Classeur Excel (.xlsx)** : 500 lignes et 30 Mo au maximum. Si le fichier est très lourd, supprimez les lignes vides sous vos données.

**Importer**

1. Cliquez sur **Importer des appels d’offres** (survolez le bouton : il crée des demandes de caution provisoire depuis un fichier Excel d’appels d’offres).
2. **Étape 1 – Importer** : glissez le fichier dans la zone, ou cliquez sur **Parcourir**. Rien n'est enregistré à ce stade. Si le fichier est refusé (format, nombre de colonnes différent de 7 ou 8, donnée dans une colonne en trop, trop de lignes…), un message vous dit quoi corriger.
3. **Étape 2 – Contrôler** : G-Banque résume ce qu'il a lu : lignes lues, lignes avec anomalie, doublons possibles. Les nettoyages automatiques (espaces superflus, ville mise en forme, dates et montants convertis) sont appliqués sans être détaillés. Si une valeur ne correspond pas à son champ (un montant dans une colonne de date, par exemple), la ligne est signalée comme anomalie. La case **Afficher seulement les lignes à examiner** limite la liste aux lignes avec anomalie ou doublon. Pour chaque ligne à examiner, vous pouvez cliquer sur l'icône rouge d'exclusion, à droite du numéro de la ligne (la ligne ne sera pas créée), puis sur la flèche de retour pour la **réintégrer**. Pour chaque **doublon possible** (numéro déjà utilisé par une demande, une caution ou une autre ligne du fichier), G-Banque liste les demandes et cautions déjà enregistrées ; cliquez sur **Créer quand même** ou **Exclure cette ligne**. Vous ne pouvez pas continuer tant que tous les doublons ne sont pas tranchés.
4. **Étape 3 – Compléter** : un tableau présente toutes les lignes, **la date d'ouverture la plus proche en premier**. Sous chaque date d'ouverture, le même compte à rebours que dans la liste indique le nombre de jours restants (« J-5 » en gris, « J-2 · urgent » en orange, « Dépassée » en rouge). Pour chaque ligne :
   - vérifiez la **date souhaitée** : si votre fichier n'en contient pas, G-Banque la propose selon le délai en jours ouvrés des paramètres des cautions. La note sous la date l'explique : « Ouverture − 3 jours ouvrés » signifie que la date proposée tombe 3 jours ouvrés (samedis, dimanches et jours fériés exclus) avant la date d'ouverture, avec le délai réglé par défaut ; « demande urgente » s'affiche si le délai ne peut plus être tenu ou si vous choisissez une date trop proche de l'ouverture. La date souhaitée est obligatoire, ne peut pas être passée et doit être antérieure à l'ouverture ;
   - choisissez le **modèle** : **Standard** (modèle de la banque) ou **Spécifique**. Pour un modèle spécifique, cliquez sur **Joindre l'exemple** dans la colonne Exemple ;
   - choisissez le **mode de dépôt** : **Électronique** (dépôt sur le portail des marchés publics) ou **Physique** (dépôt à la banque par le coursier). Aucun modèle ni mode n'est choisi d'avance : faites ce choix pour chaque ligne. Survolez une option pour voir son explication.
   La colonne **État** indique ce qui reste à faire : « Anomalie à corriger », « Date souhaitée à revoir », « Modèle à choisir », « Mode de dépôt à choisir », « Exemple à joindre » ou « Complète » ; les cases à renseigner sont surlignées.
   - **Ouvrir la fiche d'une ligne** : cliquez sur la ligne (ailleurs que dans une case à remplir), ou sur l'icône crayon **Ouvrir la fiche de la ligne** dans la colonne Actions. La même fiche que dans la liste des demandes s'ouvre, mais **modifiable**, puisque la demande n'est pas encore créée : numéro, objet, ville, maître d'ouvrage, budget, date d'ouverture, date souhaitée, montant de la caution, mode de dépôt, modèle et, pour un modèle spécifique, l'exemple à joindre. En haut, la fiche liste ce qui reste à corriger ou à renseigner, ou indique « Ligne complète ». Cliquez sur **Appliquer** pour reporter vos modifications sur la ligne ; **Annuler** (ou Échap) ferme la fiche sans rien changer. Si vous changez la date d'ouverture sans toucher la date souhaitée, celle-ci est de nouveau proposée ; si vous avez aussi choisi une date souhaitée, elle est gardée. Le fichier Excel lui-même n'est pas modifié. Une ligne exclue n'a pas de fiche : réintégrez-la d'abord.
   - **Exclure une ligne** : cliquez sur l'icône d'exclusion dans la colonne Actions ; la ligne ne sera pas créée. Cliquez de nouveau pour la **réintégrer**.
   Le compteur en haut du tableau indique le nombre de lignes complètes ; la case **Afficher seulement les lignes à compléter** masque les lignes déjà complètes. Le bouton **Récapitulatif** s'active quand toutes les lignes sont complètes.
5. **Étape 4 – Créer** : vérifiez le récapitulatif (nombre de demandes, montant total ; le tableau rappelle le montant, la date souhaitée, le mode de dépôt et le modèle de chaque ligne) puis cliquez sur **Créer N demandes**. G-Banque contrôle une dernière fois ; s'il trouve un problème, il liste les lignes concernées avec un lien **Corriger**.
6. Une fois les demandes créées, l'écran de fin affiche chacune avec un bouton **Télécharger seule**, et un bouton **Télécharger le PDF de toutes les demandes** : ce document interne s'imprime si besoin, il n'est pas à faire signer.

**À savoir**

- **Tout ou rien** : si une seule ligne est refusée, aucune demande n'est créée ; vous corrigez puis relancez la création.
- Votre avancement est conservé dans le navigateur : si vous actualisez la page ou quittez l'écran, vous reprenez où vous étiez. **Recommencer avec un autre fichier** efface ce brouillon. Les exemples de modèles spécifiques ne sont pas conservés : joignez-les de nouveau.
- Les demandes créées ont le même état (**À valider DT**) et les mêmes droits que celles déposées une à une.

### Modifier une demande

1. Dans le tableau, cliquez sur **Modifier** sur la ligne de la demande. Seule une demande **À valider DT** se modifie : dès que la DT l'a validée ou refusée, elle est figée.
2. Le formulaire s'ouvre pré-rempli, avec les mêmes deux étapes qu'au dépôt. Modifiez les
   informations souhaitées.
3. Pour un modèle spécifique, l'exemple déjà joint est rappelé sous le champ fichier : il est
   conservé si vous ne choisissez pas de nouveau fichier, et remplacé si vous en choisissez un. Si
   vous passez à un modèle standard, l'exemple joint est retiré.
4. Cliquez sur **Enregistrer les modifications**. Vous revenez à la liste des demandes.

Les contrôles sont les mêmes qu'au dépôt : en particulier, la date souhaitée ne peut pas être passée
au moment de l'enregistrement et doit être antérieure à la date d'ouverture ; elle n'est pas
recalculée en modification. L'état de la demande, son auteur et sa date de dépôt ne changent pas.

### Imprimer une demande

Cliquez sur l'icône **Imprimer la demande (PDF)** sur la ligne de la demande (ou sur **Imprimer** sur sa carte du Kanban), à n'importe quel état : G-Banque télécharge un formulaire détaillé en PDF, à l'en-tête de Staport, avec deux cadres **Direction technique (DT)** et **Direction financière (DAF)**. Une validation déjà faite y apparaît comme un cachet « Validée électroniquement par … le … à … » ; une validation attendue indique « En attente » ; un refus montre son auteur, sa date et son motif. Ce document est **interne** : il n'est jamais envoyé à la banque. Imprimer ne change rien à la demande.

### Imprimer plusieurs demandes dans un seul PDF

1. Dans le **Tableau** ou dans le **Kanban**, cochez les demandes à inclure, **quel que soit leur état** (la case en tête de colonne coche toute la page ou toute la colonne ; votre sélection est conservée quand vous changez de page).
2. Une barre apparaît en bas : elle indique le nombre de demandes sélectionnées. **Tout désélectionner** vide la sélection.
3. Cliquez sur **Imprimer (PDF)** : G-Banque télécharge un PDF unique avec le tableau des demandes (référence, numéro, objet et ville, nature, montant, date d'ouverture, date souhaitée, mode de dépôt, banque, validation DT, validation DAF), le total et, s'il y en a, les motifs de refus. Votre sélection reste cochée.

Vous pouvez inclure 50 demandes au maximum. Après un import Excel, l'écran de fin propose **Télécharger le PDF de toutes les demandes**.

### Valider ou refuser une demande (Direction technique)

Ces actions sont réservées au **directeur du département Marchés** (Direction technique) et à l'administrateur système. Elles ne concernent que les demandes **À valider DT**.

**L'écran « À valider ».** En haut de la liste, cliquez sur **À valider** (le chiffre indique combien de demandes attendent votre décision). Il présente les demandes « À valider DT », l'ouverture la plus proche en premier, avec le maître d'ouvrage, la nature, le mode de dépôt, le modèle, le montant et la date souhaitée.

- Sur une ligne, les icônes permettent d'**Imprimer**, de **Valider** ou de **Refuser** cette demande.
- Pour en traiter plusieurs, cochez-les (la case en tête de tableau les coche toutes). La barre du bas indique leur nombre et leur montant total, puis propose **Imprimer (PDF)**, **Refuser** et **Valider**.
- Chaque validation demande une confirmation. Les demandes traitées quittent l'écran.
- Au-delà de 50 demandes en attente, les 50 plus urgentes sont affichées ; les suivantes apparaissent après vos décisions.
- « Rien à valider » signifie qu'aucune demande ne vous attend ; si le chargement échoue, cliquez sur **Réessayer**.
- **← Demandes de caution**, en haut, ramène à la liste.

Les mêmes actions restent disponibles depuis la liste :

- **Une demande** : sur sa ligne, cliquez sur l'icône **Valider (DT)** (coche verte), puis confirmez ; ou sur **Refuser (DT)** (croix rouge).
- **Plusieurs demandes** : cochez-les (toutes doivent être « À valider DT »), puis cliquez dans la barre du bas sur **Valider (DT)** et confirmez, ou sur **Refuser**. Si votre sélection mêle plusieurs états, la barre ne propose que **Imprimer (PDF)**.

Une demande validée passe à **À valider DAF** : la Direction financière la reprend. Pour un refus, saisissez le **motif** (obligatoire, 500 caractères au plus), puis cliquez sur **Refuser** : la demande passe à **Refusée**, c'est **définitif** ; Marchés devra déposer une nouvelle demande si besoin. Un refus groupé applique le même motif à chaque demande cochée.

Si une des demandes a été validée ou refusée entre-temps (par un collègue), G-Banque refuse l'action entière avec le message « Ces demandes ne sont plus « À valider DT » : DC-… Rechargez la liste ; rien n'a été enregistré. ».

### Suite du circuit

Après la DT, la **Direction financière** choisit la banque de chaque caution et valide (ou refuse) : voir le guide Finance. Une demande validée par la DAF passe ensuite à :

- **À récupérer par secrétariat** (dépôt physique) : le secrétariat remet la demande au coursier, qui la dépose à la banque ;
- **À déposer sur le portail** (dépôt électronique) : Marchés dépose la demande sur le portail des marchés publics.

### Demande à remplir à la main (CIH)

Quand la DAF choisit une banque qui refuse les demandes préremplies (aujourd'hui **CIH**) pour une demande au **modèle standard**, la liste et le Kanban affichent **« À remplir à la main »**. Avec un modèle spécifique, rien ne change.
1. Ouvrez la fiche de la demande (clic sur la ligne ou la carte), état **À récupérer par secrétariat** ou **À déposer sur le portail** : le bloc **Demande … à remplir à la main** apparaît.
2. Cliquez sur **Formulaire vierge** (le formulaire de la banque, non prérempli) et sur **Fiche de remplissage** (les informations à recopier), imprimez-les.
3. Remplissez le formulaire à la main, faites-le signer, scannez-le.
4. Cliquez sur **Joindre la demande signée** et choisissez le fichier (un seul, PDF ou Word, 10 Mo au plus). La fiche affiche le fichier, qui l'a joint, son département et la date ; la liste affiche **« Demande signée jointe »**.
5. Tant que le courrier n'est pas envoyé, **Remplacer** ou **Retirer** le scan ; ensuite il est figé (seul **Télécharger** reste).
Messages courants : « Joignez d'abord la demande … signée avant d'envoyer le courrier » (côté Finance), « Le fichier dépasse 10 Mo », format non accepté (seuls .pdf, .doc, .docx). Marchés, Finance et l'administrateur ont les mêmes droits ici.

### Supprimer une demande

Seul l'administrateur système voit le bouton **Supprimer**. Une confirmation est demandée ; la
suppression est définitive.

### Limites actuelles

Le suivi s'arrête à « À récupérer par secrétariat » et « À déposer sur le portail » : la remise au
coursier, le dépôt sur le portail et la réception de la caution ne se notent pas encore dans
G-Banque. La demande interne ne crée pas à elle seule une caution bancaire dans la liste des cautions.

## Paramètres des cautions

*Accès : sidebar → Les Cautions → Paramètres*

Cette page réunit les réglages du domaine Caution en quatre onglets ; cliquez sur un onglet pour l'afficher (le premier s'ouvre par défaut). Hormis les modèles standards, tout y est en **lecture seule** (mention « Lecture seule : modifiable par l'administrateur système ») ; pour un changement, adressez-vous à l'administrateur système.

- **Délai et jours fériés** : le **délai avant l'ouverture** (nombre de jours ouvrés retiré de la date d'ouverture pour proposer la date souhaitée ; samedis, dimanches et jours fériés exclus) ; les **jours non ouvrés** de l'année en cours ou de l'année suivante (boutons d'année en haut de la section), enregistrés automatiquement chaque 1er janvier : une ligne indique la date d'enregistrement, le nombre de samedis et dimanches et le nombre de jours fériés, puis le tableau des jours fériés (fêtes civiles « Automatique », fêtes religieuses « Estimée » d'après le calendrier hégirien ou « Confirmée » par l'administrateur, jours « Ajouté » ; un jour férié qui tombe un samedi ou un dimanche est grisé, avec une icône **i** expliquant qu'il n'est pas reporté) ; les **fêtes de chaque année** avec leur nombre de jours et si elles sont appliquées. Quand l'administrateur modifie les jours fériés, la date souhaitée de vos demandes « À valider DT » dont l’ouverture est à venir est recalculée automatiquement, même si vous l’aviez saisie vous-même ; une demande déjà validée (ou refusée) par la DT garde sa date.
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
