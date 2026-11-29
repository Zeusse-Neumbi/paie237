# Recette — ajouter un cas d'usage applicatif

Un cas d'usage relie l'UI aux ports du domaine. Il ne connait ni JavaFX ni SQLite.

## 1. Definir le besoin

- Ecrire l'entree (DTO de commande), la sortie (DTO) et les erreurs metier attendues.
- Verifier si un service existant peut etre etendu plutot qu'en creer un nouveau.

## 2. Creer le port si necessaire

- Interface dans `domain/repository/` si une nouvelle lecture/ecriture est necessaire.
- Aucune annotation technique, aucun import JDBC.

## 3. Implementer le service

- Classe dans `application/service/`, constructeur explicite, champs `final`.
- Dependre uniquement des interfaces du domaine et des DTO.
- Verifier la `Session` et les droits (`ADMIN`, `COMPTABLE`) pour toute operation sensible.
- Journaliser l'action via `AuditService`.
- Lever `AccesRefuseException`, `DonneesInvalidesException` ou `RegleMetierException`.

## 4. Exposer le DTO

- Record dans `application/dto/`, sans dependance JavaFX.
- Ne jamais retourner une entite de persistance a l'UI.

## 5. Cabler dans la racine de composition

- Ajouter le champ et l'accesseur dans `config/AppConfig.java`.
- Aucun controleur ne doit instancier un adaptateur.

## 6. Tester

- Test unitaire avec des faux ports (Mockito ou implementations en memoire).
- Cas nominal, cas d'acces refuse, cas de donnee invalide, cas metier limite.
- Test d'integration si le service touche la base.

## 7. Verifier

```bash
./mvnw verify
```
