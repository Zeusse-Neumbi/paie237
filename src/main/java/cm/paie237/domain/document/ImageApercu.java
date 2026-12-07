package cm.paie237.domain.document;

import java.util.Objects;

/**
 * Image PNG d'une page de document.
 *
 * <p>Le tableau est copie a la construction et a la lecture : un apercu ne peut pas etre
 * modifie apres coup par l'appelant.</p>
 */
public final class ImageApercu {

    private final byte[] png;

    /**
     * Cree une image d'apercu.
     *
     * @param png octets PNG non nuls
     */
    public ImageApercu(byte[] png) {
        this.png =
                Objects.requireNonNull(png, "Les octets PNG sont obligatoires.").clone();
    }

    /** Octets PNG, copies a chaque lecture. */
    public byte[] png() {
        return png.clone();
    }
}
