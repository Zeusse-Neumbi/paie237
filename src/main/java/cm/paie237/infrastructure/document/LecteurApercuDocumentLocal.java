package cm.paie237.infrastructure.document;

import cm.paie237.domain.document.ApercuDocument;
import cm.paie237.domain.document.FormatDocument;
import cm.paie237.domain.document.ImageApercu;
import cm.paie237.domain.document.LecteurApercuDocument;
import cm.paie237.domain.exception.RegleMetierException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * Adaptateur PDFBox/Apache POI du port {@link LecteurApercuDocument}.
 *
 * <p>Le PDF est rasterise en PNG sur sa premiere page ; le classeur fournit ses
 * premieres lignes. Aucun apercu n'est invente : si le fichier ne peut pas etre lu, le
 * service remonte une erreur lisible au lieu d'afficher un faux document.</p>
 */
public final class LecteurApercuDocumentLocal implements LecteurApercuDocument {

    private static final int DPI_APERCU = 110;
    private static final int LIGNES_APERCU = 12;
    private static final int COLONNES_APERCU = 6;

    @Override
    public ApercuDocument lire(Path fichier, FormatDocument format) {
        Objects.requireNonNull(fichier, "Le fichier a previsualiser est obligatoire.");
        Objects.requireNonNull(format, "Le format du document est obligatoire.");
        if (!Files.isRegularFile(fichier)) {
            throw new RegleMetierException("Le document a previsualiser est introuvable.");
        }
        return switch (format) {
            case PDF -> lirePdf(fichier);
            case EXCEL -> lireExcel(fichier);
        };
    }

    private static ApercuDocument lirePdf(Path fichier) {
        try (PDDocument document = Loader.loadPDF(fichier.toFile())) {
            if (document.getNumberOfPages() == 0) {
                throw new RegleMetierException("Le PDF genere ne contient aucune page.");
            }
            PDFRenderer renderer = new PDFRenderer(document);
            BufferedImage page = renderer.renderImageWithDPI(0, DPI_APERCU, ImageType.RGB);
            ByteArrayOutputStream sortie = new ByteArrayOutputStream();
            if (!ImageIO.write(page, "png", sortie)) {
                throw new RegleMetierException("Le rendu PNG de la premiere page a echoue.");
            }
            String description = "Page 1 sur " + document.getNumberOfPages() + " · " + page.getWidth() + " × "
                    + page.getHeight() + " px";
            return new ApercuDocument(new ImageApercu(sortie.toByteArray()), List.of(), description);
        } catch (IOException ex) {
            throw new RegleMetierException("Impossible de lire la premiere page du PDF genere.", ex);
        } catch (RuntimeException ex) {
            throw new RegleMetierException("Impossible de previsualiser le PDF genere.", ex);
        }
    }

    private static ApercuDocument lireExcel(Path fichier) {
        try (Workbook classeur = WorkbookFactory.create(fichier.toFile())) {
            if (classeur.getNumberOfSheets() == 0) {
                throw new RegleMetierException("Le classeur genere ne contient aucune feuille.");
            }
            Sheet feuille = classeur.getSheetAt(0);
            DataFormatter formateur = new DataFormatter(Locale.FRANCE);
            int nombreLignes = feuille.getLastRowNum() + 1;
            int nombreColonnes = nombreColonnes(feuille, nombreLignes);
            List<List<String>> lignes = new ArrayList<>();
            int derniereLigne = Math.min(nombreLignes, LIGNES_APERCU);
            for (int index = 0; index < derniereLigne; index++) {
                lignes.add(lireLigne(feuille.getRow(index), formateur));
            }
            String description = "Feuille « " + feuille.getSheetName() + " » · " + nombreLignes + " lignes × "
                    + nombreColonnes + " colonnes · aperçu des " + derniereLigne + " premières lignes";
            return new ApercuDocument(null, lignes, description);
        } catch (IOException ex) {
            throw new RegleMetierException("Impossible de lire la premiere feuille du classeur genere.", ex);
        } catch (RuntimeException ex) {
            throw new RegleMetierException("Impossible de previsualiser le classeur genere.", ex);
        }
    }

    private static List<String> lireLigne(Row ligne, DataFormatter formateur) {
        if (ligne == null) {
            return List.of();
        }
        int nombreCellules = Math.min(ligne.getLastCellNum(), COLONNES_APERCU);
        if (nombreCellules <= 0) {
            return List.of();
        }
        List<String> valeurs = new ArrayList<>(nombreCellules);
        for (int colonne = 0; colonne < nombreCellules; colonne++) {
            Cell cellule = ligne.getCell(colonne, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            valeurs.add(cellule == null ? "" : formateur.formatCellValue(cellule));
        }
        int fin = valeurs.size();
        while (fin > 0 && valeurs.get(fin - 1).isBlank()) {
            valeurs.remove(fin - 1);
            fin--;
        }
        return List.copyOf(valeurs);
    }

    private static int nombreColonnes(Sheet feuille, int nombreLignes) {
        int maximum = 0;
        for (int index = 0; index < Math.min(nombreLignes, LIGNES_APERCU); index++) {
            Row ligne = feuille.getRow(index);
            if (ligne != null) {
                maximum = Math.max(maximum, ligne.getLastCellNum());
            }
        }
        return Math.max(maximum, 0);
    }
}
