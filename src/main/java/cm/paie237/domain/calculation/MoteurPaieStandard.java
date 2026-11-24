package cm.paie237.domain.calculation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Implementation de reference du moteur de paie.
 *
 * <p>Le moteur est deterministe et sans effet de bord : il ne depend ni de JavaFX, ni de
 * SQLite, ni d'une bibliotheque de documents. Il peut donc etre teste avec de simples
 * objets metier.</p>
 */
public final class MoteurPaieStandard implements MoteurPaie {

    private final CalculateurBrut calculateurBrut;
    private final CalculateurCotisations calculateurCotisations;
    private final CalculateurIRPP calculateurIRPP;
    private final CalculateurNet calculateurNet;

    public MoteurPaieStandard() {
        this(new CalculateurBrut(), new CalculateurCotisations(),
                new CalculateurIRPP(), new CalculateurNet());
    }

    public MoteurPaieStandard(CalculateurBrut calculateurBrut,
                              CalculateurCotisations calculateurCotisations,
                              CalculateurIRPP calculateurIRPP,
                              CalculateurNet calculateurNet) {
        this.calculateurBrut = calculateurBrut;
        this.calculateurCotisations = calculateurCotisations;
        this.calculateurIRPP = calculateurIRPP;
        this.calculateurNet = calculateurNet;
    }

    @Override
    public BulletinCalcule calculer(ContextePaie contexte) {
        CalculateurBrut.ResultatBrut resultatBrut = calculateurBrut.calculer(contexte);
        CalculateurCotisations.ResultatCotisations resultatCotisations =
                calculateurCotisations.calculer(resultatBrut.brut(),
                        resultatBrut.brutSoumisCnps(),
                        resultatBrut.brutSoumisCfc(),
                        contexte.referentiel());
        CalculateurIRPP.ResultatIRPP resultatIRPP = calculateurIRPP.calculer(
                resultatBrut.brutImposable(),
                resultatBrut.brut(),
                resultatCotisations.cnpsSalarie(),
                contexte.referentiel());
        CalculateurNet.ResultatNet resultatNet = calculateurNet.calculer(
                resultatBrut.brut(),
                resultatCotisations.cotisationsSalarie(),
                resultatIRPP.irppMensuel(),
                resultatIRPP.cacMensuel(),
                resultatBrut.autresRetenues(),
                resultatBrut.avances(),
                resultatCotisations.cotisationsPatronales());

        List<LigneCalculee> lignes = new ArrayList<>();
        lignes.addAll(resultatBrut.lignes());
        lignes.addAll(resultatCotisations.lignes());
        lignes.addAll(resultatIRPP.lignes());
        lignes.sort(Comparator.comparingInt(LigneCalculee::ordre)
                .thenComparing(LigneCalculee::code));

        return new BulletinCalcule(
                resultatBrut.brut(),
                resultatBrut.brutImposable(),
                resultatCotisations.baseCnps(),
                resultatCotisations.baseCfc(),
                resultatCotisations.cotisationsSalarie(),
                resultatCotisations.cfcSalarie(),
                resultatIRPP.irppMensuel(),
                resultatIRPP.cacMensuel(),
                resultatBrut.autresRetenues(),
                resultatBrut.avances(),
                resultatNet.netAvantAvances(),
                resultatNet.netAPayer(),
                resultatCotisations.cotisationsPatronales(),
                resultatNet.coutEmployeur(),
                lignes
        );
    }
}
