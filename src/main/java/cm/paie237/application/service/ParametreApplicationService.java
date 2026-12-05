package cm.paie237.application.service;

import cm.paie237.domain.repository.ParametreApplicationRepository;

/**
 * Lecture des marqueurs applicatifs, notamment celui de la fixture de demonstration.
 *
 * <p>Le bandeau "Donnees de demonstration" doit rester visible lorsqu'une base
 * marquee est rouverte sans la variable d'environnement {@code PAIE237_DEMO} :
 * la source de verite est le marqueur persiste en base, pas l'environnement.</p>
 */
public final class ParametreApplicationService {

    /** Cle du marqueur ecrit par le seeder de demonstration. */
    public static final String CLE_FIXTURE_DEMO = "DEMO_FIXTURE_VERSION";

    private final ParametreApplicationRepository repository;

    public ParametreApplicationService(ParametreApplicationRepository repository) {
        this.repository = repository;
    }

    /**
     * Indique si la base contient une fixture de demonstration complete ou en cours.
     *
     * @return {@code true} si le marqueur est present et non vide
     */
    public boolean modeDemonstration() {
        return repository
                .lire(CLE_FIXTURE_DEMO)
                .filter(valeur -> !valeur.isBlank())
                .isPresent();
    }
}
