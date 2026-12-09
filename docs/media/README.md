# Démo PAIE 237

Démo silencieuse de l'application 1.0, destinée au README. Aucune maquette, aucune
donnée réelle : uniquement les écrans réels et la fixture de démonstration.

| Artefact | Format | Contrainte |
|---|---|---|
| `paie237-demo.mp4` | 1920x1080, 30 fps, H.264 High, yuv420p, faststart | 75-90 s, aucune piste audio |
| `paie237-demo.gif` | 1200x675, 10 fps, boucle | 10-12 s, moins de 8 Mo |
| `paie237-demo-poster.png` | 1920x1080 | moins de 500 Ko |
| `README.md` (racine) | section « Démo » | GIF inline + lien MP4 |

## Storyboard

| Temps | Écran | Légende incrustée | Capture source |
|---|---|---|---|
| 0-4 s | Carton typographique | « PAIE 237 — La paie camerounaise, de la saisie au bulletin. » | Composition Inter |
| 4-11 s | Connexion | « Connexion sécurisée. » | `connexion-1440x1024.png` |
| 11-21 s | Tableau de bord | « Le mois en un écran. » | `tableau-de-bord-1440x1024.png` |
| 21-27,5 s | Employés | « Employés, contrats et historique au même endroit. » | `employes-1440x1024.png` |
| 27,5-34 s | Dossier employé | « Un dossier complet, du contrat au bulletin. » | `dossier-employe-1440x1024.png` |
| 34-42 s | Éléments de paie | « Saisie guidée par période, commentaires auditables. » | capture décembre 2026 |
| 42-49,5 s | Calcul de la paie | « CNPS, CFC, FNE, IRPP, CAC : chaque ligne est calculée. » | `calcul-de-la-paie-1440x1024.png` |
| 49,5-56 s | Bulletin PDF | « Chaque bulletin fige sa base, son taux et son montant. » | capture bulletin PDF |
| 56-60,25 s | État des paies | « Totaux, variance, validation : la paie est contrôlée avant clôture. » | `etat-des-paies-1440x1024.png` |
| 60,25-64,5 s | Variance | même chapitre, vue variance | `variance-paie-1440x1024.png` |
| 64,5-71 s | Fiches de paie | « Bulletins PDF et exports Excel, prêts à archiver. » | capture Fiches, tableau Excel complet |
| 71-75 s | Paramètres | « Barèmes versionnés et datés. Aucune modification silencieuse. » | `parametres-1440x1024.png` |
| 75-78,5 s | Modale Nouvelle version | même chapitre, modale ouverte | `parametres-modale-1440x1024.png` |
| 78,5-85 s | Maintenance | « Sauvegarde, restauration et journal d'audit. » | capture maintenance, chemin neutralisé |
| 85-89 s | Carton final | « PAIE 237 1.0 — Linux · Windows · macOS. Installateurs non signés : vérifiez SHA256. » | Composition Inter |

Durée totale : **89,0 s**. Le GIF reprend quatre écrans (tableau de bord, employés,
éléments, bulletin) et se referme sur la première image pour une boucle sans couture.

## Provenance des captures

- Les neuf écrans principaux sont ceux du harnais `scripts/ui-snapshots.sh`
  (`SnapshotApp`, vrais FXML et contrôleurs, base de démonstration temporaire).
- Les vues complémentaires (Éléments en brouillon décembre 2026, bulletin PDF,
  Maintenance avec journal, Fiches avec aperçu Excel complet) ont été produites avec le
  même type de harnais JavaFX, sur la même fixture. Elles ne sont pas versionnées : ce
  sont des captures de production, pas des sources de l'application.
- La fixture `PAIE237_DEMO=true` fournit 42 employés, 42 contrats, six périodes de
  juin à novembre 2026 et 234 bulletins calculés. La vue Éléments utilise une période
  décembre 2026 en brouillon avec quatre saisies de démonstration.
- Le journal de la capture Maintenance est neutralisé : le chemin machine de la
  sauvegarde est remplacé par `sauvegardes/sauvegarde-demo.db`. Aucun chemin `/tmp`,
  `/home` ou `/opencode` n'apparaît dans les médias.
- Aucun fichier de build, aucune base locale, aucun secret n'est versionné dans
  `docs/media/`.

## Composition

La capture 1440x1024 est mise à l'échelle dans une zone de 1520x1080 (1 px de
recadrage vertical), avec un panneau éditorial navy de 400 px à droite. Les légendes
sont incrustées en Inter (OFL), les appels orange encadrent la zone commentée. Les
transitions entre écrans sont des fondus de 0,45 s ; l'ouverture et la fermeture passent
par un fondu au navy, pour éviter tout fantôme de deux layouts superposés. Les
travellings restent sous 2 % et les scènes à tableau large (bulletin PDF, aperçu Excel)
sont cadrées sans zoom, avec le bord droit du tableau dans le cadre. L'aperçu Excel
montre les colonnes CNPS salarié, CFC salarié et IRPP en entier. Aucun curseur factice,
aucune musique, aucune voix.

Palette : navy `#0B2447`, orange `#F28C28`, page `#F5F7FB`. Les cartons d'ouverture et
de fermeture sont les seuls à utiliser un dégradé navy.

## Régénérer et vérifier

Les captures se produisent avec le harnais existant :

```bash
./scripts/ui-snapshots.sh
```

L'encodage des médias livrés :

```bash
# MP4 : 1920x1080, 30 fps, sans audio, faststart
ffmpeg -f rawvideo -pix_fmt rgb24 -s 1920x1080 -r 30 -i - \
  -an -c:v libx264 -preset slow -crf 19 -pix_fmt yuv420p \
  -profile:v high -level 4.2 -g 60 -movflags +faststart \
  docs/media/paie237-demo.mp4

# GIF : palette 64 couleurs, boucle infinie
ffmpeg -framerate 10 -i gif-frames/%04d.png \
  -vf "palettegen=max_colors=64:stats_mode=diff" palette.png
ffmpeg -framerate 10 -i gif-frames/%04d.png -i palette.png \
  -lavfi "paletteuse=dither=none:diff_mode=rectangle" \
  -loop 0 docs/media/paie237-demo.gif
```

Vérification :

```bash
ffprobe -v error -show_entries \
  stream=codec_name,width,height,r_frame_rate,pix_fmt:format=duration \
  -of default=nw=1 docs/media/paie237-demo.mp4
# doit afficher h264, 1920x1080, 30/1, yuv420p, environ 89.0

ffprobe -v error -select_streams a -show_entries stream=index -of csv=p=0 \
  docs/media/paie237-demo.mp4
# doit être vide : aucune piste audio

du -h docs/media/paie237-demo.gif    # moins de 8 Mo
du -h docs/media/paie237-demo-poster.png  # moins de 500 Ko
identify docs/media/paie237-demo.gif docs/media/paie237-demo-poster.png
```

Le composeur de frames et les trois captures complémentaires sont des outils de
production locaux, non versionnés : ils ne modifient ni l'application ni son
architecture. Les artefacts finaux et leur storyboard sont versionnés ici.
