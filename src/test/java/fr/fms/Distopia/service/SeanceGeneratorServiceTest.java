package fr.fms.Distopia.service;

import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Movie;
import fr.fms.Distopia.entities.Seance;
import fr.fms.Distopia.tmdb.TmdbClient;
import fr.fms.Distopia.tmdb.dto.TmdbGenreDto;
import fr.fms.Distopia.tmdb.dto.TmdbMovieDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.client.RestClientException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


@ExtendWith(MockitoExtension.class)
class SeanceGeneratorServiceTest {
    @Mock
    private TmdbClient tmdbClient;
    @Mock
    private MovieService movieService;
    @Mock
    SeanceService seanceService;
    @Mock
    private CinemaService cinemaService;
    @InjectMocks
    private SeanceGeneratorService seanceGeneratorService;

    private Cinema cinema;
    private Movie movie;
    private TmdbMovieDto tmdbMovieDto;
    private TmdbMovieDto tmdbDetail;

    private static final LocalDateTime START_DATE = LocalDateTime.now().plusDays(1).withHour(0)
            .withMinute(0).withSecond(0).withNano(0);

    @BeforeEach
    void setUp() {
        cinema = new Cinema();
        cinema.setId(1L);
        cinema.setName("Cinema Test");

        movie = new Movie();
        movie.setId(1L);
        movie.setTitle("Inception");

        TmdbGenreDto genre =  new TmdbGenreDto();
        genre.setName("Sci-Fi");

        tmdbMovieDto = new TmdbMovieDto();
        tmdbMovieDto.setId(1L);
        tmdbMovieDto.setTitle("Inception");

        tmdbDetail = new TmdbMovieDto();
        tmdbDetail.setId(1L);
        tmdbDetail.setTitle("Inception");
        tmdbDetail.setOverview("Description Inception");
        tmdbDetail.setRuntime(148);
        tmdbDetail.setPosterPath("/inception.jpg");
        tmdbDetail.setGenres(List.of(genre));
    }

