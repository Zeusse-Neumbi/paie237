package cm.paie237.domain.miseajour;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Version SemVer utilisee par le canal de mise a jour.
 *
 * <p>Seul le noyau {@code MAJEUR.MINEUR.CORRECTIF} et l'etiquette de preversion
 * ({@code -SNAPSHOT}, {@code -rc.1}) participent a la comparaison. Les metadonnees
 * de build ({@code +...}) sont acceptees mais ignorees, conformement a SemVer 2.0.0.
 * Un prefixe {@code v} est tolere pour lire un tag Git.</p>
 */
public record VersionSemantique(int majeur, int mineur, int correctif, String prerelease)
        implements Comparable<VersionSemantique> {

    private static final Pattern FORMAT = Pattern.compile(
            "^[vV]?(\\d{1,9})\\.(\\d{1,9})\\.(\\d{1,9})(?:-([0-9A-Za-z.-]+))?(?:\\+([0-9A-Za-z.-]+))?$");
    private static final Pattern IDENTIFIANT = Pattern.compile("[0-9A-Za-z-]+");
    private static final Pattern SEPARATEUR = Pattern.compile("\\.");

    public VersionSemantique {
        if (majeur < 0 || mineur < 0 || correctif < 0) {
            throw new IllegalArgumentException("Une version SemVer ne peut pas etre negative.");
        }
        Objects.requireNonNull(prerelease, "L'etiquette de preversion est obligatoire, meme vide.");
        prerelease = prerelease.trim();
        if (!prerelease.isEmpty()) {
            for (String identifiant : SEPARATEUR.split(prerelease, -1)) {
                if (identifiant.isEmpty() || !IDENTIFIANT.matcher(identifiant).matches()) {
                    throw new IllegalArgumentException("Etiquette de preversion invalide : " + prerelease);
                }
            }
        }
    }

    /**
     * Analyse une version ou un tag Git.
     *
     * @param texte version a analyser, par exemple {@code v0.2.0} ou {@code 2.0.0-rc.1}
     * @return la version analysee
     * @throws IllegalArgumentException si le texte n'est pas une version SemVer a trois nombres
     */
    public static VersionSemantique analyser(String texte) {
        Objects.requireNonNull(texte, "Le texte de version est obligatoire.");
        Matcher matcher = FORMAT.matcher(texte.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Version SemVer invalide : " + texte);
        }
        try {
            return new VersionSemantique(
                    Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)),
                    Integer.parseInt(matcher.group(3)),
                    Objects.requireNonNullElse(matcher.group(4), ""));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Version SemVer hors limites : " + texte, ex);
        }
    }

    /** Variante tolerante utilisee par les appelants qui peuvent ignorer une version invalide. */
    public static Optional<VersionSemantique> essayer(String texte) {
        try {
            return Optional.of(analyser(texte));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** Vrai pour une version de developpement ou de preversion, par exemple {@code -SNAPSHOT}. */
    public boolean estPreversion() {
        return !prerelease.isEmpty();
    }

    /** Representation canonique sans prefixe {@code v} ni metadonnees de build. */
    public String texte() {
        String noyau = majeur + "." + mineur + "." + correctif;
        return prerelease.isEmpty() ? noyau : noyau + "-" + prerelease;
    }

    @Override
    public int compareTo(VersionSemantique autre) {
        Objects.requireNonNull(autre, "La version a comparer est obligatoire.");
        int comparaison = Integer.compare(majeur, autre.majeur);
        if (comparaison != 0) {
            return comparaison;
        }
        comparaison = Integer.compare(mineur, autre.mineur);
        if (comparaison != 0) {
            return comparaison;
        }
        comparaison = Integer.compare(correctif, autre.correctif);
        if (comparaison != 0) {
            return comparaison;
        }
        return comparerPrerelease(prerelease, autre.prerelease);
    }

    /** Une version sans preversion est toujours plus recente qu'une preversion du meme noyau. */
    private static int comparerPrerelease(String gauche, String droite) {
        if (gauche.equals(droite)) {
            return 0;
        }
        if (gauche.isEmpty()) {
            return 1;
        }
        if (droite.isEmpty()) {
            return -1;
        }
        String[] identifiantsGauche = SEPARATEUR.split(gauche, -1);
        String[] identifiantsDroite = SEPARATEUR.split(droite, -1);
        int commun = Math.min(identifiantsGauche.length, identifiantsDroite.length);
        for (int i = 0; i < commun; i++) {
            int comparaison = comparerIdentifiant(identifiantsGauche[i], identifiantsDroite[i]);
            if (comparaison != 0) {
                return comparaison;
            }
        }
        return Integer.compare(identifiantsGauche.length, identifiantsDroite.length);
    }

    private static int comparerIdentifiant(String gauche, String droite) {
        boolean gaucheNumerique = estNumerique(gauche);
        boolean droiteNumerique = estNumerique(droite);
        if (gaucheNumerique && droiteNumerique) {
            String normaliseGauche = sansZerosInitiaux(gauche);
            String normaliseDroite = sansZerosInitiaux(droite);
            int comparaison = Integer.compare(normaliseGauche.length(), normaliseDroite.length());
            return comparaison != 0 ? comparaison : normaliseGauche.compareTo(normaliseDroite);
        }
        if (gaucheNumerique) {
            return -1;
        }
        if (droiteNumerique) {
            return 1;
        }
        return gauche.compareTo(droite);
    }

    private static boolean estNumerique(String valeur) {
        for (int i = 0; i < valeur.length(); i++) {
            if (!Character.isDigit(valeur.charAt(i))) {
                return false;
            }
        }
        return !valeur.isEmpty();
    }

    private static String sansZerosInitiaux(String valeur) {
        int debut = 0;
        while (debut < valeur.length() - 1 && valeur.charAt(debut) == '0') {
            debut++;
        }
        return valeur.substring(debut);
    }
}
