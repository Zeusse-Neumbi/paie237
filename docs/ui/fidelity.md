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

Neuf ecrans et huit vues complementaires, deux tailles, 34 PNG. Toutes les
routes sont livrees ; les vues complementaires couvrent le recu de validation,
la variance, la modale Nouvelle version et les cinq etats transverses de
Parametres.

| Ecran | Statut | Reference 1440 | 1440x1024 | 1280x800 |
|---|---|---|---|---|
| Connexion | reel | page-1-001 | oui | oui |
| Tableau de bord | reel | page-2-002 | oui | oui |
| Employes | reel | page-3-003 | oui | oui |
| Dossier employe | reel (drawer 480) | page-53-053 | oui | oui |
| Elements de paie | reel #28 | page-4-004 | oui | oui |
| Calcul de la paie | reel #62 | page-5-005 | oui | oui |
| Etat des paies | reel #62 | page-6-006 | oui | oui |
| Fiches de paie | reel #32 | page-7-007 | oui | oui |
| Parametres | reel #63 | page-8-008 | oui | oui |

Vues complementaires #63 : `parametres-modale`,
`parametres-etat-vide`, `parametres-etat-aucun-resultat`,
`parametres-etat-chargement`, `parametres-etat-erreur` et
`parametres-etat-permission`, aux deux tailles. La modale et les etats sont
captures au-dessus de la vraie page, pas dans une maquette separee.

## 4. Diffs RMSE

`compare -metric RMSE capture reference diff.png`, captures 1440x1024,
campagne #87 du 2026-12-07 :

| Ecran | Reference | RMSE | Normalise | Ecart |
|---|---|---|---|---|
| Connexion | page-1-001 | 20598.9 | 0.31 | 31.43 % |
| Tableau de bord | page-2-002 | 11812.4 | 0.18 | 18.02 % |
| Employes | page-3-003 | 10106.2 | 0.15 | 15.42 % |
| Dossier employe | page-53-053 | 22923.5 | 0.35 | 34.98 % |
| Elements de paie | page-4-004 | 10091.2 | 0.15 | 15.40 % |
| Calcul de la paie | page-5-005 | 20545.2 | 0.31 | 31.35 % |
| Etat des paies | page-6-006 | 15329.3 | 0.23 | 23.39 % |
| Fiches de paie | page-7-007 | 11783.2 | 0.18 | 17.98 % |
| Parametres | page-8-008 | 10753.9 | 0.16 | 16.41 % |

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
- [x] Modale Nouvelle version sur `ModalOverlay`, focus trap, Esc, retour du
  focus et clic exterieur destructif/non destructif verifies par le harnais.
- [x] Cinq etats captures : vide, aucun resultat, chargement, erreur, permission.
- [x] Aucun montant, taux ou nom en dur ; aucune sauvegarde simulee.
- [x] 1440x1024 et 1280x800 : contenu defilant sans coupe horizontale.

### Ecrans livres

Toutes les routes du shell sont livrees. Parametres (#63) est capture avec la
modale Nouvelle version et les cinq etats transverses ; aucun ecran « a venir »
ne subsiste. Les ecarts de contenu sont justifies en section 4.

## 6. Ecarts et proprietaires

| Ecart | Proprietaire |
|---|---|
| Contraste texte/focus/bordures, libelle Identifiant, focus de la navigation active | corrige dans #87 |
| Ecran Elements de paie | livre dans #28 |
| Ecrans Calcul et Etat des paies | livres dans #62 |
| Apercu PDF/Excel et telechargement des documents | livre dans #32 ; nommage et chemins verrouilles par #33 |
| Ecrans Parametres, modales et etats transverses | livre dans #63 |
| Champs editables de la maquette Parametres sans service de mise a jour | supprimes par #63 |

Aucun autre ecart de fidelite n'est constate sur les neuf ecrans livres. Les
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
