package cm.paie237.application.dto;

/**
 * Avancement d'un calcul de paie signale par le service applicatif.
 *
 * <p>Le service ne depend pas de JavaFX : l'interface traduit ces evenements en
 * barre de progression et en libelle sur le thread JavaFX.</p>
 *
 * @param traites nombre de bulletins deja traites
 * @param total nombre total de bulletins a traiter, zero pendant la preparation
 * @param etape libelle court de l'etape en cours
 */
public record ProgressionCalculDto(int traites, int total, String etape) {

    public ProgressionCalculDto {
        if (traites < 0) {
            throw new IllegalArgumentException("Le nombre de bulletins traites ne peut pas etre negatif.");
        }
        if (total < 0) {
            throw new IllegalArgumentException("Le nombre total de bulletins ne peut pas etre negatif.");
        }
    }
}
