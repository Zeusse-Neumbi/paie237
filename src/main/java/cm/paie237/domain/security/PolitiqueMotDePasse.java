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
        if (motDePasse.codePointCount(0, motDePasse.length()) < LONGUEUR_MINIMALE) {
            throw new MotDePasseInvalideException(
                    "Le mot de passe doit contenir au moins " + LONGUEUR_MINIMALE + " caracteres.");
        }
        if (motDePasse.getBytes(StandardCharsets.UTF_8).length > LONGUEUR_MAXIMALE_OCTETS) {
            throw new MotDePasseInvalideException(
                    "Le mot de passe ne peut pas depasser " + LONGUEUR_MAXIMALE_OCTETS + " octets UTF-8.");
        }
        if (motDePasse.codePoints().noneMatch(Character::isUpperCase)) {
            throw new MotDePasseInvalideException("Le mot de passe doit contenir au moins une majuscule.");
        }
        if (motDePasse.codePoints().noneMatch(Character::isLowerCase)) {
            throw new MotDePasseInvalideException("Le mot de passe doit contenir au moins une minuscule.");
        }
        if (motDePasse.codePoints().noneMatch(Character::isDigit)) {
            throw new MotDePasseInvalideException("Le mot de passe doit contenir au moins un chiffre.");
        }
        if (motDePasse.codePoints().noneMatch(PolitiqueMotDePasse::estCaractereSpecial)) {
            throw new MotDePasseInvalideException("Le mot de passe doit contenir au moins un caractere special.");
        }
    }

    /** Un separateur, un espace insecable, un controle ou un format n'est jamais special. */
    private static boolean estCaractereSpecial(int pointDeCode) {
        if (Character.isLetterOrDigit(pointDeCode)
                || Character.isWhitespace(pointDeCode)
                || Character.isSpaceChar(pointDeCode)
                || Character.isISOControl(pointDeCode)) {
            return false;
        }
        int type = Character.getType(pointDeCode);
        return type != Character.FORMAT
                && type != Character.CONTROL
                && type != Character.UNASSIGNED
                && type != Character.PRIVATE_USE
                && type != Character.SURROGATE;
    }
}
