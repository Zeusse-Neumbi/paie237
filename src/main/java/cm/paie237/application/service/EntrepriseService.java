package cm.paie237.application.service;

import cm.paie237.application.dto.EntrepriseDto;
import cm.paie237.domain.repository.EntrepriseRepository;
import java.util.Optional;

/** Cas d'usage de lecture de l'employeur affiche dans le shell. */
public final class EntrepriseService {

    private final EntrepriseRepository entrepriseRepository;

    public EntrepriseService(EntrepriseRepository entrepriseRepository) {
        this.entrepriseRepository = entrepriseRepository;
    }

    /**
     * Charge l'entreprise configuree.
     *
     * @return entreprise presente dans la base, ou vide
     */
    public Optional<EntrepriseDto> charger() {
        return entrepriseRepository.charger().map(EntrepriseDto::depuis);
    }
}