    //---------------tests for importAndGenerate()----------------------
    @Test
    @DisplayName("importAndGenerate() - returns error when no cinemas in database")
    void importAndGenerate_ShouldReturnsErrorWhenNoCinemasInDatabase() {
        when(cinemaService.getAll()).thenReturn(List.of());

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.errors()).isNotEmpty();
        assertThat(result.moviesImported()).isZero();
        assertThat(result.seancesCreated()).isZero();
    }

    @Test
    @DisplayName("importAndGenerate() - does not call TMBD when no cinemas in database")
    void importAndGenerate_ShouldNotCallTmdbWhenNoCinemas() {
        when(cinemaService.getAll()).thenReturn(List.of());

        seanceGeneratorService.importAndGenerate();

        verify(tmdbClient, never()).getNowPlaying();
    }

    @Test
    @DisplayName("importAndGenerate() - adds errors when TMDB returns no movies")
    void importAndGenerate_ShouldAddErrorsWhenNoMovies() {
        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(tmdbClient.getNowPlaying()).thenReturn(List.of());

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.errors()).isNotEmpty();
        assertThat(result.moviesImported()).isZero();
    }

    @Test
    @DisplayName("importAndGenerate() - imports new movies from TMDB")
    void importAndGenerate_ShouldImportNewMoviesFromTmdb() {
        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(tmdbClient.getNowPlaying()).thenReturn(List.of(tmdbMovieDto));
        when(tmdbClient.getDetail(1L)).thenReturn(tmdbDetail);
        when(tmdbClient.getTrailerUrl(1L)).thenReturn("https://youtube.com/emded/test");
        when(movieService.getAllActive()).thenReturn(List.of());
        when(movieService.save(any(), any(),any(), any(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(movie);

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.moviesImported()).isEqualTo(1);
        verify(movieService, atLeastOnce()).save(isNull(), any(),eq("Inception"), anyString(), eq(148),
                eq("Sci-Fi"), contains("/inception.jpg"), anyString(), any(), any());
    }

    @Test
    @DisplayName("importAndGenerate() - skips movie already existing in database")
    void importAndGenerate_ShouldSkipMovieAlreadyInDatabase() {
        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(tmdbClient.getNowPlaying()).thenReturn(List.of(tmdbMovieDto));
        when(tmdbClient.getDetail(1L)).thenReturn(tmdbDetail);
        when(movieService.getAllActive()).thenReturn(List.of(movie));

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.moviesImported()).isZero();
        verify(movieService, never()).save(isNull(), any(),anyString(), any(), anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("importAndGenerate() - adds error to list when detail fetch fails for a movie")
    void importAndGenerate_ShouldAddErrorToListWhenDetailFetchFails() {
        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(tmdbClient.getNowPlaying()).thenReturn(List.of(tmdbMovieDto));
        when(tmdbClient.getDetail(1L)).thenThrow(new RuntimeException("API timeout"));
        when(movieService.getAllActive()).thenReturn(List.of());

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.errors()).anyMatch(e -> e.contains("1"));
    }

    @Test
    @DisplayName("importAndGenerate() - returns no errors on full successful run")
    void importAndGenerate_ShouldReturnNoErrorsOnSuccess() {
        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(tmdbClient.getNowPlaying()).thenReturn(List.of(tmdbMovieDto));
        when(tmdbClient.getDetail(1L)).thenReturn(tmdbDetail);
        when(movieService.getAllActive()).thenReturn(List.of(movie));
        when(movieService.save(any(), any(),any(), any(), anyInt(), any(),any(), any(), any(), any()))
                .thenReturn(movie);
        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of());


        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.errors()).isEmpty();
        assertThat(result.hasErrors()).isFalse();
    }

    //-------------------tests for the trailer refresh of importAndGenerate()------------------
    private static final String FRENCH_TRAILER = "https://www.youtube.com/embed/fr123";

    /**
     * Prepares a run of importAndGenerate() where the TMDB movie "Inception" already exists locally
     * (linked to the only cinema), so that nothing is imported and only the trailer refresh is observable
     *
     * @param trailerUrl the trailer currently stored for the existing movie
     */
    private void prepareRunWithExistingMovie(String trailerUrl) {
        movie.setTmdbId(1L);
        movie.setTrailerUrl(trailerUrl);
        movie.setCinemas(Set.of(cinema));

        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(tmdbClient.getNowPlaying()).thenReturn(List.of(tmdbMovieDto));
        when(movieService.getAllActive()).thenReturn(List.of(movie));
        when(movieService.findByTmdbId(1L)).thenReturn(Optional.of(movie));
        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of());
    }

    @Test
    @DisplayName("importAndGenerate() - updates the trailer of an existing movie when tmdb returns a different one")
    void importAndGenerate_ShouldUpdateTrailerOfExistingMovieWhenTmdbReturnsDifferentOne() {
        prepareRunWithExistingMovie("https://www.youtube.com/embed/en456");
        when(tmdbClient.getTrailerUrl(1L)).thenReturn(FRENCH_TRAILER);

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.trailersUpdated()).isEqualTo(1);
        assertThat(result.moviesImported()).isZero();
        verify(movieService).save(eq(1L), eq(1L), eq("Inception"), any(), anyInt(), any(), any(),
                eq(FRENCH_TRAILER), isNull(), any());
    }

    @Test
    @DisplayName("importAndGenerate() - does not save the movie when its trailer is already up to date")
    void importAndGenerate_ShouldNotSaveMovieWhenTrailerIsAlreadyUpToDate() {
        prepareRunWithExistingMovie(FRENCH_TRAILER);
        when(tmdbClient.getTrailerUrl(1L)).thenReturn(FRENCH_TRAILER);

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.trailersUpdated()).isZero();
        verify(movieService, never()).save(any(), any(), any(), any(), anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("importAndGenerate() - keeps the current trailer when tmdb has no trailer")
    void importAndGenerate_ShouldKeepCurrentTrailerWhenTmdbHasNoTrailer() {
        prepareRunWithExistingMovie("https://www.youtube.com/embed/custom");
        when(tmdbClient.getTrailerUrl(1L)).thenReturn(null);

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.trailersUpdated()).isZero();
        verify(movieService, never()).save(any(), any(), any(), any(), anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("importAndGenerate() - keeps going without error when tmdb cannot be reached for a trailer")
    void importAndGenerate_ShouldKeepGoingWhenTmdbCannotBeReachedForTrailer() {
        prepareRunWithExistingMovie("https://www.youtube.com/embed/en456");
        when(tmdbClient.getTrailerUrl(1L)).thenThrow(new RestClientException("timeout"));

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.trailersUpdated()).isZero();
        assertThat(result.errors()).isEmpty();
        assertThat(result.seancesCreated()).isEqualTo(21);
        verify(movieService, never()).save(any(), any(), any(), any(), anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("importAndGenerate() - does not refresh the trailer of a movie that is not linked to tmdb")
    void importAndGenerate_ShouldNotRefreshTrailerOfMovieNotLinkedToTmdb() {
        prepareRunWithExistingMovie("https://www.youtube.com/embed/custom");
        movie.setTmdbId(null);

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.trailersUpdated()).isZero();
        verify(tmdbClient, never()).getTrailerUrl(any());
    }

    //-------------------tests for generateSeancesForMovieAndCinema()------------------
    @Test
    @DisplayName("generateSeancesForMovieAndCinema() - creates 21 seances when none exist (7 days x 3 slots)")
    void generateSeancesForMovieAndCinema_ShouldCreate21SeancesWhenNoneExist() {
        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class),
                any(LocalDateTime.class))).thenReturn(List.of());


        int count = seanceGeneratorService.generateSeancesForMovieAndCinema(movie,cinema,START_DATE);

        assertThat(count).isEqualTo(21);
        verify(seanceService, times(21)).save(isNull(), any(LocalDateTime.class), eq(150),
                any(BigDecimal.class), eq(1L),eq(1L));
    }

    @Test
    @DisplayName("generateSeancesForMovieAndCinema() - skips already existing seances")
    void generateSeancesForMovieAndCinema_ShouldSkipExistingSeances() {
        LocalDateTime existingDate = START_DATE.withHour(14).withMinute(0);
        Seance existingSeance = new Seance();
        existingSeance.setDateTime(existingDate);

        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of(existingSeance));

        int count = seanceGeneratorService.generateSeancesForMovieAndCinema(movie,cinema,START_DATE);

        assertThat(count).isEqualTo(20);
        verify(seanceService, times(20)).save(any(), any(), anyInt(), any(BigDecimal.class), anyLong(), anyLong());
    }

    @Test
    @DisplayName("generateSeancesForMovieAndCinema() - returns 0 when all seances already exist")
    void generateSeancesForMovieAndCinema_ShouldReturnZeroWhenAllSeancesAlreadyExist() {
        List<Seance> allExisting = buildAllSeancesForWeek();
        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(allExisting);

        int count = seanceGeneratorService.generateSeancesForMovieAndCinema(movie, cinema,START_DATE);

        assertThat(count).isZero();
        verify(seanceService, never()).save(any(), any(), anyInt(),any(BigDecimal.class), anyLong(), anyLong());
    }

    @Test
    @DisplayName("generateSeancesForMovieAndCinema() - uses correct prices per slot")
    void generateSeancesForMovieAndCinema_ShouldUseCorrectPricesPerSlot() {
        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());

        seanceGeneratorService.generateSeancesForMovieAndCinema(movie,cinema,START_DATE);

        // Note: 7 days x each price once per day
        verify(seanceService, times(7)).save(isNull(), any(), eq(150), eq(new BigDecimal("9.00")),  eq(1L), eq(1L));
        verify(seanceService, times(7)).save(isNull(), any(), eq(150), eq(new BigDecimal("10.50")), eq(1L), eq(1L));
        verify(seanceService, times(7)).save(isNull(), any(), eq(150), eq(new BigDecimal("12.00")), eq(1L), eq(1L));
    }

    //------------------tests for generateForMovie() ---------------------------
    @Test
    @DisplayName("generateForMovie() - returns error when no cinemas in database")
    void generateForMovie_ShouldReturnErrorWhenNoCinemas() {
        when(cinemaService.getAll()).thenReturn(List.of());

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.generateForMovie(movie);

        assertThat(result.errors()).isNotEmpty();
        assertThat(result.seancesCreated()).isZero();
    }

    @Test
    @DisplayName("generateForMovie() - links movie to all cinemas when movie has no cinemas")
    void generateForMovie_ShouldLinkMovieToCinemasWhenMovieHasNoCinemas() {
        movie.setCinemas(null);
        Movie linkedMovie = new Movie();
        linkedMovie.setId(1L);
        linkedMovie.setCinemas(Set.of(cinema));

        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(movieService.save(eq(1L), any(),any(), any(), anyInt(), any(), any(), any(),
                eq(List.of(1L)), any())).thenReturn(linkedMovie);
        when(movieService.getById(1L)).thenReturn(linkedMovie);
        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());

        seanceGeneratorService.generateForMovie(movie);

        verify(movieService).save(eq(1L),any(), any(), any(), anyInt(), any(),
                any(), any(), eq(List.of(1L)), any());
    }

    @Test
    @DisplayName("generateForMovie() - does not re-link movie when cinemas already assigned")
    void generateForMovie_ShouldNotRelinkWhenMovieAlreadyHasCinemas() {
        movie.setCinemas(Set.of(cinema));

        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());

        seanceGeneratorService.generateForMovie(movie);
        verify(movieService, never()).save(anyLong(), any(),any(), any(),
                anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("generateForMovie() - generates seances for each cinema")
    void generateForMovie_ShouldGenerateSeancesForEachCinema() {
        Cinema cinema2 = new Cinema();
        cinema2.setId(2L);
        cinema2.setName("Cinema 2");
        movie.setCinemas(new LinkedHashSet<>(List.of(cinema, cinema2)));

        when(cinemaService.getAll()).thenReturn(List.of(cinema,cinema2));
        when(seanceService.getExistingForGeneration(eq(1L), anyLong(), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.generateForMovie(movie);

        //Note: 2 cinemas x 21 seances = 42
        assertThat(result.seancesCreated()).isEqualTo(42);
        assertThat(result.moviesImported()).isEqualTo(1);
    }

    @Test
    @DisplayName("generateForMovie() - returns no errors on successful generation")
    void generateForMovie_ShouldReturnNoErrorsOnSuccess() {
        movie.setCinemas(Set.of(cinema));

        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.generateForMovie(movie);

        assertThat(result.errors()).isEmpty();
        assertThat(result.hasErrors()).isFalse();
    }


    @Test
    @DisplayName("generateForMovie - respects explicit cinema associations")
    void generateForMovie_ShouldOnlyGenerateForAssociatedCinemas() {
        Cinema otherCinema = new Cinema();
        otherCinema.setId(2L);
        otherCinema.setName("Other Cinema");

        movie.setCinemas(Set.of(cinema));

        when(cinemaService.getAll()).thenReturn(List.of(cinema, otherCinema));

        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.generateForMovie(movie);

        assertThat(result.seancesCreated()).isEqualTo(21);

        verify(seanceService, times(21)).save(isNull(), any(LocalDateTime.class),
                eq(150), any(BigDecimal.class), eq(1L), eq(1L));

        verify(seanceService, never()).getExistingForGeneration(eq(1L), eq(2L), any(LocalDateTime.class), any(LocalDateTime.class));
    }


    @Test
    @DisplayName("importAndGenerate - respects existing movie cinema associations")
    void importAndGenerate_ShouldRespectExistingCinemaAssociations() {
        Cinema otherCinema = new Cinema();
        otherCinema.setId(2L);
        otherCinema.setName("Other Cinema");

        movie.setCinemas(Set.of(cinema));

        when(cinemaService.getAll()).thenReturn(List.of(cinema, otherCinema));
        when(tmdbClient.getNowPlaying()).thenReturn(List.of(tmdbMovieDto));
        when(tmdbClient.getDetail(1L)).thenReturn(tmdbDetail);
        when(movieService.getAllActive()).thenReturn(List.of(movie));
        when(seanceService.getExistingForGeneration(eq(1L), eq(1L), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.moviesImported()).isZero();
        assertThat(result.seancesCreated()).isEqualTo(21);

        verify(seanceService, never()).getExistingForGeneration(eq(1L), eq(2L), any(LocalDateTime.class), any(LocalDateTime.class));
    }


    @Test
    @DisplayName("generateForMovie - excludes inactive associated cinemas")
    void generateForMovie_ShouldExcludeInactiveAssociatedCinemas() {
        Cinema inactiveCinema = new Cinema();
        inactiveCinema.setId(99L);
        inactiveCinema.setName("Inactive Cinema");
        inactiveCinema.setDeleted(true);

        movie.setCinemas(Set.of(inactiveCinema));

        when(cinemaService.getAll()).thenReturn(List.of(cinema));

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.generateForMovie(movie);

        assertThat(result.seancesCreated()).isZero();
        verifyNoInteractions(seanceService);
    }

    @Test
    @DisplayName("TMDB import - skips existing soft-deleted movie")
    void importAndGenerate_ShouldSkipSoftDeletedTmdbMovie() {
        Movie deletedMovie = new Movie();
        deletedMovie.setId(7L);
        deletedMovie.setTmdbId(1L);
        deletedMovie.setTitle("Inception");
        deletedMovie.setDeleted(true);

        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(tmdbClient.getNowPlaying()).thenReturn(List.of(tmdbMovieDto));
        when(movieService.getAllActive()).thenReturn(List.of());
        when(movieService.findByTmdbId(1L)).thenReturn(Optional.of(deletedMovie));

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        assertThat(result.moviesImported()).isZero();
        assertThat(deletedMovie.isDeleted()).isTrue();

        verify(cinemaService).getAll();
        verify(tmdbClient).getNowPlaying();
        verify(movieService).findByTmdbId(1L);
        verify(tmdbClient, never()).getDetail(1L);
        verify(tmdbClient, never()).getTrailerUrl(1L);
        verify(movieService, never()).save(isNull(), any(), any(), any(), anyInt(), any(), any(), any(), any(), any());
    }


    //-------------------helper---------------------
    /**
     * Helper to generate all seances for a week for tests
     *
     * @return a List of Seances
     */
    private List<Seance> buildAllSeancesForWeek() {
        int[] hours = {14, 17, 20};
        int[] mins  = {0,  30, 45};
        List<Seance> seances = new java.util.ArrayList<>();
        for (int day = 0; day < 7; day++) {
            for (int slot = 0; slot < hours.length; slot++) {
                Seance s = new Seance();
                s.setDateTime(START_DATE.plusDays(day).withHour(hours[slot]).withMinute(mins[slot]));
                seances.add(s);
            }
        }
        return seances;
    }


    @Test
    @DisplayName("generation - skips a confirmed concurrent duplicate")
    void generateSeancesForMovieAndCinema_ShouldSkipConcurrentDuplicate() {
        LocalDateTime slot = START_DATE.withHour(14).withMinute(0);

        Seance concurrentSeance = new Seance();
        concurrentSeance.setDateTime(slot);

        when(seanceService.getExistingForGeneration(1L, 1L, START_DATE, START_DATE.plusDays(7)))
                .thenReturn(List.of(), List.of(concurrentSeance));

        doThrow(new DataIntegrityViolationException("Duplicate slot"))
                .when(seanceService)
                .save(isNull(), eq(slot), eq(150),
                        eq(new BigDecimal("9.00")), eq(1L), eq(1L));

        int count = seanceGeneratorService
                .generateSeancesForMovieAndCinema(
                        movie, cinema, START_DATE);

        assertThat(count).isEqualTo(20);

        verify(seanceService, times(21))
                .save(isNull(), any(LocalDateTime.class),
                        eq(150), any(BigDecimal.class), eq(1L), eq(1L));
    }


    @Test
    @DisplayName("generation - propagates unrelated integrity errors")
    void generateSeancesForMovieAndCinema_ShouldPropagateOtherIntegrityErrors() {
        LocalDateTime slot = START_DATE.withHour(14).withMinute(0);

        when(seanceService.getExistingForGeneration(1L, 1L, START_DATE, START_DATE.plusDays(7)))
                .thenReturn(List.of(), List.of());

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException("Other constraint");

        doThrow(exception).when(seanceService).save(isNull(), eq(slot), eq(150), eq(new BigDecimal("9.00")), eq(1L), eq(1L));

        assertThatThrownBy(() -> seanceGeneratorService.generateSeancesForMovieAndCinema(movie, cinema, START_DATE)).isSameAs(exception);

        verify(seanceService, times(2)).getExistingForGeneration(1L, 1L, START_DATE, START_DATE.plusDays(7));
    }

    @Test
    @DisplayName("TMDB import - skips duplicate titles within the same batch ")
    void importAndGenerate_ShouldSkipDuplicateTitlesInSameBatch() {
        TmdbMovieDto secondMovie = new TmdbMovieDto();
        secondMovie.setId(2L);
        secondMovie.setTitle("Inception");

        when(cinemaService.getAll()).thenReturn(List.of(cinema));
        when(tmdbClient.getNowPlaying()).thenReturn(List.of(tmdbMovieDto, secondMovie));
        when(tmdbClient.getDetail(1L)).thenReturn(tmdbDetail);
        when(tmdbClient.getDetail(2L)).thenReturn(tmdbDetail);
        when(movieService.getAllActive()).thenReturn(List.of());

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();
        assertThat(result.moviesImported()).isEqualTo(1);
    }
}

