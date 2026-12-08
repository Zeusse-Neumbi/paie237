### Limitations connues

- Installateurs **non signes** par decision (ADR 0006) : SmartScreen et Gatekeeper
  avertissent ; verifier les SHA256 et l'attestation de provenance GitHub.
- Modales et etats transverses (#63) restent a livrer ; les ecrans Parametres (#35)
  et Maintenance sauvegarde/restauration (#86) sont livres.
- Chantier UI/UX #55 et captures/recette de fidelite #61 : les captures de reference
  existent, la recette finale reste a completer.
- Documentation de release 1.0 (#42) a finaliser avant le tag : manuel, exploitation
  et checklist `release-1.0`.
- Le packaging Windows et macOS est valide en CI uniquement, sans verification locale
  sur ces systemes.
- La mise a jour est manuelle : aucune installation automatique.
