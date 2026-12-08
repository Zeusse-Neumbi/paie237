package cm.paie237.infrastructure.persistence.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.CommentaireElement;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.Database;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class JdbcElementPaieRepositoryTest {

    @TempDir
    Path dossier;

    private Database database;
    private JdbcElementPaieRepository repository;
    private Rubrique rubrique;
    private long employeId;

    @BeforeEach
    void preparer() {
        database = new Database(dossier.resolve("elements.db"));
        database.initialiser();
        repository = new JdbcElementPaieRepository(database);
        rubrique = new JdbcRubriqueRepository(database).findByCode("PRIME").orElseThrow();
        employeId = insererEmploye();
    }

    @Test
    void realiseLeCrudComplet() {
        long periodeId = creerPeriode(2026, 1, StatutPeriode.BROUILLON);
        ElementPaie cree = repository.save(element(null, periodeId, 1, "25000"));
        long id = idDe(cree);

        assertThat(repository.findById(id)).hasValueSatisfying(lu -> {
            assertThat(lu.employeId()).isEqualTo(employeId);
            assertThat(lu.periodeId()).isEqualTo(periodeId);
            assertThat(lu.rubrique()).isEqualTo(rubrique);
            assertThat(lu.ligneNo()).isEqualTo(1);
            assertThat(lu.base()).isEqualByComparingTo("0");
            assertThat(lu.quantite()).isEqualByComparingTo("1");
            assertThat(lu.taux()).isNull();
            assertThat(lu.montant()).isEqualByComparingTo("25000");
            assertThat(lu.commentaire()).isNull();
        });
        assertThat(repository.findByEmployeEtPeriode(employeId, periodeId))
                .extracting(ElementPaie::id)
                .containsExactly(id);
        assertThat(repository.findByPeriode(periodeId))
                .extracting(ElementPaie::id)
                .containsExactly(id);

        ElementPaie modifie = new ElementPaie(
                id,
                employeId,
                periodeId,
                rubrique,
                2,
                new BigDecimal("100000"),
                new BigDecimal("2"),
                new BigDecimal("0.05"),
                new BigDecimal("20000"));
        assertThat(repository.save(modifie)).isEqualTo(modifie);
        assertThat(repository.findById(id)).hasValueSatisfying(lu -> {
            assertThat(lu.ligneNo()).isEqualTo(2);
            assertThat(lu.base()).isEqualByComparingTo("100000");
            assertThat(lu.quantite()).isEqualByComparingTo("2");
            assertThat(lu.taux()).isEqualByComparingTo("0.05");
            assertThat(lu.montant()).isEqualByComparingTo("20000");
        });

        repository.supprimer(id);

        assertThat(repository.findById(id)).isEmpty();
        assertThat(repository.findByPeriode(periodeId)).isEmpty();
    }

    @Test
    void persisteEtRelitLeCommentaireALaCreationEtALaMiseAJour() {
        long periodeId = creerPeriode(2026, 12, StatutPeriode.BROUILLON);
        ElementPaie cree = repository.save(element(null, periodeId, 1, "25000", "  Note de novembre  "));
        long id = idDe(cree);

        assertThat(repository.findById(id))
                .hasValueSatisfying(lu -> assertThat(lu.commentaire()).isEqualTo("Note de novembre"));
        assertThat(repository.findByPeriode(periodeId))
                .singleElement()
                .satisfies(lu -> assertThat(lu.commentaire()).isEqualTo("Note de novembre"));

        ElementPaie modifie = cree.avecCommentaire("Note corrigée");
        assertThat(repository.save(modifie).commentaire()).isEqualTo("Note corrigée");
        assertThat(repository.findById(id))
                .hasValueSatisfying(lu -> assertThat(lu.commentaire()).isEqualTo("Note corrigée"));

        ElementPaie vide = modifie.avecCommentaire("   ");
        repository.save(vide);
        assertThat(repository.findById(id))
                .hasValueSatisfying(lu -> assertThat(lu.commentaire()).isNull());
    }

    @Test
    void relitUnCommentaireNulInsereSansColonne() {
        long periodeId = creerPeriode(2027, 1, StatutPeriode.BROUILLON);
        long id = database.enTransaction(connection -> {
            insererElementBrut(connection, periodeId, new BigDecimal("15000"));
            return Jdbc.dernierId(connection);
        });

        assertThat(repository.findById(id))
                .hasValueSatisfying(lu -> assertThat(lu.commentaire()).isNull());
    }

    @Test
    void relitUnCommentaireHistoriqueTropLongSansException() {
        long periodeId = creerPeriode(2027, 2, StatutPeriode.BROUILLON);
        long id = idDe(repository.save(element(null, periodeId, 1, "15000")));
        String historique = "a".repeat(CommentaireElement.LONGUEUR_MAX + 1);

        database.enTransaction(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("UPDATE element_paie SET commentaire = ? WHERE id = ?")) {
                statement.setString(1, historique);
                statement.setLong(2, id);
                statement.executeUpdate();
            }
            return Boolean.TRUE;
        });

        assertThat(repository.findById(id))
                .hasValueSatisfying(lu -> assertThat(lu.commentaire()).isEqualTo(historique));
    }

    @ParameterizedTest
    @EnumSource(value = StatutPeriode.class, names = "BROUILLON", mode = EnumSource.Mode.EXCLUDE)
    void refuseLInsertionSurUnePeriodeNonModifiable(StatutPeriode statut) {
        long periodeId = creerPeriode(2026, 2, statut);

        assertThatThrownBy(() -> repository.save(element(null, periodeId, 1, "10000")))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining(statut.name());

        assertThat(repository.findByPeriode(periodeId)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = StatutPeriode.class, names = "BROUILLON", mode = EnumSource.Mode.EXCLUDE)
    void refuseLaMiseAJourSurUnePeriodeNonModifiable(StatutPeriode statut) {
        long periodeId = creerPeriode(2026, 3, StatutPeriode.BROUILLON);
        ElementPaie existant = repository.save(element(null, periodeId, 1, "10000"));
        long id = idDe(existant);
        changerStatut(periodeId, statut);

        ElementPaie modifie = element(id, periodeId, 1, "99000");

        assertThatThrownBy(() -> repository.save(modifie))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining(statut.name());
        assertThat(repository.findById(id))
                .hasValueSatisfying(lu -> assertThat(lu.montant()).isEqualByComparingTo("10000"));
    }

    @ParameterizedTest
    @EnumSource(value = StatutPeriode.class, names = "BROUILLON", mode = EnumSource.Mode.EXCLUDE)
    void refuseLaSuppressionSurUnePeriodeNonModifiable(StatutPeriode statut) {
        long periodeId = creerPeriode(2026, 4, StatutPeriode.BROUILLON);
        ElementPaie existant = repository.save(element(null, periodeId, 1, "10000"));
        long id = idDe(existant);
        changerStatut(periodeId, statut);

        assertThatThrownBy(() -> repository.supprimer(id))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining(statut.name());

        assertThat(repository.findById(id)).isPresent();
    }

    @ParameterizedTest
    @EnumSource(value = StatutPeriode.class, names = "BROUILLON", mode = EnumSource.Mode.EXCLUDE)
    void refuseLeDeplacementVersUnePeriodeNonModifiable(StatutPeriode statutCible) {
        long periodeSource = creerPeriode(2026, 5, StatutPeriode.BROUILLON);
        long periodeCible = creerPeriode(2026, 6, statutCible);
        ElementPaie existant = repository.save(element(null, periodeSource, 1, "12000"));
        long id = idDe(existant);

        assertThatThrownBy(() -> repository.save(element(id, periodeCible, 1, "12000")))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining(statutCible.name());

        assertThat(repository.findById(id))
                .hasValueSatisfying(lu -> assertThat(lu.periodeId()).isEqualTo(periodeSource));
        assertThat(repository.findByPeriode(periodeCible)).isEmpty();
        assertThat(repository.findByPeriode(periodeSource))
                .extracting(ElementPaie::id)
                .containsExactly(id);
    }

    @ParameterizedTest
    @EnumSource(value = StatutPeriode.class, names = "BROUILLON", mode = EnumSource.Mode.EXCLUDE)
    void refuseLeDeplacementDepuisUnePeriodeNonModifiable(StatutPeriode statutSource) {
        long periodeSource = creerPeriode(2026, 7, StatutPeriode.BROUILLON);
        long periodeCible = creerPeriode(2026, 8, StatutPeriode.BROUILLON);
        ElementPaie existant = repository.save(element(null, periodeSource, 1, "12000"));
        long id = idDe(existant);
        changerStatut(periodeSource, statutSource);

        assertThatThrownBy(() -> repository.save(element(id, periodeCible, 1, "12000")))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining(statutSource.name());

        assertThat(repository.findById(id))
                .hasValueSatisfying(lu -> assertThat(lu.periodeId()).isEqualTo(periodeSource));
        assertThat(repository.findByPeriode(periodeCible)).isEmpty();
    }

    @Test
    void refuseUneLigneDupliqueeEtLaisseLaBaseIntacte() {
        long periodeId = creerPeriode(2026, 9, StatutPeriode.BROUILLON);
        repository.save(element(null, periodeId, 1, "5000"));

        assertThatThrownBy(() -> repository.save(element(null, periodeId, 1, "7000")))
                .isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(SQLException.class)
                .rootCause()
                .hasMessageContaining("UNIQUE");

        assertThat(repository.findByPeriode(periodeId))
                .singleElement()
                .satisfies(lu -> assertThat(lu.montant()).isEqualByComparingTo("5000"));
    }

    @Test
    void refuseUnIdentifiantInconnu() {
        long periodeId = creerPeriode(2026, 10, StatutPeriode.BROUILLON);

        assertThatThrownBy(() -> repository.save(element(9999L, periodeId, 1, "1000")))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("introuvable");
        assertThatThrownBy(() -> repository.supprimer(9999L))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("introuvable");
    }

    @Test
    void refuseUnePeriodeInconnue() {
        assertThatThrownBy(() -> repository.save(element(null, 9999L, 1, "1000")))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("Periode de paie introuvable");
    }

    @Test
    void annuleUneTransactionEnEchec() {
        long periodeId = creerPeriode(2026, 11, StatutPeriode.BROUILLON);

        assertThatThrownBy(() -> database.enTransaction(connection -> {
                    insererElementBrut(connection, periodeId, new BigDecimal("15000"));
                    throw new IllegalStateException("Echec simule");
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Echec simule");

        assertThat(repository.findByPeriode(periodeId)).isEmpty();
    }

    private ElementPaie element(@Nullable Long id, long periodeId, int ligneNo, String montant) {
        return element(id, periodeId, ligneNo, montant, null);
    }

    private ElementPaie element(
            @Nullable Long id, long periodeId, int ligneNo, String montant, @Nullable String commentaire) {
        return new ElementPaie(
                id,
                employeId,
                periodeId,
                rubrique,
                ligneNo,
                BigDecimal.ZERO,
                BigDecimal.ONE,
                null,
                new BigDecimal(montant),
                commentaire);
    }

    private long insererEmploye() {
        return database.enTransaction(connection -> {
            String sql = """
                    INSERT INTO employe (matricule, nom, prenom, date_embauche)
                    VALUES (?, ?, ?, ?)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, "MAT-026");
                statement.setString(2, "NGONO");
                statement.setString(3, "Marie");
                statement.setString(4, LocalDate.of(2024, 1, 15).toString());
                statement.executeUpdate();
            }
            return Jdbc.dernierId(connection);
        });
    }

    private long creerPeriode(int annee, int mois, StatutPeriode statut) {
        YearMonth moisDePaie = YearMonth.of(annee, mois);
        return database.enTransaction(connection -> {
            String sql = """
                    INSERT INTO periode_paie (annee, mois, date_debut, date_fin, statut)
                    VALUES (?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, annee);
                statement.setInt(2, mois);
                statement.setString(3, moisDePaie.atDay(1).toString());
                statement.setString(4, moisDePaie.atEndOfMonth().toString());
                statement.setString(5, statut.name());
                statement.executeUpdate();
            }
            return Jdbc.dernierId(connection);
        });
    }

    private void changerStatut(long periodeId, StatutPeriode statut) {
        database.enTransaction(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("UPDATE periode_paie SET statut = ? WHERE id = ?")) {
                statement.setString(1, statut.name());
                statement.setLong(2, periodeId);
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Periode de paie introuvable : " + periodeId);
                }
            }
            return Boolean.TRUE;
        });
    }

    private void insererElementBrut(Connection connection, long periodeId, BigDecimal montant) throws SQLException {
        String sql = """
                INSERT INTO element_paie (employe_id, periode_id, rubrique_id, ligne_no,
                    base, quantite, montant)
                VALUES (?, ?, ?, 1, 0, 1, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, employeId);
            statement.setLong(2, periodeId);
            statement.setLong(3, Objects.requireNonNull(rubrique.id(), "Rubrique sans identifiant"));
            statement.setBigDecimal(4, montant);
            statement.executeUpdate();
        }
    }

    private static long idDe(ElementPaie element) {
        return Objects.requireNonNull(element.id(), "Identifiant element");
    }
}
