package cm.paie237.ui.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests des noms proposes pour les documents de paie. */
class NomsDocumentsTest {

    @Test
    void nommeLeBulletinAvecSonNumeroFige() {
        assertThat(NomsDocuments.nomBulletin("PAIE-202611-MAT-001")).isEqualTo("PAIE-202611-MAT-001.pdf");
    }

    @Test
    void nommeLEtatDesPaiesAvecLAnneeEtLeMois() {
        assertThat(NomsDocuments.nomEtatPaie(2026, 11)).isEqualTo("etat-paies-2026-11.xlsx");
        assertThat(NomsDocuments.nomEtatPaie(2026, 1)).isEqualTo("etat-paies-2026-01.xlsx");
    }

    @Test
    void refuseUnMoisInvalide() {
        assertThatThrownBy(() -> NomsDocuments.nomEtatPaie(2026, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mois");
        assertThatThrownBy(() -> NomsDocuments.nomEtatPaie(2026, 13))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mois");
    }

    @Test
    void ajouteLExtensionManquante() {
        assertThat(NomsDocuments.avecExtension(Path.of("dossier", "bulletin"), TypeDocument.BULLETIN_PDF))
                .isEqualTo(Path.of("dossier", "bulletin.pdf"));
        assertThat(NomsDocuments.avecExtension(Path.of("dossier", "etat"), TypeDocument.ETAT_PAIE_EXCEL))
                .isEqualTo(Path.of("dossier", "etat.xlsx"));
    }

    @Test
    void conserveUneExtensionValideQuelQueSoitLaCasse() {
        assertThat(NomsDocuments.avecExtension(Path.of("dossier", "bulletin.PDF"), TypeDocument.BULLETIN_PDF))
                .isEqualTo(Path.of("dossier", "bulletin.PDF"));
    }

    @Test
    void remplaceUneExtensionDUnAutreFormat() {
        assertThat(NomsDocuments.avecExtension(Path.of("dossier", "document.xlsx"), TypeDocument.BULLETIN_PDF))
                .isEqualTo(Path.of("dossier", "document.pdf"));
        assertThat(NomsDocuments.avecExtension(Path.of("dossier", "document.pdf"), TypeDocument.ETAT_PAIE_EXCEL))
                .isEqualTo(Path.of("dossier", "document.xlsx"));
    }

    @Test
    void assainitLesCaracteresInterditsDuNumero() {
        assertThat(NomsDocuments.nomBulletin("PAIE/2026:11*MAT?001")).isEqualTo("PAIE-2026-11-MAT-001.pdf");
    }

    @Test
    void neProduitJamaisUnNomQuiSortDuDossierChoisi() {
        Path dossier = Path.of("documents");

        for (String numero : List.of("../../etc/passwd", "..\\..\\secret", "..", ".")) {
            String nom = NomsDocuments.nomBulletin(numero);
            Path cible = dossier.resolve(nom).normalize();

            assertThat(nom).doesNotContain("/", "\\");
            assertThat(cible.getParent()).isEqualTo(dossier);
            assertThat(cible.getFileName().toString()).isEqualTo(nom);
        }
    }
}
