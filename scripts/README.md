# Scripts

Scripts executables pour les agents et les mainteneurs.

| Script | Role |
|---|---|
| `gates.sh` | Lance un ou plusieurs gates, affiche `PASS`/`FAIL` et retourne un code non nul en cas d'echec. |
| `check-version.sh` | Verifie la coherence version Maven / CHANGELOG / tag. |
| `prepare-release.sh` | Cree la branche `release/vX.Y.Z`, bump la version, met a jour le CHANGELOG et ouvre la PR. |
| `tag-release.sh` | Tague `vX.Y.Z` apres merge et declenche la release CI. |
| `next-iteration.sh` | Apres une release, repasse `main` en `X.Y.Z-SNAPSHOT` et ouvre la PR de reprise. |
| `ui-snapshots.sh` | Capture les vrais ecrans a 1440x1024 et 1280x800, produit planches contact, diffs RMSE et audits contraste/clavier (#61). |
| `smoke-package.sh` | Construit ou reutilise le paquet, lance le mode smoke sur une base temporaire, verifie schema et integrite, nettoie (Linux/macOS). |
| `mcp/maven-indexer.sh` | Lance le MCP maven-indexer avec Node 22 LTS. |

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
