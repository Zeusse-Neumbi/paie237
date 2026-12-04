package cm.paie237.infrastructure.document;

import cm.paie237.domain.calculation.ArrondiMonetaire;
import cm.paie237.domain.document.GenerateurEtatPaieExcel;
import cm.paie237.domain.document.LigneEtatPaie;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Entreprise;
import cm.paie237.domain.model.PeriodePaie;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Adaptateur Apache POI du port {@link GenerateurEtatPaieExcel}.
 *
 * <p>Les montants proviennent exclusivement des {@link Bulletin} figes : aucun taux ni
 * total n'est recalcule ici. Les totaux affiches sont la somme des colonnes du classeur.
 * Les cellules monetaires restent numeriques, formatees en FCFA, afin que l'utilisateur
 * puisse les retrier et les additionner dans Excel.</p>
 */
public final class GenerateurEtatPaieExcelPoi implements GenerateurEtatPaieExcel {

    static final String NOM_FEUILLE = "État des paies";
    static final String FORMAT_MONTANT = "#,##0\" FCFA\"";

    private static final int COLONNE_MATRICULE = 0;
    private static final int COLONNE_EMPLOYE = 1;
    private static final int COLONNE_BRUT = 2;
    private static final int COLONNE_CNPS = 3;
    private static final int COLONNE_CFC = 4;
    private static final int COLONNE_IRPP = 5;
    private static final int COLONNE_CAC = 6;
    private static final int COLONNE_AUTRES_RETENUES = 7;
    private static final int COLONNE_TOTAL_RETENUES = 8;
    private static final int COLONNE_NET = 9;
    private static final int COLONNE_COTISATIONS_PATRONALES = 10;
    private static final int COLONNE_COUT_EMPLOYEUR = 11;

    private static final String[] ENTETES = {
        "Matricule",
        "Employé",
        "Brut",
        "CNPS salarié",
        "CFC salarié",
        "IRPP",
        "CAC",
        "Autres retenues",
        "Total retenues",
        "Net à payer",
        "Cotisations patronales",
        "Coût employeur"
    };

    private static final int NOMBRE_COLONNES = ENTETES.length;
    private static final int DERNIERE_COLONNE = NOMBRE_COLONNES - 1;

    private static final int LIGNE_TITRE = 0;
    private static final int LIGNE_SOCIETE = 1;
    private static final int LIGNE_PERIODE = 2;
    private static final int LIGNE_ENTETES = 4;
    private static final int LIGNE_PREMIERE_DONNEE = 5;

    /** 2^53 - 1 : plus grand entier exactement representable par un nombre Excel. */
    private static final long MONTANT_MAX_EXACT = 9_007_199_254_740_991L;

    @Override
    public void generer(PeriodePaie periode, Entreprise entreprise, List<LigneEtatPaie> lignes, OutputStream sortie)
            throws IOException {
        Objects.requireNonNull(periode, "La periode est obligatoire.");
        Objects.requireNonNull(entreprise, "L'entreprise est obligatoire.");
        Objects.requireNonNull(lignes, "Les lignes de l'etat des paies sont obligatoires.");
        Objects.requireNonNull(sortie, "Le flux de sortie est obligatoire.");
        List<LigneEtatPaie> lignesFigees = List.copyOf(lignes);

        try (XSSFWorkbook classeur = new XSSFWorkbook()) {
            Sheet feuille = classeur.createSheet(NOM_FEUILLE);
            Styles styles = creerStyles(classeur);
            dimensionnerColonnes(feuille);
            ecrireEntete(feuille, periode, entreprise, styles);
            ecrireDonnees(feuille, lignesFigees, styles);
            ecrireTotaux(feuille, lignesFigees, styles);
            feuille.createFreezePane(0, LIGNE_PREMIERE_DONNEE);
            if (!lignesFigees.isEmpty()) {
                feuille.setAutoFilter(new CellRangeAddress(
                        LIGNE_ENTETES, LIGNE_PREMIERE_DONNEE + lignesFigees.size() - 1, 0, DERNIERE_COLONNE));
            }
            classeur.write(sortie);
        }
    }

