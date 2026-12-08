### Limitations connues

- Installateurs **non signes** par decision (ADR 0006) : SmartScreen et Gatekeeper
  avertissent ; verifier les SHA256 et l'attestation de provenance GitHub.
- Le packaging Windows et macOS est valide en CI uniquement, sans verification locale
  sur ces systemes.
- La mise a jour est manuelle : aucune installation automatique, aucune verification au
  demarrage ni ecran « A propos » (#40).
- Aucun ecran dedie de gestion des comptes ni de consultation du journal d'audit : les
  services #34/#36 existent, mais l'exploitant passe par la base en lecture seule.
- Documentation de release 1.0 (#42) a finaliser avant le tag : manuel, exploitation et
  checklist `release-1.0`.
