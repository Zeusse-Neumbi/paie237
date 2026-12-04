# ADR-0004 — Generation PDF des bulletins

- Date : 2026-12-04
- Statut : accepte

## Contexte

Les bulletins doivent etre generes en PDF depuis les donnees figees, avec les accents
francais, les montants en FCFA et un rendu multi-page. Le domaine doit rester sans
dependance technique et l'adaptateur doit s'inserer dans la regle de dependance
`ui -> application -> domain <- infrastructure` de l'ADR-0001.

La bibliotheque doit avoir une licence permissive, etre maintenue, compatible Java 21 et
sans vulnerabilite connue a la date de la decision. L'issue #30 proposait OpenPDF ; le
choix doit etre verifie avant implementation.

## Decision

- Le port est `domain.document.GenerateurBulletinPdf`. Il recoit le `Bulletin` fige,
  l'`Employe`, la `PeriodePaie`, l'`Entreprise` et un `OutputStream`. Le placer dans
  `domain` conserve le sens de dependance impose par l'ADR-0001 : `infrastructure` ne
  depend pas de `application`. Le cas d'usage `BulletinDocumentService` le consomme.
- L'implementation est `infrastructure.document.GenerateurBulletinPdfBox`.
- La bibliotheque retenue est **Apache PDFBox 3.0.8**, licence Apache-2.0.
- La police Inter de l'interface est embarquee en sous-ensemble (`PDType0Font`) pour
  rendre les accents francais.
- Les montants, taux, bases et totaux viennent exclusivement du `Bulletin` et de ses
  `LigneBulletin` ; l'adaptateur ne recalcule aucune regle de paie.
- PDFBox depend de `commons-logging`, interdit par le build. La dependance est exclue et
  remplacee par `org.slf4j:jcl-over-slf4j` 2.0.20, qui route JCL vers SLF4J/Logback sans
  classes dupliquees.
- Aucun nom ni chemin de fichier n'est decide par le generateur : l'appelant fournit le
  flux. Le nommage et les chemins relevent de #33.

## Alternatives examinees

- **OpenPDF** (propose par l'issue) : double licence LGPL-2.1 / MPL-2.0. La licence LGPL
  impose des obligations de reliaison et de fourniture du code de la bibliotheque pour
  une application distribuee ; le projet prefere une licence Apache-2.0 sans ces
  obligations.
- **iText 7** : AGPL ou licence commerciale, incompatible avec la distribution du projet.
- **PDFBox 2.x** : fin de vie de la branche 2.x et API de chargement moins stricte ;
  la branche 3.0.8 est la version stable courante.

## Consequences

- Deux dependances supplementaires : `pdfbox` (Apache-2.0) et `jcl-over-slf4j`
  (Apache-2.0). `commons-logging` reste interdit et absent de l'arbre.
- La generation est testable sans JavaFX ni base : le port et l'adaptateur s'utilisent
  avec des objets du domaine et un flux en memoire ou un `@TempDir`.
- PDFBox 3.0.8 corrige CVE-2026-33929 (path traversal dans l'exemple
  `ExtractEmbeddedFiles`, versions 3.0.0 a 3.0.7). OSV ne signale aucune vulnerabilite
  connue pour 3.0.8. La veille CVE reste obligatoire a chaque montee de version.
- Un changement de bibliotheque ne touche que `infrastructure.document` et `pom.xml`.
