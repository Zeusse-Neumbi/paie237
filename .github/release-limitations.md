### Limitations connues

- Installateurs **non signes** par decision (ADR 0006) : SmartScreen et Gatekeeper
  avertissent ; le DEB n'est pas signe et aucun depot APT n'est publie. Verifier le
  SHA256 et l'attestation de provenance GitHub avant de contourner l'avertissement.
- Packaging Windows et macOS valide **en CI uniquement** : aucune installation sur VM
  propre Windows/macOS n'est revendiquee par la release. Le mainteneur peut la realiser
  s'il dispose d'un poste de chaque famille ; sinon la limite CI-only est acceptee et
  documentee.
- Mise a jour **manuelle** : aucune installation automatique, aucun appel reseau au
  demarrage ni ecran « A propos » (#40). Le manifeste est publie mais n'est pas appele
  par l'application.
- Aucun ecran dedie de gestion des comptes ni de consultation du journal d'audit : les
  services #34/#36 existent ; seul le journal `BASE_DONNEES` est visible en lecture seule
  dans Maintenance pour un administrateur. Le journal complet s'interroge en lecture
  seule sur la base.
- Base SQLite non chiffree au repos, modele mono-poste, sauvegardes non planifiees ni
  chiffrees par l'application.
