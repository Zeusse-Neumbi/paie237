# Design system JavaFX

Reference d'implementation des tokens et composants. La source de marque est
`design/DESIGN.md` ; ce document ajoute le mapping JavaFX.

## 1. Tokens

### 1.1 Couleurs

```css
/* src/main/resources/cm/paie237/ui/theme/tokens.css */
.root {
    -cp-navy: #0B2447;
    -cp-navy-soft: #12325C;
    -cp-orange: #F28C28;
    -cp-orange-hover: #E07B1A;
    -cp-orange-soft: #FFF1DF;
    -cp-page: #F5F7FB;
    -cp-surface: #FFFFFF;
    -cp-surface-alt: #FAFBFD;
    -cp-border: #E8EDF5;
    -cp-border-strong: #7A8CA3;
    -cp-text: #0B2447;
    -cp-muted: #5B6B80;
    -cp-muted-light: #64748B;
    -cp-success: #15803D;
    -cp-success-bg: #F0FDF4;
    -cp-warning: #8B6121;
    -cp-warning-bg: #FFF7E8;
    -cp-danger: #B91C1C;
    -cp-danger-bg: #FEF2F2;
    -cp-info: #1D4ED8;
    -cp-info-bg: #EFF6FF;
    -cp-chart-1: #CAD7E8;
    -cp-chart-2: #F28C28;
    -cp-chart-3: #15803D;
    -cp-chart-4: #0B2447;
    -cp-focus: #0B2447;
    -cp-focus-on-dark: #F28C28;
}
```

Regles :

- Les couleurs sont des **looked-up colors** JavaFX, pas des variables CSS.
- Ne jamais utiliser `-fx-text-fill: white` sur orange. Utiliser `-cp-navy`.
- Les statuts combinent couleur + texte/icone.
- Contraste : texte 4.5:1, UI 3:1, focus 3:1.
- `-cp-focus` (navy) est l'anneau par defaut sur les surfaces claires ;
  `-cp-focus-on-dark` (orange) est reserve aux fonds navy. Sur orange,
  l'anneau navy passe 6.30:1.

### 1.2 Typographie

Police : **Inter** embarquee dans `ui/fonts/`. Chargement via `Font.loadFont` au
demarrage, avant le premier ecran.

| Style | Taille / interligne | Poids | Classe JavaFX |
|---|---|---|---|
| display | 44/52 | 700 | `.text-display` |
| page title | 28/36 | 700 | `.page-title` |
| section | 20/28 | 600 | `.section-title` |
| card title | 16/24 | 600 | `.card-title` |
| body | 14/20 | 400 | `.text-body` |
| body strong | 14/20 | 600 | `.text-strong` |
| small | 12/16 | 400 | `.text-small` |
| label | 10/14, 0.08em | 700 | `.text-label` |
| kpi | 32/40 | 700 | `.kpi-value` |
| money | 14/20 | 500/600 | `.money` |
| mono | 13/18 | 500 | `.mono` |

Regles : pas plus de trois poids par ecran ; montants a droite ; espace
insecable pour les milliers ; FCFA dans l'en-tete ; dates `dd/MM/yyyy`.

### 1.3 Espacements et formes

| Token | Valeur | Usage |
|---|---|---|
| `space-1` | 4 | micro |
| `space-2` | 8 | compact |
| `space-3` | 12 | champs |
| `space-4` | 16 | cellules |
| `space-5` | 20 | groupes |
| `space-6` | 24 | cartes |
| `space-8` | 32 | sections |
| `space-10` | 40 | pages |
| `space-12` | 48 | grandes sections |
| sidebar | 236 | navigation |
| topbar | 76 | barre haute |
| content | 32 | padding |
| card-radius | 12 | cartes |
| control-radius | 8 | boutons/champs |
| control-height | 40 | boutons/champs |
| row-height | 48 | table (confortable 56) |
| header-height | 44 | en-tete de table |
| modal-width | 560 | modale standard |
| drawer-width | 480 | panneau lateral |

Ombres :

```css
.card {
    -fx-effect: dropshadow(gaussian, rgba(11,36,71,0.04), 8, 0, 0, 2);
}
.modal-card {
    -fx-effect: dropshadow(gaussian, rgba(11,36,71,0.18), 48, 0, 0, 24);
}
```

## 2. Structure des fichiers

