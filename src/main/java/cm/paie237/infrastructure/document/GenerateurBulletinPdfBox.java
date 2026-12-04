package cm.paie237.infrastructure.document;

import cm.paie237.domain.document.GenerateurBulletinPdf;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Entreprise;
import cm.paie237.domain.model.LigneBulletin;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.SensLigne;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.jspecify.annotations.Nullable;

/**
 * Adaptateur PDFBox du port {@link GenerateurBulletinPdf}.
 *
 * <p>La police Inter embarquee couvre les accents francais. Les montants proviennent
 * exclusivement du {@link Bulletin} fige : aucun taux ni total n'est recalcule ici. Le
 * document tient sur plusieurs pages si le nombre de lignes depasse la hauteur utile.</p>
 */
public final class GenerateurBulletinPdfBox implements GenerateurBulletinPdf {

    private static final String POLICE_REGULIERE = "/cm/paie237/ui/fonts/Inter-Regular.ttf";
    private static final String POLICE_GRASSE = "/cm/paie237/ui/fonts/Inter-Bold.ttf";

    private static final float HAUTEUR_PAGE = PDRectangle.A4.getHeight();
    private static final float MARGE = 40f;
    private static final float DROITE = PDRectangle.A4.getWidth() - MARGE;
    private static final float BAS_DE_PAGE = 62f;
    private static final float HAUTEUR_LIGNE = 13f;

    private static final float COL_CODE = MARGE;
    private static final float COL_LIBELLE = 102f;
    private static final float COL_BASE = 390f;
    private static final float COL_TAUX = 435f;
    private static final float COL_GAIN = 495f;
    private static final float COL_RETENUE = DROITE;
    private static final float COL_TOTAL_LIBELLE = 300f;

    private static final Color ENCRE = new Color(0.12f, 0.14f, 0.18f);
    private static final Color GRIS = new Color(0.42f, 0.46f, 0.52f);
    private static final Color FOND_TABLEAU = new Color(0.93f, 0.95f, 0.97f);

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    @Override
    public void generer(
            Bulletin bulletin, Employe employe, PeriodePaie periode, Entreprise entreprise, OutputStream sortie)
            throws IOException {
        Objects.requireNonNull(bulletin, "Le bulletin est obligatoire.");
        Objects.requireNonNull(employe, "L'employe est obligatoire.");
        Objects.requireNonNull(periode, "La periode est obligatoire.");
        Objects.requireNonNull(entreprise, "L'entreprise est obligatoire.");
        Objects.requireNonNull(sortie, "Le flux de sortie est obligatoire.");

        try (PDDocument document = new PDDocument()) {
            PDType0Font normale = chargerPolice(document, POLICE_REGULIERE);
            PDType0Font gras = chargerPolice(document, POLICE_GRASSE);
            Redacteur redacteur = new Redacteur(document, normale, gras);
            try {
                dessinerEntete(redacteur, bulletin, periode, entreprise);
                dessinerSalarie(redacteur, employe, periode);
                dessinerTableau(redacteur, bulletin, periode, entreprise);
                dessinerTotaux(redacteur, bulletin, periode, entreprise);
            } finally {
                redacteur.fermer();
            }
            ajouterPiedsDePage(document, normale, bulletin);

            PDDocumentInformation information = document.getDocumentInformation();
            information.setTitle("Bulletin de paie " + bulletin.numero());
            information.setAuthor(entreprise.nom());
            information.setSubject("Bulletin de paie " + periode.libelle());
            information.setCreator("PAIE 237");
            document.save(sortie);
        }
    }

    private static PDType0Font chargerPolice(PDDocument document, String chemin) throws IOException {
        try (InputStream flux = GenerateurBulletinPdfBox.class.getResourceAsStream(chemin)) {
            if (flux == null) {
                throw new IOException("Police embarquee introuvable : " + chemin);
            }
            return PDType0Font.load(document, flux);
        }
    }

    private static void dessinerEntete(
            Redacteur redacteur, Bulletin bulletin, PeriodePaie periode, Entreprise entreprise) throws IOException {
        float haut = HAUTEUR_PAGE - MARGE;
        redacteur.texte(redacteur.gras(), 14f, MARGE, haut, entreprise.nom());
        redacteur.texteDroite(redacteur.gras(), 15f, DROITE, haut, "BULLETIN DE PAIE");

        redacteur.texte(redacteur.normale(), 8f, MARGE, haut - 14f, coordonnees(entreprise));
        redacteur.texteDroite(redacteur.normale(), 9f, DROITE, haut - 14f, "Période : " + periode.libelle());

        redacteur.texte(redacteur.normale(), 8f, MARGE, haut - 27f, references(entreprise));
        redacteur.texteDroite(redacteur.normale(), 8f, DROITE, haut - 27f, "N° " + bulletin.numero());
        redacteur.texteDroite(
                redacteur.normale(),
                8f,
                DROITE,
                haut - 40f,
                "Statut : " + bulletin.statut().name().toLowerCase(Locale.FRANCE));

        redacteur.ligneHorizontale(MARGE, DROITE, haut - 54f);
        redacteur.y(haut - 72f);
    }

