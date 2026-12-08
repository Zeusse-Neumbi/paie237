### Limitations connues

- Installateurs **non signes** par decision (ADR 0006) : SmartScreen et Gatekeeper
  avertissent ; verifier les SHA256 et l'attestation de provenance GitHub.
- Ecrans non livres : parametres et baremes (#35, #63) et maintenance
  sauvegarde/restauration (#86). Les services associes sont livres, sans interface
  dediee.
- Chantier UI/UX #55 et captures/recette de fidelite #61 : les captures de reference
  existent, la recette finale reste a completer.
- Le packaging Windows et macOS est valide en CI uniquement, sans verification locale
  sur ces systemes.
- La mise a jour est manuelle : aucune installation automatique.
