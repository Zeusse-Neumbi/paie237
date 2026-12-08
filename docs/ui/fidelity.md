# Fidelite visuelle

Verification de la conformite a la maquette `CHARGE PAIE.pdf`. La reference est
1440x1024 ; l'application doit rester utilisable a 1280x800.

## 1. Captures de reference

| Ecran | Page(s) | Fichier |
|---|---|---|
| Connexion | 1 | `design/reference/page-1-001.png` |
| Tableau de bord | 2 | `design/reference/page-2-002.png` |
| Employes | 3 | `design/reference/page-3-003.png` |
| Elements de paie | 4 | `design/reference/page-4-004.png` |
| Calcul (avant) | 5 | `design/reference/page-5-005.png` |
| Calcul (resultat) | 22 | `design/reference/page-22-022.png` |
| Etat (calcule) | 6 | `design/reference/page-6-006.png` |
| Etat (valide) | 43 | `design/reference/page-43-043.png` |
| Fiches de paie | 7 | `design/reference/page-7-007.png` |
| Bulletin | 96 | `design/reference/page-96-096.png` |
| Parametres | 8 | `design/reference/page-8-008.png` |
| Dossier employe | 53 | `design/reference/page-53-053.png` |
| Ajouter un employe | 138 | `design/reference/page-138-138.png` |
| Lancer le calcul | 144 | `design/reference/page-144-144.png` |
| Valider la paie | 146 | `design/reference/page-146-146.png` |
| Modifier un element | 159 | `design/reference/page-159-159.png` |

Toutes les captures sont en 1440x1024 px (72 dpi sur une page de 1440x1024 pt).

## 2. Harnais execute

Le harnais complet est livre par #61 et s'execute sur un affichage reel
(`DISPLAY=:0`). Xvfb n'est pas installe ; ce harnais n'est pas un pre-requis CI.

```bash
./scripts/ui-snapshots.sh
```

Le script :

