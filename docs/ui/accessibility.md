# Accessibilite — WCAG 2.2 AA

Checklist d'implementation et de revue. Cible : WCAG 2.2 niveau AA pour les
ecrans desktop JavaFX.

## 1. Contrastes

| Combinaison | Usage | Verdict |
|---|---|---|
| `#0B2447` sur `#FFFFFF` | texte principal | AAA |
| `#64748B` sur `#FFFFFF` | texte secondaire 14 px | AA (>= 4.5:1) |
| `#0B2447` sur `#F28C28` | texte des boutons primaires | AA |
| `#FFFFFF` sur `#0B2447` | sidebar | AAA |
| `#F28C28` sur `#FFFFFF` | accents, pas de texte | interdit pour du texte |
| `#FFFFFF` sur `#F28C28` | — | interdit (contraste insuffisant) |
| `#15803D` sur `#F0FDF4` | succes | AA |
| `#B91C1C` sur `#FEF2F2` | danger | AA |
| `#8B6121` sur `#FFF7E8` | warning | AA |

Regles : ne jamais utiliser la couleur seule pour un statut. Verifier chaque
nouvelle paire avec un controle de contraste avant la PR.

## 2. Focus

- Anneau 2 px, contraste >= 3:1 entre l'etat focus et l'etat normal.
- Ne jamais supprimer le focus natif sans le remplacer.
- Sur fond orange, utiliser un anneau navy ; sur fond navy, un anneau orange ou
  blanc.
- Le focus reste visible dans les tables, les cartes cliquables et les modales.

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

## 4. Cibles

- 24x24 minimum (WCAG 2.5.8), 40x40 recommande pour les boutons icone.
- Espacement suffisant entre actions voisines.
- Les liens inline sont exemptes.

## 5. Formulaires

- Label associe a chaque champ ; pas de placeholder comme seul label.
- Requis signale par `*` et par `accessibleText`.
- Erreur : message texte + bordure + focus sur le premier champ en erreur.
- La saisie est preservee apres une erreur.
- Les messages sont en langage clair, sans code interne.

## 6. Tables

- En-tetes de colonnes exposes ; tri annonce.
- Chaque ligne a un nom lisible.
- Les montants sont lus avec leur unite (FCFA) et leur signe.
- Etat vide et chargement annonces, pas seulement visuels.

## 7. Graphiques

- Resume textuel sous le graphique : "Masse salariale de juin a novembre 2026,
  de 15,0 a 18,45 millions de FCFA, +4,2 % sur octobre."
- Les barres ont un `accessibleText` avec mois et valeur.
- Ne pas dependre de la couleur seule pour distinguer les series.

## 8. Lecteur d'ecran (JavaFX)

- `Node.setAccessibleRole(...)` pour les roles custom.
- `setAccessibleText(...)` sur les boutons icone (cloche, fermer, PDF).
- `Label.setLabelFor(...)` pour les champs.
- Les modales ont un role `DIALOG` et un titre accessible.
- Les notifications sont annoncees via `AccessibleNotification` ou un label
  `live` equivalent.

## 9. Mouvement et temps

- Pas d'animation bloquante ; transitions <= 200 ms.
- Pas de contenu clignotant.
- Les operations longues peuvent etre annulees.
- Les messages de succes restent jusqu'a fermeture explicite.

## 10. Verification

1. Parcours clavier complet : connexion -> tableau de bord -> calcul ->
   validation -> fiche.
2. Zoom/scale 125 %, 150 %, 200 % : aucun contenu coupe.
3. Contraste : outil de verification sur chaque paire.
4. Lecteur d'ecran : NVDA (Windows) ou VoiceOver (macOS) sur les 3 ecrans
   principaux.
5. 1280x800 : tableaux scrollables, KPI 2x2, modales dans l'ecran.
6. Checklist remplie dans la PR.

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