    private static void dessinerSalarie(Redacteur redacteur, Employe employe, PeriodePaie periode) throws IOException {
        redacteur.texte(redacteur.gras(), 8f, MARGE, redacteur.y(), "SALARIÉ");
        redacteur.texte(redacteur.gras(), 11f, MARGE, redacteur.y() - 16f, employe.nomComplet());

        float ligne = redacteur.y() - 34f;
        redacteur.texte(redacteur.normale(), 8f, MARGE, ligne, "Matricule : " + employe.matricule());
        redacteur.texte(redacteur.normale(), 8f, 210f, ligne, "CNPS : " + texteOuTiret(employe.numCnps()));
        redacteur.texte(redacteur.normale(), 8f, 390f, ligne, "Embauche : " + DATE.format(employe.dateEmbauche()));

        float ligneSuivante = ligne - 14f;
        redacteur.texte(
                redacteur.normale(),
                8f,
                MARGE,
                ligneSuivante,
                "N° contribuable : " + texteOuTiret(employe.numContribuable()));
        redacteur.texte(redacteur.normale(), 8f, 390f, ligneSuivante, "Période : " + periode.libelle());

        redacteur.ligneHorizontale(MARGE, DROITE, ligneSuivante - 12f);
        redacteur.y(ligneSuivante - 30f);
    }

    private static void dessinerTableau(
            Redacteur redacteur, Bulletin bulletin, PeriodePaie periode, Entreprise entreprise) throws IOException {
        dessinerEnteteTableau(redacteur);
        for (LigneBulletin ligne : bulletin.lignes()) {
            if (redacteur.y() - HAUTEUR_LIGNE < BAS_DE_PAGE) {
                redacteur.nouvellePage();
                dessinerEnteteSuite(redacteur, bulletin, periode, entreprise);
                dessinerEnteteTableau(redacteur);
            }
            dessinerLigne(redacteur, ligne);
            redacteur.y(redacteur.y() - HAUTEUR_LIGNE);
        }
        redacteur.ligneHorizontale(MARGE, DROITE, redacteur.y() + 3f);
        redacteur.y(redacteur.y() - 4f);
    }

    private static void dessinerEnteteTableau(Redacteur redacteur) throws IOException {
        float y = redacteur.y();
        redacteur.rectangle(MARGE, y - 14f, DROITE - MARGE, 16f, FOND_TABLEAU);
        float base = y - 10f;
        redacteur.texte(redacteur.gras(), 7.5f, COL_CODE, base, "Code");
        redacteur.texte(redacteur.gras(), 7.5f, COL_LIBELLE, base, "Désignation");
        redacteur.texteDroite(redacteur.gras(), 7.5f, COL_BASE, base, "Base");
        redacteur.texteDroite(redacteur.gras(), 7.5f, COL_TAUX, base, "Taux");
        redacteur.texteDroite(redacteur.gras(), 7.5f, COL_GAIN, base, "Gain");
        redacteur.texteDroite(redacteur.gras(), 7.5f, COL_RETENUE, base, "Retenue");
        redacteur.y(y - 20f);
    }

    private static void dessinerEnteteSuite(
            Redacteur redacteur, Bulletin bulletin, PeriodePaie periode, Entreprise entreprise) throws IOException {
        redacteur.texte(
                redacteur.gras(),
                9f,
                MARGE,
                redacteur.y(),
                entreprise.nom() + " - Bulletin de paie " + bulletin.numero());
        redacteur.texteDroite(redacteur.normale(), 8f, DROITE, redacteur.y(), periode.libelle());
        redacteur.ligneHorizontale(MARGE, DROITE, redacteur.y() - 6f);
        redacteur.y(redacteur.y() - 22f);
    }

