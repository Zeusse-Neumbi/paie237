package cm.paie237.domain.security;

/** Port de hachage et de verification des mots de passe. */
public interface MotDePasseHasher {

    String hacher(String motDePasseEnClair);

    boolean verifier(String motDePasseEnClair, String hash);
}
