# Contrat de design PAIE 237

Ce dossier est la reference d'implementation de l'interface. Il transforme la
maquette `CHARGE PAIE.pdf` en regles executables : tokens, composants, ecrans,
etats, clavier, accessibilite et fidelite visuelle.

## Sources

| Source | Role |
|---|---|
| `design/DESIGN.md` | Contrat de marque compatible OpenDesign (palette, type, composants, voix). |
| `design/reference/*.png` | Captures 1440x1024 de la maquette (verite visuelle). |
| `design/prototype/` | Prototype HTML de reference OpenDesign (non package). |
| `docs/ui/design-system.md` | Tokens et composants avec mapping JavaFX. |
| `docs/ui/screens.md` | Fiche de chaque ecran : layout, donnees, actions, etats. |
| `docs/ui/ux-guidelines.md` | Regles UX-01 a UX-20, avec sources. |
| `docs/ui/accessibility.md` | Checklist WCAG 2.2 AA. |
| `docs/ui/fidelity.md` | Captures, procedure de verification et tolerance. |
| `docs/ui/captures/` | Captures de la galerie de composants E7.2 (1440x1024, 1280x800, modale). |

## Regles non negociables

1. La maquette donne le **langage visuel**, pas les regles metier.
2. Tous les montants affiches viennent de `MoteurPaieStandard` ; aucun total en dur.
3. Aucune affordance factice : pas de champ editable en lecture seule, pas de
   faux bareme, pas de faux alerte, pas de selecteur de role a la connexion.
4. Le role vient de la session (`Role.ADMIN` / `Role.COMPTABLE`).
5. L'edition est verrouillee apres calcul/validation ; toute correction est
   explicite et auditee.
6. 1440x1024 est la reference ; 1280x800 doit rester utilisable.
7. WCAG 2.2 AA : focus visible, contraste, clavier, cibles 24x24.
8. Le prototype OpenDesign n'est jamais compile ni package dans l'application.

## Comment implementer un ecran

1. Lire la fiche de l'ecran dans `screens.md`.
2. Utiliser les composants et tokens de `design-system.md`.
3. Verifier les regles UX applicables dans `ux-guidelines.md`.
4. Verifier la checklist `accessibility.md`.
5. Comparer avec `design/reference/` et remplir `fidelity.md`.
6. Lancer les gates de l'issue.

## Mapping avec les issues

| Issue | Contenu |
|---|---|
| #56 | Ce contrat, `DESIGN.md`, captures de reference. |
| #57 | Fondation JavaFX : tokens, police, icones, composants, galerie. |
| #58 | Projet OpenDesign + prototype HTML. |
| #59 | Fixture 42 employes / 6 mois. |
| #60 | Shell, connexion, tableau de bord. |
| #61 | Captures, fidelite, accessibilite. |
| #62 | Calcul, etat des paies, validation. |
| #63 | Parametres, modales, etats transverses. |
| #86 | Maintenance : sauvegarde, restauration, confirmation et journal. |

Les issues UI existantes (#22, #23, #28, #32, #35, #86) consomment ce contrat.
