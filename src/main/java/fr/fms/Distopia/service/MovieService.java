package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.CinemaRepository;
import fr.fms.Distopia.dao.MovieRepository;

import fr.fms.Distopia.dao.SeanceRepository;
import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Movie;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service responsible for movie business operations.
 * <p>
 * It manages active/deleted movie queries, TMDB identifiers, cinema
 * associations, administrative search and soft deletion.
 */
@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final CinemaRepository cinemaRepository;
    private final SeanceRepository seanceRepository;
    private final SeanceService seanceService;

    public MovieService(MovieRepository movieRepository, CinemaRepository cinemaRepository, SeanceRepository seanceRepository,
                        SeanceService seanceService) {
        this.movieRepository = movieRepository;
        this.cinemaRepository = cinemaRepository;
        this.seanceRepository = seanceRepository;
        this.seanceService = seanceService;
    }
    private static final int PAGE_SIZE_ADMIN = 12;

    //----------find by id----------------------
    /**
     * Retrieves a movie by its unique identifier
     *
     * @param id the unique identifier of the movie
     * @return an {@link Optional} containing the found {@link Movie}, or empty if no movie is found
     */
    public Optional<Movie> findById(Long id) {
        return movieRepository.findById(id);
    }

    //-----tous les films (même supprimés)-----------------
    /**
     * Retrieves all movies in the database
     * <p>
     * <strong>Note:</strong> This includes movies that have been marked as soft-deleted
     *
     * @return a list of all {@link Movie} objects
     */
    public List<Movie> getAll() {
        return movieRepository.findAll();
    }

    //--------------------créer ou modifier un film------------------
    /**
     * Creates a new movie or updates an existing one,
     * along with its cinema associations
     * <p>
     * <strong>Association Handling:</strong>
     * only the differences are applied; associations with soft-deleted cinemas are kept;
     * removing an association that still has screenings is refused
     * <p>Soft-delete lifecycle:</p>
     * <ul>
     *     <li>New movies are active by default</li>
     *     <li>Updating an active movie preserves its active status</li>
     *     <li>Updating a soft-deleted movie preserves its deleted status</li>
     *     <li>Restoring a deleted movie requires an explicit restoration operation</li>
     * </ul>
     *
     * <p>Regular movie updates must never implicitly restore
     * previously deleted movies.</p>
     * <p>All requested cinema identifiers are validated before any movie field or cinema association is modified</p>
     *
     * <p>If an unknown cinema identifier is provided, the operation is rejected without modifying the movie.
     * A null cinema list preserves existing associations,while an empty list clears them</p>
     *
     * @param id          the movie identifier, or null for creation
     * @param tmdbId      the TMDB movie identifier
     * @param title       the movie title
     * @param description the movie synopsis
     * @param duration    the movie duration in minutes
     * @param genre       the movie genre
     * @param imageUrl    the movie poster URL
     * @param trailerUrl  the movie trailer URL
     * @param cinemaIds   the list of associated cinema identifiers
     * @param releaseDate the movie release date
     * @return the saved movie entity
     * @throws java.util.NoSuchElementException if the provided identifier does not match an existing movie
     * @throws IllegalArgumentException if any requested cinema identifier does not match an existing cinema
     * @throws IllegalStateException
     */
    @Transactional
    public Movie save(Long id, Long tmdbId, String title, String description, int duration, String genre, String imageUrl,
                      String trailerUrl, List<Long> cinemaIds, LocalDate releaseDate) {

        Movie movie = (id != null) ? movieRepository.findById(id).orElseThrow() : new Movie();

        List<Cinema> selectedCinemas = null;
        List<Cinema> removedCinemas = List.of();

        if (cinemaIds != null) {
            selectedCinemas = cinemaIds.stream()
                    .map(cinemaId -> {Cinema selectedCinema = cinemaRepository.findById(cinemaId).orElseThrow(() -> new IllegalArgumentException("Le cinéma sélectionné n'existe pas"));
                        if (selectedCinema.isDeleted()) {
                            throw new IllegalArgumentException("Le cinéma sélectionné est supprimé");
                        }
                        return selectedCinema;}).toList();
                        removedCinemas = findRemovedCinemas(movie, selectedCinemas);
        }

        movie.setTitle(title);
        movie.setDescription(description);
        movie.setDuration(duration);
        movie.setGenre(genre);
        movie.setImageUrl(imageUrl);
        movie.setTrailerUrl(trailerUrl);
        movie.setReleaseDate(releaseDate);
        movie.setTmdbId(tmdbId);

        if (selectedCinemas != null) {
            removedCinemas.forEach(cinema -> {
                cinema.getMovies().remove(movie);
                movie.getCinemas().remove(cinema);
            });

            selectedCinemas.forEach(cinema -> {
                if (movie.getCinemas().add(cinema)) {
                    cinema.getMovies().add(movie);
                }
            });
        }
        return movieRepository.save(movie);
    }

    //----------------suppression d'un film (il reste en bdd) + désactivation des séances liées -----------
    /**
     * Soft-deletes a movie and deactivates its associated screenings
     *
     * <p>The movie remains in the database to preserve reservation history and referential integrity</p>
     *
     * <p>All associated screenings are marked as inactive, preventing new reservations.
     * Their available seat counts remain unchanged to preserve existing capacity information</p>
     *
     * <p>The operation is transactional to ensure that the movie deletion flag and screening status changes are persisted
     * atomically</p>
     *
     * @param id the identifier of the movie to soft-delete
     */
    @Transactional
    public void softDelete(Long id) {
        movieRepository.findById(id).ifPresent(movie -> {
            movie.setDeleted(true);

            movie.getSeances().forEach(seance -> seance.setActive(false));

            seanceRepository.saveAll(movie.getSeances());
            movieRepository.save(movie);
        });
    }


    /**
     * Explicitly restores a previously soft-deleted movie
     *
     * <p>The movie is made visible again by clearing its deleted flag.
     * Associated screenings are not modified or reactivated</p>
     *
     * <p>This preserves screening lifecycle decisions and prevents cancelled or archived screenings from becoming available
     * automatically</p>
     *
     * <p>The operation is idempotent: restoring an already active movie does not trigger another database update</p>
     *
     * @param id the identifier of the movie to restore
     * @return true if  the movie was restored, false if already active
     * @throws java.util.NoSuchElementException if the movie does not exist
     */
    @Transactional
    public boolean restore(Long id) {
        Movie movie = movieRepository.findById(id).orElseThrow();

        if (!movie.isDeleted()) {
            return false;
        }
        movie.setDeleted(false);
        movieRepository.save(movie);

        return true;
    }



    //-------------chercher tous les films actifs---------------
    /**
     * Retrieves all active (non-deleted) movies
     * <p>
     * Movies are sorted alphabetically by title
     * @return the list of active movies
     */
    public List<Movie> getAllActive(){
        return movieRepository.findByDeletedFalse(Sort.by("title"));
    }

    /**
     * Retrieves all active (non-deleted) movies
     * using a custom sorting configuration
     * @param sort the sorting configuration
     * @return the list of active movies
     */
    public List<Movie> getAllActive(Sort sort) {
        return movieRepository.findByDeletedFalse(sort);
    }

    //---------------------pagination pour admin---------------------------------
    /**
     * Searches movies for the administration dashboard
     * <p>
     * Supports keyword search, deleted movie filtering,
     * pagination and dynamic sorting
     *
     * @param keyword     the keyword used to search movies
     * @param showDeleted whether deleted movies should be included
     * @param sortField   the field used for sorting
     * @param sortDir     the sorting direction (asc or desc)
     * @param page        the requested page number
     * @return a paginated list of movies
     */
    public Page<Movie> searchAdmin(@Param("keyword") String keyword,boolean showDeleted, String sortField,
                                   String sortDir,int page) {
        Sort sort = sortDir.equals("desc") ? Sort.by(sortField).descending() : Sort.by(sortField).ascending();
        Pageable pageable = PageRequest.of(page, PAGE_SIZE_ADMIN, sort);
        return movieRepository.searchAdmin(keyword, showDeleted,pageable);
    }

    /**
     * Retrieves a movie by its unique identifier
     *
     * @param id the unique identifier of the movie
     * @return the matching movie, or null if not found
     */
    public Movie getById(Long id) {
        return movieRepository.findById(id).orElse(null);
    }


    /**
     * Searches a movie using its TMDB identifier
     *
     * @param tmdbId the TMDB movie identifier
     * @return an optional containing the matching movie if found
     */
    public Optional<Movie> findByTmdbId(Long tmdbId) {
        return movieRepository.findByTmdbId(tmdbId);
    }

    /**
     * Retrieves active movies with upcoming screenings for a specific cinema
     *
     * <p>Before searching, past screenings are archived
     * through the screening activity synchronization</p>
     *
     * <p>Inactive future screenings remain inactive and are excluded from the results</p>
     *
     * @param cinemaId the cinema identifier
     * @param sort the sorting configuration
     * @return movies with upcoming active screenings
     */
    public List<Movie> getByCinemaWithUpcomingSeances(Long cinemaId, Sort sort) {
        seanceService.syncSeanceActivityStatus();
        return movieRepository.findMoviesWithUpcomingSeancesByCinemaId(cinemaId, sort);
    }

    /**
     * Determines which existing cinema associations an update removes
     *
     * <p>Associations with soft-deleted cinemas are kept, because the administration form only lists active cinemas
     * An association cannot be removed while the movie still has screenings in that cinema</p>
     *
     * @param movie the movie being updated
     * @param selectedCinemas the cinemas requested by the administrator
     * @return the cinemas whose association with the movie must be removed
     * @throws IllegalStateException if a removed association still has screenings
     */
    private List<Cinema> findRemovedCinemas(Movie movie, List<Cinema> selectedCinemas) {
        Set<Long> selectedIds = selectedCinemas.stream().map(Cinema::getId).collect(Collectors.toSet());

        List<Cinema> removed = movie.getCinemas().stream()
                .filter(cinema -> !cinema.isDeleted())
                .filter(cinema -> !selectedIds.contains(cinema.getId()))
                .toList();

        for (Cinema cinema : removed) {
            if (seanceRepository.existsByMovieIdAndCinemaId(movie.getId(), cinema.getId())) {
                throw new IllegalStateException("Impossible de retirer le cinéma « " + cinema.getName()
                        + " » : ce film y a déjà des séances");
            }
        }
        return removed;
    }
}
