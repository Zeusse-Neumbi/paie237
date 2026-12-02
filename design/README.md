# Design PAIE 237

Ce dossier contient la reference visuelle et le prototype de design. Il ne
contient aucun code de production.

| Element | Role |
|---|---|
| `DESIGN.md` | Contrat de marque : palette, typographie, composants, ecrans, regles UX. |
| `reference/` | 16 captures 1440x1024 de la maquette `CHARGE PAIE.pdf`. |
| `prototype/` | Prototype HTML/CSS/JS de reference (E7.3). Jamais compile ni package. |

## Source de verite

1. `docs/ui/` : contrat d'implementation (tokens, ecrans, accessibilite, fidelite).
2. `design/DESIGN.md` : contrat de marque.
3. `design/reference/` : verite visuelle.
4. Le code JavaFX : seule implementation livree.

## Prototype

Ouvrir `prototype/index.html` dans un navigateur. Le prototype sert a :

- valider la direction visuelle et les etats ;
- explorer les ecrans que la maquette ne couvre pas (erreurs, vide, permission) ;
- servir de reference aux issues E7.5 a E7.8.

Il n'est pas une dependance de l'application et ne doit pas etre copie dans
`src/`.

## OpenDesign

Projet local : `PAIE 237 — Design` (`paie-237-design-a000`, daemon OpenDesign
sur le port 7456). Le projet contient `DESIGN.md` et les captures de reference.

La generation via le pipeline necessite une session OpenCode Console ou
Antigravity authentifiee sur la machine. Une fois connecte, relancer un run
dans le projet pour raffiner le prototype. A defaut, le prototype est produit
a partir du meme `DESIGN.md` et archive ici.

## Verification

Voir `docs/ui/fidelity.md` : captures 1440x1024 et 1280x800, checklist par
ecran, tolerance de rendu.
