# Scripts

Scripts executables pour les agents et les mainteneurs.

| Script | Role |
|---|---|
| `gates.sh` | Lance un ou plusieurs gates, affiche `PASS`/`FAIL` et retourne un code non nul en cas d'echec. |
| `check-version.sh` | Verifie la coherence version Maven / CHANGELOG / tag. |
| `prepare-release.sh` | Cree la branche `release/vX.Y.Z`, bump la version, met a jour le CHANGELOG et ouvre la PR. |
| `tag-release.sh` | Tague `vX.Y.Z` apres merge et declenche la release CI. |
| `complete-release-notes.sh` | Complete les notes d'une release publiee avec le resume et `.github/release-limitations.md` ; idempotent et sur pour une reprise. |
| `next-iteration.sh` | Apres une release, repasse `main` en `X.Y.Z-SNAPSHOT` et ouvre la PR de reprise. |
| `ui-snapshots.sh` | Capture les vrais ecrans a 1440x1024 et 1280x800, produit planches contact, diffs RMSE et audits contraste/clavier (#61). |
| `smoke-package.sh` | Construit ou reutilise le paquet, lance le mode smoke sur une base temporaire, verifie schema et integrite, nettoie (Linux/macOS). |
| `mcp/maven-indexer.sh` | Lance le MCP maven-indexer avec Node 22 LTS. |

## Reprise des notes de release

Si l'etape de publication de `release.yml` a echoue apres la creation de la release,
rejouer le script depuis un checkout. Il lit `.github/release-limitations.md`, ne
deplace aucun tag et ne modifie rien si les limitations sont deja presentes :

```bash
GH_REPO=Zeusse-Neumbi/paie237 ./scripts/complete-release-notes.sh vX.Y.Z
```

## Gates

```bash
./scripts/gates.sh list
./scripts/gates.sh format
./scripts/gates.sh all
```

Chaque gate affiche :

```text
=== GATE format ===
scope:   tous les fichiers Java, Spotless check
command: ./mvnw -B -ntp spotless:check
GATE format: PASS
```

Un agent ne doit jamais declarer une tache terminee sans avoir lance le gate
correspondant et lu son verdict.
