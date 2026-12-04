package cm.paie237.domain.security;

import cm.paie237.domain.exception.MotDePasseInvalideException;
import java.nio.charset.StandardCharsets;
import org.jspecify.annotations.Nullable;

/**
 * Politique de complexite des mots de passe applicatifs.
 *
 * <p>Elle s'applique a la creation d'un compte et a la reinitialisation d'un mot de passe.
 * Le mot de passe en clair n'est jamais conserve, journalise ni renvoye dans un
 * message d'erreur. La borne haute de 72 octets UTF-8 evite une troncature silencieuse
 * par BCrypt.</p>
 */
public final class PolitiqueMotDePasse {

    public static final int LONGUEUR_MINIMALE = 12;
    public static final int LONGUEUR_MAXIMALE_OCTETS = 72;

    private PolitiqueMotDePasse() {}

    /**
     * Verifie qu'un mot de passe respecte la politique.
     *
     * @throws MotDePasseInvalideException si le mot de passe est absent ou trop faible
     */
    public static void verifier(@Nullable String motDePasse) {
        if (motDePasse == null || motDePasse.isEmpty()) {
            throw new MotDePasseInvalideException("Le mot de passe est obligatoire.");
        }
        if (motDePasse.length() < LONGUEUR_MINIMALE) {
            throw new MotDePasseInvalideException(
                    "Le mot de passe doit contenir au moins " + LONGUEUR_MINIMALE + " caracteres.");
        }
        if (motDePasse.getBytes(StandardCharsets.UTF_8).length > LONGUEUR_MAXIMALE_OCTETS) {
            throw new MotDePasseInvalideException(
                    "Le mot de passe ne peut pas depasser " + LONGUEUR_MAXIMALE_OCTETS + " octets UTF-8.");
        }
        if (motDePasse.chars().noneMatch(Character::isUpperCase)) {
            throw new MotDePasseInvalideException("Le mot de passe doit contenir au moins une majuscule.");
        }
        if (motDePasse.chars().noneMatch(Character::isLowerCase)) {
            throw new MotDePasseInvalideException("Le mot de passe doit contenir au moins une minuscule.");
        }
        if (motDePasse.chars().noneMatch(Character::isDigit)) {
            throw new MotDePasseInvalideException("Le mot de passe doit contenir au moins un chiffre.");
        }
        if (motDePasse
                .chars()
                .noneMatch(caractere -> !Character.isLetterOrDigit(caractere) && !Character.isWhitespace(caractere))) {
            throw new MotDePasseInvalideException("Le mot de passe doit contenir au moins un caractere special.");
        }
    }
}
