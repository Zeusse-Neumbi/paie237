package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cm.paie237.domain.document.ApercuDocument;
import cm.paie237.domain.document.FormatDocument;
import cm.paie237.domain.document.LecteurApercuDocument;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests du cas d'usage d'apercu : session revalidee puis lecture deleguee. */
class ApercuDocumentServiceTest {

    private static final Path FICHIER = Path.of("document.pdf");

    private final LecteurApercuDocument lecteur = mock(LecteurApercuDocument.class);
    private final SessionService sessions = mock(SessionService.class);
    private final ApercuDocumentService service = new ApercuDocumentService(lecteur, sessions);

    @Test
    void revalideLaSessionPuisDelegueLaLecture() {
        ApercuDocument attendu = new ApercuDocument(null, List.of(List.of("TOTAL")), "Feuille de test");
        when(lecteur.lire(FICHIER, FormatDocument.EXCEL)).thenReturn(attendu);
        Session session = session();

        ApercuDocument resultat = service.apercu(FICHIER, FormatDocument.EXCEL, session);

        assertThat(resultat).isSameAs(attendu);
        verify(sessions).revalider(session);
        verify(lecteur).lire(FICHIER, FormatDocument.EXCEL);
    }

    @Test
    void refuseUneSessionExpireeSansLireLeFichier() {
        Session session = session();
        when(sessions.revalider(session)).thenThrow(new AccesRefuseException("Votre session a expire."));

        assertThatThrownBy(() -> service.apercu(FICHIER, FormatDocument.PDF, session))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        verifyNoInteractions(lecteur);
    }

    private static Session session() {
        return new Session(
                new Utilisateur(1L, "comptable", "hash", "Comptable", Role.COMPTABLE, true, 0, null, null),
                Instant.now());
    }
}