    private static void dessinerLigne(Redacteur redacteur, LigneBulletin ligne) throws IOException {
        float base = redacteur.y() - 9f;
        redacteur.texte(
                redacteur.normale(),
                6.8f,
                COL_CODE,
                base,
                tronquer(redacteur.normale(), 6.8f, ligne.codeRubrique(), COL_LIBELLE - COL_CODE - 4f));
        redacteur.texte(
                redacteur.normale(),
                7.5f,
                COL_LIBELLE,
                base,
                tronquer(redacteur.normale(), 7.5f, ligne.libelle(), COL_BASE - COL_LIBELLE - 8f));
        redacteur.texteDroite(redacteur.normale(), 7.5f, COL_BASE, base, montant(ligne.base()));
        redacteur.texteDroite(redacteur.normale(), 7.5f, COL_TAUX, base, taux(ligne.taux()));
        if (ligne.sens() == SensLigne.GAIN) {
            redacteur.texteDroite(redacteur.normale(), 7.5f, COL_GAIN, base, montant(ligne.montant()));
        } else {
            redacteur.texteDroite(redacteur.normale(), 7.5f, COL_RETENUE, base, montant(ligne.montant()));
        }
    }

    private static void dessinerTotaux(
            Redacteur redacteur, Bulletin bulletin, PeriodePaie periode, Entreprise entreprise) throws IOException {
        if (redacteur.y() - 150f < BAS_DE_PAGE) {
            redacteur.nouvellePage();
            dessinerEnteteSuite(redacteur, bulletin, periode, entreprise);
        }
        float y = redacteur.y() - 8f;
        redacteur.texte(redacteur.gras(), 9f, COL_TOTAL_LIBELLE, y, "Récapitulatif");
        y -= 17f;
        y = ligneTotal(redacteur, "Brut", bulletin.brut(), y, false);
        y = ligneTotal(redacteur, "Cotisations salariales (CNPS + CFC)", bulletin.cotisationsSalarie(), y, false);
        y = ligneTotal(redacteur, "IRPP", bulletin.irpp(), y, false);
        y = ligneTotal(redacteur, "CAC", bulletin.cac(), y, false);
        y = ligneTotal(redacteur, "Autres retenues", bulletin.autresRetenues(), y, false);
        redacteur.ligneHorizontale(COL_TOTAL_LIBELLE, DROITE, y + 5f);
        y -= 13f;
        y = ligneTotal(redacteur, "NET À PAYER", bulletin.net(), y, true);
        y -= 9f;
        y = ligneTotal(redacteur, "Cotisations patronales", bulletin.cotisationsPatronales(), y, false);
        y = ligneTotal(redacteur, "COÛT EMPLOYEUR", bulletin.coutEmployeur(), y, true);
        redacteur.y(y);
    }

    private static float ligneTotal(Redacteur redacteur, String libelle, BigDecimal valeur, float y, boolean gras)
            throws IOException {
        PDType0Font police = gras ? redacteur.gras() : redacteur.normale();
        float taille = gras ? 9.5f : 8.5f;
        redacteur.texte(police, taille, COL_TOTAL_LIBELLE, y, libelle);
        redacteur.texteDroite(police, taille, DROITE, y, montant(valeur));
        return y - 13f;
    }

    private static void ajouterPiedsDePage(PDDocument document, PDType0Font police, Bulletin bulletin)
            throws IOException {
        int total = document.getNumberOfPages();
        for (int page = 0; page < total; page++) {
            try (PDPageContentStream contenu = new PDPageContentStream(
                    document, document.getPage(page), PDPageContentStream.AppendMode.APPEND, true, true)) {
                contenu.setNonStrokingColor(GRIS);
                String gauche = "PAIE 237 - Bulletin " + bulletin.numero() + " - Montants en FCFA";
                contenu.beginText();
                contenu.setFont(police, 7f);
                contenu.newLineAtOffset(MARGE, 25f);
                contenu.showText(compatible(police, gauche));
                contenu.endText();

                String droite = "Page " + (page + 1) + " / " + total;
                float largeur = largeur(police, 7f, droite);
                contenu.beginText();
                contenu.setFont(police, 7f);
                contenu.newLineAtOffset(DROITE - largeur, 25f);
                contenu.showText(droite);
                contenu.endText();
            }
        }
    }

    private static String coordonnees(Entreprise entreprise) {
        return joindre(entreprise.adresse(), entreprise.ville(), entreprise.telephone(), entreprise.email());
    }

    private static String references(Entreprise entreprise) {
        String contribuable =
                entreprise.numContribuable() == null ? "" : "N° contribuable : " + entreprise.numContribuable();
        String cnps = entreprise.numCnps() == null ? "" : "CNPS : " + entreprise.numCnps();
        return joindre(contribuable, cnps);
    }

