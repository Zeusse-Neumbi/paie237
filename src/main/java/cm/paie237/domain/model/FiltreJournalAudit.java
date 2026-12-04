package cm.paie237.domain.model;

import cm.paie237.domain.exception.DonneesInvalidesException;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Critere de consultation du journal d'audit.
 *
 * <p>Tous les criteres sont optionnels et se combinent avec un {@code ET}. Les dates
 * {@code du} et {@code au} sont inclusives. Le resultat est toujours borne : la limite
 * par defaut et la limite maximale protegent la memoire de l'interface.</p>
 */
public record FiltreJournalAudit(
        @Nullable Long utilisateurId,
        @Nullable String login,
        @Nullable String action,
        @Nullable String entite,
        @Nullable Long entiteId,
        @Nullable LocalDate du,
        @Nullable LocalDate au,
        int limite,
        int decalage) {

    /** Nombre maximal de lignes retournees par une consultation. */
    public static final int LIMITE_MAX = 200;

    /** Nombre de lignes retournees par defaut. */
    public static final int LIMITE_DEFAUT = 50;

    public FiltreJournalAudit {
        if (limite < 1 || limite > LIMITE_MAX) {
            throw new DonneesInvalidesException("La limite doit etre comprise entre 1 et " + LIMITE_MAX + ".");
        }
        if (decalage < 0) {
            throw new DonneesInvalidesException("Le decalage ne peut pas etre negatif.");
        }
        if (utilisateurId != null && utilisateurId <= 0) {
            throw new DonneesInvalidesException("L'identifiant utilisateur doit etre positif.");
        }
        if (entiteId != null && entiteId <= 0) {
            throw new DonneesInvalidesException("L'identifiant de l'entite doit etre positif.");
        }
        if (du != null && au != null && du.isAfter(au)) {
            throw new DonneesInvalidesException("La date de debut ne peut pas etre posterieure a la date de fin.");
        }
        login = normaliser(login);
        action = normaliser(action);
        entite = normaliser(entite);
    }

    /** Filtre sans critere, page par defaut, tri du plus recent au plus ancien. */
    public static FiltreJournalAudit tous() {
        return new FiltreJournalAudit(null, null, null, null, null, null, null, LIMITE_DEFAUT, 0);
    }

    private static @Nullable String normaliser(@Nullable String valeur) {
        if (valeur == null) {
            return null;
        }
        String normalisee = valeur.trim();
        return normalisee.isEmpty() ? null : normalisee;
    }
}