```text
src/main/resources/cm/paie237/ui/
  theme/tokens.css
  theme/base.css
  theme/components.css
  view/paie237.css        (importe les 3 fichiers)
  fonts/Inter-*.ttf
  fonts/OFL.txt
src/main/java/cm/paie237/ui/
  theme/Theme.java
  component/
    Icon.java, IconName.java
    NavItem.java, TopBar.java, PeriodSelector.java
    StatCard.java, Badge.java, AlertRow.java
    MiniBarChart.java, Stepper.java
    ModalOverlay.java, FormField.java
    EmptyState.java, Banner.java
    MoneyCell.java, BadgeCell.java
```

`paie237.css` ne contient plus de couleurs en dur : il importe les tokens et
definit uniquement les classes de layout specifiques aux ecrans.

## 3. Composants

| Composant | JavaFX | Classe(s) | Etats |
|---|---|---|---|
| Bouton primaire | `Button` | `.btn-primary` | hover, focus, pressed, disabled |
| Bouton secondaire | `Button` | `.btn-secondary` | hover, focus, pressed, disabled |
| Bouton fantome | `Button` | `.btn-ghost` | hover, focus, disabled |
| Bouton danger | `Button` | `.btn-danger` | hover, focus, disabled |
| Icone | `SVGPath` | `.icon` | couleur, taille |
| Champ texte | `TextField` | `.field` | focus, error, disabled |
| Champ mot de passe | `PasswordField` | `.field` | focus, error |
| Selection | `ComboBox` | `.select` | focus, open, disabled |
| Date | `DatePicker`/`TextField` | `.field-date` | focus, error |
| Recherche | `TextField` | `.field-search` | focus, filled |
| Badge | `Label` | `.badge-success` etc. | statique |
| Tag | `Label` | `.tag` | selected, removable |
| Carte KPI | `VBox` | `.kpi-card` | accent |
| Ligne d'alerte | `HBox` | `.alert-row` | hover, focus |
| Table | `TableView` | `.data-table` | hover, selected, empty, loading |
| Modale | `StackPane` | `.modal-scrim` / `.modal-card` | open, closing |
| Panneau | `VBox` | `.drawer` | open, dirty |
| Stepper | `HBox` | `.stepper` | current, done, future |
| Bandeau | `HBox` | `.banner-success` etc. | dismissible |
| Toast | `HBox` | `.toast` | enter, exit |
| Etat vide | `VBox` | `.empty-state` | vide, aucun-resultat, erreur, permission |
| Squelette | `Region` | `.skeleton` | animating |
| Progression | `ProgressBar` | `.progress` | determinate |
| Graphique | `HBox` custom | `.mini-chart` | data |

### 3.1 Boutons

- Hauteur 40, padding 16, rayon 8, poids 600.
- Primaire : fond `-cp-orange`, texte `-cp-navy`.
- Focus : anneau 2 px `-cp-focus` (navy) ; sur fond navy, `-cp-focus-on-dark`
  (orange) ; sur orange, navy.
- Desactive : opacite 0.45, curseur par defaut.
- Jamais deux boutons primaires dans la meme zone.

### 3.2 Champs

- Label au-dessus, 12/16 600.
- Bordure 1 px `-cp-border-strong` (3.44:1 sur blanc) ; focus `-cp-focus`
  (anneau navy 2 px).
- Erreur : bordure `-cp-danger`, message 11/16, valeur preservee.
- Aide : 11/16 `-cp-muted`.
- Pas de placeholder comme seul label.
- Montants : `TextFormatter` + `BigDecimal`, jamais `double`.

### 3.3 Table

- `TableView` avec `-fx-fixed-cell-size: 48`.
- En-tete 10/14 700 uppercase, fond `-cp-surface-alt`.
- Pas de grille verticale ; separateur 1 px `-cp-border`.
- Montants a droite, `MoneyCell`.
- Statuts `BadgeCell`.
- Selection : `-cp-orange-soft`.
- Etat vide : `EmptyState` a la place du tableau.
- Chargement : 6 lignes `skeleton`.

### 3.4 Modale

- `StackPane` au-dessus du shell, scrim `rgba(11,36,71,.45)`.
- Carte 560 px, rayon 16, padding 32, ombre modale.
- Types communs : `SUCCES`, `ERREUR`, `EXPORT`, `VALIDATION`, `CONFIRMATION` ;
  icone et classe `modal-type-*`.
- `Esc` ferme ; clic exterieur seulement si non destructif. Exception : la
  modale de saisie « Nouvelle version » le refuse pour proteger la saisie.
- Focus trap ; retour du focus au declencheur.
- Actions alignees a droite, primaire en dernier.
- Confirmation destructive : verbe explicite + consequence ; pas de focus par
  defaut sur l'action dangereuse. Le type `CONFIRMATION` est destructif par
  defaut.

### 3.5 Panneau lateral

