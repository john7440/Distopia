package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.CinemaRepository;
import fr.fms.Distopia.dao.MovieRepository;
import fr.fms.Distopia.dao.SeanceRepository;
import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Movie;
import fr.fms.Distopia.entities.Seance;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MovieServiceTest {

    @Mock
    private MovieRepository movieRepository;
    @Mock
    private CinemaRepository cinemaRepository;
    @Mock
    private SeanceRepository seanceRepository;
    @Mock
    private SeanceService seanceService;
    @InjectMocks
    private MovieService movieService;

    private Movie movie;
    private Cinema cinema;
    private Seance seance;

    private final LocalDate date =  LocalDate.parse("2026-05-01");

    @BeforeEach
    void setUp() {
        cinema = new Cinema();
        cinema.setId(1L);
        cinema.setName("Cinema Test");

        seance = new Seance();
        seance.setId(1L);
        seance.setAvailableSeats(100);

        movie = new Movie();
        movie.setId(1L);
        movie.setTitle("Movie Test");
        movie.setDeleted(false);
        movie.setSeances(new ArrayList<>(List.of(seance)));
        movie.setCinemas(new LinkedHashSet<>(List.of(cinema)));
        movie.setReleaseDate(date);
    }

    //--------test du findById()-------------------------
    @Test
    @DisplayName("findByID() - calls findById() Repository")
    void findByID_ShouldCallFindByIdRepository() {
        movieService.findById(1L);

        verify(movieRepository).findById(1L);
    }

    //--------test du getAll()-------------------------
    @Test
    @DisplayName("getAll() - calls findAll() Repository")
    void getAll_ShouldCallFindAllRepository() {
        movieService.getAll();

        verify(movieRepository).findAll();
    }

    // -------- getAllActive() -------------------------
    @Test
    @DisplayName("getAllActive() - calls findByDeletedFalse with default title sort")
    void getAllActive_ShouldCallRepositoryWithDefaultSort() {
        when(movieRepository.findByDeletedFalse(Sort.by("title")))
                .thenReturn(List.of(movie));

        List<Movie> result = movieService.getAllActive();

        assertThat(result).containsOnly(movie);
        verify(movieRepository).findByDeletedFalse(Sort.by("title"));
    }

    @Test
    @DisplayName("getAllActive(Sort) - forwards Sort to repository")
    void getAllActive_WithSort_ShouldForwardSortToRepository() {
        Sort sort = Sort.by(Sort.Direction.DESC, "releaseDate");
        when(movieRepository.findByDeletedFalse(sort)).thenReturn(List.of(movie));

        List<Movie> result = movieService.getAllActive(sort);

        assertThat(result).containsOnly(movie);
        verify(movieRepository).findByDeletedFalse(sort);
    }

    //------------------tests du softDelete() ----------------------------------

    @Test
    @DisplayName("softDelete() - disables screenings without losing available seats")
    void softDelete_shouldPreserveAvailableSeats() {
        seance.setAvailableSeats(100);
        seance.setActive(true);

        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));

        movieService.softDelete(1L);

        assertThat(movie.isDeleted()).isTrue();
        assertThat(seance.isActive()).isFalse();
        assertThat(seance.getAvailableSeats()).isEqualTo(100);

        verify(seanceRepository).saveAll(movie.getSeances());
        verify(movieRepository).save(movie);
    }


    @Test
    @DisplayName("softDelete() - does nothing when movie id not found")
    void softDelete_shouldDoNothingWhenMovieIdNotFound(){
        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        movieService.softDelete(99L);

        verify(movieRepository, never()).save(any());
        verify(seanceRepository,never()).saveAll(any());
    }

    //-------------------tests for save()-------------------------------------------
    @Test
    @DisplayName("save() - creates a new movie when id is null")
    void save_shouldCreateNewMovie_whenIdIsNull() {
        when(cinemaRepository.findById(1L)).thenReturn(Optional.of(cinema));
        when(movieRepository.save(any(Movie.class))).thenAnswer(inv -> inv.getArgument(0));

        Movie result = movieService.save(null,null, "Interstellar", "A space movie",
                169, "Sci-Fi", "url.jpg", "trailer.mp4", List.of(1L),date);

        assertThat(result.getTitle()).isEqualTo("Interstellar");
        assertThat(result.getReleaseDate()).isEqualTo(date);
        assertThat(result.getCinemas()).contains(cinema);
        verify(movieRepository).save(any(Movie.class));
    }

    @Test
    @DisplayName("save() - updates existing movie and resets cinema associations")
    void save_shouldUpdateExistingMovieAndResetCinemas_whenIdExists() {
        Cinema newCinema = new Cinema();
        newCinema.setId(2L);

        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));
        when(cinemaRepository.findById(2L)).thenReturn(Optional.of(newCinema));
        when(movieRepository.save(any(Movie.class))).thenAnswer(inv -> inv.getArgument(0));

        Movie result = movieService.save(1L, null,"Inception V2", "Updated", 148, "Thriller",
                "new.jpg", "new_trailer.mp4", List.of(2L),date);

        assertThat(result.getTitle()).isEqualTo("Inception V2");
        assertThat(result.getCinemas()).containsOnly(newCinema);
        assertThat(result.getCinemas()).doesNotContain(cinema);
    }

    @Test
    @DisplayName("save() - rejects update when movie does not exist")
    void save_ShouldRejectUpdateWhenMovieDoesNotExist() {
        LocalDate releaseDate = LocalDate.of(2026, 6, 5);

        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.save(99L, null, "Film fantôme", "Description du film",
                120, "Drame", null, null, null, releaseDate)).isInstanceOf(NoSuchElementException.class);

        verify(movieRepository, never()).save(any(Movie.class));
        verifyNoInteractions(cinemaRepository);
    }

    @Test
    @DisplayName("save() - links movie to cinemas when cinemaIds are provided")
    void save_ShouldLinkMovieToCinemasWhenCinemaIdsProvided() {
        Cinema cinema1 = new Cinema();
        cinema1.setId(1L);

        Cinema cinema2 = new Cinema();
        cinema2.setId(2L);

        when(cinemaRepository.findById(1L)).thenReturn(Optional.of(cinema1));
        when(cinemaRepository.findById(2L)).thenReturn(Optional.of(cinema2));
        when(movieRepository.save(any(Movie.class))).thenAnswer(inv -> inv.getArgument(0));

        Movie result = movieService.save(null, 100L, "Interstellar", "desc", 169,
                "Sci-Fi", "/img.jpg", "/trailer", List.of(1L, 2L), LocalDate.now());

        assertThat(result.getCinemas()).containsExactly(cinema1, cinema2);
        verify(cinemaRepository).findById(1L);
        verify(cinemaRepository).findById(2L);
    }

    @Test
    @DisplayName("save() - adds movie to cinema movie collections")
    void save_ShouldAddMovieToCinemaMovieCollections() {
        when(cinemaRepository.findById(1L)).thenReturn(Optional.of(cinema));
        when(movieRepository.save(any(Movie.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Movie result = movieService.save(null, 100L, "Interstellar", "desc", 150,
                "Sci-Fi", "/img.jpg", "/trailer", List.of(1L), LocalDate.now());

        assertThat(cinema.getMovies()).contains(result);
        assertThat(result.getCinemas()).contains(cinema);
    }

    @Test
    @DisplayName("save() - rejects unknown cinema without modifying movie")
    void save_ShouldRejectUnknownCinemaWithoutModifyingMovie() {
        List<Long> requestedCinemaIds = List.of(99L);
        cinema.getMovies().add(movie);

        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));
        when(cinemaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.save(1L, null, "Film modifié", "Nouvelle description",
                130, "Drame", "nouvelle-image.jpg", "nouveau-trailer.mp4", requestedCinemaIds,date
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cinéma");

        assertThat(movie.getTitle()).isEqualTo("Movie Test");
        assertThat(movie.getCinemas()).containsExactly(cinema);
        assertThat(cinema.getMovies()).contains(movie);

        verify(movieRepository, never()).save(any(Movie.class));
    }

    @Test
    @DisplayName("save() - rejects deleted cinema without modifying movie")
    void save_ShouldRejectDeletedCinemaWithoutModifyingMovie() {
        Cinema deletedCinema = new Cinema();
        deletedCinema.setId(99L);
        deletedCinema.setDeleted(true);

        List<Long> requestedCinemaIds = List.of(99L);

        cinema.getMovies().add(movie);

        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));
        when(cinemaRepository.findById(99L)).thenReturn(Optional.of(deletedCinema));

        assertThatThrownBy(() -> movieService.save(1L, null, "Film modifié", "Nouvelle description",
                130, "Drame", "nouvelle-image.jpg", "nouveau-trailer.mp4", requestedCinemaIds, date
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cinéma");

        assertThat(movie.getTitle()).isEqualTo("Movie Test");
        assertThat(movie.getCinemas()).containsExactly(cinema);
        assertThat(cinema.getMovies()).contains(movie);
        assertThat(deletedCinema.getMovies()).isEmpty();

        verify(movieRepository, never()).save(any(Movie.class));
    }

    @Test
    @DisplayName("save() - clears previous cinema associations before adding new ones")
    void save_ShouldClearPreviousCinemaAssociationsBeforeAddingNewOnes() {
        Cinema oldCinema = new Cinema();
        oldCinema.setId(1L);

        Cinema newCinema = new Cinema();
        newCinema.setId(2L);

        Movie existingMovie = new Movie();
        existingMovie.setId(1L);
        existingMovie.getCinemas().add(oldCinema);

        oldCinema.getMovies().add(existingMovie);

        when(movieRepository.findById(1L)).thenReturn(Optional.of(existingMovie));
        when(cinemaRepository.findById(2L)).thenReturn(Optional.of(newCinema));
        when(movieRepository.save(any(Movie.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Movie result = movieService.save(1L, 100L, "Updated", "desc", 130,
                "Drama", "/img.jpg", "/trailer", List.of(2L), LocalDate.now());

        assertThat(result.getCinemas()).containsExactly(newCinema);
        assertThat(oldCinema.getMovies()).doesNotContain(existingMovie);
    }

    @Test
    @DisplayName("save() - creates manual movie without TMDB id")
    void save_ShouldCreateManualMovieWithoutTmdbId() {
        when(movieRepository.save(any(Movie.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Movie result = movieService.save(
                null,
                null,
                "Film manuel",
                "Description manuelle",
                120,
                "Drame",
                "https://example.com/poster.jpg",
                "https://example.com/trailer",
                null,
                LocalDate.of(2026, 6, 5)
        );

        assertThat(result.getTitle()).isEqualTo("Film manuel");
        assertThat(result.getTmdbId()).isNull();
        assertThat(result.isDeleted()).isFalse();
        assertThat(result.getDuration()).isEqualTo(120);
        assertThat(result.getGenre()).isEqualTo("Drame");
        assertThat(result.getReleaseDate()).isEqualTo(LocalDate.of(2026, 6, 5));
        verify(movieRepository).save(any(Movie.class));
    }


    @Test
    @DisplayName("save() - preserves deleted status when editing a soft-deleted movie")
    void save_shouldPreserveDeletedStatusWhenUpdating() {
        movie.setDeleted(true);

        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));
        when(movieRepository.save(any(Movie.class))).thenAnswer(inv -> inv.getArgument(0));

        Movie result = movieService.save(1L, null, "Updated Movie", "Updated description",
                120, "Drama", null, null, null, date);

        assertThat(result.isDeleted()).isTrue();
        assertThat(result.getTitle()).isEqualTo("Updated Movie");

        verify(movieRepository).save(movie);
    }


    @Test
    @DisplayName("save() - creates new movies as active")
    void save_shouldCreateNewMovieAsActive() {
        when(movieRepository.save(any(Movie.class))).thenAnswer(inv -> inv.getArgument(0));

        Movie result = movieService.save(null, null, "New Movie", "Description",
                110, "Drama", null, null, null, date);

        assertThat(result.isDeleted()).isFalse();
        assertThat(result.getTitle()).isEqualTo("New Movie");

        verify(movieRepository).save(any(Movie.class));
    }

    @Test
    @DisplayName("save() - refuses to remove a cinema association when the movie has screenings there")
    void save_ShouldRefuseRemovingCinemaAssociationWithExistingSeances() {
        Cinema otherCinema = new Cinema();
        otherCinema.setId(2L);

        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));
        when(cinemaRepository.findById(2L)).thenReturn(Optional.of(otherCinema));
        when(seanceRepository.existsByMovieIdAndCinemaId(1L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> movieService.save(1L, null, "Modified title", "desc", 148, "Thriller",
                "img.jpg", "trailer", List.of(2L), date))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cinema Test");

        assertThat(movie.getTitle()).isEqualTo("Movie Test");
        assertThat(movie.getCinemas()).containsExactly(cinema);
        verify(movieRepository, never()).save(any(Movie.class));
    }

    @Test
    @DisplayName("save() - keeps the association with a soft-deleted cinema")
    void save_ShouldKeepAssociationWithSoftDeletedCinema() {
        cinema.setDeleted(true);
        cinema.getMovies().add(movie);

        Cinema activeCinema = new Cinema();
        activeCinema.setId(2L);

        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));
        when(cinemaRepository.findById(2L)).thenReturn(Optional.of(activeCinema));
        when(movieRepository.save(any(Movie.class))).thenAnswer(inv -> inv.getArgument(0));

        Movie result = movieService.save(1L, null, "Movie Test", "desc", 148, "Thriller",
                "img.jpg", "trailer", List.of(2L), date);

        assertThat(result.getCinemas()).containsExactlyInAnyOrder(cinema, activeCinema);
        assertThat(cinema.getMovies()).contains(movie);
        verifyNoInteractions(seanceRepository);
    }

    //------------------tests for searchAdmin() ---------------------------
    @Test
    @DisplayName("searchAdmin() - returns paged movies sorted ascending")
    void searchAdmin_ShouldReturnPagedMoviesSortedAscending() {
        Page<Movie> page = new PageImpl<>(List.of(movie));

        when(movieRepository.searchAdmin(eq("batman"), eq(false),
                any(Pageable.class))).thenReturn(page);

        Page<Movie> result = movieService.searchAdmin("batman", false, "title",
                        "asc", 0);

        assertThat(result.getContent()).containsExactly(movie);
        verify(movieRepository).searchAdmin(eq("batman"), eq(false), any(Pageable.class));
    }

    @Test
    @DisplayName("searchAdmin() - returns paged movies sorted descending")
    void searchAdmin_ShouldReturnPagedMoviesSortedDescending() {
        Page<Movie> page = new PageImpl<>(List.of(movie));

        when(movieRepository.searchAdmin(eq("dune"), eq(true), any(Pageable.class)))
                .thenReturn(page);

        Page<Movie> result = movieService.searchAdmin("dune", true,"releaseDate",
                "desc", 1);

        assertThat(result.getContent()).containsExactly(movie);
        verify(movieRepository).searchAdmin(eq("dune"), eq(true), any(Pageable.class));
    }

    //------------------tests for getById() ---------------------------
    @Test
    @DisplayName("getById() - returns movie when movie exists")
    void getById_ShouldReturnMovieWhenMovieExists() {
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));

        Movie result = movieService.getById(1L);

        assertThat(result).isEqualTo(movie);
        verify(movieRepository).findById(1L);
    }

    @Test
    @DisplayName("getById() - returns null when movie does not exist")
    void getById_ShouldReturnNullWhenMovieDoesNotExist() {
        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        Movie result = movieService.getById(99L);

        assertThat(result).isNull();
        verify(movieRepository).findById(99L);
    }

    //------------------tests for findByTmdbId() ---------------------------
    @Test
    @DisplayName("findByTmdbId() - returns movie when tmdb id exists")
    void findByTmdbId_ShouldReturnMovieWhenTmdbIdExists() {
        when(movieRepository.findByTmdbId(550L)).thenReturn(Optional.of(movie));

        Optional<Movie> result = movieService.findByTmdbId(550L);

        assertThat(result).contains(movie);
        verify(movieRepository).findByTmdbId(550L);
    }

    @Test
    @DisplayName("findByTmdbId() - returns empty optional when tmdb id does not exist")
    void findByTmdbId_ShouldReturnEmptyOptionalWhenTmdbIdDoesNotExist() {
        when(movieRepository.findByTmdbId(999L))
                .thenReturn(Optional.empty());

        Optional<Movie> result =movieService.findByTmdbId(999L);

        assertThat(result).isEmpty();
        verify(movieRepository).findByTmdbId(999L);
    }

    @Test
    @DisplayName("getByCinemaWithUpcomingSeances() - returns movies with upcoming seances for cinema")
    void getByCinemaWithUpcomingSeances_ShouldReturnMoviesWithUpcomingSeancesForCinema() {
        Sort sort = Sort.by("title").ascending();

        movie.setId(1L);
        movie.setTitle("Inception");

        when(movieRepository.findMoviesWithUpcomingSeancesByCinemaId(1L, sort))
                .thenReturn(List.of(movie));

        //Note: we use a helper from seanceService here (the sync)
        List<Movie> result = movieService.getByCinemaWithUpcomingSeances(1L, sort);

        assertThat(result).containsExactly(movie);
        verify(movieRepository).findMoviesWithUpcomingSeancesByCinemaId(1L, sort);
    }


    @Test
    @DisplayName("restore() - restores movie without reactivating screenings")
    void restore_shouldRestoreMovieWithoutReactivatingSeances() {
        movie.setDeleted(true);
        seance.setActive(false);
        seance.setAvailableSeats(75);

        when(movieRepository.findById(1L))
                .thenReturn(Optional.of(movie));

        boolean restored = movieService.restore(1L);

        assertThat(restored).isTrue();
        assertThat(movie.isDeleted()).isFalse();
        assertThat(seance.isActive()).isFalse();
        assertThat(seance.getAvailableSeats()).isEqualTo(75);

        verify(movieRepository).save(movie);
        verifyNoInteractions(seanceRepository);
    }

    @Test
    @DisplayName("restore() - is idempotent for active movies")
    void restore_shouldDoNothingWhenMovieIsAlreadyActive() {
        movie.setDeleted(false);
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));

        boolean restored = movieService.restore(1L);

        assertThat(restored).isFalse();
        assertThat(movie.isDeleted()).isFalse();

        verify(movieRepository, never()).save(any(Movie.class));
        verifyNoInteractions(seanceRepository);
    }

    @Test
    @DisplayName("restore() - rejects unknown movies")
    void restore_shouldRejectUnknownMovie() {
        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.restore(99L)).isInstanceOf(NoSuchElementException.class);

        verify(movieRepository, never()).save(any(Movie.class));
        verifyNoInteractions(seanceRepository);
    }

}
