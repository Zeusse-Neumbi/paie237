# ADR-0005 — Export Excel de l'etat des paies

- Date : 2026-12-04
- Statut : accepte

## Contexte

L'issue #31 demande d'exporter l'etat des paies d'une periode en XLSX : toutes les
lignes de bulletins, les en-tetes attendus, des montants numeriques et des totaux. Le
domaine doit rester sans dependance technique et l'export doit s'inserer dans la regle
`ui -> application -> domain <- infrastructure` de l'ADR-0001.

Le fichier est produit a partir des donnees figees : les bulletins de la periode, leurs
employes et l'employeur. Aucun taux ni total ne doit etre code en dur. Le nom et le
chemin du fichier restent hors du perimetre de cette issue (voir #33), comme pour le PDF
(ADR-0004).

## Decision

- Le port est `domain.document.GenerateurEtatPaieExcel`. Il recoit la `PeriodePaie`,
  l'`Entreprise`, une liste de `LigneEtatPaie` et un `OutputStream`.
- `domain.document.LigneEtatPaie` associe un `Bulletin` fige et son `Employe`. Le cas
  d'usage resout les identifiants ; l'adaptateur ne fait aucune recherche.
- L'implementation est `infrastructure.document.GenerateurEtatPaieExcelPoi`.
- La bibliotheque retenue est **Apache POI 6.0.0** (`poi` et `poi-ooxml`), licence
  **Apache-2.0**. POI 6.0.0 exige Java 17 et est teste avec Java 21 ; c'est la version
  stable publiee le 22 octobre 2026.
- POI journalise via l'API Log4j. `org.apache.logging.log4j:log4j-to-slf4j` 2.26.1 route
  ces messages vers SLF4J/Logback, sans ajouter `log4j-core`.
- POI 6.0.0 declare des versions differentes de `commons-io` et `commons-codec` selon ses
  modules. Le `dependencyManagement` du projet epingle `commons-io` 2.22.0 et
  `commons-codec` 1.23.0, les versions les plus recentes declarees par POI, pour satisfaire
  la convergence des dependances.
- Le cas d'usage `application.service.EtatPaieDocumentService` verifie la session, charge
  la periode, les bulletins, les employes et l'entreprise, trie les lignes par matricule,
  delegue l'ecriture puis journalise l'export. Il ne choisit ni nom ni chemin.
- L'adaptateur additionne les montants figes des bulletins pour les colonnes et la ligne
  `TOTAL`. Le service ne recalcule aucune regle de paie ; il ne somme le net que pour la
  description du journal d'audit.
- `Bulletin.cotisationsSalarie()` regroupe la CNPS et la CFC. La colonne `CNPS salarié`
  affiche donc `cotisationsSalarie - cfcSalarie`, la colonne `CFC salarié` affiche
  `cfcSalarie`, et `Total retenues` utilise le total canonique
  `Bulletin.totalRetenues()` (sans double comptage de la CFC).
- Le flux de sortie appartient a l'appelant : l'adaptateur ne le ferme pas.

## Format du classeur

Une seule feuille, nommee `État des paies` (Unicode). Le classeur contient :

1. le titre `ÉTAT DES PAIES`, le nom de l'entreprise et la periode avec la mention
   `Montants en FCFA` ;
2. les colonnes : Matricule, Employé, Brut, CNPS salarié, CFC salarié, IRPP, CAC,
   Autres retenues, Total retenues, Net à payer, Cotisations patronales, Coût employeur ;
3. une ligne par bulletin, triee par matricule ;
4. une ligne `TOTAL` avec l'effectif et la somme de chaque colonne monetaire.

Les montants sont des cellules numeriques au format `#,##0" FCFA"`, jamais du texte.
Les largeurs de colonnes sont fixes, l'en-tete est fige et un filtre automatique est pose
sur les donnees. Une periode sans bulletin produit un classeur valide avec des totaux a
zero lorsque l'adaptateur est appele directement ; le service, lui, refuse une periode
sans bulletin avec un message explicite.

Les colonnes proviennent exclusivement du bulletin fige et de l'identite de l'employe.
Le service ou le poste du contrat n'est pas fige dans le bulletin : il reste hors de cet
export et pourra etre affiche par l'ecran d'etat des paies (#62), qui dispose du contrat.
Le nom et le chemin du fichier restent dans #33.

## Verification de la dependance

- Licence : Apache-2.0, compatible avec la distribution du projet.
- Vulnerabilites : requete OSV sur `poi`, `poi-ooxml`, `poi-ooxml-lite`, `xmlbeans`,
  `commons-compress`, `commons-io`, `commons-codec`, `commons-collections4`,
  `commons-math3`, `SparseBitSet`, `log4j-api`, `log4j-to-slf4j` et `curvesapi` aux
  versions resolvees. Aucune vulnerabilite connue au 2026-12-04.
  GHSA-gmg8-593g-7mv3 (validation OOXML) est corrigee depuis POI 5.4.0.
- Convergence : `dependencyConvergence` et `banDuplicateClasses` passent ; `commons-io`
  et `commons-codec` sont alignes dans `dependencyManagement`.
- La veille CVE reste obligatoire a chaque montee de version.

## Alternative examinee

- **Apache POI 5.5.1** : toujours maintenue pour les corrections critiques, mais 6.0.0
  est la branche courante, exige Java 17 (disponible ici) et fournit les dernieres
  corrections. Rester en 5.x n'apporterait aucun benefice de compatibilite.
- **CSV** : plus simple, mais ne repond pas au format XLSX demande, perd les types
  numeriques, les formats FCFA et la mise en forme des totaux.
- **JExcelAPI / bibliotheques anciennes** : non maintenues et sans support XLSX moderne.

## Consequences

- Deux dependances directes supplementaires (`poi`, `poi-ooxml`), le pont
  `log4j-to-slf4j` et leurs dependances transitives. Elles restent confinees a
  `infrastructure.document` et au packaging.
- POI n'accepte que `double` pour une cellule numerique. L'ADR-0002 est amende : le
  montant est arrondi au franc, converti en `long`, puis en `double` exact uniquement si
  sa valeur absolue est inferieure a 2^53. Aucun calcul de paie ne passe par `double`.
- Le port et l'adaptateur sont testables sans JavaFX ni base : les tests ecrivent dans un
  `@TempDir`, relisent le classeur avec POI et verifient les accents, les lignes, les
  totaux numeriques et la propriete du flux.
- L'apercu, le telechargement et le nommage des fichiers restent dans #32 et #33.
