# Chantier — Agios unifiés (calculé vs facturé)

> Plan de travail du module Agios. Écrit le 09/10/2026 pour une **session dédiée** : ce fichier doit suffire
> pour reprendre sans l'historique de la session qui l'a produit. Les décisions déjà prises par HMAYDA sont
> marquées **[DÉCIDÉ]**, celles qui restent à trancher **[À TRANCHER]**. La reprise T4/2025 a été préparée
> le 26/10/2026 dans V22. La sauvegarde du 13/11/2026 confirme son application ainsi que celle de V23.

## Escompte LCN — décisions du 16/11/2026

Un agios est créé par LCN escomptée lors de son rapprochement. Il est lié à la LCN ; le taux de la ligne est conservé au moment initial. Le calcul HT couvre date de valeur et échéance incluses, sur 360 jours. Avant facturation, le montant affiché et les encours sont HT. À la validation de l'agios, l'utilisateur saisit le facturé TTC et la TVA de la transaction : le taux choisi sert aussi au calcul TTC théorique ; si la TVA est saisie par montant, un taux distinct est demandé pour le calcul. L'écart compare les deux TTC.

Une modification de la transaction LCN recalcule l'agios avec son taux initial et, si facturé, conserve le facturé et le taux TVA du calcul. L'annulation LCN supprime l'agios seulement s'il n'est pas facturé ; sinon un message demande d'annuler d'abord la transaction d'agios. Ligne/taux absents et date de valeur après échéance bloquent avec un message dédié. Les agios liés ne sont pas modifiables ou supprimables directement. Le traitement est transactionnel.

LCN 27520 : reprise de l'agios 13 existant, transaction 827 conservée. Référence validée : 640 200 DH, 5,20 %, 55 jours, 5 086,03 DH HT et 5 594,63 DH TTC au taux théorique de 10 %, facturé 5 600,13 DH. Le 10 % n'est pas une valeur imposée aux autres opérations. La ligne 32 a été confirmée pour ce cas ; ses dates enregistrées restent inchangées.

Modification de la TVA de la transaction d'un agios d'escompte déjà rapproché : le calcul théorique TTC est recalculé avec le nouveau taux ; en saisie par montant, le taux théorique est demandé (uniquement si la TVA change). **[DÉCIDÉ]** 16/11/2026, implémenté.

**ID 14 — confirmé, 16/11/2026.** SAHAM, LCN 27521 (618 300 DH, ligne 32 à 5,20 %, 60 jours inclusifs, week-ends non traités) : calculé 5 894,46 DH TTC (HT 5 358,60 + TVA théorique 10 %), facturé 6 096,44 DH, transaction 828, rapprochement 13. V31.

**ID 15 — confirmé Finance, 16/11/2026.** BMCI, factoring février 2026 : calculé 143 408,06 DH (période calculée 70), facturé 144 590,56 DH, écart +1 182,50 DH (Réclamation), transaction 988, rapprochement 18. V32.

**ID 16 — confirmé Finance, 16/11/2026.** AWB, facilité de caisse T4 2025 (« INTERET DEBITEURS ») : calculé communiqué par Finance 88 965,61 DH, facturé 85 784,02 DH, écart −3 181,59 DH (Bénéfique), sans détail journalier 2025, transaction 63 (TVA 0), rapprochement 2. V34.

**ID 17 — confirmé Finance, 16/11/2026.** BMCI, facilité de caisse T1 2026 (calcul 2, 25 jours de découvert) : calculé 11 670,07 DH, facturé 11 670,08 DH, écart +0,01 DH (Réclamation, arrondi de TVA), transaction 1719, rapprochement 31. Libellé et observation de l'agios et de sa transaction rendus explicites. Détail journalier rattaché à l'agios, période calculée 2 supprimée. V35.

**ID 18 — ventilé, 16/11/2026.** AWB, remise à l'escompte du 10/03/2026 (rapprochement 16) : un débit de 6 644,93 DH (TVA 604,08) couvre deux LCN, ventilé en un agios par LCN. L'agios 18 et la transaction 1118 restent pour la LCN 9637783 (480 900 DH, 50 jours : HT 3 840,52, calculé = facturé 4 224,57 DH) ; un nouvel agios et une nouvelle transaction portent la LCN 9637779 (430 500,20 DH, 32 jours : HT 2 200,33, calculé = facturé 2 420,36 DH). Ligne 7 à 5,75 %, TVA 10 %, écart 0,00 pour chacun. V36.

**ID 19 — confirmé Finance, 16/11/2026.** SAHAM, escompte de la LCN 9164197 (500 000 DH, ligne 32 à 5,20 %, 15 jours inclusifs) : calculé 1 191,66 DH (HT 1 083,33 + TVA théorique 10 %), facturé 1 197,16 DH, écart +5,50 DH (Réclamation), transaction 1152, rapprochement 19. V37. Libellés des agios d'escompte au format « Agios escompte LCN n° X – Banque » (agios 13, 14, 18, 19 et agios créés par le moteur), observation avec montant et période.

**ID 20 — confirmé Finance, 16/11/2026.** CDM, escompte de la LCN BA9164194 (653 700 DH, ligne 13 à 5,50 %, 33 jours inclusifs du 18/03 au 19/04/2026) : calculé 3 625,31 DH (HT 3 295,74 + TVA théorique 10 %), facturé 3 845,03 DH (équivalent à 35 jours), écart +219,72 DH (Réclamation), transaction 2212, rapprochement 32. V38.

**ID 21 — fusionné avec l'ID 23, 16/11/2026.** CIH, préfinancement T1 2026 (calcul 83 : Boulmane / Barrage 98 338,50 + Stade Marrakech 2 785,48 = 101 123,98 DH). Règle HMAYDA : un agios par type et par période. Les agios 21 (98 339,16) et 23 (3 442,48), débités le 30/03/2026 (rapprochement 22), sont fusionnés dans l'agios 21 : facturé 101 781,64 DH, calculé 101 123,98 DH, écart +657,66 DH (Réclamation). Transactions 1591 et 1590 fusionnées dans la 1591 (TVA 9 252,87) ; agios 23 et transaction 1590 supprimés ; détail journalier rattaché à l'agios 21, période 83 supprimée. V39. Restent pour CIH T1 2026 : agios 24 (droits constatés Tinghir, calcul 68) et 25 (facilité de caisse, calcul 6).

**ID 22 / 109 / 10 — préfinancement BMCI par remboursement, 17/11/2026 (V40).** Règle Finance : chez BMCI, les agios de préfinancement sont générés à l'arrivée de chaque remboursement, jour du remboursement inclus. Jours = date du remboursement − date de la dernière opération payée du marché (jour de départ exclu). Reprise : agios 10 (remboursement du 29/01, 41 jours depuis le remboursement du 19/12/2025, calculé 37 633,43 / facturé 39 469,20, écart +1 835,77), 109 (18/02, 20 jours, 13 376,43 / 13 376,45, +0,02), 22 (16/03, 26 jours, 8 950,87 / 8 950,86, −0,01), tous du T1 2026 par date de remboursement. Architecture : mode de facturation porté par la banque (`banque.mode_agios_prefinancement`), Strategy par mode (`PrefinancementAgiosStrategie` : `TRIMESTRIEL` / `PAR_REMBOURSEMENT`, registre `PrefinancementAgiosStrategies`), taux résolu par `PrefinancementTauxResolver` partagé ; l'agios individuel d'un remboursement partage le cycle de vie de l'agios d'escompte (`agios.prefinancement_id`, colonne `taux_annuel`, ex-`taux_escompte`). Le calcul trimestriel BMCI (périodes 31, 58, 77 et leur journalier) est supprimé. Les 21 remboursements antérieurs à janvier 2026 n'ont pas d'agios dans G-Banque.

**ID 24 — 17/11/2026 (V41).** CIH, droits constatés T1 2026 (calcul 68 : Tinghir, 4 169 245,14 DH débloqués le 17/03, 5,60 %, 15 jours inclusifs) : calculé 10 701,15 DH (HT 9 728,25 + TVA 972,90), facturé 9 987,66 DH (14 jours), écart −713,49 DH (Bénéfique), transaction 1592, rapprochement 22. Décision HMAYDA : règle de calcul inchangée (jours de déblocage et de remboursement inclus), écart assumé. Les trimestres T2 et T3 2026 de CIH laissent penser que la banque ne compte pas le jour du déblocage ; non appliqué. Libellé « Agios droits constatés CIH – T1 2026 ». Détail journalier du calcul 68 rattaché à l'agios, période 68 supprimée.

**ID 25 — 19/11/2026 (V42).** CIH, facilité de caisse T1 2026 (calcul 6, 90 jours) : calculé 40 111,19 DH (HT 36 464,72 + TVA 3 646,47), facturé 40 111,15 DH, écart −0,04 DH (Bénéfique, arrondi), transaction 1695, rapprochement 22. Détail journalier rattaché à l'agios (visible dans la liste des agios, l'écran « Agios calcul » étant appelé à disparaître), période 6 supprimée. Libellé « Agios facilité de caisse CIH – T1 2026 ».

