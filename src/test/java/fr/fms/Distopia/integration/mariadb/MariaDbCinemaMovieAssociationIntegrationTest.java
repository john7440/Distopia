package fr.fms.Distopia.integration.mariadb;

import fr.fms.Distopia.dao.CinemaRepository;
import fr.fms.Distopia.dao.MovieRepository;
import fr.fms.Distopia.dao.SeanceRepository;
import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Movie;
import fr.fms.Distopia.entities.Seance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


/**
 * Verifies the movie/cinema association rules enforced by the MariaDB schema
 */
@DataJpaTest
@ActiveProfiles("mariadb-test")
@TestPropertySource(locations = "classpath:application-mariadb-test.properties")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfSystemProperty(named = "distopia.mariadb.tests", matches = "true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MariaDbCinemaMovieAssociationIntegrationTest {

    @Autowired
    private MovieRepository movieRepository;
    @Autowired
    private CinemaRepository cinemaRepository;
    @Autowired
    private SeanceRepository seanceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @DisplayName("MariaDB - rejects a screening for a movie the cinema does not offer")
    void screenings_ShouldRejectMovieNotOfferedByCinema() {
        Movie movie = movieRepository.saveAndFlush(newMovie("Not offered movie"));
        Cinema cinema = cinemaRepository.saveAndFlush(newCinema("Cinema without movies"));

        assertThatThrownBy(() -> seanceRepository.saveAndFlush(newSeance(movie, cinema)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("MariaDB - removing one movie from a cinema keeps its other associations")
    void associations_ShouldOnlyDeleteTheRemovedRow() {
        Movie removedMovie = movieRepository.saveAndFlush(newMovie("Removed movie"));
        Movie screenedMovie = movieRepository.saveAndFlush(newMovie("Screened movie"));

        Cinema cinema = newCinema("Association cinema");
        cinema.getMovies().add(removedMovie);
        cinema.getMovies().add(screenedMovie);
        Cinema savedCinema = cinemaRepository.saveAndFlush(cinema);

        seanceRepository.saveAndFlush(newSeance(screenedMovie, savedCinema));

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Cinema managed = cinemaRepository.findById(savedCinema.getId()).orElseThrow();
            managed.getMovies().removeIf(movie -> movie.getId().equals(removedMovie.getId()));
        });

        Long remaining = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM cinema_movie WHERE cinema_id = ?", Long.class, savedCinema.getId());

        assertThat(remaining).isEqualTo(1L);
    }

    private Movie newMovie(String title) {
        Movie movie = new Movie();
        movie.setTitle(title);
        return movie;
    }

    private Cinema newCinema(String name) {
        Cinema cinema = new Cinema();
        cinema.setName(name);
        cinema.setAddress("1 rue du test");
        return cinema;
    }

    private Seance newSeance(Movie movie, Cinema cinema) {
        Seance seance = new Seance();
        seance.setMovie(movie);
        seance.setCinema(cinema);
        seance.setDateTime(LocalDateTime.now().plusDays(2));
        seance.setAvailableSeats(100);
        seance.setPrice(new BigDecimal("9.50"));
        return seance;
    }
}