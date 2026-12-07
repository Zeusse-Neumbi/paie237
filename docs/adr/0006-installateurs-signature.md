# ADR-0006 — Installateurs non signes par defaut et signature conditionnelle

- Date : 2026-12-07
- Statut : accepte

## Contexte

L'issue #40 demande des installateurs DEB, MSI et DMG et un canal de mise a jour. Le
depot ne dispose d'aucun certificat de signature Windows, d'aucune identite Apple
Developer ID et d'aucun secret de notarisation. Bloquer la livraison jusqu'a l'achat de
ces certificats empecherait toute publication testable.

`jpackage` produit les trois formats a partir du meme contenu. Les signatures
Authenticode, Developer ID et la notarisation sont des operations de l'environnement de
release, pas du code metier.

## Decision

- Les installateurs et images applicatives sont construits et publies **non signes par
  defaut**.
- `pom.xml` produit, par systeme, un installateur (DEB, MSI ou DMG) et une image
  applicative dans `target/dist/`.
- `.github/workflows/release.yml` contient des hooks conditionnels :
  `signtool` + verification pour Windows, `codesign` + `notarytool` + `stapler` +
  `spctl` pour macOS.
- Un hook ne s'active que si la variable de depot `WINDOWS_SIGNING_ENABLED` ou
  `MACOS_SIGNING_ENABLED` vaut `true` et si les secrets correspondants existent. Sans
  activation, le job se termine normalement et affiche que les artefacts sont non
  signes.
- Les secrets ne sont jamais affiches. Les commandes de signature ne sont executees que
  dans les etapes conditionnelles.
- Les artefacts restent verifiables par `SHA256SUMS` et par attestation de provenance
  GitHub, signee par GitHub Actions.
- Le canal de mise a jour repose sur un manifeste `mise-a-jour.properties` publie avec
  la release. Il est servi en HTTPS, contient les SHA256 des installateurs, est atteste
  par GitHub Actions et ne declenche aucune installation automatique. Il n'est pas
  signe par une cle du projet dans ce lot.

## Alternatives examinees

- **Attendre les certificats avant de publier** : rejete. Aucun secret n'existe et cela
  bloquerait les tests d'installation et la release 1.0.
- **Certificats auto-signes** : rejete. Ils n'apportent aucune confiance aux utilisateurs
  et produisent les memes avertissements, avec une rotation supplementaire.
- **Ne publier que l'image applicative** : rejete. L'issue exige des installateurs
  natifs et une mise a jour des paquets.
- **Signature du manifeste des maintenant** : rejete. Cela exige une cle dediee, un
  stockage de la cle publique dans le client et une procedure de rotation, hors
  perimetre de #40.

## Consequences

- Par defaut, SmartScreen peut avertir sur le MSI et Gatekeeper bloque l'app macOS non
  notarisee. Le DEB n'est pas signe et aucun depot APT n'est publie.
- `./scripts/gates.sh package` ne valide que Linux. Windows et macOS ne sont construits
  que par le workflow de release, sur tag ou dispatch manuel.
- Une release signee exige la configuration des variables et secrets documentes dans
  `docs/versioning.md`. Aucun secret n'est requis pour une release non signee.
- Le manifeste de mise a jour est protege par HTTPS, atteste par GitHub Actions et ses
  SHA256, pas par une cle de signature du projet. Une evolution vers un manifeste signe
  par le projet fera l'objet d'un nouvel ADR.
- L'ecran « A propos » et l'ouverture du navigateur restent a livrer ; aucun appel reseau
  n'est fait au demarrage.
