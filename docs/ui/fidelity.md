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

## 2. Procedure de capture JavaFX

Le harnais complet est livre par E7.6 (#61).

1. Lancer `SnapshotApp` sur un affichage reel (Xvfb n'est pas installe).
2. Charger chaque ecran avec la fixture E7.4 (#59).
3. Forcer la scene en 1440x1024, puis 1280x800.
4. Ecrire les PNG dans `target/ui-snapshots/`.
5. Generer une planche contact.
6. Comparer avec `design/reference/` via ImageMagick :

```bash
compare -metric RMSE target/ui-snapshots/dashboard-1440.png \
  design/reference/page-2-002.png /tmp/diff.png
```

ImageMagick 6 est disponible (`compare`). Ne pas ajouter TestFX/Monocle sans
decision explicite.

## 3. Tolerance

| Element | Tolerance |
|---|---|
| Palette | exacte (hex) |
| Sidebar / top bar | exact (236 / 76) |
| Rayons, ombres | exacts |
| Hauteur de ligne | 48 px (confortable 56) |
| Typographie | tailles/poids exacts ; rendu de texte different accepte |
| Structure | exacte (hierarchie, ordre, densite) |
| Etats | tous presents |
| Contenu | copie francaise exacte ; donnees de demonstration |

Le rendu de texte varie entre Figma/macOS et JavaFX/Linux. La structure, les
couleurs et les tailles ne varient pas.

## 4. Checklist par ecran

- [ ] Palette et tokens respectes.
- [ ] Sidebar 236 px, top bar 76 px.
- [ ] Cartes 12 px, controles 8 px, ombres conformes.
- [ ] Lignes de table 48 px, en-tete 44 px.
- [ ] Type scale et poids conformes.
- [ ] Etats hover/focus/disabled visibles.
- [ ] Etats vide/chargement/erreur.
- [ ] 1440x1024 et 1280x800.
- [ ] Parcours clavier.
- [ ] Contraste AA.
- [ ] Aucun total en dur, aucune affordance factice.

## 5. Revue de PR

Joindre :

1. Une capture 1440x1024 de l'ecran.
2. Une capture 1280x800.
3. La checklist remplie.
4. Les ecarts justifies (s'il y en a).

Un ecart de fidelite non justifie bloque la PR.
