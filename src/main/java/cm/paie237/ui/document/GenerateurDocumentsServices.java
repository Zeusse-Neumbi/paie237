package cm.paie237.ui.document;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.service.BulletinDocumentService;
import cm.paie237.application.service.EtatPaieDocumentService;
import cm.paie237.domain.security.Session;
import java.io.OutputStream;
import java.util.Objects;

/** Branchement des cas d'usage documentaires sur le generateur de l'interface. */
public final class GenerateurDocumentsServices implements GenerateurDocuments {

    private final BulletinDocumentService bulletins;
    private final EtatPaieDocumentService etats;

    public GenerateurDocumentsServices(BulletinDocumentService bulletins, EtatPaieDocumentService etats) {
        this.bulletins = Objects.requireNonNull(bulletins, "Le service des bulletins est obligatoire.");
        this.etats = Objects.requireNonNull(etats, "Le service de l'etat des paies est obligatoire.");
    }

    @Override
    public void generer(DocumentLigne document, Session session, OutputStream sortie) {
        Objects.requireNonNull(document, "Le document est obligatoire.");
        Objects.requireNonNull(session, "La session est obligatoire.");
        Objects.requireNonNull(sortie, "Le flux de sortie est obligatoire.");
        switch (document.type()) {
            case BULLETIN_PDF -> {
                BulletinDto bulletin =
                        Objects.requireNonNull(document.bulletin(), "Un bulletin PDF exige un bulletin fige.");
                bulletins.genererPdf(bulletin.employeId(), document.periode().id(), session, sortie);
            }
            case ETAT_PAIE_EXCEL -> etats.exporterExcel(document.periode().id(), session, sortie);
        }
    }
}
