package cm.paie237.infrastructure.security;

import cm.paie237.domain.security.MotDePasseHasher;
import org.mindrot.jbcrypt.BCrypt;

/** Implementation BCrypt du hachage de mot de passe. */
public final class BcryptMotDePasseHasher implements MotDePasseHasher {

    public static final int COUT_PAR_DEFAUT = 12;
    private final int cout;

    public BcryptMotDePasseHasher() {
        this(COUT_PAR_DEFAUT);
    }

    public BcryptMotDePasseHasher(int cout) {
        if (cout < 4 || cout > 31) {
            throw new IllegalArgumentException("Le cout BCrypt doit etre compris entre 4 et 31.");
        }
        this.cout = cout;
    }

    @Override
    public String hacher(String motDePasseEnClair) {
        if (motDePasseEnClair == null || motDePasseEnClair.isEmpty()) {
            throw new IllegalArgumentException("Le mot de passe ne peut pas etre vide.");
        }
        return BCrypt.hashpw(motDePasseEnClair, BCrypt.gensalt(cout));
    }

    @Override
    public boolean verifier(String motDePasseEnClair, String hash) {
        if (motDePasseEnClair == null || motDePasseEnClair.isEmpty()
                || hash == null || hash.isBlank()) {
            return false;
        }
        try {
            return BCrypt.checkpw(motDePasseEnClair, hash);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
