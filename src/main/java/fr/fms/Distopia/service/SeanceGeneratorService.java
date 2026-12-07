package fr.fms.Distopia.service;

import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Movie;
import fr.fms.Distopia.entities.Seance;
import fr.fms.Distopia.tmdb.TmdbClient;
import fr.fms.Distopia.tmdb.dto.TmdbMovieDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service responsible for importing movies from TMDB
 * and generating fictional seances<p>
 * This service:
 * <ul>
 *     <li>imports currently playing TMDB movies</li>
 *     <li>links movies to cinemas</li>
 *     <li>generates seances over several days</li>
 * </ul>
 */
@Service
public class SeanceGeneratorService {

    private final TmdbClient tmdbClient;
    private final MovieService movieService;
    private final SeanceService seanceService;
    private final CinemaService cinemaService;

    public SeanceGeneratorService(TmdbClient tmdbClient, MovieService movieService,SeanceService seanceService,
                                  CinemaService cinemaService) {
        this.tmdbClient = tmdbClient;
        this.movieService = movieService;
        this.seanceService = seanceService;
        this.cinemaService = cinemaService;
    }

    private static final Logger logger = LoggerFactory.getLogger(SeanceGeneratorService.class);

    private static final int[]    HOURS  = {14, 17, 20};

    /** Number of days covered by the generated seances, starting tomorrow */
    public static final int GENERATION_DAYS = 7;

    /** Number of seances generated per day in each cinema */
    public static final int SLOTS_PER_DAY = HOURS.length;
    private static final int[]    MINS   = {0,  30, 45};
    private static final BigDecimal[] PRICES = {
            new BigDecimal("9.00"), new BigDecimal("10.50"), new BigDecimal("12.00")
    };


    // ----------------------- point d'entrée principal--------------------------
    /**
     * Imports currently playing TMDB movies and generates screenings
     *
     * <p>Movies without cinema associations are automatically linked
     * to all active cinemas. Existing associations are preserved</p>
     *
     * <p>Screenings are generated only in eligible active cinemas</p>
     *
     * @return statistics and errors from the import and generation
     */
    public GeneratorResult importAndGenerate() {
        logger.info("Starting TMDB import and seance generation");
        List<String> errors = new ArrayList<>();

        List<Cinema> cinemas = cinemaService.getAll();
        if (cinemas.isEmpty()) {
            logger.warn("Seance generation stopped: no cinemas found");
            errors.add("Aucun cinéma en base, ajoutez des cinémas avant de générer des séances!");
            return new GeneratorResult(0, 0, errors);
        }

        int trailersUpdated = refreshTrailers();
        int moviesImported = importMovies(errors);
        linkMoviesToCinemas(cinemas);
        int seancesCreated = generateSeances(cinemas, errors);

        logger.info("TMDB import and seance generation completed: {} movies imported, {} seances created, {} errors",
                moviesImported, seancesCreated, errors.size());

        return new GeneratorResult(moviesImported, seancesCreated,trailersUpdated, errors);
    }

    // -------étape 0 - mise à jour des bandes-annonces des films déjà importés ----------------------
    /**
     * Refreshes the trailers of the active movies that are linked to TMDB
     * <p>
     * TMDB is the source of the trailer of these movies (a French trailer is preferred): the stored trailer is replaced
     * when TMDB returns a different one. When TMDB has no trailer, or cannot be reached, the current trailer is kept.
     * Movies that are not linked to TMDB are not modified, and neither are their cinema associations
     *
     * @return the number of movies whose trailer was updated
     */
    private int refreshTrailers() {
        int count = 0;
        for (Movie movie : movieService.getAllActive()) {
            if (movie.getTmdbId() == null) {
                continue;
            }
            String trailerUrl;
            try {
                trailerUrl = tmdbClient.getTrailerUrl(movie.getTmdbId());
            } catch (RestClientException e) {
                logger.warn("Trailer refresh skipped for movie {} (TMDB id {}): {}", movie.getId(), movie.getTmdbId(), e.getMessage());
                continue;
            }
            if (trailerUrl != null && !trailerUrl.equals(movie.getTrailerUrl())) {
                movieService.save(
                        movie.getId(), movie.getTmdbId(), movie.getTitle(), movie.getDescription(),
                        movie.getDuration(), movie.getGenre(), movie.getImageUrl(),
                        trailerUrl, null, movie.getReleaseDate()
                );
                count++;
            }
        }
        return count;
    }

