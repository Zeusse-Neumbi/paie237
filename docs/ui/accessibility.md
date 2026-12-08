# Accessibilite — WCAG 2.2 AA

Checklist d'implementation et de revue. Cible : WCAG 2.2 niveau AA pour les
ecrans desktop JavaFX.

La conformite globale n'est pas revendiquee : les contrastes, le focus, le
clavier et les libelles des ecrans livres sont verifies par le harnais, mais
NVDA, VoiceOver et le zoom OS en densite reelle restent non executes
(section 10.4).

## 1. Contrastes

Ratios recalculés apres #87. La colonne « Combinaison » donne la valeur apres
correction ; la colonne « Avant » rappelle le ratio mesure par #61 avec l'ancien
jeton.

| Combinaison (apres) | Usage | Avant | Apres |
|---|---|---|---|
| `#0B2447` sur `#FFFFFF` | texte principal | 15.47:1 AAA | 15.47:1 AAA |
| `#5B6B80` sur `#FFFFFF` | texte secondaire 14 px | 4.76:1 AA | 5.44:1 AA |
| `#5B6B80` sur `#F5F7FB` | texte secondaire sur page | **4.44:1 FAIL** | **5.07:1 PASS** |
| `#64748B` sur `#FFFFFF` | placeholder de champ | **2.56:1 FAIL** | **4.76:1 PASS** |
| `#0B2447` sur `#F28C28` | texte des boutons primaires | 6.30:1 AA | 6.30:1 AA |
| `#FFFFFF` sur `#0B2447` | sidebar | 15.47:1 AAA | 15.47:1 AAA |
| `#0B2447` sur `#FFFFFF` | anneau de focus sur surface | **2.45:1 FAIL** | **15.47:1 PASS** |
| `#0B2447` sur `#F5F7FB` | anneau de focus sur page | **2.29:1 FAIL** | **14.42:1 PASS** |
| `#F28C28` sur `#0B2447` | anneau de focus sur navy | 6.30:1 PASS | 6.30:1 PASS |
| `#0B2447` sur `#F28C28` | focus de la navigation active | **1.00:1 FAIL** | **6.30:1 PASS** |
| `#7A8CA3` sur `#FFFFFF` | bordure de champ sur surface | **1.46:1 FAIL** | **3.44:1 PASS** |
| `#7A8CA3` sur `#F5F7FB` | bordure de champ sur page | **1.36:1 FAIL** | **3.21:1 PASS** |
| `#15803D` sur `#F0FDF4` | succes | 4.79:1 AA | 4.79:1 AA |
| `#B91C1C` sur `#FEF2F2` | danger | 5.91:1 AA | 5.91:1 AA |
| `#8B6121` sur `#FFF7E8` | warning | 5.15:1 AA | 5.15:1 AA |
| `#1D4ED8` sur `#EFF6FF` | information | 6.16:1 AA | 6.16:1 AA |

Regles : ne jamais utiliser la couleur seule pour un statut. Verifier chaque
nouvelle paire avec un controle de contraste avant la PR.

Jetons modifies : `-cp-muted` `#64748B` -> `#5B6B80`, `-cp-muted-light`
`#94A3B8` -> `#64748B`, `-cp-border-strong` `#CAD7E8` -> `#7A8CA3`,
`-cp-focus` `#F28C28` -> `#0B2447`. Le nouvel anneau clair
`-cp-focus-on-dark: #F28C28` reste reserve aux fonds navy. `-cp-chart-1`
conserve `#CAD7E8` : c'est un remplissage de graphique, pas une bordure de
champ.

Les valeurs sont recalculees par `./scripts/ui-snapshots.sh`
(`target/ui-snapshots/audit-contraste.txt`). Depuis #87, un `FAIL` de contraste
rend le harnais non nul : il ne peut plus afficher `PASS` avec un ecart.
`ThemeTest` rejoue les memes seuils dans le gate `tests`.

## 2. Focus

- Anneau 2 px, contraste >= 3:1 entre l'etat focus et l'etat normal.
- Ne jamais supprimer le focus natif sans le remplacer.
- Sur fond clair, utiliser l'anneau navy `-cp-focus` ; sur fond navy, l'anneau
  orange `-cp-focus-on-dark` ; sur fond orange, l'anneau navy.
