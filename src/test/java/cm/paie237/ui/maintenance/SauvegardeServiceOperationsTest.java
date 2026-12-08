package cm.paie237.ui.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import cm.paie237.application.service.SauvegardeService;
import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Tests de l'adaptateur : une action d'interface produit un seul appel au service. */
class SauvegardeServiceOperationsTest {

    private static final Path DESTINATION = Path.of("/tmp/paie237-maintenance/export.db");
    private static final Path SOURCE = Path.of("/tmp/paie237-maintenance/source.db");
    private static final Path SECURITE = Path.of("/tmp/paie237-maintenance/sauvegardes/avant.db");

    @Test
    void laSauvegardeDelegueUneSeuleFoisAuService() {
        SauvegardeService service = mock(SauvegardeService.class);
        Session session = session();
        when(service.sauvegarder(session, DESTINATION)).thenReturn(DESTINATION);
        SauvegardeServiceOperations operations = new SauvegardeServiceOperations(service);

        assertThat(operations.sauvegarder(session, DESTINATION)).isEqualTo(DESTINATION);
        verify(service).sauvegarder(session, DESTINATION);
        verifyNoMoreInteractions(service);
    }

    @Test
    void laRestaurationDelegueUneSeuleFoisAuService() {
        SauvegardeService service = mock(SauvegardeService.class);
        Session session = session();
        ResultatRestauration resultat = new ResultatRestauration(SECURITE, 4);
        when(service.restaurer(session, SOURCE)).thenReturn(resultat);
        SauvegardeServiceOperations operations = new SauvegardeServiceOperations(service);

        assertThat(operations.restaurer(session, SOURCE)).isEqualTo(resultat);
        verify(service).restaurer(session, SOURCE);
        verifyNoMoreInteractions(service);
    }

    private static Session session() {
        Utilisateur utilisateur =
                new Utilisateur(1L, "admin", "hash-test", "Compte de test", Role.ADMIN, true, 0, null, null);
        return new Session(utilisateur, Instant.parse("2026-12-08T08:00:00Z"));
    }
}
