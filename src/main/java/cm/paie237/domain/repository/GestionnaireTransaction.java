package cm.paie237.domain.repository;

import java.util.function.Supplier;

/**
 * Frontiere transactionnelle du domaine : execute une operation et tout ce qu'elle
 * declenche (mutations, audit) dans une meme transaction.
 *
 * <p>L'implementation SQLite prend un verrou d'ecriture immediat afin de serialiser les
 * operations concurrentes qui lisent puis ecrivent, comme la protection du dernier
 * administrateur.</p>
 */
public interface GestionnaireTransaction {

    <T> T executer(Supplier<T> action);
}