    // -------étape 1 - import des films depuis TMDB ----------------------
    /**
     * Imports currently playing TMDB movies into the database
     * @param errors the shared error collection
     * @return the number of successfully imported movies
     */
    private int importMovies(List<String> errors) {
        List<TmdbMovieDto> nowPlaying = tmdbClient.getNowPlaying();
        if (nowPlaying.isEmpty()) {
            logger.warn("TMDB returned no now-playing movies");
            errors.add("TMDB n'a retourné aucun film ! (vérifier clé API)");
            return 0;
        }

        Set<String> existingTitles = movieService.getAllActive().stream()
                .map(m -> m.getTitle().toLowerCase())
                .collect(Collectors.toSet());

        int count = 0;
        for (TmdbMovieDto tmdbMovie : nowPlaying) {
            try {
                if (importSingleMovie(tmdbMovie, existingTitles)) count++;
            } catch (Exception e) {
                logger.error("Failed to import TMDB movie id {}", tmdbMovie.getId(), e);
                errors.add("Erreur import film ID " + tmdbMovie.getId() + " : " + e.getMessage());
            }
        }
        return count;
    }

    /**
     * Imports a single TMDB movie into the database<p>
     * Movies already existing locally are ignored
     * @param tmdbMovie the TMDB movie summary
     * @param existingTitles the set of existing local movie titles
     * @return true if the movie was imported, otherwise false
     */
    private boolean importSingleMovie(TmdbMovieDto tmdbMovie, Set<String> existingTitles) {
        if (tmdbMovie.getId() != null && movieService.findByTmdbId(tmdbMovie.getId()).isPresent()) {
            return false;
        }
        TmdbMovieDto detail = tmdbClient.getDetail(tmdbMovie.getId());
        if (detail == null) return false;

        String title = detail.getTitle() != null ? detail.getTitle() : "Sans titre";
        if (existingTitles.contains(title.toLowerCase())) return false;

        movieService.save(
                null,
                tmdbMovie.getId(),
                title,
                detail.getOverview()  != null ? detail.getOverview() : "",
                detail.getRuntime()   != null ? detail.getRuntime()  : 90,
                extractGenre(detail),
                extractImageUrl(detail),
                tmdbClient.getTrailerUrl(tmdbMovie.getId()),
                null,
                parseReleaseDate(detail.getReleaseDate())
        );
        existingTitles.add(title.toLowerCase());
        return true;
    }


    //------------étape 2 - association films/cinémas------------------------------------------
    /**
     * Associates movies without cinemas to all available cinemas
     *
     * @param cinemas the list of available cinemas
     */
    private void linkMoviesToCinemas(List<Cinema> cinemas) {
        List<Long> cinemaIds = cinemas.stream().map(Cinema::getId).toList();

        movieService.getAllActive().stream()
                .filter(m -> m.getCinemas() == null || m.getCinemas().isEmpty())
                .forEach(m -> movieService.save(
                        m.getId(), m.getTmdbId(), m.getTitle(), m.getDescription(),
                        m.getDuration(), m.getGenre(), m.getImageUrl(),
                        m.getTrailerUrl(), cinemaIds, m.getReleaseDate()
                ));
    }

