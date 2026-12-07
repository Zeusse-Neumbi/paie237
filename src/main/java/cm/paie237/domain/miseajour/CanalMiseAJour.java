package cm.paie237.domain.miseajour;

/**
 * Port de lecture du canal de mise a jour.
 *
 * <p>L'implementation peut interroger GitHub Releases ou un manifeste interne. Le port
 * ne telecharge ni n'installe aucun binaire : il retourne uniquement la derniere
 * publication publiee et une erreur explicite lorsque le canal est indisponible.</p>
 */
public interface CanalMiseAJour {

    /**
     * Retourne la derniere publication connue.
     *
     * @return publication non nulle
     * @throws cm.paie237.domain.exception.MiseAJourIndisponibleException si le canal est
     *     hors ligne, lent, mal configure ou retourne un manifeste invalide
     */
    PublicationMiseAJour dernierePublication();
}