- 480 px, hauteur complete, fond surface, ombre.
- Utilise pour le dossier employe et le detail d'un element.
- Header sticky + footer sticky (Enregistrer/Annuler).
- Garde les filtres et la periode visibles.

### 3.6 Graphique

- Composant maison : `HBox` de barres `Region` + lignes de grille.
- Barres 24 px, rayon haut 8, `-cp-chart-1`; mois courant `-cp-chart-2`.
- Valeur au-dessus de la barre courante ; labels 11/16 muted.
- Resume textuel obligatoire pour lecteur d'ecran.

## 4. Limites JavaFX connues

- Pas de `var()` CSS : utiliser les looked-up colors.
- Les popups `ComboBox` et `DatePicker` sont des controles separes : styler
  `.combo-box-popup .list-view`, `.date-picker-popup`.
- `TableView` : `setFixedCellSize` pour la performance ; factories de cellules.
- `-fx-effect` peut rendre les bords flous : preferer `background-insets` pour
  les bordures 1 px.
- Police : charger avant le premier `Scene`; tester Linux/Windows/macOS.
- Calculs longs : `Task`/`Service`, jamais sur le thread FX.
- Rendu texte : differences acceptees entre OS ; la structure et les couleurs ne
  le sont pas.

## 5. Implementation E7.2

La fondation est livree dans `src/main/java/cm/paie237/ui/theme/Theme.java` et
`src/main/java/cm/paie237/ui/component/`.

- `Theme.chargerPolice()` charge les quatre graisses Inter embarquees
  (`Inter-Regular`, `Medium`, `SemiBold`, `Bold`) et echoue si une ressource
  manque.
- `Theme.appliquer(Scene)` charge la police puis ajoute
  `view/paie237.css`, qui importe les trois feuilles du theme. `Navigation`
  l'appelle avant d'afficher la premiere scene ; aucun ecran metier n'a ete
  modifie.
- `Theme.appliquerTheme(Scene)` branche une scene isolee (galerie, apercu)
  directement sur `tokens.css`, `base.css` et `components.css`.

Composants disponibles : `Icon`/`IconName`, `StatCard`, `Badge`, `NavItem`,
`TopBar`, `PeriodSelector`, `MiniBarChart`, `ModalOverlay`, `Stepper`,
`FormField`, `EmptyState`, `Banner`, `MoneyCell`, `BadgeCell`.

Etats couverts : default, hover, focus, pressed et disabled pour les actions ;
focus et error pour les champs ; hover et selected pour la table ; done,
current et future pour le stepper ; destructif, focus trap, Esc et retour du
focus pour la modale ; vide, aucun resultat, chargement, erreur et permission
(`Banner.Variante.PERMISSION`, `EmptyState.Variante.PERMISSION`).

La galerie de validation est volontairement dans les sources de test
(`src/test/java/cm/paie237/ui/gallery/GalleryApp.java`) : elle n'est jamais
packagee dans l'application.

```bash
./mvnw -q test-compile
JFX=$(find ~/.m2/repository/org/openjfx -path '*21.0.13.1*' -name '*.jar' \
  ! -name '*-javadoc.jar' ! -name '*-sources.jar' | paste -sd:)
java --module-path "$JFX" --add-modules javafx.controls,javafx.fxml \
  -cp target/classes:target/test-classes cm.paie237.ui.gallery.GalleryApp
```

Ajouter `--capture --complet --sortie=target/ui-snapshots` pour generer les
captures de revue : 1440x1024, 1280x800, modale et planche complete. Les trois
captures de reference sont conservees dans `docs/ui/captures/`.

Limites restantes : JavaFX CSS ne supporte ni `letter-spacing` ni
`text-transform` ; les libelles sont mis en majuscules par le composant
(`Badge`) ou par le texte de la colonne. Les valeurs numeriques
(espacements, hauteurs, rayons) sont documentees dans `tokens.css` et
appliquees dans les feuilles ; elles ne sont pas des variables resolues.

## 6. Do / Don't

**Do**

- Utiliser un token pour chaque couleur, rayon, espace.
- Documenter chaque composant avec ses etats.
- Tester a 1440x1024 et 1280x800.
- Garder le shell visible (sidebar + top bar) sur les ecrans principaux.
- Afficher le statut de periode en permanence.

**Don't**

- Coder `#0B2447` dans un FXML ou un controller.
- Utiliser un `Dialog` natif pour les modales du design.
- Melanger edition inline et modale pour les memes champs.
- Afficher un total calcule a la main.
- Utiliser une couleur seule pour un statut.
- Mettre un `WebView` pour l'interface.