1. compile les sources et les tests (`test-compile`) ;
2. supprime la base de demonstration precedente, ses fichiers `-wal`, `-shm` et
   le verrou `<base>.lock` (#83) ;
3. lance `cm.paie237.ui.snapshot.SnapshotApp` avec les vrais FXML et
   controleurs (`Navigation`, `LoginController`, `ShellController`) sur une base
   temporaire : 42 employes, 42 contrats, 6 periodes, 234 bulletins ;
4. force la `Scene` a 1440x1024 puis 1280x800 pour les captures, sans jamais
   dimensionner la fenetre ni dependre du gestionnaire de fenetres ; l'audit
   clavier utilise une fenetre non decoree de 1280x800, jamais redimensionnee ;
5. capture la scene apres `applyCss()` et `layout()`, puis verifie chaque PNG
   avec `identify` ;
6. produit deux planches contact et les diffs RMSE avec ImageMagick 6
   (`convert`, `montage`, `compare`, jamais `magick`) ;
7. execute l'audit de contraste en lisant les valeurs dans `tokens.css`, puis
   l'audit clavier/focus et les controles de taille, et ecrit
   `target/ui-snapshots/rapport-captures.txt` ;
8. echoue si `SnapshotApp` ne rend pas `SNAPSHOTS_OK`, si une capture, une
   planche, un diff ou un fichier d'audit manque, si `compare` retourne une
   erreur (code > 1), si l'audit de contraste contient un `FAIL` ou si l'audit
   clavier ne rend pas `AUDIT_CLAVIER: PASS`.
   Un bouton introuvable, un Echap qui laisse le panneau ouvert ou un F5 qui
   laisse zero ligne font donc echouer la campagne. Un PNG de secours produit
   apres un timeout ne peut jamais donner un faux `PASS`.

La campagne finale produit **34 captures**, deux planches contact, neuf diffs et
cinq fichiers d'audit. Les sorties sont non versionnees :

```text
target/ui-snapshots/
  # 34 captures = 17 fichiers par taille
  <9 ecrans>-{1440x1024,1280x800}.png
  validation-paie-{1440x1024,1280x800}.png
  variance-paie-{1440x1024,1280x800}.png
  parametres-{1440x1024,1280x800}.png
  parametres-modale-{1440x1024,1280x800}.png
  parametres-etat-vide-{1440x1024,1280x800}.png
  parametres-etat-aucun-resultat-{1440x1024,1280x800}.png
  parametres-etat-chargement-{1440x1024,1280x800}.png
  parametres-etat-erreur-{1440x1024,1280x800}.png
  parametres-etat-permission-{1440x1024,1280x800}.png
  planche-contact-1440x1024.png
  planche-contact-1280x800.png
  diff-<ecran>.png                       # 9 diffs, 1440x1024
  audit-contraste.txt
  audit-clavier.txt
  audit-focus-connexion.png              # 1280x800
  audit-focus-navigation.png             # 1280x800
  audit-focus-nav-actif.png              # 1280x800
  rapport-captures.txt
  snapshot-app.log
```

`ParametresEtatBridge` vit dans `src/test/java` : il force les etats de la
vraie page pour les captures, mais n'est jamais package dans l'application.

## 3. Captures produites

Neuf ecrans reels, deux vues complementaires et la modale/les cinq etats de
Parametres, aux tailles 1440x1024 et 1280x800 : **34 PNG**. Aucun statut
`placeholder` ne subsiste ; toutes les routes du shell sont livrees.

| Ecran | Statut | Reference 1440 | 1440x1024 | 1280x800 |
|---|---|---|---|---|
| Connexion | reel | page-1-001 | oui | oui |
| Tableau de bord | reel | page-2-002 | oui | oui |
| Employes | reel | page-3-003 | oui | oui |
| Dossier employe | reel (drawer 480) | page-53-053 | oui | oui |
| Elements de paie | reel (#28) | page-4-004 | oui | oui |
| Calcul de la paie | reel (#62) | page-5-005 | oui | oui |
| Etat des paies | reel (#62) | page-6-006 | oui | oui |
| Fiches de paie | reel (#32) | page-7-007 | oui | oui |
| Parametres | reel (#35, #63) | page-8-008 | oui | oui |

Vues complementaires :

| Vue | Ecran source | Issue | 1440x1024 | 1280x800 |
|---|---|---|---|---|
| `validation-paie` | Etat des paies, recu de validation | #62 | oui | oui |
| `variance-paie` | Etat des paies, vue Variance | #62 | oui | oui |

Parametres - modale et cinq etats :

| Capture | Etat force | Source | 1440x1024 | 1280x800 |
|---|---|---|---|---|
| `parametres` | page reelle | #35, #63 | oui | oui |
| `parametres-modale` | modale « Nouvelle version » ouverte | #63 | oui | oui |
| `parametres-etat-vide` | `EmptyState.Variante.VIDE` | #63 | oui | oui |
| `parametres-etat-aucun-resultat` | recherche sans resultat | #63 | oui | oui |
| `parametres-etat-chargement` | squelette de chargement | #63 | oui | oui |
| `parametres-etat-erreur` | erreur + « Reessayer » | #63 | oui | oui |
| `parametres-etat-permission` | session `COMPTABLE`, acces refuse | #63 | oui | oui |

La modale et les etats sont captures au-dessus de la vraie page, pas dans une
maquette separee. Les etats vide, aucun resultat, chargement et erreur sont
forces sur la vraie page par `ParametresEtatBridge` (source de test, jamais
packagee) ; l'etat permission utilise une vraie session `COMPTABLE`. Aucun
ecran « a venir » n'est capture.

## 4. Diffs RMSE

`compare -metric RMSE capture reference diff.png`, captures 1440x1024,
campagne finale #61 du 2026-12-08 :

| Ecran | Reference | RMSE | Normalise | Ecart |
|---|---|---|---|---|
| Connexion | page-1-001 | 20598.9 | 0.314319 | 31.43 % |
| Tableau de bord | page-2-002 | 11812.5 | 0.180247 | 18.02 % |
| Employes | page-3-003 | 10106.2 | 0.154211 | 15.42 % |
| Dossier employe | page-53-053 | 22923.5 | 0.349791 | 34.98 % |
| Elements de paie | page-4-004 | 10091.2 | 0.153982 | 15.40 % |
| Calcul de la paie | page-5-005 | 20545.2 | 0.3135 | 31.35 % |
| Etat des paies | page-6-006 | 15329.3 | 0.23391 | 23.39 % |
| Fiches de paie | page-7-007 | 11783.2 | 0.1798 | 17.98 % |
| Parametres | page-8-008 | 10789.1 | 0.164631 | 16.46 % |

Valeurs arrondies ; le rapport genere (`rapport-captures.txt`) fait foi pour la
campagne courante.

Les references sont des maquettes de la marque d'origine `Charge Paie`, avec
des donnees differentes. L'application livre `PAIE 237` et la fixture de 42
employes : le RMSE n'est pas un seuil de passage. Les ecarts de structure et de
couleur se lisent sur les captures et les planches contact.

Ecarts justifies :

- **Marque et contenu** : `PAIE 237` remplace `Charge Paie` ; les montants, noms
  et matricules viennent de la fixture #59, pas de la maquette.
- **Connexion** : la maquette montre un selecteur de profil. Le contrat UI
  l'interdit (regle 3 : aucune affordance factice, le role vient de la session).
  Le libelle « Identifiant » remplace l'e-mail. L'ecart de structure est assume.
- **Dossier employe** : la reference page 53 est une page complete. Le contrat
  `docs/ui/screens.md` autorise un panneau lateral de 480 px ; c'est la variante
  livree par #22/#23/#85.
- **Tableau de bord** : les libelles KPI et les valeurs sont ceux des services
  (`Effectif actif`, brut, retenues, net), pas des totaux en dur.
- **Employes** : la maquette separe « Employe » et « Matricule ». Le contrat
  `screens.md` impose nom + matricule dans la premiere colonne ; la capture suit
  le contrat.
- **Parametres** : la maquette montre des champs editables, un pays, une devise
  et des garanties de securite qui n'ont pas de service. Le contrat #63 impose
  des valeurs en lecture seule, uniquement nom/ville, role/session et
  referentiel ; l'ecart de structure est assume et documente dans `screens.md`.
- **Etats** : les cinq etats et la modale sont des vues complementaires, sans
  reference de maquette dediee.

Les captures 1280x800 n'ont pas de reference : `design/reference/` est
exclusivement en 1440x1024.

## 5. Checklist par ecran

Legende : `[x]` verifie, `[!]` ecart documente, `[n/a]` sans objet.

### Connexion

- [x] Palette et tokens respectes.
- [n/a] Sidebar 236 px / top bar 76 px : ecran hors shell.
- [x] Carte 12 px, controles 8 px, ombre conforme.
- [n/a] Lignes de table 48 px / en-tete 44 px.
- [x] Type scale et poids conformes (Inter embarquee).
- [x] Focus visible : anneau navy 15.47:1 sur la carte blanche ; le bouton
  primaire garde son anneau navy sur orange (6.30:1) (#87).
- [x] Etat erreur present dans `login.fxml` et `LoginController` ; non capture
  dans cette campagne.
- [x] 1440x1024 et 1280x800.
- [x] Parcours clavier execute : champ Identifiant (libelle associe) ->
  Mot de passe -> oeil -> Se connecter -> retour. « Identifiant » est associe
  au champ (`TextField (PASS)`) et les deux champs ont un nom accessible (#87).
- [x] Contraste AA : texte secondaire 5.07:1 sur page, placeholder 4.76:1,
  bordure de champ 3.44:1, anneau de focus 15.47:1 (#87).
- [x] Aucun total en dur, aucun selecteur de role, aucune affordance factice.

### Tableau de bord

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Cartes 12 px, controles 8 px, ombre conforme.
- [n/a] Lignes de table 48 px / en-tete 44 px.
- [x] Type scale et poids conformes.
- [x] Focus visible : les entrees inactives passent (orange sur navy, 6.30:1),
  l'entree active utilise un anneau navy sur orange (6.30:1) (#87).
- [x] Etats chargement/erreur/empty presents (`chargementBox`, `erreurBox`,
  `construireSansPeriode`) ; capture de l'etat charge.
- [x] 1440x1024 et 1280x800 : KPI 4 colonnes a 1440, 2x2 a 1280, contenu
  defilant sans coupe horizontale.
- [x] Parcours clavier : Tab sur les 7 entrees, Espace ouvre Employes, F5
  actualise (execute par le harnais).
- [x] Contraste AA : texte secondaire sur page 5.07:1, anneau focus 14.42:1
  (#87).
- [x] Aucun total en dur : KPI et graphique viennent de `TableauBordService`,
  valeurs de la fixture #59.

### Employes

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Cartes 12 px, controles 8 px, ombre conforme.
- [x] Lignes 48 px, en-tete 44 px (`setFixedCellSize(48)`, `.data-table`).
- [x] Type scale et poids conformes.
- [x] Focus visible : champs et boutons secondaires utilisent l'anneau navy
  (15.47:1 sur surface) ; la table a un focus de ligne et un `accessibleText`
  par cellule (#87).
- [x] Etats vide, sans resultat, chargement et erreur implementes et branches
  sur les services ; capture de l'etat charge.
- [x] 1440x1024 et 1280x800 : la table defile, 42 lignes, footer visible.
- [x] Parcours clavier : Tab, Espace sur la navigation, ouverture du dossier,
  Echap, F5 (execute par le harnais) ; Entree sur une ligne ouvre le dossier
  (controleur).
- [x] Contraste AA : texte secondaire sur page 5.07:1 ; bordure de champ
  3.44:1 (#87).
- [x] Aucun total en dur : brut du mois issu des bulletins figes, compteur 42.

### Dossier employe

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Drawer 480 px, cartes 12 px, controles 8 px.
- [n/a] Lignes de table 48 px / en-tete 44 px : drawer de sections.
- [x] Type scale et poids conformes.
- [x] Focus visible : Echap ferme le panneau et rend le focus au declencheur
  (execute) ; anneau navy 15.47:1 sur surface (#87).
- [x] Etats chargement et erreur de l'historique presents ; capture de l'etat
  charge.
- [x] 1440x1024 et 1280x800 : panneau complet, actions fixes visibles.
- [x] Parcours clavier : ouverture, focus dans le panneau, Echap, retour du
  focus (execute par le harnais).
- [x] Contraste AA : texte secondaire 5.07:1 sur page et bordures de champ
  3.44:1 (#87).
- [x] Aucun total en dur : salaire contractuel et brut du bulletin.

### Elements de paie

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Cartes 12 px, controles 8 px, cellules editables 40 px.
- [x] Lignes de table 48 px, en-tete 44 px (`setFixedCellSize(48)`).
- [x] Type scale et poids conformes.
- [x] Focus visible sur la grille, les cellules, la recherche et les actions.
- [x] Etats vide, aucun resultat, chargement et erreur avec « Reessayer »
  couverts ; periode figee en lecture seule avec bandeau explicite.
- [x] 1440x1024 et 1280x800 : totaux visibles, pied de table replie si un
  avertissement apparait a 1280x800, aucun scroll horizontal.
- [x] Parcours clavier : Tab entre recherche, filtres, cellules et boutons,
  saisie validee, Ctrl+S et garde « Enregistrement en cours » (controleur).
- [x] Contraste AA : texte secondaire 5.07:1 sur page, bordures 3.44:1,
  anneau focus 15.47:1 (#87).
- [x] Aucun total en dur : totaux, compteur et avertissements viennent de
  `ElementPaieService` et du moteur.

### Calcul de la paie

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Cartes 12 px, controles 8 px, stepper et cartes de resultat conformes.
- [n/a] Lignes de table 48 px / en-tete 44 px : ecran de cartes et de KPI.
- [x] Type scale et poids conformes.
- [x] Periode reelle, blockers et avertissements affiches avant le calcul ;
  un blocker desactive « Lancer le calcul ».
- [x] Calcul en cours : progression non bloquante et annulation cooperative.
- [x] Resultat : KPI brut/retenues/net, repartition et ecarts issus du moteur.
- [x] Validation : recu d'approbation, puis lecture seule apres `VALIDEE` ou
  `CLOTUREE` ; « Voir les fiches » ouvre les documents reels (#32).
- [x] Focus visible sur les actions, le stepper et les cartes.
- [x] Etats blockers, calcul en cours, succes, erreur, deja calcule et valide
  couverts.
- [x] 1440x1024 et 1280x800 : progression repliee en deux colonnes a 1280,
  aucun contenu coupe.
- [x] Parcours clavier : Tab sur les actions, Entree/declenchement du calcul,
  Ctrl+Entree (controleur), navigation shell.
- [x] Contraste AA : texte secondaire 5.07:1, bouton navy sur orange 6.30:1,
  anneau focus 14.42:1 (#87).
- [x] Aucun montant en dur : brut, retenues, net et cout viennent de
  `PaieService` et des bulletins figes.

### Etat des paies

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Cartes 12 px, controles 8 px, barre de totaux navy.
- [x] Lignes de table 48 px, en-tete 44 px ; totaux et cout employeur visibles.
- [x] Vue Variance : tri par ecart, explication en langage clair, marquage
  « revu » ; une variance non revue bloque la validation.
- [x] Type scale et poids conformes.
- [x] Focus visible sur la table, la recherche, les filtres, la variance et
  « Valider ».
- [x] Etats non calcule, calcule, valide, vide, chargement et erreur couverts ;
  apres validation, lecture seule et recu affiche.
- [x] Validation reservee a un ADMIN revalide en base ; un comptable voit le
  bouton desactive et un bandeau explicite.
- [x] 1440x1024 et 1280x800 : table et totaux visibles, scroll vertical seul.
- [x] Parcours clavier : Tab, selection de ligne, activation de « Valider » et
  du recu (controleur), navigation shell.
- [x] Contraste AA : texte secondaire 5.07:1, totaux navy, anneau focus 15.47:1.
- [x] Aucun montant en dur : `EtatPaieDto`, bulletins figes et `ApprovalReceipt`.

### Fiches de paie et documents

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Cartes 12 px, listes 48/56 px, apercu sur fond `surface-alt`.
- [x] Type scale et poids conformes.
- [x] Focus visible : recherche, filtres, liste et boutons conservent l'anneau
  navy ; la liste expose un `accessibleText` par document.
- [x] Etats vide, aucun resultat, chargement, erreur et preparation de l'apercu
  implementes ; la capture initiale montre l'apercu Excel, l'apercu PDF est
  verifie par les tests et par une campagne manuelle dediee.
- [x] 1440x1024 et 1280x800 : liste et apercu visibles, contenu defilant sans
  coupe horizontale.
- [x] Parcours clavier : navigation shell, recherche, filtre et selection de la
  liste ; ouvrir/telecharger portent un nom accessible.
- [x] Contraste AA : texte secondaire sur page 5.07:1, badges PDF et Excel sur
  leurs fonds respectifs.
- [x] Aucun total en dur : montants issus du document genere, aucun faux bouton
  de telechargement.

### Parametres, modale et etats transverses

- [x] Palette et tokens respectes ; cartes 12 px, contrôles 8 px.
- [x] Sidebar 236 px, top bar 76 px, page 8 en deux colonnes.
- [x] Informations de l'entreprise limitees a nom/ville, sans champ editable.
- [x] Session, role, expiration, periodicite et date de paiement issus des
  services et de `Session`.
- [x] Version du referentiel et date d'effet visibles ; aucun taux editable.
- [x] Securite limitee aux fonctions reelles ; aucun checkmark non implemente.
- [x] Modale « Nouvelle version » sur `ModalOverlay`, largeur 720 px
  (`modal-card`), focus initial dans la modale.
- [x] Focus trap : 12 Tab et un Shift+Tab restent dans la modale ; Esc ferme et
  rend le focus au declencheur ; clic exterieur refuse sur la modale de saisie
  protegee, accepte sur une modale non destructive (harnais).
- [x] Cinq etats captures : vide, aucun resultat, chargement (squelettes),
  erreur avec « Reessayer » et permission (`Banner.Variante.PERMISSION` pour
  une session `COMPTABLE`).
- [x] Aucun montant, taux ou nom en dur ; aucune sauvegarde simulee, aucune
  coche de garantie non implementee.
- [x] 1440x1024 et 1280x800 : contenu defilant sans coupe horizontale.
- [x] Contraste AA : texte secondaire 5.07:1, boutons et focus 6.30:1 a 15.47:1
  selon le fond (#87).

### Vues complementaires et etats transverses

Les deux vues de l'etat des paies (recu de validation et variance) et les six
sorties Parametres (modale « Nouvelle version », etats vide, aucun resultat,
chargement, erreur et permission) sont capturees aux deux tailles. Aucun ecran
« a venir » ne subsiste. Les ecarts de contenu sont justifies en section 4.

## 6. Ecarts residuels

Aucun ecart de fidelite non justifie n'est constate sur les neuf ecrans livres.
Il n'y a plus de proprietaire ni d'ecran en attente : les anciens ecarts #28,
#32, #62 et #63 sont livres et verifies par la campagne finale.

Les seules differences assumees sont documentees en section 4 et relevent du
contrat UI, pas d'un defaut de fidelite :

- marque `PAIE 237` et donnees de la fixture #59 a la place de la maquette ;
- absence de selecteur de profil a la connexion (regle 3 du contrat UI) ;
- dossier employe en panneau lateral 480 px au lieu d'une page complete ;
- colonne Employe fusionnant nom et matricule ;
- Parametres en lecture seule, sans pays/devise ni sauvegarde simulee ;
- modale et cinq etats sans reference de maquette dediee.

Tout nouvel ecart doit etre rattache a une issue ouverte avant la PR.

## 7. Tolerance

| Element | Tolerance |
|---|---|
| Palette | exacte (hex) |
| Sidebar / top bar | exact (236 / 76) |
| Rayons, ombres | exacts |
| Hauteur de ligne | 48 px (confortable 56) |
| Typographie | tailles/poids exacts ; rendu de texte different accepte |
| Structure | exacte (hierarchie, ordre, densite), sauf variante autorisee par `screens.md` |
| Etats | tous presents |
| Contenu | copie francaise exacte ; donnees de demonstration |

Le rendu de texte varie entre Figma/macOS et JavaFX/Linux. La structure, les
couleurs et les tailles ne varient pas.

## 8. Revue de PR

Joindre :

1. Une capture 1440x1024 de l'ecran.
2. Une capture 1280x800.
3. La checklist remplie.
4. Les ecarts justifies (s'il y en a).

Un ecart de fidelite non justifie bloque la PR. Pour la campagne finale #61,
joindre :

1. `planche-contact-1440x1024.png` et `planche-contact-1280x800.png` ;
2. `rapport-captures.txt` (34 captures, 9 diffs RMSE) ;
3. `audit-clavier.txt` (focus initial, 12 Tab/Shift+Tab pieges, Esc et retour
   du focus, clic exterieur destructif/non destructif) ;
4. `audit-contraste.txt` et les trois PNG de focus.

Ces fichiers restent dans `target/ui-snapshots/` et ne sont pas versionnes.
