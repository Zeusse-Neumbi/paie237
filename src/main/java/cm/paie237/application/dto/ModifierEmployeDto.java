package cm.paie237.application.dto;

import cm.paie237.domain.model.Sexe;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Donnees modifiables de la fiche employe.
 *
 * <p>La date d'embauche et le contrat ne sont pas modifiables ici : ils restent portes
 * par le contrat et seront edites par l'ecran contrat (#23).</p>
 */
public record ModifierEmployeDto(
        String matricule,
        String nom,
        String prenom,
        @Nullable LocalDate dateNaissance,
        @Nullable Sexe sexe,
        @Nullable String situationFamiliale,
        int nombreEnfants,
        @Nullable String adresse,
        @Nullable String telephone,
        @Nullable String email,
        @Nullable String numCnps,
        @Nullable String numContribuable,
        @Nullable String banque,
        @Nullable String numCompte) {}
