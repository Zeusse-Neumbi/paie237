package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DatabaseSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.infrastructure.security.BcryptMotDePasseHasher;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EmployeServiceTest {

    @TempDir
    Path dossier;

    @Test
    void creeUnEmployeAvecSonContratEtRefuseLesDoublons() {
        Database database = new Database(dossier.resolve("employes.db"));
        database.initialiser();
        new DatabaseSeeder(database, new BcryptMotDePasseHasher(4), "Admin@237!2026", "Comptable@237!2026")
                .initialiser();

        AuditService auditService = new AuditService(new JdbcJournalAuditRepository(database));
        JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(database);
        EmployeService service = new EmployeService(
                new JdbcEmployeRepository(database),
                new JdbcContratRepository(database),
                auditService,
                new SessionService(utilisateurs, auditService));
        Utilisateur admin = utilisateurs.findByLogin("admin").orElseThrow();
        Session session = new Session(admin, Instant.now());

        EmployeDto cree = service.creer(dto("MAT-100", "NGONO", "Marie"), session);

        assertThat(cree.id()).isNotNull();
        assertThat(service.listerActifs(session)).hasSize(1);

        assertThatThrownBy(() -> service.creer(dto("MAT-100", "MBALLA", "Jean"), session))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("MAT-100");

        service.archiver(Objects.requireNonNull(cree.id(), "Identifiant employe"), session);
        assertThat(service.listerActifs(session)).isEmpty();
        assertThat(service.rechercher("NGONO", session)).isEmpty();

        Session expiree =
                new Session(admin, Instant.now().minus(Session.DUREE_VIE).minusSeconds(1));
        assertThatThrownBy(() -> service.listerActifs(expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThatThrownBy(() -> service.rechercher("NGONO", expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
    }

    private static NouvelEmployeDto dto(String matricule, String nom, String prenom) {
        return new NouvelEmployeDto(
                matricule,
                nom,
                prenom,
                null,
                "699 00 00 00",
                "test@paie237.cm",
                "CNPS-TEST",
                LocalDate.of(2026, 1, 5),
                TypeContrat.CDI,
                null,
                new BigDecimal("300000"),
                "Comptable",
                "Comptabilite");
    }
}
