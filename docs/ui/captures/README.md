# Captures de la galerie

Captures generees par `cm.paie237.ui.gallery.GalleryApp` (issue #57) et
verifiees manuellement. La galerie n'est jamais packagee dans l'application.

| Fichier | Taille | Contenu |
|---|---|---|
| `galerie-1440x1024.png` | 1440x1024 | Reference desktop |
| `galerie-1280x800.png` | 1280x800 | Verification de repli |
| `galerie-modale-1440x1024.png` | 1440x1024 | Modale destructive et scrim |

Regeneration :

```bash
./mvnw -q test-compile
JFX=$(find ~/.m2/repository/org/openjfx -path '*21.0.13.1*' -name '*.jar' \
  ! -name '*-javadoc.jar' ! -name '*-sources.jar' | paste -sd:)
java --module-path "$JFX" --add-modules javafx.controls,javafx.fxml \
  -cp target/classes:target/test-classes cm.paie237.ui.gallery.GalleryApp \
  --capture --sortie=target/ui-snapshots
```

## Captures des ecrans applicatifs

Les captures des vrais ecrans (connexion, tableau de bord, employes, dossier et
routes placeholders) ne sont pas versionnees. Elles sont generees par le harnais
E7.6 (#61) sur un affichage reel :

```bash
./scripts/ui-snapshots.sh
```

Sorties dans `target/ui-snapshots/` : 18 PNG (1440x1024 et 1280x800), planches
contact, diffs RMSE contre `design/reference/` et rapports d'audit. Voir
[`../fidelity.md`](../fidelity.md) et [`../accessibility.md`](../accessibility.md).
