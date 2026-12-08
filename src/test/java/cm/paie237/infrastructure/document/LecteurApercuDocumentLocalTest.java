package cm.paie237.infrastructure.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.document.ApercuDocument;
import cm.paie237.domain.document.FormatDocument;
import cm.paie237.domain.document.ImageApercu;
import cm.paie237.domain.exception.RegleMetierException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests de l'adaptateur d'apercu PDFBox et Apache POI. */
class LecteurApercuDocumentLocalTest {

    @TempDir
    Path dossier;

    private final LecteurApercuDocumentLocal lecteur = new LecteurApercuDocumentLocal();

    @Test
    void rendLaPremierePageDuPdfEnPng() throws IOException {
        Path fichier = dossier.resolve("bulletin.pdf");
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            document.save(fichier.toFile());
        }

        ApercuDocument apercu = lecteur.lire(fichier, FormatDocument.PDF);

        assertThat(apercu.aUneImage()).isTrue();
        ImageApercu image = Objects.requireNonNull(apercu.imagePremierePage(), "Image de la premiere page");
        assertThat(image.png())
                .startsWith(new byte[] {(byte) 0x89, 'P', 'N', 'G'})
                .hasSizeGreaterThan(1000);
        assertThat(apercu.aDesLignes()).isFalse();
        assertThat(apercu.description()).contains("Page 1 sur 1").contains("px");
    }

    @Test
    void litLesPremieresLignesDuClasseur() throws IOException {
        Path fichier = dossier.resolve("etat-des-paies.xlsx");
        try (Workbook classeur = new XSSFWorkbook()) {
            Sheet feuille = classeur.createSheet("État des paies");
            Row titre = feuille.createRow(0);
            titre.createCell(0).setCellValue("ÉTAT DES PAIES");
            Row entetes = feuille.createRow(1);
            entetes.createCell(0).setCellValue("Matricule");
            entetes.createCell(1).setCellValue("Employé");
            Row donnees = feuille.createRow(2);
            donnees.createCell(0).setCellValue("MAT-001");
            donnees.createCell(1).setCellValue("Ngo Bell Élodie");
            try (OutputStream sortie = Files.newOutputStream(fichier)) {
                classeur.write(sortie);
            }
        }

        ApercuDocument apercu = lecteur.lire(fichier, FormatDocument.EXCEL);

        assertThat(apercu.aUneImage()).isFalse();
        assertThat(apercu.aDesLignes()).isTrue();
        assertThat(apercu.lignesPremierePage()).hasSize(3);
        assertThat(apercu.lignesPremierePage().get(0)).containsExactly("ÉTAT DES PAIES");
        assertThat(apercu.lignesPremierePage().get(2)).containsExactly("MAT-001", "Ngo Bell Élodie");
        assertThat(apercu.description())
                .contains("Feuille « État des paies »")
                .contains("3 lignes")
                .contains("2 colonnes");
    }

    @Test
    void refuseUnDocumentAbsent() {
        Path absent = dossier.resolve("absent.pdf");

        assertThatThrownBy(() -> lecteur.lire(absent, FormatDocument.PDF))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("introuvable");
    }

    @Test
    void refuseUnPdfIllisible() throws IOException {
        Path fichier = dossier.resolve("corrompu.pdf");
        Files.writeString(fichier, "pas un pdf");

        assertThatThrownBy(() -> lecteur.lire(fichier, FormatDocument.PDF))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("PDF");
    }
}
