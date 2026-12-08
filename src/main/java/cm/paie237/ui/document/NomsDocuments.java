package cm.paie237.ui.document;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Noms de fichiers proposes pour les documents de paie.
 *
 * <p>Les noms derivent du bulletin fige (numero) et de la periode (annee, mois), sans
 * chemin absolu. Le choix du dossier reste a l'utilisateur via le selecteur de fichier.
 * Le contenu et le format des noms sont verrouilles par les tests documentaires (#33).</p>
 */
public final class NomsDocuments {

    private static final Pattern CARACTERES_INTERDITS = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");

    private NomsDocuments() {}

    /**
     * Nom propose pour le PDF d'un bulletin.
     *
     * @param numero numero fige du bulletin
     * @return nom de fichier avec l'extension {@code .pdf}
     */
    public static String nomBulletin(String numero) {
        Objects.requireNonNull(numero, "Le numero du bulletin est obligatoire.");
        return assainir(numero) + TypeDocument.BULLETIN_PDF.extension();
    }

    /**
     * Nom propose pour l'etat des paies d'une periode.
     *
     * @param annee annee de la periode
     * @param mois mois de la periode, de 1 a 12
     * @return nom de fichier avec l'extension {@code .xlsx}
     */
    public static String nomEtatPaie(int annee, int mois) {
        if (mois < 1 || mois > 12) {
            throw new IllegalArgumentException("Le mois de la periode doit etre compris entre 1 et 12.");
        }
        return String.format(Locale.ROOT, "etat-paies-%04d-%02d", annee, mois)
                + TypeDocument.ETAT_PAIE_EXCEL.extension();
    }

    /**
     * Ajoute ou remplace l'extension attendue sur le chemin choisi.
     *
     * <p>Un nom sans extension recoit celle du document. Une extension connue mais
     * differente (par exemple {@code .xlsx} pour un PDF) est remplacee, afin de ne jamais
     * produire un fichier dont le contenu ne correspond pas au nom.</p>
     *
     * @param chemin chemin choisi par l'utilisateur
     * @param type type de document
     * @return chemin avec l'extension attendue
     */
    public static Path avecExtension(Path chemin, TypeDocument type) {
        Objects.requireNonNull(chemin, "Le chemin de destination est obligatoire.");
        Objects.requireNonNull(type, "Le type de document est obligatoire.");
        Path nom = chemin.getFileName();
        if (nom == null) {
            throw new IllegalArgumentException("Le chemin de destination doit designer un fichier.");
        }
        String valeur = nom.toString();
        String minuscule = valeur.toLowerCase(Locale.ROOT);
        for (TypeDocument autre : TypeDocument.values()) {
            if (autre != type && minuscule.endsWith(autre.extension())) {
                valeur = valeur.substring(0, valeur.length() - autre.extension().length());
                minuscule = valeur.toLowerCase(Locale.ROOT);
                break;
            }
        }
        if (!minuscule.endsWith(type.extension())) {
            valeur += type.extension();
        }
        return chemin.resolveSibling(valeur);
    }

    private static String assainir(String valeur) {
        String propre = CARACTERES_INTERDITS.matcher(valeur).replaceAll("-").trim();
        return propre.isBlank() ? "document" : propre;
    }
}
