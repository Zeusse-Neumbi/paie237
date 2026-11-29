# Securite

## Versions supportees

Seule la derniere version publiee recoit des correctifs de securite.

## Signaler une vulnerabilite

Utiliser les [GitHub Security Advisories](https://github.com/Zeusse-Neumbi/paie237/security/advisories/new)
pour un signalement prive. Ne pas ouvrir d'issue publique contenant :

- un mot de passe, un hash ou un secret ;
- une base SQLite reelle ou des donnees de paie personnelles ;
- des journaux contenant des identifiants ;
- une capture d'ecran avec des donnees de salarie.

## Donnees sensibles

L'application manipule des donnees de paie. Pour tout test ou reproduction :

- utiliser `PAIE237_DB=/tmp/...` et `PAIE237_DEMO=true` ;
- ne jamais joindre la base `~/.paie237/paie.db` ;
- anonymiser les matricules, noms, numeros CNPS et montants reels ;
- supprimer les fichiers temporaires apres analyse.

## Bonnes pratiques du depot

- BCrypt cout 12 pour les mots de passe, jamais de stockage en clair.
- Journal d'audit en insertion seule.
- `PreparedStatement` uniquement.
- Secrets uniquement par variables d'environnement, jamais dans le depot.
