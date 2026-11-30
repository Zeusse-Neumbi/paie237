# Regles UX PAIE 237

Regles numerotees, citables dans les issues et les revues. Sources principales :
Nielsen Norman Group, IBM Carbon, WCAG 2.2, UX Signal (payroll), Sage Paie V8 et
Gusto.

## UX-01 — Blockers avant l'action

**Regle** : aucun bouton "Lancer le calcul" ou "Valider" avant que les blockers
soient visibles. Chaque blocker nomme la personne, le probleme et la correction,
avec un lien direct.

**Application** : tableau de bord, ecran Calcul, Etat des paies.

**Source** : UX Signal, *Payroll Software UX* — les blockers doivent etre sur
l'ecran d'arrivee, pas trois ecrans plus loin.

## UX-02 — Nommer la consequence

**Regle** : toute action irreversible ou couteuse nomme sa consequence dans le
libelle ou sous le bouton. Pas de "Oui / Non", pas de "D'accord".

**Application** : validation, archivage, reouverture, export.

**Source** : UX Signal ; NN/g, *Confirmation Dialogs*.

## UX-03 — L'approbation est un recu

**Regle** : l'ecran de validation affiche brut, net, cout employeur, effectif,
date de paiement, cutoff et variances non revues. Il doit pouvoir etre imprime
ou exporte tel quel.

**Application** : modale "Valider la paie", Etat des paies.

**Source** : UX Signal, *The final review is a receipt*.

## UX-04 — La variance est le produit

**Regle** : comparer avec la periode precedente, classer par ecart absolu,
expliquer en langage clair, permettre de marquer "revu".

**Application** : Etat des paies, tableau de bord.

**Source** : UX Signal, *Variance is the product*.

## UX-05 — Tables a quatre taches

**Regle** : une table doit permettre de trouver, comparer, ouvrir une ligne et
agir sur des lignes. Premiere colonne lisible, en-tete fixe, filtres visibles,
compteur, lignes 48 px, montants a droite.

**Application** : Employes, Elements, Etat, Fiches.

**Source** : NN/g, *Data Tables: Four Major User Tasks* ; Carbon, *Data table*.

## UX-06 — Un seul modele d'edition

**Regle** : ne pas proposer a la fois l'edition inline et une modale qui reprend
les memes champs. Choisir inline + enregistrement explicite, ou panneau lateral.

**Application** : Elements de paie, dossier employe.

**Source** : NN/g, *Data Tables* (edition en place vs modale) ; Carbon.

## UX-07 — Operations longues

**Regle** : progression avec etapes ou pourcentage, annulation, execution en
fond, resume contextuel a la fin.

**Application** : calcul, edition groupee, exports.

**Source** : NN/g, *Designing for Long Waits and Interruptions*.

## UX-08 — Etats complets

**Regle** : vide, aucun resultat, chargement, erreur, permission. Chaque etat a
un texte, une action et ne mene pas a un cul-de-sac.

**Application** : toutes les listes et cartes.

**Source** : Carbon, *Empty states* ; NN/g heuristique 9.

## UX-09 — Clavier et focus

**Regle** : parcours clavier complet, focus visible 2 px / 3:1, Esc ferme la
couche la plus haute, Entree soumet, Tab suit l'ordre visuel.

**Application** : tout l'ecran.

**Source** : WCAG 2.2, 2.1.1, 2.4.7, 2.4.13 ; NN/g heuristique 7.

## UX-10 — WCAG 2.2 AA

**Regle** : texte 4.5:1, UI 3:1, focus 3:1, cibles 24x24, labels, statut par
texte + couleur.

**Application** : tout l'ecran.

**Source** : WCAG 2.2, 1.4.3, 1.4.11, 2.5.8, 3.3.1.

## UX-11 — Montants et dates fr-CM

**Regle** : FCFA, espace insecable pour les milliers, `dd/MM/yyyy`, `BigDecimal`,
jamais `double`. L'unite est dans l'en-tete, pas repetee.

**Application** : tous les montants et dates.

**Source** : `docs/domain-paie.md` ; regles d'arrondi du projet.

## UX-12 — Aucune donnee factice

**Regle** : aucun total en dur, aucune affordance factice, aucun faux bareme,
aucun faux alerte, aucun selecteur de role. Si une donnee n'existe pas, afficher
un etat vide ou "non disponible".

**Application** : tout l'ecran.

