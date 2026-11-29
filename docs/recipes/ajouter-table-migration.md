# Recette — ajouter ou modifier une table SQLite

Le schema est versionne par `PRAGMA user_version`. `Database.initialiser()` applique
`db/schema.sql` pour une base neuve, puis les scripts de `db/migration/` dans l'ordre.

## 1. Modifier le schema

- Pour une base neuve : modifier `src/main/resources/db/schema.sql`.
- Pour une base existante : creer `src/main/resources/db/migration/V2__description.sql`
  (puis V3, etc.). Ne jamais modifier un script de migration deja applique.
- Mettre a jour `Database.VERSION_SCHEMA` si necessaire.
- Les montants sont des entiers FCFA, les dates ISO 8601, les booleens 0/1.
- Activer les cles etrangeres et conserver les triggers d'audit.

## 2. Adapter la persistance

| Element | Emplacement |
|---|---|
| Port | `domain/repository/*Repository.java` |
| Adaptateur | `infrastructure/persistence/jdbc/Jdbc*Repository.java` |
| Mapping | methode `mapper(...)` de l'adaptateur |
| Donnees initiales | `infrastructure/persistence/DatabaseSeeder.java` |
| Donnees de demo | `infrastructure/persistence/DemoDataSeeder.java` |

Regles :

- `PreparedStatement` uniquement.
- Les seeders restent idempotents.
- Les requetes sensibles sont couvertes par un test.

## 3. Tester

- `DatabaseTest` : application du schema, version, contraintes, triggers.
- `DatabaseMigrationTest` : base neuve, base existante, migration deja appliquee.
- Un test d'integration du repository concerne.

## 4. Verifier

```bash
./mvnw verify
```

Penser a supprimer la base locale de test (`PAIE237_DB=/tmp/...`) pour repartir d'un
schema neuf.
