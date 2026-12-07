# Accessibilite — WCAG 2.2 AA

Checklist d'implementation et de revue. Cible : WCAG 2.2 niveau AA pour les
ecrans desktop JavaFX.

## 1. Contrastes

| Combinaison | Usage | Verdict |
|---|---|---|
| `#0B2447` sur `#FFFFFF` | texte principal | AAA (15.47:1) |
| `#64748B` sur `#FFFFFF` | texte secondaire 14 px | AA (4.76:1) |
| `#64748B` sur `#F5F7FB` | texte secondaire sur fond de page | **FAIL (4.44:1 < 4.5)** |
| `#94A3B8` sur `#FFFFFF` | placeholder de champ | **FAIL (2.56:1 < 4.5)** |
| `#0B2447` sur `#F28C28` | texte des boutons primaires | AA (6.30:1) |
| `#FFFFFF` sur `#0B2447` | sidebar | AAA (15.47:1) |
| `#F28C28` sur `#FFFFFF` | accents, pas de texte | interdit pour du texte (2.45:1) |
| `#FFFFFF` sur `#F28C28` | — | interdit (2.45:1) |
| `#15803D` sur `#F0FDF4` | succes | AA (4.79:1) |
| `#B91C1C` sur `#FEF2F2` | danger | AA (5.91:1) |
| `#8B6121` sur `#FFF7E8` | warning | AA (5.15:1) |
| `#1D4ED8` sur `#EFF6FF` | information | AA (6.16:1) |

Regles : ne jamais utiliser la couleur seule pour un statut. Verifier chaque
nouvelle paire avec un controle de contraste avant la PR.

Les valeurs sont recalculees par `./scripts/ui-snapshots.sh`
(`target/ui-snapshots/audit-contraste.txt`). Les ecarts identifies par l'audit
#61 sont suivis dans **#87** : texte secondaire sur page, placeholder, anneau de
focus, bordure de champ et focus de la navigation active.

## 2. Focus

- Anneau 2 px, contraste >= 3:1 entre l'etat focus et l'etat normal.
- Ne jamais supprimer le focus natif sans le remplacer.
- Sur fond orange, utiliser un anneau navy ; sur fond navy, un anneau orange ou
  blanc.
- Le focus reste visible dans les tables, les cartes cliquables et les modales.

Etat livre au 2026-12-06 : l'anneau orange `#F28C28` passe sur navy (6.30:1)
mais echoue sur surface blanche (2.45:1) et sur fond de page (2.29:1). L'entree
de navigation active cumule un anneau orange sur fond orange (1.00:1) : le focus
est present dans le modele mais invisible. L'anneau navy du bouton primaire passe
(6.30:1). Voir **#87**.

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
- Les tables ont un focus de ligne visible et des en-tetes lisibles.

Parcours execute dans #61 sur `DISPLAY=:0` (voir section 10) : Tab/Shift+Tab sur
la connexion, Tab sur les sept entrees de navigation, Espace pour ouvrir
Employes, Echap pour fermer le dossier avec retour du focus, F5 pour actualiser.
Les modales et Ctrl+S restent a rejouer dans une campagne dediee.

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

Ecart #61 : dans `login.fxml`, le libelle « Identifiant » n'obtient pas de
`labelFor` effectif (`null`) parce qu'il precede le champ. « Mot de passe » est
correctement associe. Le champ Identifiant n'a pas d'`accessibleText` de secours.
Voir **#87**.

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
- Les notifications sont annoncees via `AccessibleNotification` ou un label
  `live` equivalent.

Verifie par lecture du code : `ModalOverlay` et `Drawer` exposent
`AccessibleRole.DIALOG` et un titre ; les boutons icone du shell, du drawer et
de la connexion ont un `accessibleText`. NVDA et VoiceOver n'ont pas ete
executes (section 10).

## 9. Mouvement et temps

- Pas d'animation bloquante ; transitions <= 200 ms.
- Pas de contenu clignotant.
- Les operations longues peuvent etre annulees.
- Les messages de succes restent jusqu'a fermeture explicite.

Les transitions de recherche (250 ms) et d'affichage sont non bloquantes. Le
bandeau de succes Employes disparait apres 6 s ; ce delai est a arbitrer avec la
regle « reste jusqu'a fermeture explicite » (**#87** si retenu).

## 10. Verification executee (#61)

Commande : `./scripts/ui-snapshots.sh` sur `DISPLAY=:0`, Java 21.0.13.1,
JavaFX 21.0.13.1, ImageMagick 6.9.12.