    private static String joindre(@Nullable String... valeurs) {
        StringBuilder resultat = new StringBuilder();
        for (String valeur : valeurs) {
            if (valeur == null || valeur.isBlank()) {
                continue;
            }
            if (!resultat.isEmpty()) {
                resultat.append(" - ");
            }
            resultat.append(valeur.trim());
        }
        return resultat.toString();
    }

    private static String texteOuTiret(@Nullable String valeur) {
        return valeur == null || valeur.isBlank() ? "Non renseigné" : valeur;
    }

    private static String montant(BigDecimal valeur) {
        DecimalFormatSymbols symboles = DecimalFormatSymbols.getInstance(Locale.FRANCE);
        symboles.setGroupingSeparator(' ');
        DecimalFormat format = new DecimalFormat("#,##0", symboles);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(valeur);
    }

    private static String taux(@Nullable BigDecimal valeur) {
        if (valeur == null) {
            return "";
        }
        BigDecimal pourcentage = valeur.multiply(BigDecimal.valueOf(100)).stripTrailingZeros();
        return pourcentage.toPlainString().replace('.', ',') + " %";
    }

    private static String tronquer(PDType0Font police, float taille, String valeur, float largeurMax)
            throws IOException {
        String texte = compatible(police, valeur);
        if (largeur(police, taille, texte) <= largeurMax) {
            return texte;
        }
        String suffixe = "...";
        int fin = texte.length();
        while (fin > 0 && largeur(police, taille, texte.substring(0, fin) + suffixe) > largeurMax) {
            fin--;
        }
        return fin == 0 ? suffixe : texte.substring(0, fin) + suffixe;
    }

    private static float largeur(PDType0Font police, float taille, String valeur) throws IOException {
        return police.getStringWidth(valeur) / 1000f * taille;
    }

    private static String compatible(PDType0Font police, String valeur) throws IOException {
        StringBuilder resultat = new StringBuilder(valeur.length());
        for (int index = 0; index < valeur.length(); ) {
            int point = valeur.codePointAt(index);
            if (point == '\n' || point == '\r' || point == '\t') {
                resultat.append(' ');
            } else if (police.hasGlyph(point)) {
                resultat.appendCodePoint(point);
            } else {
                resultat.append('?');
            }
            index += Character.charCount(point);
        }
        return resultat.toString();
    }

    private static final class Redacteur {

        private final PDDocument document;
        private final PDType0Font normale;
        private final PDType0Font gras;
        private PDPageContentStream contenu;
        private float y;

        private Redacteur(PDDocument document, PDType0Font normale, PDType0Font gras) throws IOException {
            this.document = document;
            this.normale = normale;
            this.gras = gras;
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            this.contenu = new PDPageContentStream(document, page);
            this.y = HAUTEUR_PAGE - MARGE;
        }

        private PDType0Font normale() {
            return normale;
        }

        private PDType0Font gras() {
            return gras;
        }

        private float y() {
            return y;
        }

        private void y(float nouvellePosition) {
            this.y = nouvellePosition;
        }

        private void nouvellePage() throws IOException {
            contenu.close();
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            contenu = new PDPageContentStream(document, page);
            y = HAUTEUR_PAGE - MARGE;
        }

        private void fermer() throws IOException {
            contenu.close();
        }

        private void texte(PDType0Font police, float taille, float x, float y, String valeur) throws IOException {
            String compatible = compatible(police, valeur);
            if (compatible.isEmpty()) {
                return;
            }
            contenu.setNonStrokingColor(ENCRE);
            contenu.beginText();
            contenu.setFont(police, taille);
            contenu.newLineAtOffset(x, y);
            contenu.showText(compatible);
            contenu.endText();
        }

        private void texteDroite(PDType0Font police, float taille, float droite, float y, String valeur)
                throws IOException {
            String compatible = compatible(police, valeur);
            if (compatible.isEmpty()) {
                return;
            }
            texte(police, taille, droite - largeur(police, taille, compatible), y, compatible);
        }

        private void rectangle(float x, float y, float largeur, float hauteur, Color couleur) throws IOException {
            contenu.setNonStrokingColor(couleur);
            contenu.addRect(x, y, largeur, hauteur);
            contenu.fill();
        }

        private void ligneHorizontale(float x, float droite, float y) throws IOException {
            contenu.setStrokingColor(GRIS);
            contenu.setLineWidth(0.5f);
            contenu.moveTo(x, y);
            contenu.lineTo(droite, y);
            contenu.stroke();
        }
    }
}
