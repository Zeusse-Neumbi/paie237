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
   erreur (code > 1), ou si l'audit clavier ne rend pas `AUDIT_CLAVIER: PASS`.
   Un bouton introuvable, un Echap qui laisse le panneau ouvert ou un F5 qui
   laisse zero ligne font donc echouer la campagne. Un PNG de secours produit
   apres un timeout ne peut jamais donner un faux `PASS`.

Les sorties sont non versionnees :

```text
target/ui-snapshots/
  <ecran>-1440x1024.png
  <ecran>-1280x800.png
  planche-contact-1440x1024.png
  planche-contact-1280x800.png
  diff-<ecran>.png
  audit-contraste.txt
  audit-clavier.txt
  audit-focus-connexion.png
  audit-focus-navigation.png
  audit-focus-nav-actif.png
  rapport-captures.txt
```

## 3. Captures produites

Neuf ecrans, deux tailles, dix-huit PNG. Les cinq routes non livrees sont
capturees telles quelles : l'ecran « a venir » est une preuve honnete du
perimetre, pas une maquette.

| Ecran | Statut | Reference 1440 | 1440x1024 | 1280x800 |
|---|---|---|---|---|
| Connexion | reel | page-1-001 | oui | oui |
| Tableau de bord | reel | page-2-002 | oui | oui |
| Employes | reel | page-3-003 | oui | oui |
| Dossier employe | reel (drawer 480) | page-53-053 | oui | oui |
| Elements de paie | placeholder #28 | page-4-004 | oui | oui |
| Calcul de la paie | placeholder #62 | page-5-005 | oui | oui |
| Etat des paies | placeholder #62 | page-6-006 | oui | oui |
| Fiches de paie | placeholder #32 | page-7-007 | oui | oui |
| Parametres | placeholder #63 | page-8-008 | oui | oui |

Aucune fidelite n'est revendiquee pour les cinq placeholders : leur diff mesure
l'ecart entre un ecran « a venir » et une maquette qui n'est pas encore
implementee.

## 4. Diffs RMSE

`compare -metric RMSE capture reference diff.png`, captures 1440x1024 :

