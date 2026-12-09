# Présentation PAIE 237 1.0

Deck de soutenance du projet **PAIE 237 1.0** (groupe 888, cours ICL) :
18 slides 16:9, en français, avec notes orateur et captures réelles de l'application.

## Fichiers

| Fichier | Rôle |
|---|---|
| [`paie237-1.0/index.html`](paie237-1.0/index.html) | Deck source, navigable au clavier. |
| [`paie237-1.0/paie237-1.0.pdf`](paie237-1.0/paie237-1.0.pdf) | Export PDF, 18 pages, 1440 × 810 pt (16:9). |
| `paie237-1.0/assets/themes/paie237.css` | Thème PAIE 237 dérivé de `design/DESIGN.md`. |
| `paie237-1.0/assets/deck.css` | Composition des layouts et règles d'impression. |
| `paie237-1.0/assets/fonts/` | Inter local (Regular, Medium, SemiBold, Bold) + licence OFL. |
| `paie237-1.0/assets/screens/` | Captures curatées et recadrées de la campagne #61. |
| `paie237-1.0/assets/base.css`, `paie237-1.0/assets/runtime.js`, `paie237-1.0/assets/animations/` | Assets repris d'Open Design `html-ppt`, licence MIT incluse. |

## Ouvrir le deck

```bash
cd docs/presentation/paie237-1.0
python3 -m http.server 8765
# ouvrir http://127.0.0.1:8765/
```

Navigation : `←` / `→`, `Espace`, `Home`, `End`. `S` ouvre le mode présentateur
(écran courant, suivant, notes, minuteur), `N` le tiroir de notes, `O` la vue
d'ensemble, `F` le plein écran. Le lien profond `#/N` ouvre la slide N.

## Construire le PDF

Le PDF est un export Playwright du HTML, pas un document séparé. Il a été produit
avec **Playwright 1.60.0**, Chromium, en média `print`, sur une page de
1920 × 1080 px, avec `printBackground` et `preferCSSPageSize`.

```bash
# 1. servir le deck (voir ci-dessus)
# 2. dans un dossier de travail, installer Playwright
cd /tmp && npm install --no-save playwright@1.60.0

# 3. exporter
node - <<'JS'
const { chromium } = require('playwright');
(async () => {
  const browser = await chromium.launch({ headless: true });
  const page = await browser.newPage({ viewport: { width: 1920, height: 1080 } });
  await page.goto('http://127.0.0.1:8765/', { waitUntil: 'networkidle' });
  await page.waitForTimeout(1000);
  await page.emulateMedia({ media: 'print' });
  await page.pdf({
    path: 'paie237-1.0.pdf',
    width: '1920px',
    height: '1080px',
    printBackground: true,
    preferCSSPageSize: true,
    margin: { top: '0', bottom: '0', left: '0', right: '0' }
  });
  await browser.close();
})();
JS
```

Pour des aperçus PNG slide par slide :

```bash
for i in $(seq 1 18); do
  npx --yes playwright@1.60.0 screenshot \
    --browser chromium --viewport-size=1920,1080 --wait-for-timeout=800 \
    "http://127.0.0.1:8765/#/$i" "/tmp/paie237-s$(printf '%02d' $i).png"
done
```

## Thème et direction visuelle

Le thème reprend les tokens de [`design/DESIGN.md`](../../design/DESIGN.md) :

- navy `#0B2447`, orange `#F28C28`, page `#F5F7FB`, surfaces blanches ;
- Inter local, grille de 8 px, rayons 8/12/16 px ;
- ton calme et auditable, pas de dégradé dans le contenu, pas d'illustration décorative ;
- textes et chiffres alignés, montants en FCFA avec espace insécable.