    //----------------------------étape 3 - génération des séances---------------------
    /**
     * Generates fictional screenings for active movies
     *
     * <p>Each movie is scheduled only in its eligible cinemas.
     * Existing movie/cinema associations are respected</p>
     *
     * @param cinemas the currently active cinemas
     * @param errors the shared error collection
     * @return the number of generated screenings
     */
    private int generateSeances(List<Cinema> cinemas, List<String> errors) {
        List<Movie> movies = movieService.getAllActive();
        if (movies.isEmpty()) {
            errors.add("Aucun film actif en base après import");
            return 0;
        }

        LocalDateTime startDate = LocalDateTime.now(ZoneId.systemDefault()).plusDays(1)
                .withHour(0).withMinute(0).withSecond(0).withNano(0);

        int count = 0;
        for (Movie movie : movies) {
            List<Cinema> eligibleCinemas = resolveGenerationCinemas(movie, cinemas);

            for (Cinema cinema : eligibleCinemas) {
                count += generateSeancesForMovieAndCinema(movie, cinema, startDate);
            }
        }
        return count;
    }


    /**
     * Generates fictional screenings for a movie in a cinema over a seven-day period
     *
     * <p>Existing screenings, including inactive ones, are skipped to preserve screening lifecycle decisions</p>
     *
     * <p>If an insertion fails because of a database integrity constraint, the generation window is queried again.
     * When the requested screening slot now exists, the conflicting insertion is skipped</p>
     *
     * <p>Unrelated integrity errors are propagated rather than silently ignored</p>
     *
     * @param movie the movie to schedule
     * @param cinema the cinema hosting the screenings
     * @param startDate the first day of generation
     * @return the number of successfully created screenings
     * @throws DataIntegrityViolationException if an integrity violation occurs without a matching existing slot
     */
    public int generateSeancesForMovieAndCinema(Movie movie, Cinema cinema, LocalDateTime startDate) {

        LocalDateTime endExclusive = startDate.plusDays(GENERATION_DAYS);

        Set<LocalDateTime> existing = seanceService
                .getExistingForGeneration(movie.getId(), cinema.getId(), startDate, endExclusive)
                .stream()
                .map(Seance::getDateTime)
                .collect(Collectors.toSet());

        int count = 0;
        for (int day = 0; day < GENERATION_DAYS; day++) {
            for (int slot = 0; slot < HOURS.length; slot++) {

                LocalDateTime dateTime = startDate.plusDays(day).withHour(HOURS[slot]).withMinute(MINS[slot]);

                if (existing.contains(dateTime)) {
                    continue;
                }

                try {
                    seanceService.save(null, dateTime, 150, PRICES[slot], movie.getId(), cinema.getId());
                    existing.add(dateTime);
                    count++;
                } catch (DataIntegrityViolationException e) {

                    boolean slotNowExists = seanceService
                            .getExistingForGeneration(movie.getId(), cinema.getId(), startDate, endExclusive)
                            .stream()
                            .anyMatch(s -> dateTime.equals(s.getDateTime()));

                    if (!slotNowExists) {
                        throw e;
                    }

                    existing.add(dateTime);

                    logger.info("Skipping existing screening slot: movieId={}, cinemaId={}, dateTime={}", movie.getId(),
                            cinema.getId(), dateTime);
                }
            }
        }
        return count;
    }