    private static void dimensionnerColonnes(Sheet feuille) {
        feuille.setColumnWidth(COLONNE_MATRICULE, 14 * 256);
        feuille.setColumnWidth(COLONNE_EMPLOYE, 32 * 256);
        for (int colonne = COLONNE_BRUT; colonne <= DERNIERE_COLONNE; colonne++) {
            feuille.setColumnWidth(colonne, 17 * 256);
        }
    }

    private static void ecrireEntete(Sheet feuille, PeriodePaie periode, Entreprise entreprise, Styles styles) {
        Row titre = feuille.createRow(LIGNE_TITRE);
        titre.setHeightInPoints(22f);
        Cell celluleTitre = titre.createCell(0);
        celluleTitre.setCellValue("ÉTAT DES PAIES");
        celluleTitre.setCellStyle(styles.titre());
        feuille.addMergedRegion(new CellRangeAddress(LIGNE_TITRE, LIGNE_TITRE, 0, DERNIERE_COLONNE));

        Row societe = feuille.createRow(LIGNE_SOCIETE);
        Cell celluleSociete = societe.createCell(0);
        celluleSociete.setCellValue(entreprise.nom());
        celluleSociete.setCellStyle(styles.sousTitre());
        feuille.addMergedRegion(new CellRangeAddress(LIGNE_SOCIETE, LIGNE_SOCIETE, 0, DERNIERE_COLONNE));

        Row lignePeriode = feuille.createRow(LIGNE_PERIODE);
        Cell cellulePeriode = lignePeriode.createCell(0);
        cellulePeriode.setCellValue("Période : " + periode.libelle() + " - Montants en FCFA");
        cellulePeriode.setCellStyle(styles.sousTitre());
        feuille.addMergedRegion(new CellRangeAddress(LIGNE_PERIODE, LIGNE_PERIODE, 0, DERNIERE_COLONNE));

        Row entetes = feuille.createRow(LIGNE_ENTETES);
        entetes.setHeightInPoints(32f);
        for (int colonne = 0; colonne < NOMBRE_COLONNES; colonne++) {
            Cell cellule = entetes.createCell(colonne);
            cellule.setCellValue(ENTETES[colonne]);
            cellule.setCellStyle(styles.entete());
        }
    }

    private static void ecrireDonnees(Sheet feuille, List<LigneEtatPaie> lignes, Styles styles) {
        int numeroLigne = LIGNE_PREMIERE_DONNEE;
        for (LigneEtatPaie ligne : lignes) {
            Row row = feuille.createRow(numeroLigne);
            row.setHeightInPoints(18f);
            Bulletin bulletin = ligne.bulletin();
            Employe employe = ligne.employe();

            ecrireTexte(row, COLONNE_MATRICULE, employe.matricule(), styles.texte());
            ecrireTexte(row, COLONNE_EMPLOYE, employe.nomComplet(), styles.texte());
            ecrireMontant(row, COLONNE_BRUT, bulletin.brut(), styles.montant());
            ecrireMontant(row, COLONNE_CNPS, cnpsSalarie(bulletin), styles.montant());
            ecrireMontant(row, COLONNE_CFC, bulletin.cfcSalarie(), styles.montant());
            ecrireMontant(row, COLONNE_IRPP, bulletin.irpp(), styles.montant());
            ecrireMontant(row, COLONNE_CAC, bulletin.cac(), styles.montant());
            ecrireMontant(row, COLONNE_AUTRES_RETENUES, bulletin.autresRetenues(), styles.montant());
            ecrireMontant(row, COLONNE_TOTAL_RETENUES, bulletin.totalRetenues(), styles.montant());
            ecrireMontant(row, COLONNE_NET, bulletin.net(), styles.montant());
            ecrireMontant(row, COLONNE_COTISATIONS_PATRONALES, bulletin.cotisationsPatronales(), styles.montant());
            ecrireMontant(row, COLONNE_COUT_EMPLOYEUR, bulletin.coutEmployeur(), styles.montant());
            numeroLigne++;
        }
    }