**Source** : AGENTS.md ; revue de la maquette.

## UX-13 — Session et role

**Regle** : le role vient du compte. Les actions sensibles sont reservees et
auditees. Pas de selecteur de profil a la connexion.

**Application** : connexion, validation, parametres.

**Source** : `PeriodePaieService.changerStatut` (ADMIN) ; NN/g heuristique 5.

## UX-14 — Desktop et densite

**Regle** : 1440x1024 reference, 1280x800 utilisable, 125–200 % scaling, pas de
contenu coupe. Lignes 48 px par defaut.

**Application** : tout l'ecran.

**Source** : Carbon (tailles de lignes) ; directives desktop.

## UX-15 — Tokens source unique

**Regle** : chaque couleur, rayon, espace et police vient de
`docs/ui/design-system.md`. Aucun `#hex` dans un FXML ou un controller.

**Application** : code JavaFX.

**Source** : W3C Design Tokens Community Group ; `design/DESIGN.md`.

## UX-16 — Erreurs actionnables

**Regle** : langage clair, cause, action, saisie preservee, pas de code interne.

**Application** : formulaires, calcul, exports.

**Source** : NN/g, *Error-Message Guidelines* ; Carbon, *Empty states*.

## UX-17 — Recherche et filtres

**Regle** : chaque liste a une recherche, des filtres visibles, un compteur et
une reinitialisation. Les filtres actifs sont lisibles.

**Application** : Employes, Elements, Etat, Fiches.

**Source** : NN/g, *Data Tables*.

## UX-18 — Statut de periode

**Regle** : le statut (brouillon, calcule, valide, cloture) est toujours visible.
L'edition est verrouillee apres calcul/validation.

**Application** : shell, Elements, Calcul, Etat.

**Source** : `StatutPeriode` ; Sage Paie V8 (pilotage du cycle).

## UX-19 — Correction explicite

**Regle** : toute reouverture/correction est explicite, auditee et affiche ce qui
sera recalcule et ce qui restera identique.

**Application** : Etat des paies, calcul.

**Source** : UX Signal, *Design the correction*.

## UX-20 — Aide contextuelle

**Regle** : tooltips, aides sous les champs, empty states instructifs. Pas de
manuel obligatoire pour la tache courante.

**Application** : tout l'ecran.

**Source** : NN/g heuristique 10 ; Carbon.

## Heuristiques de reference

Les 10 heuristiques de Nielsen restent le cadre de revue :

1. Visibilite du statut.
2. Langage du metier.
3. Controle et liberte (annuler, revenir).
4. Coherence et standards.
5. Prevention des erreurs.
6. Reconnaissance plutot que memoire.
7. Flexibilite et efficacite (clavier, raccourcis).
8. Design minimaliste.
9. Aide a reconnaitre, diagnostiquer et corriger.
10. Aide et documentation.

## Sources

- NN/g, *10 Usability Heuristics for User Interface Design* :
  https://www.nngroup.com/articles/ten-usability-heuristics/
- NN/g, *Data Tables: Four Major User Tasks* :
  https://www.nngroup.com/articles/data-tables/
- NN/g, *8 Design Guidelines for Complex Applications* :
  https://www.nngroup.com/articles/complex-application-design/
- NN/g, *Designing for Long Waits and Interruptions* :
  https://www.nngroup.com/articles/designing-for-waits-and-interruptions/
- NN/g, *Confirmation Dialogs* :
  https://www.nngroup.com/articles/confirmation-dialog/
- NN/g, *Website Forms Usability* :
  https://www.nngroup.com/articles/web-form-design/
- Carbon, *Data table* :
  https://carbondesignsystem.com/components/data-table/usage/
- Carbon, *Empty states* :
  https://carbondesignsystem.com/patterns/empty-states/
- UX Signal, *Payroll Software UX* :
  https://uxsignalstudio.com/blog/payroll-software-ux
- WCAG 2.2, *Focus Appearance* :
  https://www.w3.org/WAI/WCAG22/Understanding/focus-appearance.html
- WCAG 2.2, *Target Size (Minimum)* :
  https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html
- Sage Paie V8, tableau de bord :
  https://aig.fr/actualites/derniere-mise-a-jour-de-sage-100-paie-and-rh-en-v8
- Gusto, approbations de paie :
  https://support.gusto.com/article/240829150046240/Set-up-approvals-for-payroll