- Le focus reste visible dans les tables, les cartes cliquables et les modales.

Etat livre apres #87 : l'anneau navy `#0B2447` passe 15.47:1 sur surface,
14.42:1 sur page et 6.30:1 sur orange. L'anneau orange `#F28C28` reste reserve
au fond navy (6.30:1). L'entree de navigation active utilise un anneau navy sur
fond orange (6.30:1) : le focus est desormais visible, alors qu'il etait a
1.00:1 avant #87. Le champ focalise conserve sa bordure `-cp-border-strong` et
ajoute l'anneau navy.

`ThemeTest.leFocusDeLaNavigationActiveEstVisibleSurOrange` verifie la cascade
`.nav-item-actif:focused` apres `.nav-item:focused` et les deux jetons. Le
harnais capture `audit-focus-nav-actif.png`, `audit-focus-navigation.png` et
`audit-focus-connexion.png`.

## 3. Clavier

| Touche | Action |
|---|---|
| Tab / Shift+Tab | navigation dans l'ordre visuel |
| Entree | action par defaut / soumettre |
| Espace | activer un bouton, une case |
| Esc | fermer la modale / le panneau / le menu |
| Fleches | naviguer dans une table, un menu, un groupe |
| Ctrl+S | enregistrer |
| Ctrl+Entree | lancer le calcul |
| F5 | actualiser |

- Aucune action disponible uniquement au survol.
- Les modales capturent le focus et le rendent au declencheur.
- Exception documentee : la modale de saisie « Nouvelle version » refuse le clic
  exterieur pour ne pas perdre les taux, plafonds et le barème en cours ; Esc
  reste disponible. Ce n'est pas une confirmation destructive.
- Les tables ont un focus de ligne visible et des en-tetes lisibles.

Parcours execute dans la campagne finale #61 du 2026-12-08, apres #87 et #63,
sur `DISPLAY=:0` (voir section 10) : Tab/Shift+Tab sur la connexion, Tab sur les
sept entrees de navigation, Espace pour ouvrir Employes, Echap pour fermer le
dossier avec retour du focus, F5 pour actualiser, puis ouverture de la modale
« Nouvelle version » : focus initial dans la modale, douze Tab et un Shift+Tab
pieges, clic exterieur refuse sur la modale destructive, Echap avec retour du
focus au declencheur et clic exterieur accepte sur une modale non destructive.
Ctrl+S reste verifie par le controleur, pas rejoue dans le harnais.

## 4. Cibles

- 24x24 minimum (WCAG 2.5.8), 40x40 recommande pour les boutons icone.
- Espacement suffisant entre actions voisines.
- Les liens inline sont exemptes.

Boutons icone du shell et du drawer : 40x40 px. Boutons de ligne de table :
cible textuelle « Voir → » avec `accessibleText`. Aucune cible mesuree sous
24x24 dans les captures.

## 5. Formulaires

- Label associe a chaque champ ; pas de placeholder comme seul label.
- Requis signale par `*` et par `accessibleText`.
- Erreur : message texte + bordure + focus sur le premier champ en erreur.
- La saisie est preservee apres une erreur.
- Les messages sont en langage clair, sans code interne.

Correctif #87 : `login.fxml` declare `fx:id="identifiantLabel"` et
`LoginController.initialize()` appelle `identifiantLabel.setLabelFor(loginField)`.
Le libelle « Identifiant » cible donc effectivement le champ, et
`loginField.setAccessibleText("Identifiant")` fournit un nom de secours.
« Mot de passe » reste associe ; le bouton oeil met a jour `labelFor` vers le
`PasswordField` ou le `TextField` visible a chaque bascule, sans jamais pointer
vers le champ masque.

Le harnais echoue desormais si l'un des deux libelles n'a pas de cible ou si un
champ de connexion n'a pas de nom accessible. Il active aussi le bouton oeil
dans les deux sens et verifie que `labelFor` suit le champ visible ou masque
(section 10.1). Ces regressions sont executees sur `DISPLAY=:0` ; le toolkit
JavaFX n'ayant pas de mode headless dans les gates CI, elles ne sont pas
rejouees par JUnit.

