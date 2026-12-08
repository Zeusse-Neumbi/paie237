package cm.paie237.ui;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.ui.theme.Theme;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Contrat des vues FXML chargees par {@link Navigation}.
 *
 * <p>Les controleurs sont injectes par {@code FXMLLoader.setController} : une vue
 * ne doit donc pas declarer {@code fx:controller}. Les classes de style multiples
 * doivent utiliser une liste FXML, car une chaine avec espaces serait traitee
 * comme une seule classe par JavaFX.</p>
 */
class FxmlContractTest {

    private static final List<String> VUES = List.of(
            "/cm/paie237/ui/view/login.fxml",
            "/cm/paie237/ui/view/dashboard.fxml",
            "/cm/paie237/ui/view/employes.fxml",
            "/cm/paie237/ui/view/documents.fxml",
            "/cm/paie237/ui/view/elements.fxml",
            "/cm/paie237/ui/view/calcul.fxml",
            "/cm/paie237/ui/view/etat.fxml",
            "/cm/paie237/ui/view/maintenance.fxml",
            "/cm/paie237/ui/view/parametres.fxml",
            "/cm/paie237/ui/view/shell.fxml");
    private static final String FX_NAMESPACE = "http://javafx.com/fxml";

    @Test
    void lesVuesNeDeclarentPasDeControleurFxCarNavigationLinjecte() throws Exception {
        for (String vue : VUES) {
            Document document = lire(vue);
            assertThat(contientControleurFx(document.getDocumentElement()))
                    .as(vue + " ne doit pas declarer fx:controller")
                    .isFalse();
        }
    }

    @Test
    void lesClassesDeStyleMultiplesUtilisentUneListeFxml() throws Exception {
        for (String vue : VUES) {
            Document document = lire(vue);
            List<Element> elements = new ArrayList<>();
            collecter(document.getDocumentElement(), elements);
            for (Element element : elements) {
                String classes = element.getAttribute("styleClass");
                assertThat(classes)
                        .as(vue + " : styleClass doit etre une liste, pas une chaine avec espaces")
                        .doesNotContain(" ");
            }
        }
    }

    @Test
    void lesEcransCalculEtEtatExposentLeursContrats() throws Exception {
        assertThat(identifiants(lire("/cm/paie237/ui/view/calcul.fxml")))
                .contains(
                        "racine",
                        "statutBadge",
                        "stepperHost",
                        "controlesHost",
                        "syntheseHost",
                        "lancerButton",
                        "progressBar",
                        "annulerButton",
                        "resultatBox",
                        "kpisHost",
                        "repartitionHost",
                        "receiptHost",
                        "varianceHost",
                        "erreurBox");
        assertThat(identifiants(lire("/cm/paie237/ui/view/etat.fxml")))
                .contains(
                        "racine",
                        "statutBadge",
                        "exporterButton",
                        "validerButton",
                        "table",
                        "varianceCard",
                        "rechercheField",
                        "filtreService",
                        "totauxBar",
                        "emptyStateHost",
                        "lectureSeuleHost",
                        "recuValideHost",
                        "erreurBox");
        assertThat(identifiants(lire("/cm/paie237/ui/view/parametres.fxml")))
                .contains(
                        "modalHost",
                        "racine",
                        "nouvelleVersionButton",
                        "maintenanceButton",
                        "nouvelleVersionAide",
                        "permissionBox",
                        "messageHost",
                        "chargementBox",
                        "contenuBox",
                        "referentielBox",
                        "versionDetailBox",
                        "entrepriseCard",
                        "entrepriseNomLabel",
                        "entrepriseVilleLabel",
                        "entrepriseLectureSeuleLabel",
                        "accesCard",
                        "accesNomLabel",
                        "accesLoginLabel",
                        "accesRoleBadge",
                        "accesEtatBadge",
                        "accesSessionLabel",
                        "accesExpirationLabel",
                        "paieCard",
                        "paiePeriodiciteLabel",
                        "paieDatePaiementLabel",
                        "paieDatePaiementDetailLabel",
                        "paieVersionLabel",
                        "paieDateEffetLabel",
                        "paieLectureSeuleLabel",
                        "securiteCard",
                        "securiteSessionLabel",
                        "securiteMotDePasseLabel",
                        "securiteJournalLabel",
                        "securiteMaintenanceButton",
                        "rechercheVersionsField",
                        "reinitialiserVersionsButton",
                        "aucunResultatHost",
                        "versionSelectionneeLabel",
                        "versionValiditeLabel",
                        "versionStatutBadge",
                        "versionNoteLabel",
                        "compteurVersionsLabel",
                        "tableVersions",
                        "parametresTable",
                        "baremeTable",
                        "parametresAppHost",
                        "emptyStateHost",
                        "erreurBox");
    }

    @Test
    void lEcranMaintenanceExposeSesEtatsEtSesActions() throws Exception {
        assertThat(identifiants(lire("/cm/paie237/ui/view/maintenance.fxml")))
                .contains(
                        "racine",
                        "roleBadge",
                        "permissionHost",
                        "operationsBox",
                        "sauvegardeAvertissementHost",
                        "destinationLabel",
                        "choisirDestinationButton",
                        "sauvegarderButton",
                        "sauvegardeProgressBox",
                        "sauvegardeResultHost",
                        "restaurationAvertissementHost",
                        "sourceLabel",
                        "choisirSourceButton",
                        "restaurerButton",
                        "restaurationProgressBox",
                        "messageHost",
                        "journalCard",
                        "journalHost",
                        "journalEtatLabel");
    }

    @Test
    void laMaintenanceEstLivree() {
        assertThat(Route.MAINTENANCE.estImplemente()).isTrue();
        assertThat(Route.MAINTENANCE.libelle()).isEqualTo("Maintenance");
        assertThat(Route.PARAMETRES.estImplemente()).isTrue();
    }

    private static Document lire(String chemin) throws Exception {
        try (InputStream flux = Theme.ressource(chemin).openStream()) {
            DocumentBuilderFactory fabrique = DocumentBuilderFactory.newInstance();
            fabrique.setNamespaceAware(true);
            return fabrique.newDocumentBuilder().parse(flux);
        }
    }

    private static void collecter(Element element, List<Element> resultat) {
        resultat.add(element);
        NodeList enfants = element.getChildNodes();
        for (int index = 0; index < enfants.getLength(); index++) {
            Node enfant = enfants.item(index);
            if (enfant instanceof Element enfantElement) {
                collecter(enfantElement, resultat);
            }
        }
    }

    private static boolean contientControleurFx(Element element) {
        NamedNodeMap attributs = element.getAttributes();
        for (int index = 0; index < attributs.getLength(); index++) {
            Attr attribut = (Attr) attributs.item(index);
            if (FX_NAMESPACE.equals(attribut.getNamespaceURI()) && "controller".equals(attribut.getLocalName())) {
                return true;
            }
        }
        return false;
    }

    private static List<String> identifiants(Document document) {
        List<Element> elements = new ArrayList<>();
        collecter(document.getDocumentElement(), elements);
        List<String> identifiants = new ArrayList<>();
        for (Element element : elements) {
            NamedNodeMap attributs = element.getAttributes();
            for (int index = 0; index < attributs.getLength(); index++) {
                Attr attribut = (Attr) attributs.item(index);
                if (FX_NAMESPACE.equals(attribut.getNamespaceURI()) && "id".equals(attribut.getLocalName())) {
                    identifiants.add(attribut.getValue());
                }
            }
        }
        return identifiants;
    }
}