| Ecran | Reference | RMSE | Normalise | Ecart |
|---|---|---|---|---|
| Connexion | page-1-001 | 20571 | 0.31 | 31.39 % |
| Tableau de bord | page-2-002 | 11764 | 0.18 | 17.95 % |
| Employes | page-3-003 | 10017 | 0.15 | 15.29 % |
| Dossier employe | page-53-053 | 22883 | 0.35 | 34.92 % |
| Elements de paie | page-4-004 | 10641 | 0.16 | 16.24 % |
| Calcul de la paie | page-5-005 | 19872 | 0.30 | 30.32 % |
| Etat des paies | page-6-006 | 18744 | 0.29 | 28.60 % |
| Fiches de paie | page-7-007 | 10602 | 0.16 | 16.18 % |
| Parametres | page-8-008 | 10449 | 0.16 | 15.94 % |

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
- **Placeholders** : les ecarts 16 a 30 % sont attendus. Le proprietaire est
  indique dans le tableau de la section 3.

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
- [!] Focus visible : anneau present mais `#F28C28` sur blanc = 2.45:1 < 3:1
  (#87).
- [x] Etat erreur present dans `login.fxml` et `LoginController` ; non capture
  dans cette campagne.
- [x] 1440x1024 et 1280x800.
- [!] Parcours clavier execute : champ Identifiant (sans libelle associe) ->
  Mot de passe -> oeil -> Se connecter -> retour. Le libelle « Identifiant »
  n'est pas associe au champ (`labelFor` nul), alors que « Mot de passe » l'est
  (#87).
- [!] Contraste AA : le texte secondaire de la carte passe sur blanc ; l'anneau
  de focus echoue (#87).
- [x] Aucun total en dur, aucun selecteur de role, aucune affordance factice.

### Tableau de bord

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Cartes 12 px, controles 8 px, ombre conforme.
- [n/a] Lignes de table 48 px / en-tete 44 px.
- [x] Type scale et poids conformes.
- [!] Focus visible : les entrees de navigation inactives passent (6.30:1),
  l'entree active a un anneau orange sur orange invisible (1.00:1, #87).
- [x] Etats chargement/erreur/empty presents (`chargementBox`, `erreurBox`,
  `construireSansPeriode`) ; capture de l'etat charge.
- [x] 1440x1024 et 1280x800 : KPI 4 colonnes a 1440, 2x2 a 1280, contenu
  defilant sans coupe horizontale.
- [x] Parcours clavier : Tab sur les 7 entrees, Espace ouvre Employes, F5
  actualise (execute par le harnais).
- [!] Contraste AA : texte secondaire sur page 4.44:1, anneau focus 2.29:1
  (#87).
- [x] Aucun total en dur : KPI et graphique viennent de `TableauBordService`,
  valeurs de la fixture #59.

### Employes

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Cartes 12 px, controles 8 px, ombre conforme.
- [x] Lignes 48 px, en-tete 44 px (`setFixedCellSize(48)`, `.data-table`).
- [x] Type scale et poids conformes.
- [!] Focus visible : champs et boutons secondaires utilisent l'anneau orange
  a 2.45:1 ; la table a un focus de ligne et un `accessibleText` par cellule
  (#87).
- [x] Etats vide, sans resultat, chargement et erreur implementes et branches
  sur les services ; capture de l'etat charge.
- [x] 1440x1024 et 1280x800 : la table defile, 42 lignes, footer visible.
- [x] Parcours clavier : Tab, Espace sur la navigation, ouverture du dossier,
  Echap, F5 (execute par le harnais) ; Entree sur une ligne ouvre le dossier
  (controleur).
- [!] Contraste AA : texte secondaire sur page 4.44:1 ; bordure de champ
  1.46:1 (#87).
- [x] Aucun total en dur : brut du mois issu des bulletins figes, compteur 42.

### Dossier employe

- [x] Palette et tokens respectes.
- [x] Sidebar 236 px, top bar 76 px.
- [x] Drawer 480 px, cartes 12 px, controles 8 px.
- [n/a] Lignes de table 48 px / en-tete 44 px : drawer de sections.
- [x] Type scale et poids conformes.
- [!] Focus visible : Echap ferme le panneau et rend le focus au declencheur
  (execute) ; anneau des boutons a 2.45:1 (#87).
- [x] Etats chargement et erreur de l'historique presents ; capture de l'etat
  charge.
- [x] 1440x1024 et 1280x800 : panneau complet, actions fixes visibles.
- [x] Parcours clavier : ouverture, focus dans le panneau, Echap, retour du
  focus (execute par le harnais).
- [!] Contraste AA : texte secondaire et bordures de champ (#87).
- [x] Aucun total en dur : salaire contractuel et brut du bulletin.

### Routes non livrees

- Elements de paie (#28) : `[n/a]` fidelite non revendiquee.
- Calcul de la paie et Etat des paies (#62) : `[n/a]`.
- Fiches de paie (#32) : `[n/a]`.
- Parametres (#63) : `[n/a]`.

Les captures de ces routes montrent l'ecran « Ecran a venir » du shell, sans
donnee simulee ni action factice.

## 6. Ecarts et proprietaires

| Ecart | Proprietaire |
|---|---|
| Contraste texte/focus/bordures, libelle Identifiant, focus de la navigation active | #87 |
| Ecran Elements de paie | #28 |
| Ecrans Calcul et Etat des paies | #62 |
| Ecrans Fiches de paie et documents | #32 |
| Ecrans Parametres, modales et etats transverses | #63 |

Aucun autre ecart de fidelite n'est constate sur les quatre ecrans livres. Les
differences de marque, de donnees et de variante de dossier sont justifiees en
section 4.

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

Un ecart de fidelite non justifie bloque la PR. Pour #61, joindre la planche
contact, le rapport de diff et les audits de contraste et de clavier generes
dans `target/ui-snapshots/`.
