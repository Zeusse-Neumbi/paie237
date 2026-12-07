# Recette — ajouter un ecran JavaFX

L'UI reste mince : elle affiche des DTO et appelle des services. Aucune regle de paie,
aucun SQL, aucune entite de persistance.

## 1. Creer la vue

- FXML dans `src/main/resources/cm/paie237/ui/view/`.
- CSS dans `paie237.css` si un style nouveau est necessaire.
- Identifiants `fx:id` explicites, en francais.

## 2. Creer le controleur

- Classe dans `ui/controller/`.
- Champs `@FXML` prives, methode `initialize()` pour le binding.
- Injecter les services via le constructeur ou `Navigation` / `AppConfig`.
- Aucun calcul metier : appeler le service et afficher le DTO.
- Afficher les erreurs metier avec un message lisible, pas une stack trace.

## 3. Navigation

- Ajouter l'entree dans `ui/Navigation.java`.
- Verifier les droits avant d'ouvrir l'ecran.
- Conserver le style et la mise en page des ecrans existants.

## 4. Tester

- Les tests automatises n'ouvrent pas de fenetre JavaFX.
- Tester la logique dans le service, pas dans le controleur.
- Verification manuelle avec une base isolee :

```bash
PAIE237_DB=/tmp/paie237-ui.db PAIE237_DEMO=true ./mvnw javafx:run
```

Le parcours complet creation -> modification -> changement de contrat -> archivage est
couvert sans JavaFX par `EmployeContratScenarioTest`. La recette
[scenario-employe-contrat.md](scenario-employe-contrat.md) detaille les donnees,
la piste d'audit attendue et les valeurs de reference a preserver.

## 5. Verifier

```bash
./mvnw verify
```

Ajouter une capture d'ecran dans la description de PR pour tout changement visuel.