    /**
     * Generates fictional screenings for a specific movie
     *
     * <p>Existing cinema associations are respected. If the movie
     * has no associated cinemas, it is first linked to all active
     * cinemas to preserve the default generation behavior</p>
     *
     * <p>Only active cinemas are eligible for generation</p>
     *
     * @param movie the movie to schedule
     * @return generation statistics and errors
     */
    public GeneratorResult generateForMovie(Movie movie) {
        List<String> errors = new ArrayList<>();

        List<Cinema> cinemas = cinemaService.getAll();
        if (cinemas.isEmpty()) {
            errors.add("Aucun cinéma en base !");
            return new GeneratorResult(0, 0, errors);
        }

        List<Long> cinemaIds = cinemas.stream().map(Cinema::getId).toList();
        if (movie.getCinemas() == null || movie.getCinemas().isEmpty()) {
            movieService.save(
                    movie.getId(), movie.getTmdbId(), movie.getTitle(), movie.getDescription(),
                    movie.getDuration(), movie.getGenre(), movie.getImageUrl(),
                    movie.getTrailerUrl(), cinemaIds, movie.getReleaseDate()
            );
            movie = movieService.getById(movie.getId());
        }

        LocalDateTime startDate = LocalDateTime.now(ZoneId.systemDefault()).plusDays(1)
                .withHour(0).withMinute(0).withSecond(0).withNano(0);

        List<Cinema> eligibleCinemas = resolveGenerationCinemas(movie, cinemas);

        int count = 0;
        for (Cinema cinema : eligibleCinemas) {
            count += generateSeancesForMovieAndCinema(movie, cinema, startDate);
        }

        return new GeneratorResult(1, count, errors);
    }


    /**
     * Selects active cinemas eligible for screening generation
     *
     * <p>When a movie has explicit cinema associations, only associated cinemas that are still active are selected</p>
     *
     * <p>When no associations exist, all active cinemas are eligible, preserving the default generation behavior</p>
     *
     * @param movie the movie to schedule
     * @param activeCinemas all currently active cinemas
     * @return the eligible cinemas for screening generation
     */
    private List<Cinema> resolveGenerationCinemas(
            Movie movie, List<Cinema> activeCinemas) {

        if (movie.getCinemas() == null
                || movie.getCinemas().isEmpty()) {
            return activeCinemas;
        }

        Set<Long> associatedIds = movie.getCinemas().stream()
                .map(Cinema::getId)
                .collect(Collectors.toSet());

        return activeCinemas.stream()
                .filter(cinema -> associatedIds.contains(cinema.getId()))
                .toList();
    }


    //--------------------------méthodes helpers--------------------------------
    /**
     * Extracts the main genre of a TMDB movie
     *
     * @param detail the TMDB movie detail
     * @return the first genre name, or "Inconnu" if unavailable
     */
    private String extractGenre(TmdbMovieDto detail) {
        return (detail.getGenres() != null && !detail.getGenres().isEmpty())
                ? detail.getGenres().get(0).getName()
                : "Inconnu";
    }

    /**
     * Builds the full TMDB poster image URL
     * @param detail the TMDB movie detail
     * @return the full image URL, or null if unavailable
     */
    private String extractImageUrl(TmdbMovieDto detail) {
        return detail.getPosterPath() != null
                ? TmdbClient.IMG_BASE + detail.getPosterPath()
                : null;
    }

    /**
     * Parses a release date string
     * @param raw the raw release date string
     * @return the parsed release date, or null if invalid
     */
    private LocalDate parseReleaseDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try { return LocalDate.parse(raw); } catch (Exception e) { return null; }
    }

    //---------------------------résultat-----------------------------------------------
    /**
     * Generation result statistics
     *
     * @param moviesImported the number of imported movies
     * @param seancesCreated the number of generated seances
     * @param trailersUpdated the number of existing movies whose trailer was updated
     * @param errors the list of generation errors
     */
    public record GeneratorResult(int moviesImported, int seancesCreated, int trailersUpdated,List<String> errors) {
        /**
         * Copies the error list so the result cannot be modified from outside
         */
        public GeneratorResult {
            errors = List.copyOf(errors);
        }

        /**
         * Builds a result without any trailer update
         *
         * @param moviesImported the number of imported movies
         * @param seancesCreated the number of generated seances
         * @param errors the list of generation errors
         */
        public GeneratorResult(int moviesImported, int seancesCreated, List<String> errors) {
            this(moviesImported, seancesCreated, 0, errors);
        }

        /**
         * Indicates whether generation errors occurred
         * @return true if at least one error exists
         */
        public boolean hasErrors() {
            return !errors.isEmpty(); }
    }
}