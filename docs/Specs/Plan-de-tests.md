# Distopia - Plan de tests et jeu d'essai

**Stratégie de test, cas d'essai et résultats**  
Version testée : `main`, commit `8445398` (21 décembre 2026)

## Sommaire

- [Objectifs et périmètre](#1-objectifs-et-périmètre)
- [Stratégie de test](#2-stratégie-de-test)
- [Environnements](#3-environnements)
- [Jeu de données](#4-jeu-de-données)
- [Jeu d'essai](#5-jeu-dessai)
- [Tests manuels](#6-tests-manuels)
- [Bilan](#7-bilan)

## 1. Objectifs et périmètre

Ce plan vérifie que l'application respecte les règles de gestion et les critères d'acceptation du [cahier des charges](Cahier-des-charges.md) (sections 4 et 8.1). La priorité est donnée aux risques les plus graves :

| Risque | Priorité | Réponse |
|---|:---:|---|
| Vendre plus de places que disponibles | Haute | Tests unitaires, contrainte en base, test de concurrence sur MariaDB |
| Accéder à l'administration sans en avoir le droit | Haute | Tests Spring Security (anonyme, utilisateur, administrateur) |
| Perdre ou modifier une réservation existante | Haute | Tests des refus de modification et de suppression |
| Attaquer le formulaire de connexion par force brute | Moyenne | Test du blocage après 5 échecs |
| Créer des doublons lors des imports | Moyenne | Tests des imports, contraintes d'unicité |
| Indisponibilité de TMDB ou de MongoDB | Moyenne | Tests avec service simulé en erreur |

Hors périmètre : tests de charge, test d'intrusion, compatibilité avec d'anciens navigateurs.

## 2. Stratégie de test

| Niveau | Ce qui est vérifié | Outils | Lancement |
|---|---|---|---|
| Unitaire | Règles métier des services, isolées de la base | JUnit 5, Mockito, AssertJ | `.\mvnw.cmd test` |
| Web | Routes, validation, droits d'accès, jeton CSRF | MockMvc, Spring Security Test | `.\mvnw.cmd test` |
| Intégration H2 | Requêtes des repositories | Spring Data JPA, H2 | `.\mvnw.cmd test` |
| Intégration MariaDB | Contraintes et accès simultanés sur la vraie base | MariaDB 11.4 | `-Dtest=MariaDb*` |
| Intégration MongoDB | Journal des imports | MongoDB 8.0 | `-Dtest=Mongo*` |
| Bout en bout | Parcours complets dans un navigateur | Selenium, Chrome | `-Dtest=*SeleniumTest` |
| Analyse statique | Bugs probables et failles de sécurité | SpotBugs, FindSecBugs | `.\mvnw.cmd compile spotbugs:check` |
| Accessibilité, qualité web | WCAG 2.0 à 2.2 (A et AA), performance | axe-core, Lighthouse | Voir `docs/lighthouse` |
| Manuel | Ce que les tests automatisés ne couvrent pas | Navigateur | Section 6 |

Tous les tests automatisés sont relancés par GitHub Actions à chaque push sur `main` et `01-dev`, et à chaque pull request

**Critères d'acceptation d'une version** : aucun test en échec, aucune alerte SpotBugs non justifiée, l'image Docker démarre et la page d'accueil répond.

## 3. Environnements

| Environnement | Base de données | Usage |
|---|---|---|
| Poste de développement | H2 en mémoire, ou MariaDB et MongoDB de `compose.test.yaml` | Tests pendant le développement |
| Intégration continue | H2, MariaDB 11.4, MongoDB 8.0 | Validation de chaque push |
| Conteneurs (`compose.yaml`) | MariaDB 11.4, MongoDB 8.0 | Tests manuels et démonstration |

Les tests n'utilisent jamais la base de développement. L'API TMDB est simulée : les tests ne dépendent pas d'Internet.

## 4. Jeu de données

Données fictives, à créer pour les tests manuels :

| Donnée | Valeur |
|---|---|
| Ville | Dax |
| Cinéma | Cinema Test, 12 rue test, 40100 Dax |
| Films | Inception (148 min, associé au cinéma), Dune (155 min, non associé) |
| Séance S1 | Inception, date future à 20 h 45, 10 places, 9,50 € |
| Séance S2 | Inception, date future à 18 h 00, 1 place, 9,50 € |
| Utilisateurs | `alice` / `alice@test.fr`, `bob` / `bob@test.fr` (rôle USER) |
| Administrateur | Compte créé au démarrage par les variables d'environnement |

## 5. Jeu d'essai

Lecture des résultats :
- **Conforme (CI)** : test automatisé réussi dans l'exécution n° 50 de GitHub Actions, sur le commit testé
- **Conforme (SQL)** : requête exécutée le 23 décembre 2026 sur le schéma `schema.sql` (MariaDB 11.4), message obtenu indiqué

### 5.1. Fonctionnalité représentative : réserver des places

| N° | Cas | Données en entrée | Résultat attendu | Résultat | Preuve |
|---|---|---|---|---|---|
| R01 | Réservation nominale | 10 places restantes, quantité 3 | Réservation de 3 places, il en reste 7 | Conforme (CI) | `should_create_reservation_when_seats_are_available` |
| R02 | Dernière place (limite) | 1 place restante, quantité 1 | Réservation acceptée, il reste 0 place | Conforme (CI) | `should_allow_reservation_when_exactly_one_seat_left` |
| R03 | Pas assez de places | 2 places restantes, quantité 5 | Refus « Seulement 2 places disponibles », rien n'est enregistré | Conforme (CI) | `should_throw_exception_when_not_enough_seats_available` |
| R04 | Séance complète | 0 place restante, quantité 1 | Refus, rien n'est enregistré | Conforme (CI) | `should_throw_exception_when_seance_is_full` |
| R05 | Quantité invalide (limite) | Quantité 0 | Refus « La quantité doit être supérieure à 0 » | Conforme (CI) | `createReservation_ShouldThrowException_WhenQuantityIsLessThanOne` |
| R06 | Séance passée | Séance de la veille, quantité 1 | Refus « Cette séance n'est plus disponible à la réservation » | Conforme (CI) | `createReservation_ShouldThrowException_WhenSeanceIsInThePast` |
| R07 | Film supprimé | Film retiré du catalogue | Refus « Ce film n'est plus disponible à la réservation » | Conforme (CI) | `createReservation_ShouldThrowException_WhenMovieIsDeleted` |
| R08 | Séance déjà réservée | Réservation existante, sans confirmation | Confirmation demandée, rien n'est enregistré | Conforme (CI) | `reserveSeance_ShouldAddConfirmation_WhenAlreadyBookedAndConfirmedIsNull` |
| R09 | Ajout de places confirmé | 2 places déjà réservées, quantité 3 | Une seule réservation de 5 places | Conforme (CI) | `should_update_existing_reservation_instead_of_creating_new` |
| R10 | Prix conservé | Réservation à 8,50 €, ajout de 3 places | Le prix unitaire reste 8,50 € | Conforme (CI) | `createReservation_shouldPreserveOriginalUnitPrice` |
| R11 | **Deux demandes simultanées** | 1 place restante, 2 utilisateurs en même temps | Une demande acceptée, l'autre refusée, il reste 0 place | Conforme (CI) | `reservations_ShouldPreventConcurrentOverselling` |
| R12 | Parcours complet | Utilisateur connecté, clic sur Réserver | « Réservation bien enregistrée », séance visible dans « Mes réservations » à 9,50 € | Conforme (CI) | `reservation_ShouldCreateReservation_WhenUserIsLoggedIn` |

Le cas R11 a aussi été rejoué directement en SQL avec deux connexions. Avec le verrou (`SELECT … FOR UPDATE`), la seconde transaction a attendu 17 secondes la fin de la première, puis a lu 0 place restante : rien n'est enregistré. 
Sans le verrou, les deux transactions ont lu 1 place et la base contient 2 réservations pour une seule place : la contrainte CHECK ne suffit pas, car la seconde écrit 0 et non -1.

### 5.2. Comptes et sécurité

| N° | Cas | Données en entrée | Résultat attendu | Résultat | Preuve |
|---|---|---|---|---|---|
| S01 | Inscription nominale | Nom et e-mail libres | Compte créé, rôle USER | Conforme (CI) | `register_shouldCreateUser_whenUsernameIsAvailable` |
| S02 | Compte en double | Nom ou e-mail déjà pris | « Nom d'utilisateur ou email déjà utilisé » | Conforme (CI) | `register_ShouldRedirectWithError_WhenUserAlreadyExists` |
| S03 | Inscriptions simultanées | Même nom, au même instant | Un seul compte créé | Conforme (CI) | `registration_ShouldPreventConcurrentDuplicateUsername` |
| S04 | Mot de passe haché | Inscription | Le mot de passe est encodé avant l'enregistrement | Conforme (CI) | `register_shouldEncodePassword_beforeSaving` |
| S05 | Force brute | 5 mauvais mots de passe, puis le bon | Connexion refusée, message « Trop de tentatives » | Conforme (CI) | `login_ShouldBlockUsernameAfterTooManyFailedAttempts` |
| S06 | Fin du blocage | 15 minutes plus tard | Connexion de nouveau possible | Conforme (CI) | `isBlocked_ShouldReturnFalseAfterBlockDuration` |
| S07 | Administration, visiteur | `GET /admin/cinemas` sans connexion | Redirection vers la connexion | Conforme (CI) | `adminCinemas_ShouldRedirectAnonymousUser` |
| S08 | Administration, utilisateur | `GET /admin/cinemas` avec le rôle USER | Erreur 403 | Conforme (CI) | `adminCinemas_ShouldForbidRegularUser` |
| S09 | Administration, administrateur | `GET /admin/cinemas` avec le rôle ADMIN | Page affichée | Conforme (CI) | `adminCinemas_ShouldAllowAdminUser` |
| S10 | Réservation sans connexion | `POST /reserve` | Redirection vers la connexion | Conforme (CI) | `reserve_ShouldRedirectAnonymousUserWithValidCsrfToken` |
| S11 | Attaque CSRF | `POST /reserve` sans jeton | Erreur 403 | Conforme (CI) | `reserve_ShouldBeForbiddenWithoutCsrfToken` |
| S12 | Lien dangereux | Site web `javascript:alert(1)` pour un cinéma | Valeur refusée | Conforme (CI) | `website_ShouldRejectValueThatIsNotHttpUrl` |

### 5.3. Administration, imports et génération

| N° | Cas | Données en entrée | Résultat attendu | Résultat | Preuve |
|---|---|---|---|---|---|
| A01 | Modifier une séance réservée | Changer le nombre de places | Refus, la séance reste inchangée | Conforme (CI) | `save_shouldRejectSeatChangeWhenReservationsExist` |
| A02 | Supprimer une séance réservée | Suppression individuelle | Refus, réservations conservées | Conforme (CI) | `delete_shouldRefuseDeletionWhenSeanceHasReservations` |
| A03 | Suppression groupée | Une des séances est réservée | Refus de toute la suppression | Conforme (CI) | `deleteSelected_shouldRefuseDeletionWhenOneSelectedSeanceHasReservations` |
| A04 | Film non proposé par le cinéma | Séance de Dune à Cinema Test | Refus | Conforme (CI) | `save_shouldRejectSeanceWhenCinemaDoesNotOfferMovie` |
| A05 | Restaurer un film | Film supprimé puis restauré | Film visible, ses séances restent désactivées | Conforme (CI) | `restore_shouldRestoreMovieWithoutReactivatingSeances` |
| A06 | Supprimer une ville | Ville liée à un cinéma | Ville supprimée, cinéma conservé sans ville | Conforme (CI) | `delete_shouldNullifyAssociatedCinemasTown_beforeDeletion` |
| A07 | Import CSV nominal | 1 ligne valide | 1 cinéma importé, 0 ignoré | Conforme (CI) | `importFromCsv_ShouldImportCinemaWhenRowIsValid` |
| A08 | Import CSV, doublon | Cinéma déjà présent | Ligne ignorée | Conforme (CI) | `importFromCsv_ShouldSkipCinemaWhenCinemaAlreadyExists` |
| A09 | Import CSV, position impossible | Latitude 95, longitude 200 | Cinéma importé sans coordonnées | Conforme (CI) | `importFromCsv_ShouldRejectOutOfRangeCoordinates` |
| A10 | Génération des séances | 1 film, 1 cinéma, 7 jours | 21 séances créées | Conforme (CI) | `generateSeancesForMovieAndCinema_ShouldCreate21SeancesWhenNoneExist` |
| A11 | MongoDB arrêtée | Import pendant la panne | L'import continue, sans erreur | Conforme (CI) | `record_ShouldNotThrowWhenMongoIsDown` |

### 5.4. Intégrité de la base de données

Ces cas contournent l'application et vérifient que la base refuse elle-même les données invalides.

| N° | Cas | Résultat attendu | Résultat obtenu |
|---|---|---|---|
| B01 | Nom `JONATHAN` alors que `jonathan` existe | Refus | Conforme (SQL) : `Duplicate entry` (`uk_users_username`) |
| B02 | E-mail déjà utilisé | Refus | Conforme (SQL) : `Duplicate entry` (`uk_users_email`) |
| B03 | Rôle `ROOT` | Refus | Conforme (SQL) : `ck_users_role` |
| B04 | Séance avec 501 places | Refus | Conforme (SQL) : `ck_seance_available_seats` |
| B05 | Nombre de places à -1 | Refus | Conforme (SQL) : `ck_seance_available_seats` |
| B06 | Séance à 0 € | Refus | Conforme (SQL) : `ck_seance_price` |
| B07 | Même film, même cinéma, même horaire | Refus | Conforme (SQL) : `Duplicate entry` (`uk_seance_movie_cinema_datetime`) |
| B08 | Séance d'un film non associé au cinéma | Refus | Conforme (SQL) : clé étrangère `fk_seance_cinema_movie` |
| B09 | Réservation de 0 place | Refus | Conforme (SQL) : `ck_reservation_quantity` |
| B10 | Deux réservations du même utilisateur pour la même séance | Refus | Conforme (SQL) : `Duplicate entry` (`uk_reservation_user_seance`) |
| B11 | Suppression d'une séance réservée | Refus | Conforme (SQL) : clé étrangère `fk_reservation_seance` |

## 6. Tests manuels

À exécuter avec `docker compose up -d --build`, le jeu de données de la section 4, puis à compléter (résultat, date, capture).

| N° | Cas | Étapes | Résultat attendu | Résultat obtenu |
|---|---|---|---|---|
| M01 | Mot de passe trop court | S'inscrire avec 3 caractères, après avoir retiré `minlength` dans les outils du navigateur | Refus côté serveur | Conforme le 23/12/2026 : « Le mot de passe doit contenir au moins 6 caractères » |
| M02 | Mot de passe de 80 caractères | S'inscrire avec 80 caractères, après avoir retiré `maxlength` dans les outils du navigateur | Refus côté serveur | Conforme le 23/12/2026 : « Le mot de passe est trop long (72 caractères max) » |
| M03 | Injection de script (XSS) | Créer un film nommé `<script>alert(1)</script>`, afficher sa fiche | Le texte s'affiche, aucun script ne s'exécute | Conforme le 23/12/2026 : titre affiché avec ses balises |
| M04 | Cloisonnement des réservations | Réserver avec `jonathan2`, puis se connecter avec `rafael` | `rafael` ne voit pas la réservation de `jonathan2` | Conforme le 23/12/2026 : page vide pour `rafael` |
| M05 | Déconnexion | Se déconnecter, puis ouvrir `/my-reservations` | Redirection vers la connexion | Conforme le 24/12/2026 |
| M06 | Persistance | `docker compose down`, puis `docker compose up -d` | Les données sont conservées | Conforme le 24/12/2026 : 5 utilisateurs, 37 films, 2 réservations avant et après |
| M07 | Clavier seul | Réserver une place sans la souris | Parcours possible, focus toujours visible | Conforme le 24/12/2026 |
| M08 | TMDB indisponible | Lancer sans jeton TMDB, ouvrir l'accueil | La page s'affiche, sans les films TMDB | Conforme le 23/12/2026 : message d'indisponibilité, reste du site utilisable |

### Anomalies trouvées pendant les tests manuels

| Anomalie | Cause | Correction |
|---|---|---|
| Boutons invisibles en bas des modales de film et de cinéma | Un formulaire entre `.modal-content` et `.modal-body` bloquait le défilement | Hauteur transmise par le formulaire (CSS) |
| Heure de réservation en retard d'une heure | Conteneurs à l'heure UTC | `TZ: Europe/Paris` pour l'application et la base |
| URL de film acceptée jusqu'à 500 caractères, colonne limitée à 255 | Validation et schéma différents | Limite à 255, test ajouté |
| Prix affichés avec un point | Séparateur décimal par défaut de Thymeleaf | Virgule imposée |

## 7. Bilan

| Indicateur | Résultat | Source |
|---|---|---|
| Tests exécutés | 461, dont 0 échec | Exécution locale du 7 décembre 2026 (`docs/05-Test-Coverage`) |
| Couverture | 98 % des instructions, 86 % des branches | Rapport JaCoCo (`docs/05-Test-Coverage`) |
| Intégration continue | Réussie sur la version testée | GitHub Actions, exécution n° 50 |
| Accessibilité | 0 erreur axe-core sur 35 écrans | `docs/lighthouse/lighthouse-README.md` |
| Cas de ce jeu d'essai | 54 conformes sur 54 | Sections 5 et 6 |

### Points à améliorer

| Constat | Action |
|---|---|
| Dependabot n'est actif que depuis le 23 décembre 2026 (44 alertes traitées) | L'activer dès la création du prochain dépôt |
| Pas de test de charge | Ajouter un test de charge simple |
