package cm.paie237.ui.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.domain.model.StatutBulletin;
import cm.paie237.domain.model.StatutPeriode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests de la liste des documents d'une periode. */
class DocumentsPeriodeTest {

    private static final PeriodePaieDto PERIODE = new PeriodePaieDto(
            2L,
            2026,
            11,
            "Novembre 2026",
            LocalDate.of(2026, 11, 1),
            LocalDate.of(2026, 11, 30),
            StatutPeriode.CALCULEE);

    @Test
    void listeLEtatDesPaiesPuisLesBulletinsTriesParNom() {
        List<DocumentLigne> documents = DocumentsPeriode.construire(
                PERIODE, List.of(bulletin("MAT-002", "Mbarga André"), bulletin("MAT-001", "Ngo Bell Élodie")));

        assertThat(documents).hasSize(3);
        assertThat(documents.get(0).type()).isEqualTo(TypeDocument.ETAT_PAIE_EXCEL);
        assertThat(documents.get(0).nomFichier()).isEqualTo("etat-paies-2026-11.xlsx");
        assertThat(documents.get(0).sousTitre()).contains("2 bulletins", "Novembre 2026");
        assertThat(documents.get(1).titre()).contains("Mbarga André");
        assertThat(documents.get(1).nomFichier()).isEqualTo("PAIE-202611-MAT-002.pdf");
        assertThat(documents.get(2).titre()).contains("Ngo Bell Élodie");
        assertThat(documents.get(2).nomFichier()).isEqualTo("PAIE-202611-MAT-001.pdf");
        assertThat(documents)
                .allSatisfy(document -> assertThat(document.periode()).isEqualTo(PERIODE));
    }

    @Test
    void neProduitAucunDocumentSansBulletin() {
        assertThat(DocumentsPeriode.construire(PERIODE, List.of())).isEmpty();
    }

    @Test
    void refuseUnBulletinPdfSansBulletinFige() {
        assertThatThrownBy(() -> new DocumentLigne(
                        TypeDocument.BULLETIN_PDF, "Bulletin", "Sans donnees", "bulletin.pdf", null, PERIODE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bulletin fige");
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