**ID 26 — 19/11/2026 (V43).** BMCI, factoring mars 2026 (calcul 29, 31 jours, 5,50 %) : calculé 215 202,37 DH (HT 195 638,51 + TVA 19 563,86), facturé 208 449,22 DH, écart −6 753,15 DH (Bénéfique), transaction 1752, rapprochement 31. Calcul recontrôlé à la main sur les opérations payées : HT identique. L'écart avec la banque équivaut exactement à deux jours du remboursement du 18/03 (20 091 986,21 DH à 5,5 %) : la banque semble l'avoir pris en compte deux jours plus tôt (hypothèse non vérifiée sur relevé). Dates enregistrées conservées ; règle de calcul inchangée. Libellés des agios 12, 15 et 26 alignés (« Agios factoring BMCI – <mois> 2026 »). Les tests de migration V42/V43 sont laissés au pipeline (V42 vérifiée localement, V43 non exécutée).

**ID 27 — 19/11/2026 (V44).** AWB, facilité de caisse T1 2026 (calcul 1, 90 jours, taux 6,90 % de la ligne 1) : calculé 122 647,28 DH (HT 111 497,45 + TVA 11 149,83), facturé 118 207,17 DH, écart −4 440,11 DH (Bénéfique), transaction 1787, rapprochement 25. Le facturé correspond à un taux de 6,65 % (T2 : 71 696,43 calculé contre 71 696,44 facturé, T1 à 3,63 DH près) ; le taux de la ligne reste 6,90 % (à faire vérifier par Finance). Les agios 28 à 32 (718,98 et 4 × 110,00, frais fixes du même arrêté) restent à traiter. Libellé « Agios facilité de caisse AWB – T1 2026 ». Test V44 laissé au pipeline.

**Frais fixes d'agios — décision HMAYDA 19/11/2026 (option A, groupe par groupe).** Les lignes d'« agios » sans calcul (frais fixes) sont des frais bancaires, pas des agios : reclassement groupe par groupe, validé par HMAYDA, en touchant la config, les lignes déjà générées et leurs transactions. G1 (V45) : forfaits d'arrêté de compte AWB, 4 × 110,00 DH en T1 (agios 29 à 32, rapprochement 25) et en T2 2026 (agios 69 à 72, rapprochement 51), repris en frais bancaires « Frais arrêté de compte AWB – T1/T2 2026 » ; transactions, TVA historique (10,00 en T1, 0,00 en T2) et totaux des rapprochements inchangés. Groupes G2 à G7, vérifiés sur la base le 22/11/2026 (migrations jusqu'à V92) : plus aucun n'est ouvert, ce ne sont pas des frais bancaires. G2 AWB 718,98 = agios 28, complément de 27 (V46) ; G3 AWB 678,27 = agios 93 fusionné dans 92 (V77, facturé 72 599,78 = 71 921,51 + 678,27) ; G4 CIH 1 502,81 × 2 = agios 55 et 87, compléments de 56 et 88 (V62, V75) ; G6 CDM 5,34 = agios 49, complément de 48 (V57) ; G7 SAHAM 6,41 = agios 38, complément de 37 (V52). G5 BMCE 1 711,64 n'est pas un complément : c'est le facturé de l'agios 46, droit constaté T1 2026 (V54, calculé 33 425,14, écart −31 713,50 conservé, décision HMAYDA 20/11/2026) ; à rapprocher avec l'agios 45 (préfinancement BMCE T1, facturé 90 812,24 pour 47 348,10 calculé, écart +43 464,14) contre le relevé BMCE du 10/04/2026 pour savoir si l'écart est réel ou une imputation entre types. **Génération dynamique (validée, non codée)** : à chaque fin de trimestre, pour AWB, un frais de 110,00 DH par type d'agios (facilité de caisse, droits constatés, préfinancement, factoring) qui existe dans `agios` pour la période ; l'escompte LCN est exclu ; libellé porteur du type et de la période. Elle suppose que le moteur de calcul alimente `agios` pour les périodes en cours (étape 2 du plan). **Précisions du 19/11/2026 (HMAYDA)** : le générateur sera codé après la fusion, quand les périodes en cours passeront de « Agios calcul » à la liste des agios ; un agios à zéro ou inexistant pour un type et une période est ignoré (aucun frais) ; le factoring est retiré de ce concept (types retenus : facilité de caisse, droits constatés, préfinancement) ; l'anti-doublon repose sur le libellé (type + période).

