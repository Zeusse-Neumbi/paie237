package cm.paie237.domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** En-tete d'un bulletin calcule, avec ses lignes figees. */
public record Bulletin(
        @Nullable Long id,
        Long employeId,
        Long periodeId,
        String numero,
        BigDecimal brut,
        BigDecimal cotisationsSalarie,
        BigDecimal cfcSalarie,
        BigDecimal irpp,
        BigDecimal cac,
        BigDecimal autresRetenues,
        BigDecimal net,
        BigDecimal cotisationsPatronales,
        BigDecimal coutEmployeur,
        StatutBulletin statut,
        List<LigneBulletin> lignes) {

    public Bulletin {
        Objects.requireNonNull(employeId, "L'employe est obligatoire.");
        Objects.requireNonNull(periodeId, "La periode est obligatoire.");
        if (numero == null || numero.isBlank()) {
            throw new IllegalArgumentException("Le numero de bulletin est obligatoire.");
        }
        brut = nonNegatif(brut, "brut");
        cotisationsSalarie = nonNegatif(cotisationsSalarie, "cotisations salarie");
        cfcSalarie = nonNegatif(cfcSalarie, "CFC salarie");
        irpp = nonNegatif(irpp, "IRPP");
        cac = nonNegatif(cac, "CAC");
        autresRetenues = nonNegatif(autresRetenues, "autres retenues");
        net = nonNegatif(net, "net");
        cotisationsPatronales = nonNegatif(cotisationsPatronales, "cotisations patronales");
        coutEmployeur = nonNegatif(coutEmployeur, "cout employeur");
        statut = statut == null ? StatutBulletin.CALCULE : statut;
        lignes = lignes == null ? List.of() : List.copyOf(lignes);
    }

    public BigDecimal totalRetenues() {
        return cotisationsSalarie.add(irpp).add(cac).add(autresRetenues);
    }

    public Bulletin avecId(long nouvelId) {
        return new Bulletin(
                nouvelId,
                employeId,
                periodeId,
                numero,
                brut,
                cotisationsSalarie,
                cfcSalarie,
                irpp,
                cac,
                autresRetenues,
                net,
                cotisationsPatronales,
                coutEmployeur,
                statut,
                lignes);
    }

    private static BigDecimal nonNegatif(BigDecimal valeur, String champ) {
        Objects.requireNonNull(valeur, "Le champ " + champ + " est obligatoire.");
        if (valeur.signum() < 0) {
            throw new IllegalArgumentException("Le champ " + champ + " ne peut pas etre negatif.");
        }
        return valeur;
    }
}
