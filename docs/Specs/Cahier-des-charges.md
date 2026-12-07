# Distopia - Cahier des charges

**Application web de gestion d'un parc de cinémas**  
Projet d'évaluation Spring Boot / JPA / Thymeleaf  
29 novembre 2026

## Sommaire

- [Présentation du projet](#1-présentation-du-projet)
- [Expression des besoins](#2-expression-des-besoins)
- [Utilisateurs et fonctionnalités](#3-utilisateurs-et-fonctionnalités)
- [Principales règles de gestion](#4-principales-règles-de-gestion)
- [Exigences de qualité](#5-exigences-de-qualité)
- [Environnement technique](#6-environnement-technique)
- [Périmètre et limites](#7-périmètre-et-limites)
- [Validation du projet et livrables](#8-validation-du-projet-et-livrables)

## 1. Présentation du projet

Distopia est une application web permettant de gérer et de consulter un parc de cinémas répartis en France. Elle centralise les informations concernant les villes, les cinémas, les films et les séances.

Les visiteurs peuvent rechercher un cinéma, découvrir les films proposés et consulter les séances disponibles. Ils peuvent également créer un compte afin de réserver des places et retrouver leurs réservations.

L'administrateur dispose d'un espace dédié pour gérer le catalogue et la programmation des séances.

Ce projet est réalisé dans le cadre d'une évaluation pédagogique. Les séances générées sont fictives : l'application ne constitue pas un service de billetterie connecté à des cinémas réels.

## 2. Expression des besoins

### 2.1. Besoins initiaux du client

Le sujet d'évaluation demande de réaliser une application simple de gestion d'un parc de cinémas. L'administrateur doit pouvoir ajouter, modifier et supprimer des villes, les cinémas associés et les films à l'affiche.

Un visiteur doit pouvoir consulter les cinémas d'une ville, rechercher un cinéma par mot-clé, afficher les films proposés dans un cinéma et consulter les séances d'un film. Chaque cinéma doit notamment être caractérisé par son nom, son adresse et sa liste de films.

Le sujet prévoit également la réservation d'une place par un utilisateur connecté après le choix d'un film et d'une séance.

### 2.2. Fonctionnalités complémentaires

Pour enrichir l'application et faciliter sa gestion, les fonctionnalités suivantes ont été intégrées au cours du développement :

- Consultation et importation de films depuis TMDB, avec affiches, synopsis et bandes-annonces lorsqu'ils sont disponibles
- Importation des cinémas à partir d'un fichier CSV
- Gestion et génération de séances fictives
- Réservation de plusieurs places et consultation d'un historique personnel
- Restauration des films et cinémas supprimés

> Ces fonctionnalités complètent le sujet initial et ne sont pas présentées comme des demandes initiales du client

### 2.3. Objectifs

L'application doit être simple à utiliser, permettre une gestion centralisée des informations et faciliter la recherche de films et de séances. Elle doit protéger les réservations existantes, éviter les doublons et garantir la conservation des données.

## 3. Utilisateurs et fonctionnalités

L'application distingue trois profils:

| Fonctionnalité                              | Visiteur | Utilisateur connecté | Administrateur |
|---------------------------------------------|:--------:|:--------------------:|:--------------:|
| Consulter les films, cinémas et séances     |   Oui    |         Oui          |      Oui       |
| Rechercher et filtrer les cinémas           |   Oui    |         Oui          |      Oui       |
| Créer un compte et se connecter             |   Oui    |          -           |       -        |
| Réserver des places                         |   Non    |         Oui          |      Oui       |
| Consulter ses propres réservations          |   Non    |         Oui          |      Oui       |
| Se déconnecter                              |    -     |         Oui          |      Oui       |
| Gérer les villes, cinémas, films et séances |   Non    |         Non          |      Oui       |
| Importer des données et générer des séances |   Non    |         Non          |      Oui       |

### 3.1. Visiteur

Le visiteur doit pouvoir :

- Consulter la page d'accueil avec les films à l'affiche et les films prochainement disponibles (issus de TMDB)
- Rechercher les cinémas par nom, ville ou département et consulter leurs informations
- Consulter le catalogue des films, les films programmés dans un cinéma et les fiches de films
- Afficher les séances disponibles, leurs horaires, leurs tarifs et le nombre de places restantes
- Créer un compte et se connecter à l'application

> Note: les films présentés par TMDB ne sont pas nécessairement programmés dans le catalogue local

### 3.2. Utilisateur connecté

En plus des fonctionnalités publiques, l'utilisateur connecté doit pouvoir choisir une séance, sélectionner le nombre de places souhaité et effectuer une réservation.

Si une réservation existe déjà pour la même séance, une confirmation doit être demandée avant d'ajouter des places. L'utilisateur doit aussi pouvoir retrouver ses réservations, les quantités et les tarifs associés dans son espace personnel.

### 3.3. Administrateur

L'administrateur doit disposer des fonctionnalités suivantes :

| Domaine       | Fonctionnalités                                                                                                                |
|---------------|--------------------------------------------------------------------------------------------------------------------------------|
| Villes        | Ajouter, modifier et supprimer des villes                                                                                      |
| Cinémas       | Ajouter, modifier, supprimer, restaurer et importer des cinémas depuis un fichier CSV                                          |
| Films         | Ajouter, modifier, supprimer, restaurer et associer les films à des cinémas. Rechercher et importer des films depuis TMDB      |
| Séances       | Créer, modifier, consulter les séances archivées et supprimer des séances individuellement, par sélection ou selon les filtres |
| Programmation | Importer les films à l'affiche depuis TMDB et générer des séances fictives sur sept jours                                      |

> Les principales listes d'administration doivent proposer des outils de recherche, de tri, de filtrage et de pagination adaptés à chaque domaine

## 4. Principales règles de gestion

Ces règles garantissent le bon fonctionnement de l'application et protègent les données des utilisateurs.

### Comptes utilisateurs

Le nom d'utilisateur et l'adresse email doivent être uniques. L'inscription publique crée uniquement un compte utilisateur standard. Les fonctionnalités d'administration sont réservées aux comptes administrateurs.

### Villes, cinémas et films

- Un cinéma peut être associé à une ville ; la suppression d'une ville ne doit pas entraîner la disparition de ses cinémas.
- Un cinéma peut proposer plusieurs films et un film peut être programmé dans plusieurs cinémas.
- La suppression d'un film ou d'un cinéma doit le retirer du catalogue public tout en conservant ses données et l'historique des réservations.
- Leur restauration doit être explicite et ne doit pas réactiver automatiquement les séances désactivées

### Séances

- Chaque séance concerne un film et un cinéma, à une date et une heure données, avec un tarif et un nombre de places disponibles.
- Un même film ne peut pas être programmé deux fois au même horaire dans le même cinéma
- Les séances passées ou désactivées ne sont pas réservables. Les séances passées sont archivées lors de la mise à jour de leur statut
- Lorsqu'une séance possède des réservations, son film, son cinéma, sa date, son tarif et son nombre de places ne peuvent plus être modifiés par l'administration. Sa suppression est également interdite, y compris lors d'une suppression groupée.

### Réservations

- Une réservation est accessible uniquement à un utilisateur connecté, pour une séance disponible
- Le nombre de places demandé doit être positif et ne pas dépasser les places restantes. Une même place ne peut pas être attribuée deux fois, même lors de demandes simultanées.
- Les places réservées sont déduites des places disponibles. En cas de refus, les données doivent rester inchangées
- Les réservations supplémentaires compatibles sont regroupées après confirmation. Le prix unitaire enregistré lors de la réservation doit être conservé
- Un utilisateur ne peut consulter que ses propres réservations

### Imports et génération

Les imports doivent éviter les doublons et ne jamais restaurer automatiquement un film ou un cinéma supprimé. Les lignes CSV invalides sont ignorées et un bilan de l'import est présenté.

La génération crée des séances fictives pour les cinémas actifs éligibles. Elle respecte les associations déjà définies, un film actif sans cinéma associé est rattaché aux cinémas actifs. Les créneaux déjà existants, même désactivés, ne sont pas recréés.

## 5. Exigences de qualité

L'application doit offrir une navigation claire et des formulaires compréhensibles, avec des confirmations pour les opérations sensibles et des messages adaptés en cas d'erreur.

| Exigence         | Résultat attendu                                                                                                                                                   |
|------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Sécurité         | Les accès sont contrôlés selon le rôle. Les mots de passe sont hachés et les clés d'API et mots de passe de base de données ne figurent pas en clair dans le dépôt |
| Fiabilité        | Les réservations et les opérations d'administration préservent la cohérence des données, y compris dans les scénarios concurrents testés                           |
| Persistance      | Les données sont conservées lors du redémarrage ou de la recréation du conteneur de développement, tant que son volume est conservé                                |
| Disponibilité    | L'accueil reste consultable si TMDB est temporairement indisponible, même sans ses listes de films                                                                 |
| Maintenabilité   | Le projet est organisé, documenté et accompagné de tests automatisés                                                                                               |
| Reproductibilité | L'installation et les tests sont documentés (les bases de test restent indépendantes de la base de développement)                                                  |

## 6. Environnement technique

Distopia est une application web Java utilisant une architecture MVC multicouche. Les pages sont générées côté serveur avec Thymeleaf. La base de données MariaDB fonctionne sous Docker Compose, tandis que l'application est exécutée sur la machine de développement.

| Technologie        | Version ou outil retenu                                          |
|--------------------|------------------------------------------------------------------|
| Langage            | Java 17                                                          |
| Framework          | Spring Boot 3.5.14, Spring MVC, Spring Security, Spring Data JPA |
| Interface          | Thymeleaf, HTML, CSS, JavaScript et Bootstrap                    |
| Base de données    | MariaDB 11.4 (image Docker)                                      |
| Compilation        | Maven 3.9.14                                                     |
| Données externes   | API TMDB et fichier CSV local                                    |
| Tests              | JUnit 5, Mockito, H2, MariaDB et Selenium 4.27.0                 |
| Couverture de code | JaCoCo 0.8.11                                                    |
| Outils             | IntelliJ IDEA, Git, GitHub et Docker Compose                     |

Les versions effectives des bibliothèques, les détails d'architecture, les configurations et les procédures d'installation seront développés dans les spécifications techniques et le README. Le projet utilise deux environnements MariaDB distincts, l'un pour le développement et l'autre pour les tests d'intégration.

## 7. Périmètre et limites

Le projet couvre la consultation, la gestion des cinémas et de leur programmation ainsi que la réservation de places fictives. Il ne comprend pas le paiement en ligne, l'émission de billets, la sélection de fauteuils ni l'annulation des réservations par un utilisateur.

Les horaires générés ne correspondent pas aux programmations réelles des cinémas. Les contenus issus de TMDB dépendent de la disponibilité du service externe. Les éléments illustratifs de l'interface, tels que la newsletter et les liens légaux non fonctionnels, ne constituent pas des fonctionnalités livrées.

Aucun budget, délai contractuel ni objectif de disponibilité commerciale n'a été fixé. La mise en production commerciale n'entre pas dans le périmètre de l'évaluation.

## 8. Validation du projet et livrables

### 8.1. Critères d'acceptation

La recette finale doit permettre de vérifier les principaux parcours suivants :

| Scénario                                                 | Résultat attendu                                                                                        |
|----------------------------------------------------------|---------------------------------------------------------------------------------------------------------|
| Rechercher un cinéma et consulter ses films et séances   | Les résultats correspondent à la recherche et seules les séances éligibles sont proposées               |
| Créer un compte, se connecter et se déconnecter          | Les accès correspondent au profil de l'utilisateur et les comptes dupliqués sont refusés                |
| Réserver des places disponibles, puis en ajouter         | Les réservations sont enregistrées correctement et les places restantes sont mises à jour               |
| Réserver une séance complète ou indisponible             | La demande est refusée sans modification des données                                                    |
| Réserver simultanément la dernière place                 | Une seule demande est acceptée                                                                          |
| Gérer une ville, un cinéma ou un film                    | Les informations sont modifiables et les suppressions respectent les règles de conservation des données |
| Modifier ou supprimer une séance réservée                | L'opération interdite est refusée et les réservations sont conservées                                   |
| Importer des cinémas ou des films et générer des séances | Les données admissibles sont ajoutées sans doublons ni restauration implicite                           |
| Recréer le conteneur MariaDB                             | Les données de développement sont conservées                                                            |

> Les tests automatisés et la vérification manuelle de ces parcours permettront de confirmer la conformité du projet. Les résultats de la **certification finale** seront présentés dans un rapport distinct.

### 8.2. Livrables attendus

Le dossier projet comprendra :

- Le présent cahier des charges et les spécifications techniques détaillées
- Le modèle de données (MCD et MLD)
- Les diagrammes UML de cas d'utilisation, de classes et de séquence
- Les diagrammes d'architecture, les maquettes et les captures d'écran
- Le code source, les configurations Docker et les tests automatisés
- Le Readme contenant les instructions d'installation et d'utilisation
- Les résultats de la recette et les preuves de qualité du projet
