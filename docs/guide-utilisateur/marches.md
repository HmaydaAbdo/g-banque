# Guide utilisateur — Département Marchés

> Le département Marchés partage avec Finance le module **Cautions** : demandes de caution, liste des
> cautions et modèles standards des banques. Les écrans des commissions et de la TVA sur cautions
> restent réservés à Finance.

## Accès requis

Votre compte doit être rattaché au département `MARCHES`, avec le rôle **Membre** ou **Directeur**.
L'administrateur système conserve son accès transversal.

Après connexion, ouvrez **Les Cautions** dans le menu latéral. Ce groupe contient :

| Sous-élément | Ce que vous y faites |
|---|---|
| **Demandes de caution** | Consulter, déposer, modifier et imprimer les demandes internes |
| **Liste des cautions** | Consulter, créer, modifier, clôturer et exporter les cautions (fonctionnement décrit dans le guide Finance, section Module Caution) |
| **Modèles standards** | Consulter, ajouter, modifier et télécharger le modèle de caution de chaque banque |

Les sous-éléments **Commissions sur cautions** et **TVA sur cautions** n'apparaissent pas pour le
département Marchés.

## Demandes de caution

### Consulter les demandes

L'écran **Demandes de caution** propose deux vues :

- **Tableau** : numéro, numéro et objet de l'appel d'offres ou du marché, nature, montant de la caution, date souhaitée,
  état et actions. Le champ **Rechercher** filtre sur le numéro, l'objet ou le nom du marché ou le maître
  d'ouvrage ; la liste **État** filtre par état.
- **Kanban** : les demandes regroupées par état. Cliquer sur une carte ouvre le tableau filtré sur
  cet état. Les cartes ne peuvent pas être déplacées.

Le KPI en haut de l'écran indique le nombre de demandes **À signer DT**.

### Déposer une demande

1. Dans l'écran **Demandes de caution**, cliquez sur **Nouvelle demande** (en haut à droite).
2. Dans l'étape **Nature & marché**, choisissez la nature de la caution : provisoire, définitive,
   restitution d'avance ou retenue de garantie. Le formulaire s'adapte automatiquement :
   - **Caution provisoire** (appel d'offres) : saisissez manuellement le numéro de l'appel
     d'offres, sa **date d'ouverture** (date limite d'acceptation des candidatures), son objet,
     son budget, la ville d'exécution et le maître d'ouvrage ;
   - **Autre nature** (marché déjà acquis) : sélectionnez un marché actif, dont les données sont
     reprises automatiquement ; indiquez la ville d'exécution.
   Si vous changez de nature en cours de saisie, la saisie du marché est effacée.
3. Cliquez sur **Continuer**.
4. Dans **Caution & modèle**, saisissez le montant de la caution et la date à laquelle vous
   souhaitez la recevoir (aujourd'hui ou une date future). Pour un appel d'offres, cette date est
   proposée automatiquement 2 jours avant la date d'ouverture ; vous pouvez la modifier.
5. Indiquez si la banque utilisera son modèle standard ou un modèle spécifique. Pour un modèle
   spécifique, joignez l'exemple. La banque émettrice n'est pas choisie à cette étape ; le DF la
   choisira ultérieurement.
6. Cliquez sur **Déposer la demande**. G-Banque l'enregistre à l'état **À signer DT** et ouvre le
   formulaire imprimable.
7. Imprimez le formulaire pour obtenir la signature DT. Le document comporte aussi un emplacement de
   signature DF et un champ banque à compléter pendant l'étape Finance.

Tous les champs sont obligatoires (la date d'ouverture ne concerne que les appels d'offres). Les montants doivent être supérieurs à zéro. Si une valeur manque
ou n'est pas valide, le formulaire signale l'information à corriger et la demande n'est pas déposée.

### Modifier une demande

1. Dans le tableau, cliquez sur **Modifier** sur la ligne de la demande.
2. Le formulaire s'ouvre pré-rempli, avec les mêmes deux étapes qu'au dépôt. Modifiez les
   informations souhaitées.
3. Pour un modèle spécifique, l'exemple déjà joint est rappelé sous le champ fichier : il est
   conservé si vous ne choisissez pas de nouveau fichier, et remplacé si vous en choisissez un. Si
   vous passez à un modèle standard, l'exemple joint est retiré.
4. Cliquez sur **Enregistrer les modifications**. Vous revenez à la liste des demandes.

Les contrôles sont les mêmes qu'au dépôt : en particulier, la date souhaitée ne peut pas être passée
au moment de l'enregistrement. L'état de la demande, son auteur et sa date de dépôt ne changent pas.

### Imprimer une demande

Cliquez sur **Imprimer** sur la ligne de la demande pour rouvrir le formulaire imprimable.

### Supprimer une demande

Seul l'administrateur système voit le bouton **Supprimer**. Une confirmation est demandée ; la
suppression est définitive.

### Limites de cette étape

Le dépôt ne fait pas encore le téléversement du scan signé. Après signature DT, l'étape suivante
permettra de rattacher le scan à cette demande ; Finance traitera ensuite la demande, DF choisira la
banque et signera, puis Finance importera le scan final pour faire évoluer l'état vers **Prête pour
émission**. La demande interne ne crée pas à elle seule une caution bancaire dans la liste des cautions.

## Modèles standards des banques

Chaque banque peut avoir **un seul** modèle standard de caution.

### Consulter les modèles

L'écran **Modèles standards** liste les modèles enregistrés : banque, nom du fichier et date
d'enregistrement. Cliquez sur **Télécharger** pour ouvrir le fichier d'un modèle.

### Ajouter un modèle

1. Cliquez sur **Ajouter un modèle** (en haut à droite de la liste).
2. Choisissez la banque : seules les banques qui n'ont pas encore de modèle sont proposées. Si toutes
   les banques en ont déjà un, un message vous invite à modifier le modèle existant.
3. Sélectionnez le fichier transmis par la banque.
4. Cliquez sur **Enregistrer le modèle**. Vous revenez à la liste.

La banque et le fichier sont obligatoires.

### Modifier un modèle

1. Cliquez sur **Modifier** sur la ligne du modèle.
2. Vous pouvez changer la banque (seules les banques sans autre modèle sont proposées) et/ou
   choisir un nouveau fichier. Le fichier actuel est rappelé sous le champ : sans nouveau fichier,
   il est conservé.
3. Cliquez sur **Enregistrer les modifications**.

Message d'erreur possible : « Un modèle standard existe déjà pour cette banque » — la banque choisie
a reçu un modèle entre-temps ; choisissez-en une autre ou modifiez le modèle existant.

### Supprimer un modèle

Seul l'administrateur système voit le bouton **Supprimer**. Une confirmation est demandée ; la
suppression est définitive.