    private static void ecrireTotaux(Sheet feuille, List<LigneEtatPaie> lignes, Styles styles) {
        Row row = feuille.createRow(LIGNE_PREMIERE_DONNEE + lignes.size());
        row.setHeightInPoints(20f);

        ecrireTexte(row, COLONNE_MATRICULE, "TOTAL", styles.libelleTotal());
        ecrireTexte(row, COLONNE_EMPLOYE, "Effectif : " + lignes.size(), styles.libelleTotal());

        Totaux totaux = Totaux.depuis(lignes);
        ecrireMontant(row, COLONNE_BRUT, totaux.brut(), styles.montantTotal());
        ecrireMontant(row, COLONNE_CNPS, totaux.cnps(), styles.montantTotal());
        ecrireMontant(row, COLONNE_CFC, totaux.cfc(), styles.montantTotal());
        ecrireMontant(row, COLONNE_IRPP, totaux.irpp(), styles.montantTotal());
        ecrireMontant(row, COLONNE_CAC, totaux.cac(), styles.montantTotal());
        ecrireMontant(row, COLONNE_AUTRES_RETENUES, totaux.autresRetenues(), styles.montantTotal());
        ecrireMontant(row, COLONNE_TOTAL_RETENUES, totaux.totalRetenues(), styles.montantTotal());
        ecrireMontant(row, COLONNE_NET, totaux.net(), styles.montantTotal());
        ecrireMontant(row, COLONNE_COTISATIONS_PATRONALES, totaux.cotisationsPatronales(), styles.montantTotal());
        ecrireMontant(row, COLONNE_COUT_EMPLOYEUR, totaux.coutEmployeur(), styles.montantTotal());
    }

    private static void ecrireTexte(Row ligne, int colonne, String valeur, CellStyle style) {
        Cell cellule = ligne.createCell(colonne);
        cellule.setCellValue(valeur);
        cellule.setCellStyle(style);
    }

    private static void ecrireMontant(Row ligne, int colonne, BigDecimal montant, CellStyle style) {
        Cell cellule = ligne.createCell(colonne);
        cellule.setCellValue(montantCellule(montant));
        cellule.setCellStyle(style);
    }

    /**
     * POI n'accepte que {@code double} pour une cellule numerique. Les montants sont des
     * entiers FCFA deja arrondis et inferieurs a 2^53 : la conversion est donc exacte et
     * n'alimente aucun calcul de paie.
     */
    private static double montantCellule(BigDecimal montant) {
        long francs = ArrondiMonetaire.arrondir(montant).longValueExact();
        if (francs < -MONTANT_MAX_EXACT || francs > MONTANT_MAX_EXACT) {
            throw new IllegalArgumentException(
                    "Le montant " + francs + " depasse la precision numerique exacte d'Excel.");
        }
        return (double) francs;
    }

    /**
     * {@code cotisationsSalarie} regroupe la CNPS et la CFC. La colonne CNPS isole donc
     * la pension en retirant la CFC, presentee separement dans sa propre colonne.
     */
    private static BigDecimal cnpsSalarie(Bulletin bulletin) {
        return bulletin.cotisationsSalarie().subtract(bulletin.cfcSalarie());
    }