**ID 28 — 19/11/2026 (V46, complément d'agios).** AWB, 718,98 DH débités le 08/04/2026 (transaction 1788, rapprochement 25) : complément que la banque a débité après revérification de son calcul de la facilité de caisse T1 2026. Décision HMAYDA (option 1) : le module respecte le débit réel de la banque, donc le complément reste une ligne à part (sa propre transaction) rattachée à l'agios principal par `agios.agios_principal_id`. Seul le principal porte le calculé ; le facturé du groupe est la somme des facturés ; écart du principal = (facturé + compléments) − calculé, soit −3 721,13 DH pour l'agios 27. La règle « un agios par type et par période » devient « un principal par type et période, plus ses compléments ». Le calcul nocturne ignore les compléments. À trancher plus tard : le 678,27 de l'agios 93 (T3) est-il un complément ? et l'agios 23 de CIH (V39) doit-il être séparé de l'agios 21 ? Frontend : liste uniquement (build frontend non exécuté localement, `node_modules` absents du worktree).

**ID 33 — 19/11/2026 (V47).** CDM, facilité de caisse T2 2026, 16 782,98 DH débités le 02/07/2026 (transaction 3678, rapprochement 49). Calculé du moteur repris : 16 781,77 DH (HT 15 256,09 + TVA 1 525,68, 48 jours à 5,75 %), écart +1,21 DH (Réclamation). La TVA de la transaction reste à 0,00 (décision HMAYDA). Le détail journalier (91 lignes) est rattaché à l'agios 33, la période calculée 9 est supprimée. Libellé « Agios facilité de caisse CDM – T2 2026 ». Validé sur copie de la base locale.

**ID 34 — 19/11/2026 (V48).** CDM, préfinancement T1 2026, 59 562,29 DH débités le 01/04/2026 (transaction 1798, rapprochement 32). Calculé du moteur repris : 59 731,76 DH (HT 54 301,48 + TVA 5 430,28, encours 4 039 152,22 puis 3 460 971,66 à 5,50 %), facturé 59 562,29, écart −169,47 DH (Bénéfique), cause non identifiée. TVA de la transaction conservée (5 414,75). 180 lignes journalières rattachées à l'agios 34, période calculée 79 (encore ouverte) supprimée. Libellé « Agios préfinancement CDM – T1 2026 ». Validé sur copie de la base locale.

**ID 35 — 19/11/2026 (V49, BP T1 2026, ventilation).** Le débit unique « intérêts débiteurs » de BP (79 674,99 DH, 01/04/2026, transaction 1834, rapprochement 27) est ventilé sur décision HMAYDA : facilité de caisse 11 334,08 (calcul 5, agios 35 conservé), droit constaté 3 119,87 (calcul 67, nouvel agios), préfinancement 48 024,60 (calcul 82, nouvel agios), calculé = facturé (écart 0) ; le reste, 17 196,44 DH, est une commission sur caution (commission manuelle sans caution individuelle, comme au T4 2025). TVA 10 % extraite par composante, reliquat sur la commission : débit (79 674,99) et TVA (7 243,18) du rapprochement 27 inchangés. Détail journalier rattaché à chaque agios, périodes 5, 67 et 82 supprimées. Répond à la question ouverte n° 1 pour le T1 2026. Validé sur copie de la base locale.

**ID 36 — 20/11/2026 (V50).** SAHAM Bank, préfinancement T1 2026, 63 448,83 DH débités le 31/03/2026, valeur 01/04 (transaction 1876, rapprochement 28). Calculé du moteur repris : 63 449,10 DH (HT 57 681,00 + TVA 5 768,10, encours constant 4 909 000 à 4,70 % sur 90 jours), facturé 63 448,83, écart −0,27 DH (Bénéfique), dû à l'arrondi journalier du moteur (HT sans arrondi = 57 680,75 = HT de la banque). TVA de la transaction conservée (5 768,08). 90 lignes journalières rattachées à l'agios 36, période calculée 80 (encore ouverte) supprimée. Libellé « Agios préfinancement SAHAM – T1 2026 ». Validé sur copie de la base locale. Restent pour SAHAM T1 : agios 37 (facilité de caisse, calcul 4) et 38 (6,41 DH).

**ID 37 — 20/11/2026 (V51).** SAHAM Bank, facilité de caisse T1 2026, 18 046,36 DH débités le 31/03/2026, valeur 01/04 (transaction 1877, rapprochement 28). Calculé du moteur repris : 18 047,48 DH (HT 16 406,72 + TVA 1 640,76), facturé 18 046,36, écart −1,12 DH (Bénéfique), montants confirmés par HMAYDA. TVA de la transaction conservée (1 640,58). Détail journalier rattaché à l'agios 37, période calculée 4 (clôturée) supprimée. Libellé « Agios facilité de caisse SAHAM – T1 2026 ». Migration et test écrits sans exécution ni validation sur copie (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre) ; la CI exécutera le test.

**ID 38 — 20/11/2026 (V52, complément de l'agios 37).** SAHAM Bank, 6,41 DH débités le 31/03/2026, valeur 01/04 (transaction 1878, rapprochement 28), même libellé que l'agios 37 : aucun calcul du moteur ne l'explique. Décision HMAYDA : complément (option 1 de l'analyse, pas de reclassement en frais bancaire), rattaché à l'agios principal 37 (facilité de caisse T1 2026, rattachement déduit du libellé identique, à corriger si Finance indique le préfinancement). Facturé du groupe 18 052,77 DH, calculé 18 047,48, écart +5,29 DH (Réclamation). Transaction et TVA (0,58) conservées. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 45 et 46 — 20/11/2026 (V53, V54, BMCE T1 2026).** Les deux lignes « AGIOS 1 ER TRIMESTRE » de BMCE, débitées le 10/04/2026 (valeur 01/04, rapprochement 30), sont deux agios de types différents, sans ventilation : décision HMAYDA, l'agios 45 est le préfinancement et l'agios 46 est le droit constaté, avec écart conservé. Agios 45 (V53, transaction 2066, TVA 8 255,66) : facturé 90 812,24 DH, calculé 47 348,10 (calcul 76, encours 3 550 000 à 4,85 %), écart +43 464,14 DH (Réclamation). Agios 46 (V54, transaction 2065, TVA 155,60) : facturé 1 711,64 DH, calculé 33 425,14 (calcul 65, du 24/02 au 31/03), écart −31 713,50 DH (Bénéfique). Cumul des deux : +11 750,64 DH par rapport au calculé, cause non établie, à faire vérifier par Finance avec l'avis BMCE. Détail journalier rattaché à chaque agios, périodes 65 et 76 supprimées. Migrations et tests écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 47 — 20/11/2026 (V55, CDM T2 2026).** CDM, droit constaté T2 2026, 7 863,65 DH débités le 02/07/2026, valeur 01/07 (transaction 3679, rapprochement 49), libellé « AGIOS AU 30/06/2026 » comme l'agios 57. Décision HMAYDA : c'est le droit constaté. Calculé 5 242,44 DH (calcul 23 : 6 jours du 25/06 au 30/06, encours 4 973 056,42 à 5,75 %), facturé 7 863,65, écart +2 621,21 DH (Réclamation) conservé (le facturé vaut 1,5 fois le calculé à 0,01 près, cause non établie). TVA de la transaction conservée à 0,00 (comme l'agios 33). Détail journalier rattaché à l'agios 47, période 23 (clôturée) supprimée. L'agios 57 (47 022,83, préfinancement T2, calcul 14) reste à traiter. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 48 — 20/11/2026 (V56, CDM T1 2026).** CDM, facilité de caisse T1 2026, 19 941,28 DH débités le 01/04/2026 (transaction 2190, rapprochement 32), libellé « AGIOS ET FRAIS AU 31/03/2026 » comme l'agios 49. Décision HMAYDA : c'est la facilité de caisse. Calculé 20 174,18 DH (calcul 3 : 90 jours à 5,75 %, solde débiteur variable), facturé 19 941,28, écart −232,90 DH (Bénéfique) conservé, cause non établie. TVA de la transaction conservée (1 812,84). Détail journalier rattaché à l'agios 48, période 3 (clôturée) supprimée. L'agios 49 (5,34 DH) reste à traiter. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 49 — 20/11/2026 (V57, complément de l'agios 48).** CDM, 5,34 DH débités le 01/04/2026 (transaction 2191, rapprochement 32), même libellé « AGIOS ET FRAIS AU 31/03/2026 » que l'agios 48 : aucun calcul du moteur ne l'explique. Décision HMAYDA : complément de la facilité de caisse, rattaché à l'agios principal 48 (comme l'agios 38 pour SAHAM). Facturé du groupe 19 946,62 DH, calculé 20 174,18, écart −227,56 DH (Bénéfique). Transaction et TVA (0,49) conservées. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 50 — 20/11/2026 (V58, BMCI factoring avril 2026).** BMCI, « AGIOS / MOBILISATION FACTORING », 237 600,20 DH débités le 05/05/2026, valeur 04/05 (transaction 2443, rapprochement 37). Décision HMAYDA : c'est le factoring d'avril. Calculé 237 600,21 DH (calcul 71, HT 216 000,18 + TVA 21 600,03), facturé 237 600,20, écart −0,01 DH (Bénéfique) conservé. TVA de la transaction conservée (21 600,02). Détail journalier rattaché à l'agios 50, période 71 supprimée. Libellé « Agios factoring BMCI – avril 2026 », mensuel, période 4. Détail journalier non recalculé jour par jour pour cet agios. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 51 — 20/11/2026 (V59, BMCI factoring mai 2026).** BMCI, « AGIOS UTILISATION LIGNE ASMN FACTORING MOIS 05/2026 », 339 176,01 DH débités le 02/06/2026, valeur 01/06 (transaction 3087, rapprochement 40). Décision HMAYDA : c'est le factoring de mai. Calculé 338 443,26 DH (calcul 72 : 31 jours à 5,50 %, encours 59 661 885,03 puis 85 978 167,02 puis 75 000 000,00 ; HT 307 675,73 + TVA 30 767,53), facturé 339 176,01, écart +732,75 DH (Réclamation) conservé, comparé en TTC car la TVA de la transaction est à 0,00 (conservée). Détail journalier recontrôlé : aucune ligne en désaccord avec la formule. Détail journalier rattaché à l'agios 51, période 72 supprimée. Libellé « Agios factoring BMCI – mai 2026 », mensuel, période 5. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 53 — 20/11/2026 (V60, BMCI facilité de caisse T2 2026).** BMCI, « AGIOS 2 EME TRIMESTRE 2026 », 17 998,22 DH débités le 30/06/2026, valeur 01/07 (transaction 3631, rapprochement 47). Décision HMAYDA : c'est la facilité de caisse. Calculé 17 998,26 DH (calcul 8 : 36 jours de débit à 5,75 %, HT 16 362,03 + TVA 1 636,23), facturé 17 998,22, écart −0,04 DH (Bénéfique) conservé. TVA de la transaction conservée à 0,00. Détail journalier recontrôlé : aucune ligne en désaccord avec la formule. Détail rattaché à l'agios 53, période 8 (clôturée) supprimée. Libellé « Agios facilité de caisse BMCI – T2 2026 ». Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 54 — 20/11/2026 (V61, CIH droit constaté T2 2026).** CIH, « AGIOS 2 TRIMETSRE 2026 », 65 602,80 DH débités le 30/06/2026 (transaction 3663, rapprochement 43). Décision HMAYDA : c'est le droit constaté. Calculé 66 286,35 DH (calcul 27, HT 60 259,91 + TVA 6 026,44), facturé 65 602,80, écart −683,55 DH (Bénéfique) conservé. TVA de la transaction conservée à 0,00. Détail journalier rattaché à l'agios 54, période 27 (clôturée) supprimée. Libellé « Agios droit constaté CIH – T2 2026 ». Restent pour CIH T2 : agios 55 (1 502,81 DH) et 56 (100 524,48 DH, proche du préfinancement calculé 100 918,09) ; la facilité de caisse calculée (48 094,36) n'a pas de ligne. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 55 et 56 — 20/11/2026 (V62, CIH préfinancement T2 2026).** CIH, « AGIOS 2EME TRIMETSRE 2026 », débités le 30/06/2026 (rapprochement 43) : agios 56 = 100 524,48 DH (transaction 3665), agios 55 = 1 502,81 DH (transaction 3664). Décision HMAYDA : les deux sont du préfinancement. L'agios 56 est le principal (calculé 100 918,09 DH, calcul 16 : HT 91 743,47 + TVA 9 174,62 ; détail journalier rattaché, période 16 supprimée) ; l'agios 55 est son complément. Facturé du groupe 102 027,29 DH, écart +1 109,20 DH (Réclamation) conservé, calculé à la lecture. TVA des transactions conservée à 0,00. Reste pour CIH T2 : la facilité de caisse calculée (48 094,36 DH, calcul 12) n'a pas de ligne facturée. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 57 — 20/11/2026 (V63, CDM préfinancement T2 2026).** CDM, « AGIOS AU 30/06/2026 », 47 022,83 DH débités le 02/07/2026, valeur 01/07 (transaction 3680, rapprochement 49). Décision HMAYDA : c'est le préfinancement. Calculé 47 022,84 DH (calcul 14, HT 42 747,96 + TVA 4 274,88), facturé 47 022,83, écart −0,01 DH (Bénéfique) conservé. TVA de la transaction conservée à 0,00. Détail journalier rattaché à l'agios 57, période 14 (clôturée) supprimée. Libellé « Agios préfinancement CDM – T2 2026 ». Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 58 — 20/11/2026 (V64, BP ventilation T2 2026).** BP, « Intérêts débiteurs 2ème trimestre 2026 », débit unique de 106 627,03 DH le 02/07/2026, valeur 30/06 (transaction 3716, rapprochement 52). Décision HMAYDA : montants calculés conservés, facturés ventilés ainsi : facilité de caisse 13 230,26 (calculé 14 777,59, écart −1 547,33), préfinancement 35 723,57 (calculé 115 124,89, écart −79 401,32), droit constaté 24 556,95 (calculé 25 269,26, écart −712,31), le reste 33 116,25 étant la commission sur caution (nouvelle commission manuelle). Agios 58 conservé pour la facilité de caisse ; deux nouveaux agios (préfinancement, droit constaté) ; détail journalier de chaque calcul rattaché à son agios, périodes 11, 15 et 26 supprimées. TVA de la transaction (0,00) conservée : toutes les composantes à 0,00, totaux du rapprochement 52 inchangés. L'agios 114 (complément T2, PREVU, 79 579,50, sans transaction) n'est pas traité ici. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 59 — 20/11/2026 (V65, SAHAM escompte LCN 3274985).** SAHAM BANK, « AGIOS SUR ESCOMPTE LCN°3274985 AWB », 8 903,28 DH débités le 02/07/2026 (transaction 3739, rapprochement 50). Décision HMAYDA : c'est l'escompte de la LCN 3274985 (LCN 384, 500 000 DH, valeur 02/07/2026, échéance 21/10/2026, ligne 60 à 5,20 %, crédit transaction 3758). 112 jours inclusifs : HT 8 088,89 + TVA théorique 10 % 808,89 = calculé 8 897,78 DH, facturé 8 903,28, écart +5,50 DH (Réclamation) conservé, identique à l'écart de l'agios 19. TVA de la transaction conservée à 0,00. Le libellé d'origine portait « AWB » alors que la LCN est chez SAHAM BANK : libellé normalisé « Agios escompte LCN n° 3274985 – SAHAM BANK ». Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 60 et 61 — 20/11/2026 (V66, SAHAM facilité de caisse et préfinancement T2 2026).** SAHAM, « INTERETS DEBITEUR AU 30-06-2026 », deux débits du 30/06/2026, valeur 01/07 (rapprochement 50). Décision HMAYDA : agios 60 = facilité de caisse (33 773,54 DH facturé, transaction 3740, calcul 10 : 33 773,58 TTC, écart −0,04 Bénéfique) ; agios 61 = préfinancement (64 153,82 DH facturé, transaction 3741, calcul 81 encore ouvert : 64 154,09 TTC, écart −0,27 Bénéfique). Écarts conservés, TVA des transactions conservée à 0,00. Détail journalier rattaché à chaque agios, périodes 10 et 81 supprimées. Libellés « Agios facilité de caisse SAHAM – T2 2026 » et « Agios préfinancement SAHAM – T2 2026 ». Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 62 — 20/11/2026 (V67, BMCI factoring juin 2026).** BMCI, « AGIOS FACTORING DU MOIS 06-2026 », 378 124,89 DH débités le 03/07/2026, valeur 02/07 (transaction 3766, rapprochement 47). Décision HMAYDA : c'est le factoring de juin. Calculé 378 124,80 DH (calcul 73 : 30 jours à 5,50 % sur un encours constant de 75 000 000,00 ; HT 343 749,90 + TVA 34 374,90), facturé 378 124,89, écart +0,09 DH (Réclamation) conservé. TVA de la transaction conservée à 0,00. Détail journalier recontrôlé : aucune ligne en désaccord avec la formule. Détail rattaché à l'agios 62, période 73 supprimée. Libellé « Agios factoring BMCI – juin 2026 », mensuel, période 6. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 63 — 20/11/2026 (V68, CIH facilité de caisse T2 2026).** CIH, « AGIOS AU 30-06-2026 », 48 094,26 DH débités le 30/06/2026, valeur 01/07 (transaction 3819, rapprochement 43). Décision HMAYDA : c'est la facilité de caisse. Calculé 48 094,36 DH (calcul 12 : 69 jours de débit, HT 43 722,14 + TVA 4 372,22), facturé 48 094,26, écart −0,10 DH (Bénéfique) conservé. TVA de la transaction conservée à 0,00. Détail rattaché à l'agios 63, période 12 (clôturée) supprimée. Libellé « Agios facilité de caisse CIH – T2 2026 ». Le T2 de CIH est désormais entièrement repris (agios 54, 55, 56, 63). Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 64 et 65 — 20/11/2026 (V69, BMCE droit constaté et préfinancement T2 2026).** BMCE, « AGIOS / 2 EME TRIMESTRE 2026 », deux débits du 10/07/2026, valeur 01/07 (rapprochement 53). Décision HMAYDA : agios 64 = droit constaté (134 403,23 DH facturé, transaction 3921, calcul 24 : 187 638,43 TTC conservé, écart −53 235,20 Bénéfique) ; agios 65 = préfinancement (47 874,22 DH facturé, transaction 3922, calcul 13 : 47 874,19 TTC, écart +0,03 Réclamation). Écarts conservés, TVA des transactions conservée à 0,00. Détail journalier rattaché à chaque agios, périodes 13 et 24 supprimées. Libellés « Agios droit constaté BMCE – T2 2026 » et « Agios préfinancement BMCE – T2 2026 ». Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 66, 67 et 68 — 20/11/2026 (V70, AWB facilité de caisse et droit constaté T2 2026).** AWB, « AGIOS / 2EME TRIMESTRE 2026 », trois débits du 14/07/2026, valeur 01/07 (rapprochement 51). Décision HMAYDA : agios 66 = facilité de caisse (71 696,44 DH facturé, transaction 3960, calcul 7 : 74 391,76 TTC, écart −2 695,32 Bénéfique). Agios 67 (172 795,55) et 68 (29 541,02) = droit constaté, **fusionnés** dans l'agios 67 (facturé 202 336,57, calcul 64 encore ouvert : 193 047,00 TTC, écart +9 289,57 Réclamation) : transactions 3961 et 3962 fusionnées dans la 3961, agios 68 et transaction 3962 supprimés (même précédent que V39, agios 21/23 CIH). Écarts conservés, TVA des transactions conservée à 0,00 ; débit et TVA du rapprochement 51 inchangés (il passe de 3 à 2 lignes d'agios). Détail journalier rattaché à chaque agios, périodes 7 et 64 supprimées. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 82 — 20/11/2026 (V71, BMCI factoring août 2026).** BMCI, « AGIOS UTILISATION LIGNE ASMN FACTORING 08/2026 », 272 441,80 DH débités le 02/09/2026, valeur 01/09 (transaction 5245, rapprochement 62). Décision HMAYDA : c'est le factoring d'août. Calculé 273 581,04 DH (calcul 75 : 31 jours, HT 248 710,11 + TVA 24 870,93), facturé 272 441,80, écart −1 139,24 DH (Bénéfique) conservé. TVA de la transaction conservée à 0,00. Détail rattaché à l'agios 82, période 75 (ouverte) supprimée. Libellé « Agios factoring BMCI – août 2026 », mensuel, période 8. Le factoring de juillet (calcul 74, 311 162,96 TTC) correspond à l'agios 115 « AGIOS SUR MOBILISATION FACTORING » (309 724,83 DH, transaction 4586, rapprochement 59), traité à son rang. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 115 — 20/11/2026 (V72, BMCI factoring juillet 2026).** BMCI, « AGIOS SUR MOBILISATION FACTORING », 309 724,83 DH débités le 04/08/2026, valeur 03/08 (transaction 4586, rapprochement 59). Identifié par HMAYDA comme le factoring de juillet (transaction vérifiée dans l'application). Calculé 311 162,96 DH (calcul 74 : 31 jours, HT 282 875,42 + TVA 28 287,54), facturé 309 724,83, écart −1 438,13 DH (Bénéfique) conservé. TVA de la transaction conservée à 0,00. Détail rattaché à l'agios 115, période 74 (ouverte) supprimée. Libellé « Agios factoring BMCI – juillet 2026 », mensuel, période 7. Traité hors de l'ordre des identifiants à la demande de HMAYDA, juste après l'agios 82. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 83 — 20/11/2026 (V73, CDM remise à l'escompte du 28/09/2026, ventilé).** CDM, « Agios / Escompte LCN », un débit de 9 060,83 DH (valeur 25/09, transaction 5674, rapprochement 63) pour deux LCN escomptées le 28/09 sur la ligne 13 à 5,50 % : 1222397 (368 600,80 DH, échéance 10/12, 74 jours : HT 4 167,24, calculé 4 583,96) et 1222396 (375 200,40 DH, échéance 05/12, 69 jours : HT 3 955,24, calculé 4 350,76). Calculé total 8 934,72, facturé 9 060,83, écart +126,11 DH (Réclamation). Décision HMAYDA : l'écart est divisé sur les deux LCN (+63,06 sur la 1222397, +63,05 sur la 1222396, le centime restant à la première) : facturés 4 647,02 et 4 413,81. Ventilation en un agios par LCN comme l'agios 18 (V36) : agios 83 et transaction 5674 conservés pour la 1222397, nouvel agios et nouvelle transaction pour la 1222396. TVA de la transaction (0,00) conservée ; rapprochement 63 inchangé en débit et TVA. Reste le même cas côté SAHAM (agios 84, rapprochement 61). Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 84 — 20/11/2026 (V74, SAHAM remise à l'escompte du 28/09/2026, ventilé).** SAHAM, « AGIOS / ESCOMPTE LCN », un débit de 9 860,90 DH (valeur 28/09, transaction 5687, rapprochement 61) pour deux LCN escomptées le 28/09 sur la ligne 60 à 5,20 % : 1222398 (380 204,55 DH, échéance 15/12, 79 jours : HT 4 338,56, calculé 4 772,42) et 1222399 (375 954,65 DH, échéance 20/12, 84 jours : HT 4 561,58, calculé 5 017,74). Calculé total 9 790,16, facturé 9 860,90, écart +70,74 DH (Réclamation). Même règle que l'agios 83 (décision HMAYDA) : écart divisé par moitié (35,37 DH chacune), facturés 4 807,79 et 5 053,11. Ventilation en un agios par LCN : agios 84 et transaction 5687 conservés pour la 1222398, nouvel agios et nouvelle transaction pour la 1222399. TVA de la transaction (0,00) conservée ; rapprochement 61 inchangé en débit et TVA. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 86 à 89 — 20/11/2026 (V75, CIH T3 2026).** CIH, « AGIOS / T3 2026 », quatre débits du 30/09/2026 (rapprochement 64, TVA des transactions 0,00 conservée). Décision HMAYDA, écarts conservés : agios 86 = droit constaté (20 081,11 DH facturé, calcul 36 : 20 081,09 TTC, écart +0,02 Réclamation) ; agios 89 = facilité de caisse (39 929,86 DH facturé, valeur 01/10, calcul 22 : 39 929,76 TTC, écart +0,10 Réclamation) ; agios 88 = préfinancement principal (100 524,48 DH, calcul 43 : 102 027,08 TTC) et agios 87 = son complément (1 502,81 DH) — mêmes montants que les agios 56 et 55 du T2 ; facturé du groupe 102 027,29, écart +0,21 Réclamation, calculé à la lecture. Détail journalier rattaché aux agios 86, 88 et 89, périodes 22, 36 et 43 (ouvertes) supprimées. CIH est désormais repris jusqu'au T3. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 90-91 — 20/11/2026 (V76, SAHAM T3 2026).** SAHAM, « AGIOS T3 2026 », deux débits du 30/09/2026 (valeur 01/10, rapprochement 71, TVA des transactions 0,00 conservée). Décision HMAYDA, écarts conservés : agios 90 = préfinancement (64 858,79 DH facturé, calcul 41 : 64 859,08 TTC, écart −0,29 Bénéfique) ; agios 91 = facilité de caisse (17 881,41 DH facturé, calcul 20 : 17 881,44 TTC, écart −0,03 Bénéfique). Détail journalier rattaché aux agios 90 et 91, périodes 20 et 41 (ouvertes) supprimées. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 92 à 95 — 20/11/2026 (V77, AWB T3 2026).** AWB, « AGIOS T3 2026 », quatre débits du 08/10/2026 (valeur 01/10, rapprochement 69, TVA des transactions 0,00 conservée). Décision HMAYDA : ce ne sont pas des compléments, les débits sont fusionnés par type, écarts conservés : facilité de caisse = agios 92 (71 921,51) + agios 93 (678,27) fusionnés dans l'agios 92, facturé 72 599,78 DH, calcul 17 : 74 394,84 TTC, écart −1 795,06 Bénéfique ; droit constaté = agios 94 (112 608,34) + agios 95 (47 725,51) fusionnés dans l'agios 94, facturé 160 333,85 DH, calcul 28 : 160 334,08 TTC, écart −0,23 Bénéfique. Transactions 5991 et 5993 et agios 93 et 95 supprimés (débit et TVA du rapprochement 69 inchangés). Détail journalier rattaché aux agios 92 et 94, périodes 17 et 28 (ouvertes) supprimées. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 97 à 99 — 20/11/2026 (V78, CDM T3 2026).** CDM, « AGIOS T3 2026 », trois débits du 01/10/2026 (valeur 01/10, rapprochement 68, TVA des transactions 0,00 conservée). Décision HMAYDA, écarts conservés : agios 97 = préfinancement (25 353,69 DH facturé, calcul 40 : 25 787,49 TTC, écart −433,80 Bénéfique) ; agios 98 = facilité de caisse (26 831,15, calcul 19 : 27 502,57, écart −671,42 Bénéfique) ; agios 99 = droit constaté (64 839,40, calcul 33 : 66 875,80, écart −2 036,40 Bénéfique). Détail journalier rattaché aux agios 97, 98 et 99, périodes 19, 33 et 40 (ouvertes) supprimées. L'agios 96 n'existe pas. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 100-101 — 20/11/2026 (V79, BMCE T3 2026).** BMCE, « AGIOS T3 2026 », deux débits du 09/10/2026 (valeur 01/10, rapprochement 73). TVA enregistrée sur les transactions conservée telle quelle (1 711,92 et 13 270,51). Décision HMAYDA, écarts conservés : agios 100 = préfinancement (18 831,17 DH facturé, calcul 39 : 20 250,92 TTC, écart −1 419,75 Bénéfique) ; agios 101 = droit constaté (145 975,56, calcul 32 : 151 261,89, écart −5 286,33 Bénéfique). Détail journalier rattaché aux agios 100 et 101, périodes 32 et 39 (ouvertes) supprimées. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 110-111 — 20/11/2026 (V80, BMCI factoring septembre et facilité de caisse T3).** BMCI, rapprochement 74 (clôture provisoire), TVA des transactions 0,00 conservée. Décision HMAYDA, écarts conservés : agios 110 = factoring de septembre 2026 (253 727,96 DH facturé, débité le 02/10, valeur 01/10, calcul 37 : 248 863,63 TTC, écart +4 864,33 Réclamation) ; agios 111 = facilité de caisse du T3 2026 (23 251,29 facturé, débité le 30/09, valeur 01/10, calcul 18 : 23 251,33 TTC, écart −0,04 Bénéfique). Détail journalier rattaché aux agios 110 et 111, périodes 18 et 37 (ouvertes) supprimées. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 120 — 21/11/2026 (V83, BMCI factoring octobre 2026, agios prévu).** Premier agios prévu repris : « AGIOS / MOBILISATION FACTORING DU MOIS 10/2026 », prévu 291 790,35 DH, émis le 02/11/2026, sans transaction ni date de débit. Décision HMAYDA : c'est le factoring d'octobre de BMCI, rattaché au calcul 56 (31 jours, 290 768,74 TTC à ce jour). Principe validé pour tous les agios prévus : l'agios reste PREVU sans facturé, porte son détail journalier et son montant calculé, et le calcul de nuit le recalcule chaque jour jusqu'au rapprochement (aucune évolution du moteur : décision du 16/11/2026). Période 56 supprimée. Les périodes sans agios (BMCI et BP novembre, T4 2026, BP T3 dans l'attente de l'agios 112) ne sont pas créées en agios : question ouverte à la fin du chantier. Migration et test écrits sans exécution (consigne HMAYDA : ne rien tester jusqu'à nouvel ordre).

**ID 121 — 21/11/2026 (V84, AWB escompte LCN, agios prévu ventilé).** « AGIOS / ESCOMPTE LCN », prévu 15 995,71 DH, émis le 04/11/2026, sans transaction : cumul des LCN 1222444 (numéro stocké 12222444, id 516), 1222445 (517) et 1222446 (518), escomptées le 04/11 sur la ligne 7 à 5,75 %. Calculé total 15 995,73 TTC (HT 5 005,43 + 4 809,77 + 4 726,37 = 14 541,57), écart prévisionnel −0,02. Décision HMAYDA : ventilation en un agios prévu par LCN, selon le modèle de l'application (agios PREVU de type escompte LCN, montant prévu = HT, facturé et calculé TTC vides jusqu'au rapprochement) : agios 121 conservé pour la LCN 516, deux nouveaux agios pour les LCN 517 et 518. Migration et test écrits sans exécution.

**ID 113 — 21/11/2026 (V85, BP préfinancement T3 2026, agios prévu).** « COMPLEMENT / AGIOS T3 2026 », prévu 283 075,43 DH, sans transaction. Décision HMAYDA : c'est le préfinancement du T3 2026 de BP et son montant doit être 363 017,21 DH (calculé du calcul 42, 92 jours). Agios 113 typé préfinancement trimestriel T3, prévu porté à 363 017,21, détail journalier du calcul 42 rattaché, période 42 supprimée ; l'agios reste PREVU et le calcul de nuit continue sur l'agios. Libellé et observation d'origine conservés. L'agios 114 (BP T2, prévu 79 579,50) reste à traiter : HMAYDA le destine au module de prévision, dans l'attente de précisions. Migration et test écrits sans exécution.

**ID 114 — 21/11/2026 (V86, BP T2 2026, déplacé vers le module Provision).** « COMPLEMENT / AGIOS T2 2026 », prévu 79 579,50 DH, émis le 30/06/2026, sans transaction. Décision HMAYDA : agios de préfinancement non débité par BP ; il sort de la liste des agios et devient une provision prévue (décaissement, motif AGIOS, même libellé, date et montant) au cas où la banque le débiterait. Agios 114 supprimé. Migration et test écrits sans exécution.

**ID 112 — 21/11/2026 (V87, BP « intérêts débiteurs » T3 2026, ventilé).** « AGIOS / INTERETS DEBITEURS T3 2026 », un débit unique de 149 954,40 DH (02/10/2026, valeur 30/09, rapprochement 70, transaction 6143, TVA 0,00 conservée). Décision HMAYDA, montants calculés conservés, le reste est la commission sur caution : facilité de caisse 3 636,65 (calcul 21 : 3 664,18, écart −27,53 ; agios 112 et transaction 6143 conservés) ; droit constaté 68 848,81 (calcul 35 : 72 073,35, écart −3 224,54 ; nouvel agios, le type étant déduit : le préfinancement du T3 est l'agios prévu 113) ; commission sur caution 77 468,94 (nouvelle commission manuelle sans caution individuelle). Totaux du rapprochement 70 inchangés ; détail journalier rattaché, périodes 21 et 35 supprimées. Migration et test écrits sans exécution.

**Règle du 16/11/2026 — agios payé = calcul interne arrêté.** Un agios payé (facturé et rapproché) n'est plus recalculé par le calcul nocturne : calculé et détail journalier sont figés. Cela couvre les agios 12, 15 et 17 repris avec détail.

**Détail journalier rattaché à l'agios (V33, 16/11/2026).** Les lignes journalières des agios 12 et 15 sont rattachées à l'agios (`agios_journalier.agios_id`) ; les périodes calculées 69 et 70 sont supprimées. Un agios qui porte son détail journalier est calculé au sein de l'agios par le calcul nocturne : son montant calculé est la somme de son détail, sans période calculée. Les autres agios et périodes restent inchangés jusqu'à leur reprise. Reste : écran de détail journalier depuis Agios list.

## Reprise ID 11 — décision Finance du 16/11/2026

BMCE, préfinancement T4 2025 : montant calculé communiqué par Finance **25 778,42 DH**, montant facturé **71 010,26 DH**, écart facturé − calculé **+45 231,84 DH** (Réclamation). Le financement de 3 550 000 DH porte sur le marché Moulay Abdellah ; aucun détail journalier 2025 n'est reconstitué. V27 reprend l'agios 11 après vérification de son unique transaction 497 et du rapprochement 7 clôturé, sans les modifier. L'information calculée est fournie par Finance et n'est pas un calcul journalier du système.

La sauvegarde du 13/11/2026 confirme que V22 et V23 sont appliquées. **ID 12 — confirmé Finance, 16/11/2026.** BMCI, factoring janvier 2026 : calculé 157 127,70 DH (période calculée 69), facturé 150 330,11 DH, écart −6 797,59 DH (Bénéfique). La transaction 574 et le rapprochement 11 définitivement clôturé sont conservés. Les 31 lignes journalières ont été recalculées à partir des opérations payées et du taux ; V28 reprend les montants sans supprimer le calcul 69 ni ses détails, dont le transfert vers l'objet unifié reste à réaliser.

**ID 13 — analyse en cours.** SAHAM, agios de remise à l'escompte LCN n° 27520 : 5 600,13 DH, transaction 827, rapprochement 13 clôturé. LCN 272 de 640 200 DH, date de valeur 25/02/2026, échéance 20/04/2026, crédit transaction 825 ; frais de timbre distinct de 1,88 DH, transaction 829. La règle de calcul de l'escompte et son éventuel montant calculé restent à confirmer avec Finance ; aucun calculateur dédié n'a été identifié.

## Reprise validée le 26/10/2026 — première tranche

La référence courante est `gbanque-20261026.sql.gz` (production V20). Le traitement suit strictement
les IDs ; les IDs 4 à 10 ont été arbitrés avec Finance. La V21 du dépôt est un préalable indépendant.
Les constats du 09/10 ci-dessous restent des constats historiques, remplacés par les décisions de
cette section pour cette tranche.

- **Alignement JPA/PostgreSQL** : V22 créait `periode_numero` et `annee` en `SMALLINT`, tandis que
  l'entité `Agios` les expose en `Integer`. V23 élargit ces deux colonnes en `INTEGER` dans `agios`
  et `agios_aud`, sans modifier une migration déjà publiée.

| ID initial | Transaction initiale | Banque | Nature et montant facturé = calculé (DH) | Période |
|---|---|---|---|---|
| 4 | 20 | SAHAM | Facilité de caisse 22 856,98 | T4 2025 |
| 5 | 19 | SAHAM | Préfinancement 64 858,79 | T4 2025 |
| 6 | 62 | AWB | Droits constatés 19 389,83 | T4 2025 |
| 7 | 68 | BMCI | Factoring 230 935,73 | M12 2025 |
| 8 | 125 | BP | FC 11 902,06 ; droits constatés 45 172,50 ; préfinancement 70 818,60 ; commission sur caution 50 565,44 | T4 2025 |
| 9 | 136 | CDM | FC 30 122,29 ; préfinancement 43 570,08 ; droits constatés 31 678,37 | T4 2025 |
| 10 | 468 | BMCI | Préfinancement 39 469,20 | T4 2025 |

- **V22 préparée** : enrichit `agios` et `agios_aud` de `type_agios`, `periodicite`, `periode_numero`,
  `annee`, `montant_calcule`, `montant_facture`. L'ancien `montant` continue de porter le facturé
  pour ces opérations payées et reste compatible avec l'application actuelle.
- Les IDs 8 et 9 et leurs transactions 125 et 136 sont conservés pour la FC. Quatre agios, une
  commission et cinq transactions sont créés avec leurs identités automatiques. Chaque agios
  repris possède exactement sa transaction, de même que la commission. La commission est une
  saisie manuelle agrégée `CAUTION`, sans `caution_id` individuel inventé.
- **TVA** : `AgiosValidationService` et `CommissionValidationService` utilisent `TvaResolver`,
  qui extrait la TVA du TTC via `TVAUtils`. Il n'existe pas de taux unique imposé par domaine.
  Les deux débits ventilés ont historiquement 10 % ; la V22 reprend ce taux sur chaque composante
  (arrondi à deux décimales). Totaux conservés : 16 223,51 pour BP, 9 579,16 pour CDM.
  Les autres transactions gardent leur TVA historique, y compris zéro pour les IDs 6 et 7.
- **Champs requis** : les IDs 4–10 et les lignes enrichies créées portent type, périodicité, numéro
  de période, année et calculé. Une contrainte validée interdit toute métadonnée partielle : une
  ligne est entièrement classée ou reste à reprendre ; le facturé reste nullable. Les autres IDs
  ne sont pas encore classés : le `NOT NULL` global est différé jusqu'à leur reprise, sans valeur
  métier de remplacement. L'API et la liste exposent désormais ces colonnes ; la fusion du calcul journalier reste à réaliser.
- **Historique 2025 de la tranche V22 (IDs 4–10)** : le calculé est une valeur de reprise fournie par Finance, égale au facturé,
  et ne constitue pas une reconstitution journalière. Aucune ligne journalière 2025 n'est créée.
- **Écart décidé le 26/10** : `facturé − calculé`, exprimé en DH avec son signe, calculé à la lecture,
  jamais stocké. Positif : **Réclamation** ; négatif : **Bénéfique** ; zéro : **Aucun écart**.
  Sans facturé : écart indisponible, sans classification. La V22 ne crée aucune colonne d'écart.
- **Clôtures** : Finance autorise les ventilations en rapprochements définitivement clôturés si
  les totaux restent identiques. La migration contrôle l'état initial, le lien individuel des
  sources, les montants, les totaux débit/crédit/TVA et les données des rapprochements. Toute
  divergence annule la migration entière. Les révisions Envers historiques sont préservées ;
  la correction SQL n'en crée pas, selon la décision documentée dans V21.
- **Vérifications locales** : `AgiosT42025MigrationTest`, trois tests réussis (cas métier, base
  vierge compatible avec l'application actuelle, refus atomique d'un montant divergent), compilation
  backend réussie. Les 26 tests de migrations ont réussi ; les trois tests V22 ont ensuite été
  rejoués avec succès sur la contrainte transitoire finale. Les fixtures minimales V7 et V11 ciblent
  désormais leurs versions propres, sans les soumettre aux garde-fous du lot complet exigé par V22.
  Répétition SQL
  transactionnelle V21 puis V22 sur une base locale isolée restaurée depuis la sauvegarde :
  après V21, 87 → 91 agios, 5 949 → 5 954 transactions, 6 013 → 6 014 commissions.
  Les 8 581 lignes journalières, les périodes calculées, les rapprochements, tous leurs totaux et
  les lignes initiales hors tranche sont identiques par empreinte avant/après V22.
  À la date de ces vérifications, la base utilisée par l'application et la production n'avaient pas reçu V22.

### Suite backend/frontend — état et travaux à confirmer

1. Faire porter les champs unifiés par l'entité, les DTO, la validation et les lectures API ; exiger
   les champs métier, garder le facturé absent tant que l'agios n'est pas facturé et l'exiger à la
   validation. Le débit de la transaction prend le facturé, avec une transaction propre par agios payé.
   Le service calcule l'écart et sa qualification dans la réponse de lecture, sans colonne persistée ;
   le frontend les affiche sans dupliquer la règle métier. « Réclamation » est une qualification
   de l'écart, sans création automatique d'une démarche de réclamation supplémentaire.
   L'ancien champ `montant`, conservé seulement pour la compatibilité de V22, sera retiré après
   adaptation de tous ses consommateurs pour éviter une duplication durable du facturé.
2. Raccorder l'orchestrateur et les détails journaliers 2026 à l'objet unifié, préserver les données
   2025 sans recalcul, puis retirer l'ancienne double alimentation sans doublon de transactions.
3. Présenter un seul écran Agios : type, période, calculé, facturé, écart signé en DH et qualification,
   validation avec saisie du facturé, détail journalier quand il existe. Ne pas déduire zéro d'un
   facturé absent ; afficher l'attente de facturation. Les agios de la tranche V22 auront « Aucun écart » ; l’ID 11 présente un écart positif.
4. Reprendre les IDs suivants dans l'ordre, puis appliquer une nouvelle migration de contraintes
   globales et terminer la fusion des périodes calculées. Synchroniser les quatre niveaux de
   documentation et vérifier backend, frontend et parcours navigateur lors de cette bascule.

---

# 1. Objectif

- Remplacer la saisie manuelle des agios et la clôture de période par **un seul objet métier** portant un
  **montant calculé** et un **montant facturé** — pour mesurer en permanence l'exactitude du calcul. **[DÉCIDÉ]**
- **Tout type d'agios est calculé** ; plus aucune création manuelle à terme. Tout type non couvert
  aujourd'hui doit être couvert, **cas par cas**. **[DÉCIDÉ]**
- Le **calcul journalier est conservé** (`agios_journalier`) partout où il s'applique. **[DÉCIDÉ]**
- Les **encours** affichent le **cumul calculé à ce jour** ; le **facturé remplace le calculé** dès qu'il est
  saisi (c'est ce que la banque débite réellement). **[DÉCIDÉ]**
- Le montant facturé exact est **précisé à la validation** (rapprochement), en regard du calculé affiché.
  L'**écart signé en DH** (facturé moins calculé) est recalculé à l'affichage, **jamais enregistré**.
  Positif : Réclamation ; négatif : Bénéfique ; zéro : Aucun écart. **[DÉCIDÉ, 26/10/2026]**
- Modèle : **option A** (une ligne par banque, type et période, avec calculé + facturé). **[DÉCIDÉ]**
- Les deux lignes `PREVU` (BMCI 300 000, AWB 23 251,30) sont remplacées par le calcul détaillé en **dernière
  étape**. **[DÉCIDÉ]**
- Rétroactif : l'historique n'existe que depuis 2026 ; les trimestres antérieurs ne sont pas calculables. **[DÉCIDÉ]**

---

# 2. État des lieux (dump du 09/10/2026)

## 2.1 Données

| Table | Lignes | Rôle |
|---|---|---|
| `agios` | 77 (75 `PAYE`, 2 `PREVU`) — 4 992 792,83 MAD | saisie manuelle des agios réels de la banque |
| `agios_trimestriel` | 50 | une période calculée (type × banque × trimestre/mois), statut `OUVERT`/`CLOTURE` |
| `agios_journalier` | 5 626 | calcul jour par jour (type, banque, marché, base, taux, HT, TVA, TTC) |

- 75 transactions de rapprochement ont pour source `AGIOS` (`transaction.referent` = `agios.id`).
- Types calculés : `FACILITE_CAISSE`, `PREFINANCEMENT`, `DROIT_CONSTATE` (trimestriels), `FACTORING` (mensuel).
  TVA fixe de 10 %, base 360 jours. Facilité de caisse : solde du rapprochement ; préfinancement/DC : encours
  par marché reconstitué depuis les opérations `PAYE`.
- Aucun calcul pour : escompte LCN, frais fixes, frais d'engagement factoring, T4/2025, préfinancement et DC du
  T1/2026, factoring BMCI hors mars et septembre.

## 2.2 Ce que le calcul retrouve ou pas (analyse du 09/10/2026 ; scripts supprimés, voir l'historique git `a9563902^:sql/analyse_agios/`)

- **Colle à la banque (± centimes)** : facilité de caisse BMCI T1/T2, CIH T1–T3, SAHAM T1–T3, CDM T2 ;
  préfinancement BMCE T2, CDM T2, SAHAM T3, CIH T3 (somme de deux lignes : 100 524,48 + 1 502,81).
- **S'écarte** : facilité de caisse AWB (T1 122 647 / 118 207 ; T2 74 392 / 71 696), CDM T1 (20 174 / 19 941),
  factoring BMCI mars (211 825,80 / 208 449,22, période restée `OUVERT`).
- **Agrégé côté banque** : BP, une seule ligne « intérêts débiteurs » (79 675 T1 ; 106 627 T2).
- **Sans équivalent calculé** : 8 lignes escompte LCN (une par remise, pas par période), forfaits d'arrêté de compte
  AWB 110,00 ×8 (devenus frais bancaires, V45), droits constatés (aucun total ne retrouve une ligne). Les anciens
  « petits frais fixes » 718,98, 678,27, 6,41 et 5,34 sont des compléments ou une fusion d'agios (voir G2 à G7).
- Plusieurs lignes bancaires par (banque, type, période) existent aujourd'hui : CIH T3 (préfinancement ×2),
  AWB T1/T2/T3 (4 à 7 lignes), CIH T1 (4), CDM T1 (4).

## 2.3 Anomalies de données à traiter avant migration

1. La transaction **63** (AWB, 85 784,02, rapprochement 2) référence l'agios **4** (SAHAM) au lieu de l'agios
   **16** (AWB « INTERET DEBITEURS », `PAYE` sans transaction). Correction proposée : un `UPDATE` du `referent`
   de la transaction 63 vers 16 (montants/soldes inchangés). **[À TRANCHER : accord explicite]**
2. Les **13 périodes clôturées** pointent vers un `agios_definitif_id` inexistant (agios définitifs supprimés et
   remplacés par les lignes réelles). Recommandation : ignorer à la migration. **[À TRANCHER]**

## 2.4 Code existant (module `Agios/`)

- **Backend** : entités `Agios`, `AgiosTrimestriel`, `AgiosJournalier` ; calculateurs
  `FcAgiosCalculateur`, `PrefinancementAgiosCalculateur`, `DroitConstateAgiosCalculateur`,
  `FactoringAgiosCalculateur` (interfaces `AgiosCalculateur` / `AgiosCalculateurMultiMarche`) ;
  `AgiosOrchestrateurService` (scheduler 02h00 Casablanca, recalcul manuel, clôture, PDF) ; `AgiosService` ;
  validation unifiée : `AgiosValidationService`, `AgiosSyncHandler`, `AgiosReversalHandler`,
  `AgiosBatchValidationHandler` (`TransactionSource.AGIOS`).
- **Endpoints** : `/agios` (CRUD, recherche, PDF, `toggle-status` et `DELETE` réservés `SYSTEM_ADMIN`) et
  `/agios/calcul` (types, trimestres, détail, agrégats, marchés, PDF, recalculer, clôturer) — `FINANCE_OR_ADMIN`.
- **Alimentent `agios` aujourd'hui (4 chemins)** : saisie manuelle (`AgiosController.createAgios`) ; clôture
  (`AgiosOrchestrateurService.cloturerTrimestre`) ; **`ChargesFixesScheduler`** (dernier jour du mois 07h00,
  ligne `PREVU` pour chaque charge fixe de type `AGIOS` — une seule configuration : BMCI « AGIOS UTILISATION
  LIGNE ASMN FACTORING », 300 000,00) ; modification de statut/dates par les services de validation.
- **Frontend** : `portail/agios` (liste, formulaire) ; `portail/agios-calcul` (dashboard, détail) ;
  `portail/etatsDesEncours/dtos/agios` ; `admin/charges-fixes-config` (type `AGIOS`) ; badges et routes
  (`TransactionSource.ts`, sidebar, `portail.routes.ts`, recapitulatif).
- **Vue SQL** `sql/v_recapitulatif_encours.sql` : branche 14 (`AGIOS`) lit la table `agios`.
- **Docs à mettre à jour** : `docs/modules` (chapitre 23 — Agios), `docs/direction`, `docs/guide-utilisateur`
  (admin.md/finance.md), `docs/rbac` (chapitre 20 — Agios), `conventions/` si un pattern change.
- Aucun test automatisé du module (seul `GBanqueApplicationTests` existe) : la recette repose sur la matrice
  calculé/facturé (§5, étape 1).

---

# 3. Modèle cible (à valider avant tout code)

Une seule table métier `agios`, une ligne par **(banque, type_agios, période)** :

| Champ | Rôle |
|---|---|
| `banque_id`, `type_agios`, `periode` (trimestre 1–4 ou mois 1–12), `annee`, `date_debut`, `date_fin` | clé fonctionnelle (unique) |
| `montant_calcule_ht`, `montant_calcule_tva`, `montant_calcule_ttc` | cumul des lignes journalières jusqu'à aujourd'hui (ou jusqu'à `date_fin`) |
| `nb_jours_calcules`, `nb_jours_total`, `date_dernier_calcul` | suivi du calcul |
| `montant_facture` (nullable) | montant exact débité par la banque, saisi **à la validation** |
| `statut` | voir cycle de vie ci-dessous |
| `date_operation`, `date_valeur`, `libelle`, `observation` | alimentés par la validation (comme les autres sources) |

- **Écart signé en DH** : facturé moins calculé, calculé à l'affichage, jamais stocké.
  Réclamation si positif, Bénéfique si négatif, Aucun écart à zéro ; absent si le facturé est absent.
- **Montant retenu pour les encours** : `montant_facture` s'il existe, sinon `montant_calcule_ttc`.
- **Cycle de vie proposé** : `OUVERT` (période en cours, cumul recalculé chaque nuit) → `CLOTURE` (période
  terminée, calcul figé, prêt à valider) → `PAYE` (validé dans un rapprochement avec le montant facturé). Le
  recalcul d'une période reste possible tant qu'elle n'est pas `CLOTURE`. **[À CONFIRMER]**
- `agios_journalier` : conservé ; son lien `trimestre_id` est remplacé par le lien vers la nouvelle ligne.
- `transaction.referent` continue de pointer sur `agios.id` (source `AGIOS`) — donc **ids conservés** ou
  remappés dans le script de migration.

**Points ouverts du modèle :**

- **[À TRANCHER] Plusieurs débits pour un même (banque, type, période)** : le modèle impose un facturé par
  ligne. Les cas existants (§2.2) se règlent en **définissant assez de types** (ex. `FRAIS_FIXES`,
  `ESCOMPTE_LCN`) pour qu'un type n'apparaisse qu'une fois par période ; sinon prévoir plusieurs
  transactions pour une même ligne (relation n–1). À fixer lors du typage des 77 lignes.
- **[À TRANCHER] Escompte LCN** : la banque débite **par remise** (une ligne par LCN), pas par période. Le
  grain de ce type est probablement « un LCN escompté », pas « un trimestre ». Règle de calcul à découvrir.
- **[À TRANCHER] Granularité marché** : le calcul préfinancement/DC reste détaillé par marché dans
  `agios_journalier` ; la ligne `agios` est agrégée par banque.
- **[À TRANCHER] Type des lignes historiques non classables** (46 « arrêtés de trimestre ») : type
  « historique » dédié ou classement manuel par Finance.

---

# 4. Questions restant à poser à Finance

| # | Sujet | État |
|---|---|---|
| 4 | Règle de calcul de l'escompte LCN (jours remise → échéance, taux, commission, TVA, où vit le taux) | à découvrir le 10/10 |
| 5 | Petits frais fixes : montant, périodicité, par compte ou par banque ? (AWB 110,00, 718,98, 678,27 ; SAHAM 6,41 ; CDM 5,34) | Résolue (22/11/2026) : 110,00 = forfait d'arrêté de compte AWB (frais bancaire généré chaque fin de trimestre) ; 718,98, 678,27, 6,41 et 5,34 = compléments ou fusion d'agios, pas des frais fixes. Reste à rapprocher le cas BMCE T1 (agios 45 et 46) avec le relevé du 10/04/2026. |
| 3 | Droits constatés : facturés ? dans quelle ligne ? | règle de calcul existante, correspondance bancaire non établie |
| 1 | BP : ventilation de la ligne « intérêts débiteurs » agrégée par type | à demander |
| 6 | Seuil d'écart acceptable (MAD / %) et qui l'analyse | à demander |
| — | AWB facilité de caisse : cause de l'écart (taux ? date de valeur ?) | à investiguer |

---

# 5. Plan de travail

## Étape 0 — Cadrage (10/10, avec Finance)
Obtenir les réponses du §4, le **catalogue des types d'agios par banque** (fréquence mensuelle/trimestrielle) et
la règle de chaque type. Livrable : tableau banque × type × fréquence × règle.

## Étape 1 — Préparation des données (aucun code applicatif)
1. Rejouer l'analyse sur la copie de base la plus récente (scripts à récupérer dans l'historique git : `git show a9563902^:sql/analyse_agios/README.md`).
2. Typer avec Finance les 77 lignes → **(banque, type, période)** ; produire la **matrice banque × type × période**
   (✔ couvert, ◐ écart, ✘ non calculé). Elle devient le **jeu de recette** de tout le chantier.
3. Corriger les anomalies §2.3 (scripts SQL transactionnels, test à blanc sur copie, garde-fous `WHERE`,
   exécution **en une seule requête** dans phpMyAdmin, sauvegarde préalable — procédure utilisée pour les
   corrections du 09/10/2026).

## Étape 2 — Couvrir les types manquants, un par un
Chacun = un nouveau `AgiosCalculateur` (ou une évolution) + une valeur de `TypeAgios` + règle validée par
Finance + comparaison avec la matrice. Ordre par enjeu financier :

1. **Factoring** (2,28 M MAD) : BMCI en mensuel rétroactif sur 2026 (janvier→septembre), frais d'engagement AWB.
   Clôturer proprement mars (`OUVERT` aujourd'hui).
2. **BP** : comprendre la ligne agrégée (§4.1) ; adapter les types ou le rapprochement en conséquence.
3. **AWB facilité de caisse** : expliquer l'écart (T1 3,6 %, T2 3,8 %).
4. **Droits constatés** : établir s'ils sont facturés et où.
5. **Escompte LCN** : nouveau calculateur (grain : remise), selon la règle du 10/10.
6. **Frais fixes** : paramétrage par banque/période (remplace la configuration `AGIOS` des charges fixes).
7. **Rétroactif 2026** : recalculer ce que les données permettent (préfinancement/DC T1/2026) ; T4/2025 non calculable.

## Étape 3 — Modèle unifié (après validation des points ouverts §3)
1. Validation d'architecture (CLAUDE.md : **attendre l'accord** avant de modifier le modèle).
2. Script de migration versionné dans `sql/` : création de la table unifiée, reprise des 77 lignes (ids
   conservés pour `transaction.referent`), reprise des périodes calculées, rattachement des lignes journalières,
   suppression des anciennes tables **après** recette.
3. Backend : entité, repository, spécifications, DTO, mapper, service ; adaptation de l'orchestrateur
   (clôture ne crée plus d'agios), de la validation unifiée (le montant facturé est saisi à la validation, le
   calculé affiché), des handlers de synchro/annulation/lot, de la vue `v_recapitulatif_encours` (branche 14),
   des PDF/Excel, des métriques, de l'audit.
4. Retrait de la **création manuelle** (`POST /agios`) et du type `AGIOS` dans les charges fixes
   (`ChargesFixesScheduler`, écran de configuration) — **en dernière étape**, avec le remplacement des deux
   lignes `PREVU`.
5. Frontend : un écran unique (liste par période avec calculé, facturé, écart signé en DH et qualification), détail journalier
   conservé, formulaire de validation avec calculé affiché et facturé saisi, adaptation des encours.
6. RBAC : revoir les `@PreAuthorize` et les guards ; mettre à jour `docs/rbac` dans le même changement.

## Étape 4 — Temps réel dans les encours
Les encours lisent le montant retenu (§3). Le cumul calculé est rafraîchi par le scheduler nocturne ; décider si
un recalcul à la demande (ou un recalcul à chaque opération sur l'encours d'un marché) est nécessaire pour un
affichage « temps réel » au sens strict. **[À TRANCHER avec Finance]**

## Étape 5 — Recette et bascule
- Comparer calculé et facturé sur tout l'historique 2026 migré, banque par banque, avec le seuil de l'étape 0.
- Vérifier les soldes de rapprochement et les encours avant/après migration (aucun écart toléré).
- Documentation : `docs/modules` (ch. 23), `docs/direction`, `docs/guide-utilisateur`, `docs/rbac` (ch. 20),
  conventions, tickets Jira (projet GBAN, Epic GBAN-1) — **tâche non terminée tant que les quatre niveaux ne sont pas synchronisés**.
- Supprimer le dead code (anciens DTO/endpoints/écrans) et lancer `graphify update .`.

---

# 6. Risques

- **Liens transaction ↔ agios** (75 transactions, rapprochements définitivement clôturés) : toute migration doit
  conserver ces liens ; ne jamais modifier une transaction d'un rapprochement `CLOTURE_DEFINITIVE` par
  l'application (verrouillée), uniquement par SQL contrôlé.
- **Lignes bancaires multiples** par type/période : peut forcer plusieurs types ou une relation n–1.
- **Écarts persistants** (AWB, BP) : le calcul ne sera jamais « juste » tant que la règle bancaire réelle n'est
  pas comprise ; ne pas masquer l'écart.
- **Absence de tests** sur le module : la matrice de l'étape 1 est la seule référence ; écrire des tests des
  calculateurs au fil de l'eau.
- **Tâche de nuit** : en septembre/octobre 2026 le recalcul n'a pas tourné pour tous les types
  (cause non établie, voir `Backend/logs/` depuis la mise en place du fichier de logs) — à surveiller avant de
  s'appuyer sur un affichage temps réel.

---

# 7. Démarrage de la session dédiée

1. Lire : ce fichier, `CLAUDE.md`, `conventions/architecture.md`, `conventions/design-patterns.md`,
   `conventions/jpa.md`, `conventions/database.md`, tickets Jira de l'Epic GBAN-1.
2. Obtenir la base à jour (dump) et la charger dans un schéma d'analyse **séparé** ; rejouer
   les scripts d'analyse (historique git, `a9563902^:sql/analyse_agios/`).
3. Reprendre au point : décisions du 10/10 avec Finance (§4) → étape 1 → étape 2.
4. `graphify query` avant toute lecture de code ; `graphify update .` après modification.