`assets/base.css`, `assets/runtime.js` et `assets/animations/animations.css` sont
repris d'**Open Design `html-ppt`** (MIT, auteur `lewislulu`,
<https://github.com/lewislulu/html-ppt-skill>) et ne sont pas modifiés. Le texte
complet de la licence MIT est dans
[`paie237-1.0/assets/LICENSE-html-ppt.txt`](paie237-1.0/assets/LICENSE-html-ppt.txt).
Le thème `paie237.css` et la composition `deck.css` sont spécifiques au projet.
Les polices Inter viennent de `src/main/resources/cm/paie237/ui/fonts/` ; leur
licence OFL est dans
[`paie237-1.0/assets/fonts/OFL.txt`](paie237-1.0/assets/fonts/OFL.txt).

## Captures

Les 15 images de `paie237-1.0/assets/screens/` viennent de la campagne de
captures #61 du 2026-12-08 : 34 captures, soit 17 captures par taille
(9 écrans + 2 vues + modale + 5 états), aux tailles 1440 × 1024 et
1280 × 800. Certaines sont recadrées pour rester lisibles :
liste des employés, drawer du dossier, reçu de validation, modale Paramètres et
cinq états transverses. Aucune capture n'est simulée ou recomposée ; les données
visibles sont celles du jeu de démonstration.

## Plan des 18 slides

| # | Titre | Contenu principal |
|---|---|---|
| 1 | Couverture | PAIE 237 1.0, groupe 888, cours ICL, capture du tableau de bord. |
| 2 | Contexte | Paie des PME camerounaises, CNPS/IRPP/CFC/FNE/CAC, référentiel daté. |
| 3 | Problème | Quatre signaux : fragilité, contrôle, traçabilité, dépendance. |
| 4 | Objectifs | Fiable, auditable, installable, documenté — avec preuves. |
| 5 | Planification | Epics E1–E7, jalons v0.1.0 → v1.0.0, cinq releases. |
| 6 | Méthode | Issue → branche → PR → gates → release, CI et definition of done. |
| 7 | Architecture | ui → application → domain ← infrastructure, config, chemin d'un PDF. |
| 8 | Domaine paie | Chaîne de calcul, cas T7, T7–T12, BigDecimal/HALF_UP. |
| 9 | Sécurité | BCrypt, rôles, sessions, audit append-only, actifs et hors périmètre. |
| 10 | Employés et contrats | Liste, recherche/filtres, drawer, historique des contrats. |
| 11 | Parcours paie | Saisie → calcul → validation → état figé, reçu et variances. |
| 12 | Documents | PDFBox, POI, aperçu, téléchargement, écriture atomique, audit. |
| 13 | Paramètres et états | Version datée, modale commune, cinq états transverses. |
| 14 | Maintenance | `VACUUM INTO`, contrôles, restauration, journal `BASE_DONNEES`. |
| 15 | Qualité | 622 tests, PIT 93,9 %, 34 captures, 11 gates, audits. |
| 16 | Livraison | 5 releases, 8 assets, SHA256SUMS, manifeste, attestations. |
| 17 | Limites | Signature, CI-only, MAJ manuelle, écrans absents, SQLite, mono-poste. |
| 18 | Bilan et perspectives | Acquis, prochaines étapes, question / réponse. |

## Vérification

- PDF : **18 pages**, 1440 × 810 pt, ratio 16:9, polices Inter embarquées.
- HTML : aucune requête externe ; polices et captures locales ; textes alternatifs
  sur toutes les images.
- Contrôle de débordement : aucun texte hors cadre sur les 18 slides, toutes les
  images chargées, notes orateur de 119 à 153 mots.
- Rendu vérifié page par page le 2026-12-09 ; voir aussi
  `./scripts/gates.sh format version` et `git diff --check`.

## Limites

- Pas d'export PPTX : le HTML et le PDF sont les livrables.
- Les captures montrent le jeu de démonstration, pas une recette de production.
- Les chiffres sont datés du 2026-12-08 ; ils ne remplacent pas les preuves de la
  CI ou les documents de release.
