-- ============================================================================
-- Distopia - Script de création du schéma (DDL) - MariaDB 11.4
-- Dérivé du MLD : docs/08-Data-Model/MLD.puml
-- Note: sur base vide uniquement !
-- ============================================================================


-- ----------------------------------------------------------------------------
-- town : ville
-- ----------------------------------------------------------------------------
CREATE TABLE town ( id BIGINT NOT NULL AUTO_INCREMENT,name VARCHAR(100) NOT NULL, PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- cinema : cinéma (suppression logique via deleted)
-- Une ville supprimée ne supprime pas ses cinémas : town_id passe à NULL
-- ----------------------------------------------------------------------------
CREATE TABLE cinema (   id         BIGINT       NOT NULL AUTO_INCREMENT,
                        name       VARCHAR(120) NOT NULL,
                        address    VARCHAR(255) NOT NULL,
                        website    VARCHAR(255),
                        latitude   DOUBLE,
                        longitude  DOUBLE,
                        image_url  VARCHAR(500),
                        department VARCHAR(3),
                        deleted    BOOLEAN      NOT NULL DEFAULT FALSE,
                        town_id    BIGINT,
                        PRIMARY KEY (id),
                        CONSTRAINT uk_cinema_name_address UNIQUE (name, address),
                        CONSTRAINT fk_cinema_town FOREIGN KEY (town_id)
                            REFERENCES town (id) ON DELETE SET NULL,
                        CONSTRAINT ck_cinema_latitude  CHECK (latitude  BETWEEN -90  AND 90),
                        CONSTRAINT ck_cinema_longitude CHECK (longitude BETWEEN -180 AND 180)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- movie : film (suppression logique via deleted)
-- tmdb_id est unique mais facultatif (films ajoutés manuellement)
-- ----------------------------------------------------------------------------
CREATE TABLE movie (   id           BIGINT       NOT NULL AUTO_INCREMENT,
                       tmdb_id      BIGINT,
                       title        VARCHAR(150) NOT NULL,
                       description  TEXT,
                       duration     INT          NOT NULL DEFAULT 0,
                       genre        VARCHAR(80),
                       image_url    VARCHAR(255),
                       trailer_url  VARCHAR(255),
                       release_date DATE,
                       deleted      BOOLEAN      NOT NULL DEFAULT FALSE,
                       PRIMARY KEY (id),
                       CONSTRAINT uk_movie_tmdb_id UNIQUE (tmdb_id),
                       CONSTRAINT ck_movie_duration CHECK (duration BETWEEN 0 AND 600)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- cinema_movie : association « le cinéma propose le film » (N-N)
-- ----------------------------------------------------------------------------
CREATE TABLE cinema_movie (   cinema_id BIGINT NOT NULL,
                              movie_id  BIGINT NOT NULL,
                              PRIMARY KEY (cinema_id, movie_id),
                              CONSTRAINT fk_cinema_movie_cinema FOREIGN KEY (cinema_id)
                                  REFERENCES cinema (id) ON DELETE RESTRICT,
                              CONSTRAINT fk_cinema_movie_movie FOREIGN KEY (movie_id)
                                  REFERENCES movie (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- seance : séance d'un film dans un cinéma
-- - un même film ne peut pas être programmé deux fois au même horaire
--   dans le même cinéma (uk_seance_movie_cinema_datetime)
-- - le couple (cinéma, film) doit exister dans cinema_movie
-- - active = FALSE : séance désactivée ou archivée (non réservable)
-- ----------------------------------------------------------------------------
CREATE TABLE seance (   id              BIGINT        NOT NULL AUTO_INCREMENT,
                        date_time       DATETIME(6)   NOT NULL,
                        available_seats INT           NOT NULL,
                        price           DECIMAL(10,2) NOT NULL,
                        active          BOOLEAN       NOT NULL DEFAULT TRUE,
                        movie_id        BIGINT        NOT NULL,
                        cinema_id       BIGINT        NOT NULL,
                        PRIMARY KEY (id),
                        CONSTRAINT uk_seance_movie_cinema_datetime UNIQUE (movie_id, cinema_id, date_time),
                        CONSTRAINT fk_seance_cinema_movie FOREIGN KEY (cinema_id, movie_id)
                            REFERENCES cinema_movie (cinema_id, movie_id) ON DELETE RESTRICT,
                        CONSTRAINT ck_seance_available_seats CHECK (available_seats BETWEEN 0 AND 500),
                        CONSTRAINT ck_seance_price CHECK (price > 0),
                        INDEX idx_seance_active_date_time (active, date_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- users : comptes utilisateurs
-- Le mot de passe est stocké haché (BCrypt, 60 caractères).
-- ----------------------------------------------------------------------------
CREATE TABLE users (   id       BIGINT       NOT NULL AUTO_INCREMENT,
                       username VARCHAR(50)  NOT NULL,
                       email    VARCHAR(120) NOT NULL,
                       password VARCHAR(255) NOT NULL,
                       role     VARCHAR(20)  NOT NULL DEFAULT 'USER',
                       PRIMARY KEY (id),
                       CONSTRAINT uk_users_username UNIQUE (username),
                       CONSTRAINT uk_users_email    UNIQUE (email),
                       CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;


-- ----------------------------------------------------------------------------
-- reservation : réservation d'un utilisateur pour une séance
-- - une seule ligne par couple (utilisateur, séance) : les places
--   supplémentaires sont ajoutées à la quantité existante
-- - unit_price_at_booking conserve le prix au moment de la réservation
-- ----------------------------------------------------------------------------
CREATE TABLE reservation (   id                    BIGINT        NOT NULL AUTO_INCREMENT,
                             reserved_at           DATETIME(6)   NOT NULL,
                             quantity              INT           NOT NULL,
                             unit_price_at_booking DECIMAL(10,2) NOT NULL,
                             user_id               BIGINT        NOT NULL,
                             seance_id             BIGINT        NOT NULL,
                             PRIMARY KEY (id),
                             CONSTRAINT uk_reservation_user_seance UNIQUE (user_id, seance_id),
                             CONSTRAINT fk_reservation_user FOREIGN KEY (user_id)
                                 REFERENCES users (id) ON DELETE RESTRICT,
                             CONSTRAINT fk_reservation_seance FOREIGN KEY (seance_id)
                                 REFERENCES seance (id) ON DELETE RESTRICT,
                             CONSTRAINT ck_reservation_quantity CHECK (quantity >= 1),
                             CONSTRAINT ck_reservation_unit_price CHECK (unit_price_at_booking > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;