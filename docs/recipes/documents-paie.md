# Recette — documents de paie (PDF et Excel)

Cette recette decrit la generation, le nommage, l'enregistrement et l'apercu des
documents produits par l'ecran **Fiches de paie**, ainsi que les limites a connaitre.
Elle est verrouillee par
`src/test/java/cm/paie237/scenario/DocumentScenarioTest.java`, complete par
`AtelierDocumentsTest`, `NomsDocumentsTest`, `BulletinPdfTest`,
`EtatPaieExcelTest` et `LecteurApercuDocumentLocalTest`.

## 1. Perimetre

| Document | Contenu | Format | Source |
|---|---|---|---|
| Bulletin individuel | En-tete employeur, salarie, lignes, recapitulatif, net et cout | PDF A4 | `BulletinDocumentService` + `GenerateurBulletinPdfBox` |
| Etat des paies | Une ligne par bulletin, totaux de colonnes | XLSX, feuille `État des paies` | `EtatPaieDocumentService` + `GenerateurEtatPaieExcelPoi` |

Les deux documents partent des **bulletins figes** en base. Aucun taux, aucune
cotisation et aucun total de paie n'est recalcule dans l'adaptateur de document :

- le PDF affiche les champs du `Bulletin` et ses `LigneBulletin` ;
- l'Excel ecrit les montants du `Bulletin`, et ses totaux additionnent ces montants
  figes ligne par ligne.

Le cas de reference reste : brut `300 000`, net `267 269`, cout employeur `346 350`.
Un document qui affiche une autre valeur sur ce cas signale d'abord une rupture du
fige ou du cablage, pas un probleme de mise en forme.

## 2. Nommage

Le nom propose est calcule avant l'ouverture du selecteur, sans chemin ni dossier :

| Document | Modele | Exemple |
|---|---|---|
| Bulletin | `PAIE-YYYYMM-MATRICULE.pdf` (numero fige + `.pdf`) | `PAIE-202611-MAT-001.pdf` |
| Etat des paies | `etat-paies-YYYY-MM.xlsx` | `etat-paies-2026-11.xlsx` |

Regles appliquees par `NomsDocuments` :

- le numero du bulletin vient du bulletin fige, jamais du nom du salarie ;
- les caracteres `\ / : * ? " < > |` et les caracteres de controle sont remplaces par
  `-` ; un numero vide devient `document` ;
- un nom sans extension recoit l'extension du type ;
- une extension connue mais differente est remplacee : choisir `etat.pdf` pour l'etat
  Excel produit `etat.xlsx` ; choisir `bulletin.xlsx` pour un PDF produit
  `bulletin.pdf` ;
- une extension deja correcte est conservee, meme en majuscules (`bulletin.PDF`) ;
- le nom propose ne contient jamais de separateur de chemin : un numero hostile ne peut
  pas faire sortir le fichier du dossier choisi.

Le dossier est choisi par l'utilisateur dans `FileChooser`. L'application ne fabrique
pas de chemin absolu a sa place ; elle normalise ensuite le chemin choisi.

## 3. Enregistrement

`AtelierDocuments.enregistrer` applique la meme politique pour tous les documents :

1. corriger l'extension selon le type ;
2. convertir en chemin absolu normalise ;
3. refuser un dossier de destination absent ou un chemin qui designe un dossier ;
4. creer un fichier temporaire `paie237-document-*.part` **dans le dossier de
   destination** ;
5. generer le document complet dans ce temporaire ;
6. deplacer le temporaire vers la cible avec `ATOMIC_MOVE` et `REPLACE_EXISTING`, avec
   repli sur un `move` classique si le systeme de fichiers ne supporte pas le mouvement
   atomique ;
7. supprimer le temporaire dans tous les cas, y compris apres une erreur.

Consequences :

- un echec de generation ne cree aucun fichier cible et supprime le `.part` ; si un
  fichier existe deja sous le nom cible, il reste intact jusqu'au mouvement final ;