## 6. Tables

- En-tetes de colonnes exposes ; tri annonce.
- Chaque ligne a un nom lisible.
- Les montants sont lus avec leur unite (FCFA) et leur signe.
- Etat vide et chargement annonces, pas seulement visuels.

La table Employes expose `accessibleText` sur la table, chaque cellule d'employe
et chaque action « Ouvrir le dossier de ... ». Le montant brut porte « FCFA »
dans son `accessibleText` ; l'absence de bulletin est annoncee « Paie non
calculee pour cette periode ».

## 7. Graphiques

- Resume textuel sous le graphique : « Masse salariale de juin a novembre 2026,
  de 15,0 a 18,45 millions de FCFA, +4,2 % sur octobre. »
- Les barres ont un `accessibleText` avec mois et valeur.
- Ne pas dependre de la couleur seule pour distinguer les series.

`MiniBarChart` expose le resume et un `accessibleText` par barre. La capture du
tableau de bord montre le resume sous le graphique.

## 8. Lecteur d'ecran (JavaFX)

- `Node.setAccessibleRole(...)` pour les roles custom.
- `setAccessibleText(...)` sur les boutons icone (cloche, fermer, PDF).
- `Label.setLabelFor(...)` pour les champs.
- Les modales ont un role `DIALOG` et un titre accessible.
- Les bandeaux exposent un texte et une description de role
  (`setAccessibleRoleDescription`). JavaFX 21 ne fournit ni
  `AccessibleNotification` ni live region ARIA : l'annonce automatique d'un
  bandeau n'est donc pas garantie et n'a pas ete verifiee avec un lecteur
  d'ecran. Le bandeau reste affiche jusqu'a fermeture explicite pour permettre
  sa relecture.

Verifie par lecture du code : `ModalOverlay` et `Drawer` exposent
`AccessibleRole.DIALOG` et un titre ; les boutons icone du shell, du drawer, de
la connexion et des bandeaux ont un `accessibleText`. NVDA et VoiceOver n'ont
pas ete executes (section 10.4).

## 9. Mouvement et temps

- Pas d'animation bloquante ; transitions <= 200 ms.
- Pas de contenu clignotant.
- Les operations longues peuvent etre annulees.
- Les messages de succes restent jusqu'a fermeture explicite.

