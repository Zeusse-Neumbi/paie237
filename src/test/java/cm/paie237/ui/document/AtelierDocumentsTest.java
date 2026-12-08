package cm.paie237.ui.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.service.ApercuDocumentService;
import cm.paie237.domain.document.ApercuDocument;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.StatutBulletin;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests de l'atelier de documents : liste, annulation, extension et apercu. */
class AtelierDocumentsTest {

    private static final PeriodePaieDto PERIODE = new PeriodePaieDto(
            2L,
            2026,
            11,
            "Novembre 2026",
            LocalDate.of(2026, 11, 1),
            LocalDate.of(2026, 11, 30),
            StatutPeriode.CALCULEE);

    @TempDir
    Path dossier;

    private final AtomicInteger generations = new AtomicInteger();
    private final ApercuDocumentService apercuService = mock(ApercuDocumentService.class);
    private @Nullable Path destination;
    private @Nullable Path ouvert;
    private List<BulletinDto> bulletins = List.of();
    private AtelierDocuments atelier;

    @BeforeEach
    void preparerAtelier() {
        when(apercuService.apercu(any(), any(), any()))
                .thenAnswer(invocation -> new ApercuDocument(null, List.of(List.of("ÉTAT DES PAIES")), "Apercu"));
        ChargeurBulletins chargeur = (periodeId, session) -> bulletins;
        GenerateurDocuments generateur = (document, session, sortie) -> {
            generations.incrementAndGet();
            try {
                sortie.write("%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII));
            } catch (IOException ex) {
                throw new RegleMetierException("Ecriture impossible.", ex);
            }
        };
        SelecteurFichier selecteur = (titre, nomPropose, type) -> destination;
        OuvreurDocument ouvreur = fichier -> ouvert = fichier;
        atelier = new AtelierDocuments(chargeur, generateur, apercuService, selecteur, ouvreur, dossier);
    }

    @Test
    void listeLEtatDesPaiesEtLesBulletins() {
        bulletins = List.of(bulletin("MAT-002", "Mbarga André"), bulletin("MAT-001", "Ngo Bell Élodie"));

        List<DocumentLigne> documents = atelier.lister(PERIODE, session());

        assertThat(documents).hasSize(3);
        assertThat(documents.getFirst().type()).isEqualTo(TypeDocument.ETAT_PAIE_EXCEL);
        assertThat(documents.get(1).nomFichier()).isEqualTo("PAIE-202611-MAT-002.pdf");
    }

    @Test
    void retourneUneListeVideSansBulletin() {
        assertThat(atelier.lister(PERIODE, session())).isEmpty();
    }

    @Test
    void propageLErreurDeChargement() {
        AtelierDocuments enErreur = new AtelierDocuments(
                (periodeId, session) -> {
                    throw new AccesRefuseException("Votre session a expire.");
                },
                (document, session, sortie) -> {},
                apercuService,
                (titre, nomPropose, type) -> null,
                fichier -> {});

        assertThatThrownBy(() -> enErreur.lister(PERIODE, session()))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
    }

    @Test
    void annuleLeTelechargementQuandLeSelecteurEstAnnule() {
        DocumentLigne document = DocumentLigne.bulletin(bulletin("MAT-001", "Ngo Bell Élodie"), PERIODE);
        destination = null;

        Optional<Path> resultat = atelier.telecharger(document, session());

        assertThat(resultat).isEmpty();
        assertThat(generations).hasValue(0);
        assertThat(dossier).isEmptyDirectory();
    }

    @Test
    void enregistreLeDocumentAvecLExtensionAttendue() throws IOException {
        DocumentLigne document = DocumentLigne.bulletin(bulletin("MAT-001", "Ngo Bell Élodie"), PERIODE);
        destination = dossier.resolve("bulletin-sans-extension");

        Optional<Path> resultat = atelier.telecharger(document, session());

        assertThat(resultat).isPresent();
        Path fichier = resultat.get();
        assertThat(fichier.getFileName().toString()).isEqualTo("bulletin-sans-extension.pdf");
        assertThat(fichier).hasContent("%PDF-1.7\n");
        assertThat(generations).hasValue(1);
    }

    @Test
    void enregistreLExterneExcelAvecLExtensionXlsx() {
        DocumentLigne document = DocumentLigne.etatPaie(PERIODE, 1);
        destination = dossier.resolve("etat.pdf");

        Optional<Path> resultat = atelier.telecharger(document, session());

        assertThat(resultat).isPresent();
        assertThat(resultat.get().getFileName().toString()).isEqualTo("etat.xlsx");
    }

    @Test
    void remplaceUnFichierExistantSansLaisserDePartiel() throws IOException {
        DocumentLigne document = DocumentLigne.bulletin(bulletin("MAT-001", "Ngo Bell Élodie"), PERIODE);
        destination = dossier.resolve("bulletin.pdf");
        Files.writeString(destination, "ancien contenu");

        Optional<Path> resultat = atelier.telecharger(document, session());

        assertThat(resultat).isPresent();
        assertThat(destination).hasContent("%PDF-1.7\n");
        try (Stream<Path> fichiers = Files.list(dossier)) {
            assertThat(fichiers.map(fichier -> fichier.getFileName().toString()).toList())
                    .containsExactly("bulletin.pdf");
        }
    }

    @Test
    void supprimeLePartielQuandLaGenerationEchoue() throws IOException {
        AtelierDocuments enEchec = new AtelierDocuments(
                (periodeId, session) -> List.of(),
                (document, session, sortie) -> {
                    try {
                        sortie.write("partiel".getBytes(StandardCharsets.US_ASCII));
                    } catch (IOException ex) {
                        throw new RegleMetierException("Ecriture impossible.", ex);
                    }
                    throw new RegleMetierException("Generation interrompue.");
                },
                apercuService,
                (titre, nomPropose, type) -> destination,
                fichier -> {},
                dossier);
        destination = dossier.resolve("bulletin");
        DocumentLigne document = DocumentLigne.bulletin(bulletin("MAT-001", "Ngo Bell Élodie"), PERIODE);

        assertThatThrownBy(() -> enEchec.telecharger(document, session()))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("interrompue");
        assertThat(dossier.resolve("bulletin.pdf")).doesNotExist();
        try (Stream<Path> fichiers = Files.list(dossier)) {
            assertThat(fichiers).isEmpty();
        }
    }

    @Test
    void refuseUnDossierCommeDestination() {
        destination = dossier;
        DocumentLigne document = DocumentLigne.bulletin(bulletin("MAT-001", "Ngo Bell Élodie"), PERIODE);

        assertThatThrownBy(() -> atelier.telecharger(document, session()))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("dossier");
        assertThat(generations).hasValue(0);
    }

    @Test
    void prepareUnApercuTemporairePuisLeSupprime() {
        DocumentLigne document = DocumentLigne.bulletin(bulletin("MAT-001", "Ngo Bell Élodie"), PERIODE);

        ApercuPrepare prepare = atelier.preparerApercu(document, session());

        assertThat(prepare.fichier()).exists();
        assertThat(prepare.apercu().description()).isEqualTo("Apercu");
        assertThat(dossier).isNotEmptyDirectory();
        atelier.supprimerApercu(prepare.fichier());
        assertThat(prepare.fichier()).doesNotExist();
        assertThat(dossier).isEmptyDirectory();
    }

    @Test
    void supprimeLeTemporaireQuandLApercuEchoue() {
        when(apercuService.apercu(any(), any(), any())).thenThrow(new RegleMetierException("PDF illisible."));
        DocumentLigne document = DocumentLigne.bulletin(bulletin("MAT-001", "Ngo Bell Élodie"), PERIODE);

        assertThatThrownBy(() -> atelier.preparerApercu(document, session()))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("PDF illisible");
        assertThat(dossier).isEmptyDirectory();
    }

    @Test
    void ouvreLeDocumentPrepare() {
        Path fichier = dossier.resolve("bulletin.pdf");
        atelier.ouvrir(fichier);

        assertThat(ouvert).isEqualTo(fichier);
    }

    private static Session session() {
        return new Session(
                new Utilisateur(1L, "comptable", "hash", "Comptable", Role.COMPTABLE, true, 0, null, null),
                Instant.now());
    }

    private static BulletinDto bulletin(String matricule, String nomComplet) {
        return new BulletinDto(
                1L,
                10L,
                2L,
                "PAIE-202611-" + matricule,
                matricule,
                nomComplet,
                "Novembre 2026",
                new BigDecimal("300000"),
                new BigDecimal("15600"),
                new BigDecimal("1558"),
                new BigDecimal("15573"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("267269"),
                new BigDecimal("46350"),
                new BigDecimal("346350"),
                StatutBulletin.CALCULE,
                List.of());
    }
}
