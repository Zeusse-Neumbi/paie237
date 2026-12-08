package cm.paie237.ui.document;

import cm.paie237.domain.document.ApercuDocument;
import java.nio.file.Path;

/**
 * Apercu prepare et fichier temporaire associe.
 *
 * @param fichier fichier genere, conserve pour l'action Ouvrir
 * @param apercu apercu de la premiere page ou des premieres lignes
 */
public record ApercuPrepare(Path fichier, ApercuDocument apercu) {}
