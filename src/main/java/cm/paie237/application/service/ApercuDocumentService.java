package cm.paie237.application.service;

import cm.paie237.domain.document.ApercuDocument;
import cm.paie237.domain.document.FormatDocument;
import cm.paie237.domain.document.LecteurApercuDocument;
import cm.paie237.domain.security.Session;
import java.nio.file.Path;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Cas d'usage de lecture d'un apercu de document.
 *
 * <p>La session est revalidee avant toute lecture, comme pour la generation : un apercu
 * expose les memes donnees de paie que le document complet.</p>
 */
public final class ApercuDocumentService {

    private final LecteurApercuDocument lecteur;
    private final SessionService sessionService;

    public ApercuDocumentService(LecteurApercuDocument lecteur, SessionService sessionService) {
        this.lecteur = Objects.requireNonNull(lecteur, "Le lecteur d'apercu est obligatoire.");
        this.sessionService = Objects.requireNonNull(sessionService, "Le service de session est obligatoire.");
    }

    /**
     * Lit l'apercu d'un document deja genere.
     *
     * @param fichier document PDF ou XLSX existant
     * @param format format attendu
     * @param session session ouverte, obligatoire
     * @return apercu de la premiere page ou des premieres lignes
     */
    public ApercuDocument apercu(Path fichier, FormatDocument format, @Nullable Session session) {
        Objects.requireNonNull(fichier, "Le fichier a previsualiser est obligatoire.");
        Objects.requireNonNull(format, "Le format du document est obligatoire.");
        sessionService.revalider(session);
        return lecteur.lire(fichier, format);
    }
}