Preuves dans `target/ui-snapshots/` :

- `audit-contraste.txt` : calcul WCAG, valeurs lues dans `tokens.css` ;
- `audit-clavier.txt` : ordre de tabulation, activation, Echap, F5 ;
- `audit-focus-connexion.png`, `audit-focus-navigation.png`,
  `audit-focus-nav-actif.png` : focus visible, chacun exactement en 1280x800 ;
- 18 captures 1440x1024 et 1280x800, dimensions verifiees ;
- deux planches contact et neuf diffs RMSE.

### 10.1 Clavier et focus (execute)

Connexion, scene 1280x800 :

```text
Focus initial : TextField (labelFor nul)
Tab 1 : champ Identifiant -> Mot de passe
Tab 2 : Mot de passe -> Afficher le mot de passe
Tab 3 : Afficher le mot de passe -> Se connecter
Tab 4 : Se connecter -> champ Identifiant
Shift+Tab : Mot de passe -> champ Identifiant
```

Shell, scene 1280x800 :

```text
Tab 1..6 : Tableau de bord -> Employes -> Elements -> Calcul -> Etat -> Fiches -> Parametres
Espace sur Employes : liste chargee, 42 lignes
Ouverture du dossier : panneau present, focus sur Fermer le panneau
Echap : panneau ferme, focus rendu a Ouvrir le dossier de ABENA Alice
F5 : route Employes rechargee, 42 lignes
```

Constats :

- Le focus est visible sur les entrees inactives (orange sur navy, 6.30:1).
- Le focus de l'entree active est invisible (orange sur orange, 1.00:1, #87).
- L'anneau des champs et boutons secondaires est visible mais sous 3:1 (#87).
- Le panneau dossier capture le focus, ferme sur Echap et rend le focus au
  declencheur : conforme.
- Verdict genere : `AUDIT_CLAVIER: PASS`. Le script refuse `PASS` si un bouton
  manque, si Echap laisse le panneau ouvert, si F5 laisse zero ligne ou si un
  pas de tabulation ne deplace pas le focus. Un seam
  `--audit-panne=<accueil|employes|dossier>` verifie ces echecs en execution.

### 10.2 Contrastes (execute)

| Paire | Ratio | Verdict |
|---|---|---|
| Texte principal / surface | 15.47:1 | PASS |
| Texte secondaire / surface | 4.76:1 | PASS |
| Texte secondaire / page | 4.44:1 | FAIL |
| Placeholder / surface | 2.56:1 | FAIL |
| Bouton primaire | 6.30:1 | PASS |
| Sidebar | 15.47:1 | PASS |
| Succes, danger, warning, info | 4.79 a 6.16:1 | PASS |
| Focus orange / surface | 2.45:1 | FAIL |
| Focus orange / page | 2.29:1 | FAIL |
| Focus orange / navy | 6.30:1 | PASS |
| Focus navy / orange | 6.30:1 | PASS |
| Bordure de champ / surface | 1.46:1 | FAIL |

Les correctifs sont hors #61 et suivis dans **#87**.

### 10.3 Tailles et zoom (execute)

- 1440x1024 : 9 captures produites (4 ecrans reels, 5 placeholders), scene forcee.
- 1280x800 : 9 captures produites, taille de repli exigee par le contrat.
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
- Pieges de focus des modales et Ctrl+S : controles par lecture du code et des
  tests, pas rejoues dans ce harnais.
- Navigation par fleches dans les tables : non rejouee.

## 11. Criteres WCAG vises

- 1.4.3 Contrast (Minimum) — AA
- 1.4.11 Non-text Contrast — AA
- 2.1.1 Keyboard — A
- 2.4.3 Focus Order — A
- 2.4.7 Focus Visible — AA
- 2.4.13 Focus Appearance — AAA (cible interne)
- 2.5.8 Target Size (Minimum) — AA
- 3.3.1 Error Identification — A
- 3.3.3 Error Suggestion — AA
- 4.1.2 Name, Role, Value — A

## 12. Definition of done accessibilite

1. Chaque paire de contraste est calculee et consignee.
2. Le parcours clavier des ecrans livres est rejoue sur un affichage reel.
3. Le focus est capture au moins une fois par ecran critique.
4. Les ecarts sont listes avec une issue.
5. Les elements non executes (NVDA/VoiceOver, zoom OS) sont declares.
6. `./scripts/ui-snapshots.sh` reste vert et les captures sont jointes a la PR.
