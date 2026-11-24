package cm.paie237.application.dto;

import java.util.List;

/** Resultat d'un calcul de periode, avec les avertissements non bloquants. */
public record ResultatCalculDto(
        List<BulletinDto> bulletins,
        List<String> avertissements
) {

    public ResultatCalculDto {
        bulletins = List.copyOf(bulletins);
        avertissements = List.copyOf(avertissements);
    }

    public EtatPaieDto etat() {
        return EtatPaieDto.depuis(bulletins);
    }
}
