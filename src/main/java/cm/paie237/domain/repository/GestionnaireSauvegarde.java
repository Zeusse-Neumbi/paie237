package cm.paie237.domain.repository;

import cm.paie237.domain.model.ResultatRestauration;
import java.nio.file.Path;

/**
 * Port de sauvegarde et de restauration de la base de donnees.
 *
 * <p>L'implementation garantit une copie coherente, verifie le fichier candidat
 * (entete SQLite, integrite, version de schema) et remplace la base vive de facon
 * atomique. Aucun secret ne transite par ce port : il ne manipule que des chemins.</p>
 */
public interface GestionnaireSauvegarde {

    /** Emplacement absolu de la base vive. */
    Path fichierBase();

    /**
     * Cree une sauvegarde coherente de la base vive vers {@code destination}.
     *
     * @throws RuntimeException si la copie, l'ecriture ou la verification echoue
     */
    void sauvegarder(Path destination);

    /**
     * Verifie qu'un fichier est une base SQLite saine et compatible.
     *
     * @return la version de schema portee par le fichier
     * @throws RuntimeException si le fichier est absent, vide, corrompu ou d'une
     *     version non supportee
     */
    int verifier(Path candidat);

    /**
     * Restaure la base a partir de {@code candidat}.
     *
     * <p>Une sauvegarde de securite de la base vive est ecrite dans
     * {@code dossierSauvegardes} avant tout remplacement. En cas d'echec apres la
     * bascule, la base d'origine est remise en place.</p>
     */
    ResultatRestauration restaurer(Path candidat, Path dossierSauvegardes);
}
