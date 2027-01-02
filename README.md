# Distopia

[![CI](https://github.com/john7440/Distopia/actions/workflows/ci.yml/badge.svg)](https://github.com/john7440/Distopia/actions/workflows/ci.yml)

Application web de gestion d'un parc de cinémas, développée dans le cadre du titre professionnel  
Concepteur Développeur d'Applications (CDA) - Spring Boot / JPA / Thymeleaf

📖 [Consulter le wiki de Distopia](https://github.com/john7440/Distopia/wiki) · 🎬 [Voir les 11 infographies interactives sur GitHub Pages](https://john7440.github.io/Distopia/)

## Table des matières
- [Présentation](#présentation)
- [Fonctionnalités](#fonctionnalités)
- [Architecture](#architecture)
- [Technologies](#technologies)
- [Installation](#installation)
- [Configuration](#configuration)
- [Utilisation](#utilisation)
- [Structure du projet](#structure-du-projet)
- [Documentation](#documentation)
- [Tests](#tests)
- [Intégration continue](#intégration-continue)
- [Sauvegarde et retour arrière](#sauvegarde-et-retour-arrière)
- [Accessibilité et qualité](#accessibilité-et-qualité)
- [Screenshots](#screenshots)
- [Sécurité](#sécurité)
- [Données personnelles](#données-personnelles)

## Présentation

Distopia est une application web permettant de consulter et gérer un parc de cinémas répartis en France.  
Les visiteurs peuvent consulter les films, les cinémas, les séances disponibles et accéder aux informations issues
de l'API TMDB.  
Les utilisateurs connectés peuvent réserver une ou plusieurs places pour une séance donnée et voir leurs réservations.  
L'administrateur dispose d'une interface complète pour gérer les villes, les cinémas, les films, les séances, ainsi que les
imports depuis TMDB (API) et CSV.

> L'authentification est gérée avec Spring Security, session HTTP et hachage des mots de passe avec BCrypt
---

## Fonctionnalités

### Visiteur (non connecté) 
- Consulter la page d'accueil avec les films TMDB :
  - carrousel des films à l'affiche (les films réservables en premier)
  - onglets films à l'affiche / prochainement disponibles
- Consulter les **Cinémas** : recherche par département, ville ou nom, 12 cinémas par page
- Consulter la liste des **films** : recherche instantanée et tri (titre, date de sortie, durée)
- Voir la **fiche d'un film** :
  - bande-annonce chargée uniquement au clic (YouTube en mode `nocookie`)
  - galerie d'images TMDB
  - **séances par cinéma et par jour**, avec un choix du cinéma par recherche (département, code postal, ville ou nom)
- Choisir le thème clair ou sombre
- S'inscrire / Se connecter
- Consulter les pages **Mentions légales** et **Politique de confidentialité**

### Utilisateur connecté
- **Réserver une ou plusieurs places** pour une séance (avec contrôle du nombre de places dispos)
- Confirmer l'ajout de places sur une séance déjà réservée, directement depuis la fiche du film
- Consulter **ses réservations**, séparées entre séances à venir et séances passées (places, prix unitaire, total)

### Administrateur
- Une interface d'administration au même style que le site public : bandeau illustré avec chiffres clés, onglets entre les 5 pages, barre de recherche, tableaux en cartes avec pastilles de statut
- Des formulaires en modales découpées en sections (icônes, unités, aide en infobulle) ; le choix des cinémas d'un film se fait par cases à cocher filtrables (recherche par nom, ville ou département, tout cocher / tout décocher, compteur)
- Gérer les **Villes** : ajouter, modifier, supprimer (les cinémas associés conservent leur existence, leur ville passe à `null`), les doublons sont refusés
- Gérer les **Cinémas** : ajouter, modifier, suppression logique (soft delete) et restauration, associer à une ville, importer depuis un fichier CSV
- Gérer les **Films** : ajouter, importer depuis TMDB, modifier, suppression logique (*soft delete* -le film reste en bdd) et restauration
- Gérer les **Séances** : ajouter, modifier, supprimer (bloqué si des réservations existent), archiver les séances passées, supprimer une sélection ou tous les résultats filtrés
- Générer automatiquement des séances fictives pour les films importés
- Importer automatiquement des films actuellement à l'affiche depuis TMDB
- Consulter l'**historique des imports** (films TMDB, films à l'affiche, cinémas CSV) : les 10 derniers imports avec leur résultat et leurs avertissements, enregistrés dans MongoDB
---

## Architecture

L'application suit une **architecture MVC multi-couches** :

![Schéma d'architecture](docs/06-Architecture/Architecture-Distopia.png)

Une version interactive est disponible dans `docs/06-Architecture/Architecture-Distopia.html` (à télécharger puis à ouvrir dans un navigateur)

### Couches principales

- **Web Layer** : contrôleurs Spring MVC
- **Form Layer** : objets de formulaire validés avec Jakarta Validation
- **Service Layer** : logique métier
- **Data Access Layer** : repositories Spring Data JPA (MariaDB) et Spring Data MongoDB
- **Domain Layer** : entités JPA et document MongoDB `ImportLog`
- **External API Layer** : client TMDB
- **Exception Layer** : exceptions métier et gestion globale des erreurs

### Deux bases de données

- **MariaDB** (relationnel) stocke les données métier liées entre elles : utilisateurs, cinémas, films, séances, réservations. Les clés étrangères et les transactions garantissent leur cohérence
- **MongoDB** (NoSQL, documents) stocke le journal des imports. Chaque import a des détails différents (identifiant TMDB, nombre de cinémas ignorés...) : un document souple évite de créer une colonne par cas. Si MongoDB est arrêté, le site continue de fonctionner, seul l'historique des imports est indisponible

### Validation

Les formulaires principaux utilisent des objets dédiés :

- `RegisterForm`
- `CinemaForm`
- `MovieForm`
- `SeanceForm`
- `TownForm`

Ces objets permettent de valider les entrées utilisateur avant d'appeler les services métier

### Gestion des erreurs

L'application utilise un `GlobalExceptionHandler` pour centraliser certaines erreurs :

- erreurs de validation de paramètres
- erreurs métier non interceptées localement
- erreurs inattendues

Les formulaires utilisent aussi `BindingResult` pour rediriger l'utilisateur avec un message d'erreur clair en cas de donnée invalide

---

## Technologies

| Composant           | Technologie                                |
|---------------------|--------------------------------------------|
| **Langage**         | Java 17                                    |
| **Framework**       | Spring Boot 3.5.16                         |
| **Web**             | Spring MVC                                 |
| **Vue**             | Thymeleaf + Thymeleaf Layout               |
| **ORM**             | Spring Data JPA / Hibernate                |
| **Sécurité**        | Spring Security                            |
| **Validation**      | Jakarta Validation                         |
| **Base de données** | MariaDB 11.4 (Docker Compose), H2 pour les tests |
| **NoSQL**           | MongoDB 8.0 (Spring Data MongoDB) pour le journal des imports |
| **API externe**     | TMDB API                                   |
| **Cache**           | Spring Cache + Caffeine (réponses TMDB gardées 6 h) |
| **Supervision**     | Spring Boot Actuator (caches et métriques, admin seulement) |
| **Frontend**        | Bootstrap 5.3, Bootstrap Icons, JavaScript |
| **Build**           | Maven (wrapper `mvnw`)                     |
| **Tests**           | JUnit 5, Mockito, AssertJ, MockMvc, Selenium |
| **Couverture**      | JaCoCo                                     |
| **Analyse statique** | SpotBugs + FindSecBugs                    |
| **Conteneurs**      | Docker (image de l'application), Docker Compose |
| **CI**              | GitHub Actions                             |
| **IDE**             | IntelliJ IDEA                              |

---

## Installation

### Démarrage rapide avec Docker

Pour tester Distopia sans installer Java ni MariaDB, seul Docker est nécessaire :

```bash
git clone https://github.com/john7440/Distopia.git
cd Distopia
cp .env.example .env   # puis renseigner les mots de passe, la clé TMDB et le compte admin
docker compose up -d --build
```
Le conteneur `app` est construit depuis le `Dockerfile` et démarre une fois les bases `db` (MariaDB) et `mongo` (MongoDB) prêtes.  
Ouvrir ensuite [http://localhost:8080/index](http://localhost:8080/index).

```bash
docker compose logs -f app   # suivre les logs de l'application
docker compose down          # arrêter (ajouter -v pour repartir d'une base vide)
```
> Les étapes suivantes décrivent l'installation pour développer le projet dans IntelliJ

### 1. Cloner le dépôt

```bash
git clone https://github.com/john7440/Distopia.git
```

### 2. Ouvrir dans IntelliJ IDEA

1. `File` -> `Open` -> Sélectionner le dossier du projet
2. Attendre qu'IntelliJ indexe le projet et télécharger les dépendances Maven
3. Vérifier que `pom.xml` est bien reconnu

### 3. Vérifier Java

```bash
java -version
```
Java 17 minimum est requis.

### 4. Créer le fichier `.env`

Copier `.env.example` en `.env` à la racine du projet, puis choisir les mots de passe de la base :

```bash
DISTOPIA_DB_PASSWORD=motDePasseDistopia
DISTOPIA_DB_ROOT_PASSWORD=motDePasseRoot
DISTOPIA_MONGO_PASSWORD=motDePasseMongo
TMDB_API_TOKEN=votreJetonTmdb
ADMIN_USERNAME=admin
ADMIN_EMAIL=admin@distopia.fr
ADMIN_PASSWORD=motDePasseAdmin
```
> Les variables `TMDB_API_TOKEN` et `ADMIN_*` ne sont lues dans ce fichier que par le conteneur `app`
> Le fichier `.env` est ignoré par Git : aucun mot de passe n'est stocké dans le dépôt

### 5. Lancer les bases avec Docker Compose

```bash
docker compose up -d db mongo
```
Le conteneur `db` (MariaDB 11.4) écoute sur `127.0.0.1:3308`.  
Au premier démarrage, le script `docs/08-Data-Model/schema.sql` crée les tables (la base est persistée dans le volume `mariadb-data`).  
Le conteneur `mongo` (MongoDB 8.0) écoute sur `127.0.0.1:27018` et conserve le journal des imports dans le volume `mongo-data`.

### 6. Installer les dépendances

```bash
.\mvnw.cmd clean install -DskipTests
```
Note: sous Linux / macOS utiliser `./mvnw`, ou `mvn` si Maven est installé

## Configuration

La configuration principale se trouve dans:
`src/main/resources/application.properties`

```bash
spring.application.name=Distopia

# Database
spring.datasource.url=${DB_URL:jdbc:mariadb://127.0.0.1:3308/distopia2}
spring.datasource.username=${DB_USER:distopia}
spring.datasource.password=${DB_PASS}
spring.datasource.driver-class-name=org.mariadb.jdbc.Driver

# JPA
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=false

# APIs
tmdb.api.token=${TMDB_API_TOKEN:}

#first admin account, created at startup when all three values are set
distopia.admin.username=${ADMIN_USERNAME:}
distopia.admin.email=${ADMIN_EMAIL:}
distopia.admin.password=${ADMIN_PASSWORD:}
```

> Hibernate est en mode `validate` : le schéma est géré par `schema.sql`, Hibernate vérifie seulement qu'il correspond aux entités

### Variables d'environnement
Le projet utilise des variables d'environnement pour éviter de stocker les mots de passe et clés API dans le code :

| Variable         | Obligatoire | Rôle                                                        |
|------------------|-------------|-------------------------------------------------------------|
| `DB_PASS`        | oui         | Mot de passe de l'utilisateur MariaDB (`DISTOPIA_DB_PASSWORD`) |
| `DB_USER`        | non         | Utilisateur MariaDB (par défaut `distopia`)                 |
| `DB_URL`         | non         | URL JDBC (par défaut la base Docker sur le port 3308)       |
| `MONGO_PASS`     | non         | Mot de passe MongoDB (`DISTOPIA_MONGO_PASSWORD`) : sans MongoDB, seul l'historique des imports est indisponible |
| `MONGO_USER`     | non         | Utilisateur MongoDB (par défaut `distopia`)                 |
| `MONGO_HOST` / `MONGO_PORT` | non | Hôte et port MongoDB (par défaut `127.0.0.1:27018`)    |
| `TMDB_API_TOKEN` | non         | Jeton TMDB « API Read Access Token » : sans lui, l'accueil et l'import TMDB sont vides |
| `ADMIN_USERNAME` | non         | Nom du premier compte administrateur                        |
| `ADMIN_EMAIL`    | non         | Email du premier compte administrateur                      |
| `ADMIN_PASSWORD` | non         | Mot de passe du premier compte administrateur               |

### Compte administrateur

Aucun identifiant n'est écrit dans le code. Au démarrage, `AdminAccountInitializer` crée le premier compte
administrateur si les trois variables `ADMIN_USERNAME`, `ADMIN_EMAIL` et `ADMIN_PASSWORD` sont renseignées.  
L'opération est idempotente : un compte existant n'est jamais modifié (le mot de passe n'est pas réinitialisé à chaque démarrage).

#### Le projet utilise deux sources de données externes :

1. un fichier CSV local pour importer les cinémas 
2. l'API TMDB pour rechercher/importer des films

### Import des cinémas depuis CSV

Les cinémas peuvent être importés depuis un fichier CSV déjà présent dans le projet :

```text
src/main/resources/data/cinemas.csv
```

L'import est lancé depuis l'interface administrateur: `/admin/cinemas`

Le bouton Importer CSV appelle le service CinemaCsvImporter, qui lit le fichier CSV, crée les villes si nécessaire, ignore les doublons et ajoute les cinémas en base.

### Ajout des films

Possibilité d'ajout de film manuellement.

L'administrateur peut rechercher et importer des films depuis TMDB via: `/admin/import-movies`

> Pour cette méthode, il faut le jeton TMDB **API Read Access Token** dans la variable d'environnement `TMDB_API_TOKEN`
> (sur themoviedb.org : Paramètres > API). Ce n'est pas la « clé API » courte : le jeton est envoyé dans l'en-tête
> `Authorization: Bearer`, il n'apparaît donc jamais dans les URL ni dans les journaux.

Lors de l'import TMDB, l'application récupère automatiquement :
- le titre 
- la description 
- la durée 
- le genre 
- l'affiche 
- la date de sortie 
- la bande-annonce 
- l'identifiant TMDB

Note : L'identifiant TMDB est stocké en base afin d'éviter les confusions entre les films locaux et les films issus de l'API

Les réponses de TMDB (films à l'affiche, prochaines sorties, détails, bandes-annonces, images) sont gardées
**6 heures** dans un cache mémoire Caffeine (`CacheConfig`). L'accueil n'appelle donc plus TMDB à chaque visite
(auparavant : une requête par film affiché). Les réponses vides ou en erreur ne sont pas mises en cache.

Un administrateur connecté peut vérifier le cache avec **Spring Boot Actuator** (réservé au rôle ADMIN, seuls
ces deux points d'entrée sont exposés) :
- [`/actuator/caches`](http://localhost:8080/actuator/caches) : la liste des caches TMDB
- [`/actuator/metrics/cache.gets?tag=name:tmdbNowPlaying&tag=result:hit`](http://localhost:8080/actuator/metrics/cache.gets?tag=name:tmdbNowPlaying&tag=result:hit) :
  le nombre de fois où les films à l'affiche ont été servis depuis le cache (`result:miss` = appels réels à TMDB)

### Génération automatique des séances

Lorsqu'un film est importé depuis TMDB, l'application peut générer automatiquement des séances fictives pour les cinémas disponibles

> L'administrateur peut aussi lancer un import automatique des films actuellement à l'affiche, accompagné de la génération automatique des séances, depuis l'interface d'administration.

--- 
## Utilisation

### Lancer l'application

**Option A - IntelliJ IDEA :**

Naviguer vers `src/main/java/fr/fms/Distopia/DistopiaApplication.java`  
Clic droit -> `Run 'DistopiaApplication.main()'`

**Option B - Maven :**

```powershell
$env:DB_PASS="motDePasseDistopia"
$env:TMDB_API_TOKEN="votreJetonTmdb"
.\mvnw.cmd spring-boot:run
```
Puis ouvrir votre navigateur à l'adresse : [http://localhost:8080/index](http://localhost:8080/index)

> Les variables d'environnement (`DB_PASS`, `MONGO_PASS`, `TMDB_API_TOKEN`, `ADMIN_*`) doivent être définies dans la configuration de lancement d'IntelliJ ou dans le terminal

**Option C - Docker :**

```bash
docker compose up -d --build
```
L'application et les deux bases (MariaDB et MongoDB) tournent dans trois conteneurs (voir [Démarrage rapide avec Docker](#démarrage-rapide-avec-docker)).  
L'image est construite en deux étapes : le jar est compilé dans une image JDK, puis copié dans une image JRE plus légère où l'application tourne avec un utilisateur non root.

### Tableau des routes

| Route                                  | Accès    | Description                                         |
|----------------------------------------|----------|-----------------------------------------------------|
| `/index`                               | Tous     | Page d'accueil                                      |
| `/cinemas`                             | Tous     | Liste des cinémas (recherche, filtres, pagination)  |
| `/movies` / `/movies?cinemaId=x`       | Tous     | Films à l'affiche, ou films d'un cinéma             |
| `/movie?id=x&cinemaId=y&date=aaaa-mm-jj` | Tous   | Fiche d'un film et ses séances par cinéma et par jour |
| `/movie/tmdb/{tmdbId}`                 | Tous     | Fiche d'un film TMDB pas encore importé             |
| `/mentions-legales`                    | Tous     | Mentions légales et crédits                         |
| `/confidentialite`                     | Tous     | Politique de confidentialité                        |
| `/my-reservations`                     | Connecté | Réservations à venir et passées                     |
| `/reserve` (POST)                      | Connecté | Réserver une ou plusieurs places                    |
| `/admin/towns`                         | Admin    | Gestion des villes                                  |
| `/admin/cinemas`                       | Admin    | Gestion des cinémas et import CSV                   |
| `/admin/movies`                        | Admin    | Gestion des films                                   |
| `/admin/import-movies`                 | Admin    | Recherche et import TMDB, génération des séances    |
| `/admin/seances`                       | Admin    | Gestion des séances                                 |

---

## Structure du projet

```text
src
├── main
│   ├── java
│   │   └── fr.fms.Distopia
│   │       ├── config
│   │       ├── dao
│   │       ├── entities
│   │       ├── exceptions
│   │       ├── service
│   │       ├── tmdb
│   │       │   ├── dto
│   │       │   └── web
│   │       └── web
│   │           └── form
│   └── resources
│       ├── static
│       │   ├── css
│       │   ├── images
│       │   └── js
│       ├── templates
│       │   ├── error
│       │   └── fragments
│       ├── data
│       └── application.properties
└── test
    └── java
        └── fr.fms.Distopia
```
À la racine : `Dockerfile` (image de l'application), `compose.yaml` (application + MariaDB + MongoDB), `compose.test.yaml` (base des tests d'intégration), `spotbugs-exclude.xml` (alertes SpotBugs écartées) et `.github/workflows/ci.yml` (CI).
### Packages principaux

| Package      | Rôle                          |
|--------------|-------------------------------|
| `config`     | Spring Security, création du compte administrateur |
| `dao`        | Repositories JPA              |
| `entities`   | Entités JPA                   |
| `exceptions` | Exceptions métier             |
| `service`    | Logique métier                |
| `tmdb`       | Client API TMDB               |
| `tmdb.dto`   | DTO de désérialisation TMDB   |
| `tmdb.web`   | Contrôleur d'import TMDB      |
| `web`        | Contrôleurs MVC et gestion globale des erreurs |
| `web.form`   | DTO de formulaires validés    |

---

## Documentation
La documentation du projet contient les diagrammes suivants :
- Diagramme de Use Case
- Diagramme de Classe avec les entities principales
- Diagramme de Séquence :
  - Inscription Utilisateur
  - Reservation Séance pour un film
  - Import de film Tmdb
  - Validation formulaire Admin
- Diagramme de couches de l'application
- Diagramme des modules fonctionnels
- Modèle de données : MCD, MLD et script `schema.sql`
- Cahier des charges et spécifications (`docs/Specs`)
- Maquette (`docs/04-Maquette`) et schéma d'enchaînement des écrans (`Enchainement-maquettes.puml`)
- Rapports Lighthouse (`docs/lighthouse`)

Les sources PlantUML (`.puml`) sont à côté de chaque image dans `docs/`.  
Le schéma d'architecture est généré avec [archify](https://github.com/tt-a1i/archify) : sa source est le fichier JSON `docs/06-Architecture/Architecture-Distopia.json`.

## Tests

Le projet contient 491 tests : unitaires, contrôleurs et sécurité (MockMvc), intégration (H2, MariaDB, MongoDB) et e2e (Selenium) :

### Pour lancer les tests
```bash
.\mvnw.cmd test
```
Sans Chrome installé, les tests Selenium peuvent être exclus :
```bash
.\mvnw.cmd test "-Dtest=!*SeleniumTest"
```
![Resultats Tests](docs/05-Test-Coverage/ResultsUnitTests.png)
### Lancer l'analyse statique

```bash
./mvnw compile spotbugs:check   # échoue si SpotBugs ou FindSecBugs trouve une alerte
./mvnw compile spotbugs:gui     # parcourir les alertes dans une interface graphique
```

### Générer le rapport Jacoco
```bash
mvn clean verify
```
Le rapport est généré dans:
`target/site/jacoco/index.html`

![Resultats Tests](docs/05-Test-Coverage/JacocoReport.png)

### Tests d'intégration MariaDB

Certains tests (concurrence des réservations, unicité, inscription simultanée) tournent sur une vraie base MariaDB isolée.  
Ils sont désactivés par défaut et se lancent avec la base de test Docker (port 3309) :

```bash
# copier mariadb-test.env.example en mariadb-test.env et renseigner les mots de passe
docker compose -f compose.test.yaml --env-file mariadb-test.env up -d
.\mvnw.cmd test "-Dtest=MariaDb*" "-Ddistopia.mariadb.tests=true"
```
> La variable `DISTOPIA_TEST_DB_PASSWORD` doit aussi être définie pour Maven

### Tests d'intégration MongoDB

Le journal des imports est testé sur une vraie base MongoDB (port 27019), démarrée par le même fichier `compose.test.yaml` :

```bash
.\mvnw.cmd test "-Dtest=Mongo*" "-Ddistopia.mongo.tests=true"
```
> La variable `DISTOPIA_TEST_MONGO_PASSWORD` doit être définie dans `mariadb-test.env` et pour Maven

### Tests end-to-end

Le projet inclus également des tests Selenium pour :
- la navigation de la page d'accueil
- l'inscription d'un nouvel utilisateur
- la réservation d'une séance pour un utilisateur connecté
- la navigation admin

### Outils utilisés
- JUnit 5
- Mockito
- AssertJ
- MockMvc
- JaCoCo
- SpotBugs + FindSecBugs
- Selenium
- h2database

## Intégration continue

Le workflow GitHub Actions `.github/workflows/ci.yml` se lance à chaque push sur `main` et `01-dev` et à chaque pull request :

- **Build et tests** : compilation, tests unitaires, MVC, H2 et Selenium (Chrome headless), rapport JaCoCo en artefact
- **Tests d'intégration MariaDB** : une base MariaDB 11.4 est démarrée en service pour les tests `MariaDb*`
- **Tests d'intégration MongoDB** : une base MongoDB 8.0 est démarrée en service pour les tests `Mongo*`
- **Analyse statique** : SpotBugs avec l'extension FindSecBugs (bugs probables et failles de sécurité OWASP), le build échoue si une alerte apparaît. Les alertes écartées sont justifiées dans `spotbugs-exclude.xml`
- **Image Docker** : `docker compose up -d --build` construit l'image de l'application, puis le job vérifie que la page d'accueil répond

## Sauvegarde et retour arrière

Avant chaque mise à jour, sauvegarder la base MariaDB :
```powershell
docker compose exec db sh -c 'MYSQL_PWD=$MARIADB_ROOT_PASSWORD mariadb-dump -u root --single-transaction distopia2 > /tmp/sauvegarde.sql'
docker compose cp db:/tmp/sauvegarde.sql ./sauvegarde.sql
```

En cas de problème, revenir à la version précédente (les données restent dans les volumes) :
```powershell
git checkout v2.1.0
docker compose up -d --build
```

Si les données sont abîmées, restaurer la sauvegarde (elle remplace les données actuelles) :
```powershell
docker compose stop app
docker compose cp ./sauvegarde.sql db:/tmp/sauvegarde.sql
docker compose exec db sh -c 'MYSQL_PWD=$MARIADB_ROOT_PASSWORD mariadb -u root distopia2 < /tmp/sauvegarde.sql'
docker compose start app
```
> Si une version modifie le schéma, revenir en arrière demande aussi de restaurer la sauvegarde. Le journal des imports (MongoDB) n'est pas sauvegardé : il n'est pas indispensable au site

## Accessibilité et qualité

- Audit Lighthouse avant / après sur les pages publiques (mobile et desktop) : voir `docs/lighthouse/lighthouse-README.md`
- Contrastes ≥ 4,5:1, focus visibles, lien d'évitement, `prefers-reduced-motion`, thème clair / sombre
- Un `<h1>` par page, hiérarchie des titres respectée, icônes décoratives en `aria-hidden`
- Pages d'erreur 403, 404 et générique dans le style du site
- Audit axe-core (WCAG 2.0 à 2.2, niveaux A et AA) de **toutes** les pages, y compris les pages connectées et l'administration avec ses modales ouvertes : 35 écrans, thème clair et sombre, ordinateur et mobile, **0 erreur** (détail dans `docs/lighthouse/lighthouse-README.md`)
- Affichage sans défilement horizontal jusqu'à 320 px de large (WCAG 1.4.10), titres d'onglet au format « Distopia — Page »

## Screenshots

Captures en thème clair (décembre 2026).

### Page d'accueil

![Home page](docs/Screenshots/home.png)

![Home page - films](docs/Screenshots/home2.png)

### Films à l'affiche

![Movies](docs/Screenshots/movies.png)

### Détails d'un film

![Movie detail](docs/Screenshots/details.png)

### Choix d'une séance

![Seances](docs/Screenshots/seances.png)

### Cinémas

![Cinemas](docs/Screenshots/cinemas.png)

### Admin cinémas

![Admin cinemas](docs/Screenshots/admin-cinemas.png)

### Admin films

![Admin movies](docs/Screenshots/admin-movies.png)

### Admin import TMDB

![Admin import](docs/Screenshots/admin-import.png)

### Admin séances

![Admin seances](docs/Screenshots/admin-seances.png)

### Admin villes

![Admin towns](docs/Screenshots/admin-towns.png)

## Sécurité

L'application utilise Spring Security.

Règles principales :
- les pages publiques sont accessibles sans authentification
- les réservations nécessitent un utilisateur connecté
- les routes /admin/** et /actuator/** nécessitent le rôle ADMIN
- tous les formulaires POST sont protégés par un jeton CSRF

Les mots de passe sont hachés avec BCrypt.  
Après **5 échecs de connexion** sur un même nom d'utilisateur, la connexion est bloquée **15 minutes** (`LoginAttemptService`, `LoginAttemptFilter`) : le mot de passe n'est même plus vérifié, ce qui arrête une attaque par force brute.  
Les réservations verrouillent la séance (verrou pessimiste) pour ne jamais vendre plus de places que disponibles.  
Les identifiants (base, TMDB, administrateur) sont lus depuis des variables d'environnement, jamais depuis le code.  
Le tri et la pagination des listes d'administration n'acceptent que des valeurs autorisées, et les erreurs 403 et 500 ont leurs propres pages.  
Dans l'image Docker, l'application ne tourne pas en root.  
L'analyse **SpotBugs** + **FindSecBugs** (règles OWASP) est lancée à chaque build de la CI.
**Dependabot** surveille les dépendances : chaque alerte est corrigée, ou écartée avec une justification.

## Données personnelles

Les pages **Mentions légales** et **Politique de confidentialité** (liens dans le pied de page) détaillent les données
enregistrées (compte, réservations), le cookie de session, le stockage local du thème et les services tiers.  
La bande-annonce YouTube n'est chargée qu'au clic de l'utilisateur : aucune requête n'est envoyée à YouTube avant.

# Licence

Ce projet est réalisé dans le cadre du titre professionnel Concepteur Développeur d'Applications et est destiné à des fins pédagogiques uniquement.  
Les images des bandeaux des pages Films et Cinémas ont été générées par IA (Z-Image-Turbo et FLUX.1 Krea).  
Les photos d'illustration des cinémas proviennent de [pxhere.com](https://pxhere.com/) (licence CC0).
© 2026 [Jonathan Maier](https://github.com/john7440)
