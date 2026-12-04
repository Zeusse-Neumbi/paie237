package cm.paie237.infrastructure.persistence.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JdbcContratRepositoryTest {

    private static final LocalDate DEBUT = LocalDate.of(2024, 1, 1);
    private static final LocalDate FIN = LocalDate.of(2024, 6, 30);

    @TempDir
    Path dossier;

    private Database database;
    private JdbcContratRepository repository;
    private long employeId;

    @BeforeEach
    void preparer() {
        database = new Database(dossier.resolve("contrats.db"));
        database.initialiser();
        repository = new JdbcContratRepository(database);
        employeId = insererEmploye("MAT-021");
    }

    @Test
    void realiseLeCrudEtRelitLeContratActif() {
        Contrat cree = repository.save(contrat(null, TypeContrat.CDI, DEBUT, null, "300000", true));
        long id = idDe(cree);

        assertThat(repository.findById(id)).hasValueSatisfying(lu -> {
            assertThat(lu.employeId()).isEqualTo(employeId);
            assertThat(lu.type()).isEqualTo(TypeContrat.CDI);
            assertThat(lu.dateDebut()).isEqualTo(DEBUT);
            assertThat(lu.dateFin()).isNull();
            assertThat(lu.salaireBase()).isEqualByComparingTo("300000");
            assertThat(lu.poste()).isEqualTo("Comptable");
            assertThat(lu.service()).isEqualTo("Comptabilite");
            assertThat(lu.categorie()).isEqualTo("Cadre");
            assertThat(lu.actif()).isTrue();
        });
        assertThat(repository.findActif(employeId))
                .hasValueSatisfying(lu -> assertThat(lu.id()).isEqualTo(id));
        assertThat(repository.findEnVigueurPour(employeId, LocalDate.of(2035, 1, 1)))
                .hasValueSatisfying(lu -> assertThat(lu.id()).isEqualTo(id));
        assertThat(repository.findByEmployeId(employeId))
                .extracting(Contrat::id)
                .containsExactly(id);
    }

    @Test
    void metAJourUnContratActif() {
        Contrat cree = repository.save(contrat(null, TypeContrat.CDI, DEBUT, null, "300000", true));
        long id = idDe(cree);

        Contrat modifie = new Contrat(
                id,
                employeId,
                TypeContrat.CDI,
                DEBUT,
                null,
                new BigDecimal("350000"),
                "Chef comptable",
                "Finances",
                "Cadre",
                true);

        assertThat(repository.save(modifie)).isEqualTo(modifie);
        assertThat(repository.findById(id)).hasValueSatisfying(lu -> {
            assertThat(lu.salaireBase()).isEqualByComparingTo("350000");
            assertThat(lu.poste()).isEqualTo("Chef comptable");
            assertThat(lu.service()).isEqualTo("Finances");
        });
    }

    @Test
    void refuseUnDeuxiemeContratActifPourLeMemeEmploye() {
        repository.save(contrat(null, TypeContrat.CDI, DEBUT, null, "300000", true));

        assertThatThrownBy(() -> repository.save(contrat(null, TypeContrat.CDD, DEBUT, FIN, "350000", true)))
                .isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(SQLException.class)
                .rootCause()
                .hasMessageContaining("UNIQUE");

        assertThat(repository.findByEmployeId(employeId)).hasSize(1);
    }

    @Test
    void clotureConserveLHistoriqueEtRefuseLaDoubleCloture() {
        Contrat premier = repository.save(contrat(null, TypeContrat.CDI, DEBUT, null, "300000", true));
        long premierId = idDe(premier);

        Contrat cloture = repository.cloturer(premierId, FIN);
        assertThat(cloture.actif()).isFalse();
        assertThat(cloture.dateFin()).isEqualTo(FIN);

        Contrat second = repository.save(contrat(null, TypeContrat.CDI, FIN.plusDays(1), null, "350000", true));
        long secondId = idDe(second);

        assertThat(repository.findActif(employeId))
                .hasValueSatisfying(lu -> assertThat(lu.id()).isEqualTo(secondId));
        assertThat(repository.findByEmployeId(employeId))
                .extracting(Contrat::id)
                .containsExactly(secondId, premierId);
        assertThat(repository.findById(premierId)).hasValueSatisfying(lu -> {
            assertThat(lu.actif()).isFalse();
            assertThat(lu.dateFin()).isEqualTo(FIN);
        });

        assertThatThrownBy(() -> repository.cloturer(premierId, FIN.plusDays(1)))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("deja cloture");
        assertThat(repository.findById(premierId))
                .hasValueSatisfying(lu -> assertThat(lu.dateFin()).isEqualTo(FIN));
    }

    @Test
    void retrouveUnContratCloturePourUneDateHistoriqueMaisPasCommeContratActif() {
        Contrat premier = repository.save(contrat(null, TypeContrat.CDI, DEBUT, null, "300000", true));
        long premierId = idDe(premier);
        repository.cloturer(premierId, FIN);
        Contrat second = repository.save(contrat(null, TypeContrat.CDI, FIN.plusDays(1), null, "350000", true));
        long secondId = idDe(second);

        assertThat(repository.findEnVigueurPour(employeId, DEBUT.plusMonths(2))).hasValueSatisfying(lu -> {
            assertThat(lu.id()).isEqualTo(premierId);
            assertThat(lu.actif()).isFalse();
        });
        assertThat(repository.findEnVigueurPour(employeId, FIN.plusDays(1)))
                .hasValueSatisfying(lu -> assertThat(lu.id()).isEqualTo(secondId));
        assertThat(repository.findActif(employeId))
                .hasValueSatisfying(lu -> assertThat(lu.id()).isEqualTo(secondId));
    }

    @Test
    void respecteLesBornesDeDateSansFiltrerSurLeDrapeauActif() {
        Contrat cdd = repository.save(contrat(null, TypeContrat.CDD, DEBUT, FIN, "300000", true));
        long id = idDe(cdd);

        assertThat(repository.findEnVigueurPour(employeId, DEBUT.minusDays(1))).isEmpty();
        assertThat(repository.findEnVigueurPour(employeId, DEBUT))
                .hasValueSatisfying(lu -> assertThat(lu.id()).isEqualTo(id));
        assertThat(repository.findEnVigueurPour(employeId, FIN))
                .hasValueSatisfying(lu -> assertThat(lu.id()).isEqualTo(id));
        assertThat(repository.findEnVigueurPour(employeId, FIN.plusDays(1))).isEmpty();

        repository.cloturer(id, FIN);

        assertThat(repository.findEnVigueurPour(employeId, DEBUT)).isPresent();
        assertThat(repository.findEnVigueurPour(employeId, FIN)).isPresent();
        assertThat(repository.findActif(employeId)).isEmpty();
    }

    @Test
    void refuseUneClotureAvantLeDebutEtUnContratInconnu() {
        Contrat cdi = repository.save(contrat(null, TypeContrat.CDI, DEBUT, null, "300000", true));
        long id = idDe(cdi);

        assertThatThrownBy(() -> repository.cloturer(id, DEBUT.minusDays(1)))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("preceder");
        assertThat(repository.findById(id))
                .hasValueSatisfying(lu -> assertThat(lu.actif()).isTrue());

        assertThatThrownBy(() -> repository.cloturer(9999L, FIN))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("introuvable");
    }

    @Test
    void refuseDeModifierOuDeRouvrirUnContratCloture() {
        Contrat cree = repository.save(contrat(null, TypeContrat.CDI, DEBUT, null, "300000", true));
        long id = idDe(cree);
        Contrat actifModifie = new Contrat(
                id, employeId, TypeContrat.CDI, DEBUT, null, new BigDecimal("350000"), null, null, null, true);
        repository.cloturer(id, FIN);

        assertThatThrownBy(() -> repository.save(actifModifie))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("cloture");
        Contrat rouvert = new Contrat(
                id, employeId, TypeContrat.CDI, DEBUT, FIN, new BigDecimal("350000"), null, null, null, true);
        assertThatThrownBy(() -> repository.save(rouvert))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("cloture");
        assertThat(repository.findById(id)).hasValueSatisfying(lu -> {
            assertThat(lu.actif()).isFalse();
            assertThat(lu.salaireBase()).isEqualByComparingTo("300000");
        });
    }

    @Test
    void refuseDeCloturerParSave() {
        Contrat cree = repository.save(contrat(null, TypeContrat.CDI, DEBUT, null, "300000", true));
        long id = idDe(cree);
        Contrat desactive = new Contrat(
                id, employeId, TypeContrat.CDI, DEBUT, FIN, new BigDecimal("300000"), null, null, null, false);

        assertThatThrownBy(() -> repository.save(desactive))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("cloturer");
        assertThat(repository.findById(id)).hasValueSatisfying(lu -> {
            assertThat(lu.actif()).isTrue();
            assertThat(lu.dateFin()).isNull();
        });
    }

    @Test
    void refuseUneMiseAJourSansContratExistant() {
        Contrat inconnu = new Contrat(
                9999L, employeId, TypeContrat.CDI, DEBUT, null, new BigDecimal("300000"), null, null, null, true);

        assertThatThrownBy(() -> repository.save(inconnu))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("introuvable");
    }

    @Test
    void appliqueLesContraintesSqlDeDateEtDeSalaire() {
        assertThatThrownBy(() -> insererContratBrut("CDI", DEBUT, null, BigDecimal.ZERO))
                .isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(SQLException.class)
                .rootCause()
                .hasMessageContaining("CHECK");
        assertThatThrownBy(() -> insererContratBrut("CDD", DEBUT, null, new BigDecimal("300000")))
                .isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(SQLException.class)
                .rootCause()
                .hasMessageContaining("CHECK");
        assertThatThrownBy(() -> insererContratBrut("CDD", DEBUT, DEBUT.minusDays(1), new BigDecimal("300000")))
                .isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(SQLException.class)
                .rootCause()
                .hasMessageContaining("CHECK");

        assertThat(repository.findByEmployeId(employeId)).isEmpty();
    }

    private Contrat contrat(
            @Nullable Long id,
            TypeContrat type,
            LocalDate debut,
            @Nullable LocalDate fin,
            String salaire,
            boolean actif) {
        return new Contrat(
                id, employeId, type, debut, fin, new BigDecimal(salaire), "Comptable", "Comptabilite", "Cadre", actif);
    }

    private long insererEmploye(String matricule) {
        return database.enTransaction(connection -> {
            String sql = """
                    INSERT INTO employe (matricule, nom, prenom, date_embauche)
                    VALUES (?, ?, ?, ?)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, matricule);
                statement.setString(2, "NGONO");
                statement.setString(3, "Marie");
                statement.setString(4, LocalDate.of(2024, 1, 15).toString());
                statement.executeUpdate();
            }
            return Jdbc.dernierId(connection);
        });
    }

    private void insererContratBrut(String type, LocalDate debut, @Nullable LocalDate fin, BigDecimal salaire) {
        database.avecConnexion(connection -> {
            String sql = """
                    INSERT INTO contrat (employe_id, type, date_debut, date_fin, salaire_base, actif)
                    VALUES (?, ?, ?, ?, ?, 1)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, employeId);
                statement.setString(2, type);
                Jdbc.setDate(statement, 3, debut);
                Jdbc.setDate(statement, 4, fin);
                statement.setBigDecimal(5, salaire);
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });
    }

    private static long idDe(Contrat contrat) {
        return Objects.requireNonNull(contrat.id(), "Identifiant contrat");
    }
}