- un fichier existant portant le nom cible est **remplace** sans confirmation
  supplementaire : c'est la politique de collision actuelle, le selecteur reste le seul
  point de choix ;
- le document n'est visible sous son nom final qu'une fois complet.

L'apercu temporaire suit un autre cycle : fichier `paie237-document-*.pdf` ou `.xlsx`
dans le dossier temporaire du systeme, supprime au changement de selection, a la
fermeture de l'ecran ou en cas d'echec. `deleteOnExit` reste un filet de securite pour
un arret brutal.

## 4. Apercu et telechargement

- PDF : la premiere page est rasterisee en PNG (110 dpi) par PDFBox ; l'apercu n'est
  jamais une image factice.
- Excel : les premieres lignes de la premiere feuille sont affichees (12 lignes,
  6 colonnes maximum), les montants etant formates en FCFA.
- Un fichier absent, vide ou illisible produit une erreur lisible ; l'ecran propose de
  reessayer ou de telecharger.
- Chaque generation, apercu compris, revalide la session. Pour un telechargement, le
  fichier `.part` temporaire est cree dans le dossier de destination **avant** cette
  revalidation ; si la session est expiree, il est supprime et aucun fichier final n'est
  conserve.
- Le telechargement et l'apercu sont journalises par les services documentaires :
  `GENERATION_BULLETIN_PDF` et `EXPORT_ETAT_PAIE_EXCEL`. Le journal ne contient ni mot
  de passe, ni hash, ni secret.

## 5. Limites connues

- Le PDF embarque la police Inter ; un caractere absent de la police est remplace par
  `?`. Un libelle trop long est tronque avec `...`, jamais coupe au milieu d'un octet.
- Le PDF n'est ni signe, ni chiffre, ni horodate. Une fois enregistre, le fichier sort du
  perimetre de l'application et peut etre copie librement.
- L'Excel n'ecrit pas de formules : les cellules monetaires sont numeriques, mais les
  totaux sont des valeurs figees. Un montant non entier en FCFA est arrondi
  `HALF_UP` ; un montant hors de la precision exacte d'Excel (2^53 - 1) est refuse.
- Les noms de fichiers restent soumis aux limites du systeme de fichiers de
  l'utilisateur ; les accents du contenu sont couverts par la police PDF embarquee et par
  l'encodage XLSX.
- Les tests documentaires n'ouvrent aucune fenetre JavaFX et ne commitent aucun PDF,
  XLSX ou fichier genere : tout passe par `@TempDir`.

## 6. Tests et gates

```bash
# Scenario documentaire complet
./mvnw test -Dtest=DocumentScenarioTest

# Tests cibles nommage, chemins, PDF et Excel
./mvnw test -Dtest='AtelierDocumentsTest,NomsDocumentsTest,BulletinPdfTest,EtatPaieExcelTest'

# Gates de l'issue #33
./scripts/gates.sh format
./scripts/gates.sh version

# Verification exigeante du contenu, des chemins et de la couverture
./scripts/gates.sh compile
./scripts/gates.sh tests
./scripts/gates.sh coverage
```

Le scenario cree une base SQLite neuve, un employe et son contrat a `300 000`, calcule
la periode de novembre 2026, puis genere les deux documents par `AtelierDocuments`. Il
verifie les noms, les extensions, les accents, les lignes, le net `267 269`, le cout
`346 350`, l'absence de `.part` et le nettoyage apres une session expiree.

## 7. Regles a conserver

- Ne jamais recalculer un montant dans un adaptateur de document.
- Ne jamais construire un nom de fichier par concatenation d'un chemin utilisateur.
- Ne jamais ecrire directement dans le fichier cible : temporaire puis mouvement.
- Ne jamais afficher un apercu invente quand le document ne peut pas etre lu.
- Ne pas modifier les valeurs de reference T7 pour faire passer un test documentaire.
- Ne pas ajouter de PDF, XLSX ou base locale au depot.