    private static Styles creerStyles(Workbook classeur) {
        Font policeTitre = classeur.createFont();
        policeTitre.setBold(true);
        policeTitre.setFontHeightInPoints((short) 14);
        policeTitre.setColor(IndexedColors.DARK_BLUE.getIndex());

        Font policeSousTitre = classeur.createFont();
        policeSousTitre.setItalic(true);
        policeSousTitre.setFontHeightInPoints((short) 10);
        policeSousTitre.setColor(IndexedColors.GREY_50_PERCENT.getIndex());

        Font policeGrasse = classeur.createFont();
        policeGrasse.setBold(true);

        Font policeEntete = classeur.createFont();
        policeEntete.setBold(true);
        policeEntete.setColor(IndexedColors.WHITE.getIndex());

        CellStyle titre = classeur.createCellStyle();
        titre.setFont(policeTitre);
        titre.setVerticalAlignment(VerticalAlignment.CENTER);

        CellStyle sousTitre = classeur.createCellStyle();
        sousTitre.setFont(policeSousTitre);
        sousTitre.setVerticalAlignment(VerticalAlignment.CENTER);

        CellStyle entete = classeur.createCellStyle();
        entete.setFont(policeEntete);
        entete.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        entete.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        entete.setAlignment(HorizontalAlignment.CENTER);
        entete.setVerticalAlignment(VerticalAlignment.CENTER);
        entete.setWrapText(true);
        entete.setBorderTop(BorderStyle.THIN);
        entete.setBorderRight(BorderStyle.THIN);
        entete.setBorderBottom(BorderStyle.THIN);
        entete.setBorderLeft(BorderStyle.THIN);

        CellStyle texte = classeur.createCellStyle();
        texte.setVerticalAlignment(VerticalAlignment.CENTER);
        texte.setBorderBottom(BorderStyle.HAIR);

        DataFormat formats = classeur.createDataFormat();
        CellStyle montant = classeur.createCellStyle();
        montant.cloneStyleFrom(texte);
        montant.setDataFormat(formats.getFormat(FORMAT_MONTANT));
        montant.setAlignment(HorizontalAlignment.RIGHT);

        CellStyle libelleTotal = classeur.createCellStyle();
        libelleTotal.cloneStyleFrom(texte);
        libelleTotal.setFont(policeGrasse);
        libelleTotal.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        libelleTotal.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        libelleTotal.setBorderTop(BorderStyle.DOUBLE);
        libelleTotal.setBorderBottom(BorderStyle.DOUBLE);

        CellStyle montantTotal = classeur.createCellStyle();
        montantTotal.cloneStyleFrom(montant);
        montantTotal.setFont(policeGrasse);
        montantTotal.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        montantTotal.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        montantTotal.setBorderTop(BorderStyle.DOUBLE);
        montantTotal.setBorderBottom(BorderStyle.DOUBLE);

        return new Styles(titre, sousTitre, entete, texte, montant, libelleTotal, montantTotal);
    }

    private record Styles(
            CellStyle titre,
            CellStyle sousTitre,
            CellStyle entete,
            CellStyle texte,
            CellStyle montant,
            CellStyle libelleTotal,
            CellStyle montantTotal) {}

    private record Totaux(
            BigDecimal brut,
            BigDecimal cnps,
            BigDecimal cfc,
            BigDecimal irpp,
            BigDecimal cac,
            BigDecimal autresRetenues,
            BigDecimal totalRetenues,
            BigDecimal net,
            BigDecimal cotisationsPatronales,
            BigDecimal coutEmployeur) {

        private static Totaux depuis(List<LigneEtatPaie> lignes) {
            BigDecimal brut = BigDecimal.ZERO;
            BigDecimal cnps = BigDecimal.ZERO;
            BigDecimal cfc = BigDecimal.ZERO;
            BigDecimal irpp = BigDecimal.ZERO;
            BigDecimal cac = BigDecimal.ZERO;
            BigDecimal autresRetenues = BigDecimal.ZERO;
            BigDecimal totalRetenues = BigDecimal.ZERO;
            BigDecimal net = BigDecimal.ZERO;
            BigDecimal cotisationsPatronales = BigDecimal.ZERO;
            BigDecimal coutEmployeur = BigDecimal.ZERO;

            for (LigneEtatPaie ligne : lignes) {
                Bulletin bulletin = ligne.bulletin();
                brut = brut.add(bulletin.brut());
                cnps = cnps.add(cnpsSalarie(bulletin));
                cfc = cfc.add(bulletin.cfcSalarie());
                irpp = irpp.add(bulletin.irpp());
                cac = cac.add(bulletin.cac());
                autresRetenues = autresRetenues.add(bulletin.autresRetenues());
                totalRetenues = totalRetenues.add(bulletin.totalRetenues());
                net = net.add(bulletin.net());
                cotisationsPatronales = cotisationsPatronales.add(bulletin.cotisationsPatronales());
                coutEmployeur = coutEmployeur.add(bulletin.coutEmployeur());
            }

            return new Totaux(
                    brut,
                    cnps,
                    cfc,
                    irpp,
                    cac,
                    autresRetenues,
                    totalRetenues,
                    net,
                    cotisationsPatronales,
                    coutEmployeur);
        }
    }
}
