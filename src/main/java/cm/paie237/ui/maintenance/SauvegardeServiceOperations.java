package cm.paie237.ui.maintenance;

import cm.paie237.application.service.SauvegardeService;
import cm.paie237.domain.model.ResultatRestauration;
import cm.paie237.domain.security.Session;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Adaptateur de l'ecran de maintenance vers {@link SauvegardeService}.
 *
 * <p>Cet adaptateur est volontairement sans logique : il transmet la session et le
 * chemin au cas d'usage, qui revalide l'administrateur et journalise l'operation une
 * seule fois.</p>
 */
public final class SauvegardeServiceOperations implements OperationsSauvegarde {

    private final SauvegardeService service;

    public SauvegardeServiceOperations(SauvegardeService service) {
        this.service = Objects.requireNonNull(service, "Le service de sauvegarde est obligatoire.");
    }

    @Override
    public Path sauvegarder(Session session, Path destination) {
        return service.sauvegarder(session, destination);
    }

    @Override
    public ResultatRestauration restaurer(Session session, Path source) {
        return service.restaurer(session, source);
    }
}