Les transitions de recherche (250 ms) et d'affichage sont non bloquantes. Le
bandeau de succes Employes ne disparait plus automatiquement : il reste jusqu'a
fermeture explicite (bouton « Fermer le message », deja present), conformement a
la regle ci-dessus. Avant #87, il disparaissait apres 6 s, ce qui retirait le
retour avant qu'un utilisateur lent ou un lecteur d'ecran puisse le lire. Le
texte et la variante sont exposes via `accessibleText` et
`accessibleRoleDescription`; l'annonce automatique reste non verifiee avec
NVDA/VoiceOver (JavaFX 21 n'a pas de live region). Le harnais declenche un
archivage reel sur la base de demonstration, attend 6.5 s, verifie que le
bandeau est toujours la, puis le ferme et verifie sa disparition (section
10.1). Ce controle n'est pas rejoue par JUnit faute de toolkit JavaFX headless
dans les gates CI.

## 10. Verification executee (#61 finale, #63, #87)

Commande : `./scripts/ui-snapshots.sh` sur `DISPLAY=:0`, Java 21.0.13.1,
JavaFX 21.0.13.1, ImageMagick 6.9.12. Derniere campagne : 2026-12-08.

Preuves dans `target/ui-snapshots/` :

- `audit-contraste.txt` : calcul WCAG, valeurs lues dans `tokens.css` ;
- `audit-clavier.txt` : ordre de tabulation, activation, Echap, F5, focus trap
  et retour du focus de la modale ;
- `audit-focus-connexion.png`, `audit-focus-navigation.png`,
  `audit-focus-nav-actif.png` : focus visible, chacun exactement en 1280x800 ;
- **34 captures** 1440x1024 et 1280x800 (17 par taille), dimensions verifiees :
  neuf ecrans, deux vues complementaires, modale et cinq etats Parametres ;
- deux planches contact et neuf diffs RMSE.

Les blocs ci-dessous sont la sortie brute de la campagne finale du 2026-12-08.
Les PNG generes ne sont pas versionnes ; ils restent dans
`target/ui-snapshots/`.

### 10.1 Clavier et focus (execute)

```text
PAIE 237 - audit clavier, focus et tailles
Genere le : 2026-12-08T15:02:29.398863797
Affichage : DISPLAY=:0

1. Connexion - ordre de tabulation (scene 1280x800)
Focus initial : TextField [Identifiant]
Libelle « Identifiant » associé : TextField (PASS)
Libelle « Mot de passe » associé : PasswordField (PASS)
Champs sans nom accessible : aucun
Tab 1 : TextField [Identifiant] -> PasswordField [Mot de passe]
Tab 2 : PasswordField [Mot de passe] -> Button [Afficher le mot de passe]
Tab 3 : Button [Afficher le mot de passe] -> Button [Se connecter →]
Tab 4 : Button [Se connecter →] -> TextField [Identifiant]
Tab 5 : TextField [Identifiant] -> PasswordField [Mot de passe]
Shift+Tab : PasswordField [Mot de passe] -> TextField [Identifiant]
Oeil, mot de passe affiche : champ visible=true, labelFor=TextField visible (PASS), nom accessible=present
Oeil, mot de passe masque : champ masque=true, labelFor=PasswordField (PASS)

2. Shell - navigation au clavier (scene 1280x800)
Focus nav actif : NavItem [Tableau de bord] · anneau focused=true · anneau navy sur fond orange = 6.30:1
Focus nav inactif : NavItem [Employés] · anneau orange sur navy = 6.30:1
Tab 1 : NavItem [Tableau de bord] -> NavItem [Employés]
Tab 2 : NavItem [Employés] -> NavItem [Éléments de paie]
Tab 3 : NavItem [Éléments de paie] -> NavItem [Calcul de la paie]
Tab 4 : NavItem [Calcul de la paie] -> NavItem [État des paies]
Tab 5 : NavItem [État des paies] -> NavItem [Fiches de paie]
Tab 6 : NavItem [Fiches de paie] -> NavItem [Maintenance]
Espace sur « Employés » : liste chargee, 42 lignes visibles.
Ouverture du dossier : panneau present, focus=Button [Fermer le panneau]
Echap : panneau ferme, focus rendu a Button [Ouvrir le dossier de ABENA Alice]
F5 : route « Employés » rechargee, 42 lignes visibles.

Bandeau de succes Employes : persistance et fermeture
Bandeau de succes Employes : affiche=oui
Bandeau de succes apres 6.5 s : present (PASS)
Fermeture explicite du bandeau : retire (PASS)

3. Modales Parametres - Esc, focus trap, retour du focus, clic exterieur
Focus initial dans la modale : oui (PASS) · DatePicker [Date d'effet]
Tab 1 : TextField [Taux salarié (%)] (dans la modale)
Tab 2 : TextField [Taux patronal (%)] (dans la modale)
Tab 3 : TextField [Plafond (FCFA)] (dans la modale)
Tab 4 : TextField [Taux salarié (%)] (dans la modale)
Tab 5 : TextField [Taux patronal (%)] (dans la modale)
Tab 6 : TextField [Taux salarié (%)] (dans la modale)
Tab 7 : TextField [Taux patronal (%)] (dans la modale)
Tab 8 : TextField [Taux salarié (%)] (dans la modale)
Tab 9 : TextField [Taux patronal (%)] (dans la modale)
Tab 10 : TextField [Taux salarié (%)] (dans la modale)
Tab 11 : TextField [Taux patronal (%)] (dans la modale)
Tab 12 : TextField [Borne min (FCFA)] (dans la modale)
Shift+Tab : TextField [Taux patronal (%)] (dans la modale)
Clic exterieur, modale de saisie destructive (exception) : reste ouverte (PASS)
Esc : modale fermee, focus rendu au declencheur : oui (PASS)
Clic exterieur, modale non destructive : fermee (PASS)

4. Tailles et equivalents de zoom
1440x1024 : 17 captures produites (ecrans reels, modale et cinq etats), scene forcee.
1280x800  : 17 captures produites, taille de repli exigee par le contrat.
Le meme viewport logique 1280x800 correspond a 125 % sur un ecran 1600x1000,
150 % sur 1920x1200 et 200 % sur 2560x1600 : aucun contenu horizontal coupe.
Limite : la densite de pixels de ces ecrans n'a pas ete capturee ici.

5. Non execute
- NVDA (Windows) : indisponible sur cette machine Linux.
- VoiceOver (macOS) : indisponible sur cette machine Linux.
- Zoom OS 125/150/200 % en densite reelle : ecran de developpement 1536x864.
- Ctrl+S de la modale Nouvelle version : verifie par le controleur, pas rejoue ici.
- Annonce automatique des bandeaux : JavaFX 21 n'expose pas de live region ;
  le bandeau reste jusqu'a fermeture explicite et son texte est expose, mais
  l'annonce NVDA/VoiceOver n'a pas ete verifiee.

6. Verdict
AUDIT_CLAVIER: PASS
```

Constats :

- Le focus est visible sur les entrees inactives (orange sur navy, 6.30:1) et
  sur l'entree active (navy sur orange, 6.30:1).
- Les champs et boutons secondaires utilisent l'anneau navy : 15.47:1 sur
  surface, 14.42:1 sur page.
- « Identifiant » et « Mot de passe » sont associes a leur champ
  (`TextField (PASS)`, `PasswordField (PASS)`) et aucun champ n'est sans nom.
- La bascule oeil est activee deux fois : `labelFor` cible le `TextField`
  visible, puis le `PasswordField` masque, avec un nom accessible present.
- Le bandeau de succes Employes est encore present apres 6.5 s et n'est retire
  que par une fermeture explicite : pas de disparition automatique.
- Le panneau dossier capture le focus, ferme sur Echap et rend le focus au
  declencheur : conforme.
- La modale « Nouvelle version » donne le focus initial au `DatePicker`, garde
  le focus sur 12 Tab puis un Shift+Tab, refuse le clic exterieur sur la saisie
  destructive, ferme sur Esc en rendant le focus au declencheur et accepte le
  clic exterieur sur une modale non destructive : conforme.
- Verdict genere : `AUDIT_CLAVIER: PASS`. Le script refuse `PASS` si un bouton
  manque, si un libelle n'est pas associe, si un champ n'a pas de nom, si la
  bascule du mot de passe ne suit pas le champ cible, si le bandeau de succes
  disparait avant 6.5 s ou survit a sa fermeture, si Echap laisse le panneau
  ouvert, si F5 laisse zero ligne ou si un pas de tabulation ne deplace pas le
  focus. Un seam `--audit-panne=<accueil|employes|dossier>` verifie ces echecs
  en execution.
- Ces deux regressions sont executees par le harnais sur `DISPLAY=:0`, pas par
  un test JUnit : le toolkit JavaFX n'a pas de mode headless dans les gates CI
  (pas de Monocle, pas de Xvfb). Le harnais n'est donc pas un check CI.

### 10.2 Contrastes (execute)

```text
4. Audit de contraste WCAG 2.2 AA (valeurs lues dans tokens.css)
Seuils : texte 4.5:1, composants et focus 3:1.

COMBINAISON                          AVANT      ARRIERE    RATIO    VERDICT
Texte principal sur surface          #0B2447    #FFFFFF    15,47    PASS (seuil 4,5)
Texte secondaire sur surface         #5B6B80    #FFFFFF    5,44     PASS (seuil 4,5)
Texte secondaire sur page            #5B6B80    #F5F7FB    5,07     PASS (seuil 4,5)
Texte secondaire sur surface-alt     #5B6B80    #FAFBFD    5,25     PASS (seuil 4,5)
Texte secondaire sur orange-soft     #5B6B80    #FFF1DF    4,90     PASS (seuil 4,5)
Texte discret sur surface            #64748B    #FFFFFF    4,76     PASS (seuil 4,5)
Texte de bouton primaire             #0B2447    #F28C28    6,30     PASS (seuil 4,5)
Sidebar navy                         #FFFFFF    #0B2447    15,47    PASS (seuil 4,5)
Succes                               #15803D    #F0FDF4    4,79     PASS (seuil 4,5)
Danger                               #B91C1C    #FEF2F2    5,91     PASS (seuil 4,5)
Avertissement                        #8B6121    #FFF7E8    5,15     PASS (seuil 4,5)
Information                          #1D4ED8    #EFF6FF    6,16     PASS (seuil 4,5)
Anneau focus sur surface             #0B2447    #FFFFFF    15,47    PASS (seuil 3,0)
Anneau focus sur page                #0B2447    #F5F7FB    14,42    PASS (seuil 3,0)
Anneau focus sur orange              #0B2447    #F28C28    6,30     PASS (seuil 3,0)
Anneau focus sur navy                #F28C28    #0B2447    6,30     PASS (seuil 3,0)
Bordure de champ sur surface         #7A8CA3    #FFFFFF    3,44     PASS (seuil 3,0)
Bordure de champ sur page            #7A8CA3    #F5F7FB    3,21     PASS (seuil 3,0)

Ecarts constates :
- Aucun.
Seuils rejoues a chaque campagne ; un verdict en echec fait echouer le harnais (#87).
```

Les 18 paires passent. Le harnais retourne un code non nul si une paire
echoue, et `ThemeTest` rejoue les seuils de texte, de focus et de bordure dans
le gate `tests`.

### 10.3 Tailles et zoom (execute)

- 1440x1024 : 17 captures produites (ecrans reels, modale et cinq etats), scene forcee.
- 1280x800 : 17 captures produites, taille de repli exigee par le contrat.
- Aucune barre horizontale sur le shell ; les tableaux et le contenu defilent
  verticalement.
- Le viewport logique 1280x800 correspond a 125 % sur un ecran 1600x1000, 150 %
  sur 1920x1200 et 200 % sur 2560x1600. Le layout ne coupe pas horizontalement a
  cette taille ; la densite de pixels de ces ecrans n'a pas ete capturee ici.

### 10.4 Non execute

- NVDA (Windows) : indisponible sur cette machine Linux.
- VoiceOver (macOS) : indisponible sur cette machine Linux.
- Zoom OS 125/150/200 % en densite reelle : l'ecran de developpement est
  1536x864 ; seule l'equivalence de viewport logique est verifiee.
- Ctrl+S de la modale Nouvelle version : controle par le code et les tests,
  pas rejoue dans ce harnais.
- Une seule modale reelle est capturee (« Nouvelle version ») ; les variantes
  `SUCCES`, `ERREUR`, `EXPORT` et `CONFIRMATION` sont couvertes par
  `ModalOverlayTest`, pas par des captures.
- Navigation par fleches dans les tables : non rejouee.
- Annonce automatique des bandeaux par un lecteur d'ecran : JavaFX 21 n'expose
  pas de live region ARIA ; le texte est expose et le bandeau persiste, mais
  l'annonce NVDA/VoiceOver n'a pas ete verifiee.
- Conformite WCAG 2.2 AA globale : non revendiquee tant que ces points ne sont
  pas executes.

## 11. Criteres WCAG vises

- 1.3.1 Info and Relationships — A
- 1.4.3 Contrast (Minimum) — AA
- 1.4.11 Non-text Contrast — AA
- 2.1.1 Keyboard — A
- 2.4.3 Focus Order — A
- 2.4.7 Focus Visible — AA
- 2.4.13 Focus Appearance — AAA (cible interne)
- 2.5.8 Target Size (Minimum) — AA
- 3.3.1 Error Identification — A
- 3.3.2 Labels or Instructions — A
- 3.3.3 Error Suggestion — AA
- 4.1.2 Name, Role, Value — A
- 4.1.3 Status Messages — AA (texte expose, annonce automatique non verifiee)

## 12. Definition of done accessibilite

1. Chaque paire de contraste est calculee et consignee.
2. Le parcours clavier des ecrans livres est rejoue sur un affichage reel.
3. Le focus est capture au moins une fois par ecran critique.
4. Les ecarts sont listes avec une issue.
5. Les elements non executes (NVDA/VoiceOver, zoom OS) sont declares.
6. `./scripts/ui-snapshots.sh` reste vert et les captures sont jointes a la PR.
