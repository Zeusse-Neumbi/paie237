/**
 * Emplacement reserve aux composants d'audit d'infrastructure.
 *
 * <p>Le journal est deja expose par le port {@code domain.repository.JournalAuditRepository}
 * et implemente en SQLite. Ce package accueillera les eventuelles decorateurs de
 * journalisation (horodatage, machine, rotation) sans modifier le domaine.</p>
 */
package cm.paie237.infrastructure.audit;
