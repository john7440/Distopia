package fr.fms.Distopia.dao;

import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Movie;
import fr.fms.Distopia.entities.Seance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for public screening queries
 *
 * <p>Uses H2 to verify screening visibility against the persisted movie and cinema lifecycle states</p>
 */
@DataJpaTest
@ActiveProfiles("test")
class SeanceRepositoryIntegrationTest {

    @Autowired
    private SeanceRepository seanceRepository;

    @Autowired
    private MovieRepository movieRepository;
    @Autowired
    private CinemaRepository cinemaRepository;

    @Test
    @DisplayName("public screening queries exclude deleted cinemas")
    void publicQueries_ShouldExcludeDeletedCinema() {

        Movie movie = new Movie();
        movie.setTitle("Film de test");
        movie = movieRepository.saveAndFlush(movie);

        Cinema cinema = new Cinema();
        cinema.setName("Cinéma supprimé");
        cinema.setAddress("1 rue du test");
        cinema.setDeleted(true);
        cinema = cinemaRepository.saveAndFlush(cinema);

        Seance seance = new Seance();
        seance.setMovie(movie);
        seance.setCinema(cinema);
        seance.setDateTime(LocalDateTime.now().plusDays(2));
        seance.setAvailableSeats(80);
        seance.setPrice(new BigDecimal("9.50"));
        seance.setActive(true);

        seanceRepository.saveAndFlush(seance);

        assertThat(seanceRepository.findUpcomingSeancesByMovie(movie.getId(), PageRequest.of(0, 10)).getContent()).isEmpty();
        assertThat(seanceRepository.findUpcomingActiveByMovieAndCinema(movie.getId(), cinema.getId(), LocalDateTime.now())).isEmpty();
    }

    @Test
    @DisplayName("findTmdbIdsWithBookableSeances returns only movies with an upcoming active seance with available seats")
    void findTmdbIdsWithBookableSeances_ShouldReturnOnlyBookableMovies() {
        Cinema openCinema = saveCinema("Cinéma ouvert", false);
        Cinema deletedCinema = saveCinema("Cinéma supprimé", true);

        Movie bookable = saveMovie(100L, false);
        Movie past = saveMovie(200L, false);
        Movie soldOut = saveMovie(300L, false);
        Movie inactive = saveMovie(400L, false);
        Movie inDeletedCinema = saveMovie(500L, false);
        Movie deletedMovie = saveMovie(600L, true);

        saveSeance(bookable, openCinema, LocalDateTime.now().plusDays(2), 50, true);
        saveSeance(past, openCinema, LocalDateTime.now().minusDays(2), 50, true);
        saveSeance(soldOut, openCinema, LocalDateTime.now().plusDays(2), 0, true);
        saveSeance(inactive, openCinema, LocalDateTime.now().plusDays(2), 50, false);
        saveSeance(inDeletedCinema, deletedCinema, LocalDateTime.now().plusDays(2), 50, true);
        saveSeance(deletedMovie, openCinema, LocalDateTime.now().plusDays(2), 50, true);

        assertThat(seanceRepository.findTmdbIdsWithBookableSeances(List.of(100L, 200L, 300L, 400L, 500L, 600L, 999L)))
                .containsExactly(100L);
    }

    private Movie saveMovie(Long tmdbId, boolean deleted) {
        Movie movie = new Movie();
        movie.setTitle("Film " + tmdbId);
        movie.setTmdbId(tmdbId);
        movie.setDeleted(deleted);
        return movieRepository.saveAndFlush(movie);
    }

    private Cinema saveCinema(String name, boolean deleted) {
        Cinema cinema = new Cinema();
        cinema.setName(name);
        cinema.setAddress("1 rue du test");
        cinema.setDeleted(deleted);
        return cinemaRepository.saveAndFlush(cinema);
    }

    private void saveSeance(Movie movie, Cinema cinema, LocalDateTime dateTime, int availableSeats, boolean active) {
        Seance seance = new Seance();
        seance.setMovie(movie);
        seance.setCinema(cinema);
        seance.setDateTime(dateTime);
        seance.setAvailableSeats(availableSeats);
        seance.setPrice(new BigDecimal("9.50"));
        seance.setActive(active);
        seanceRepository.saveAndFlush(seance);
    }
}
