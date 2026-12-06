package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.CinemaRepository;
import fr.fms.Distopia.dao.MovieRepository;
import fr.fms.Distopia.dao.ReservationRepository;
import fr.fms.Distopia.dao.SeanceRepository;
import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Movie;
import fr.fms.Distopia.entities.Seance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Objects;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * Service responsible for seance business operations.
 * <p>
 * It manages seance retrieval, creation, deletion rules, administrative search
 * and upcoming seance pagination.
 */
@Service
public class SeanceService {

    private final SeanceRepository seanceRepository;
    private final MovieRepository movieRepository;
    private final CinemaRepository cinemaRepository;
    private final ReservationRepository reservationRepository;

    public SeanceService(SeanceRepository seanceRepository, MovieRepository movieRepository, CinemaRepository cinemaRepository,
                         ReservationRepository reservationRepository) {
        this.seanceRepository = seanceRepository;
        this.movieRepository = movieRepository;
        this.cinemaRepository = cinemaRepository;
        this.reservationRepository = reservationRepository;
    }

    private static final int PAGE_SIZE_ADMIN = 20;

    //---------------films réservables---------------------
    /**
     * Finds, among the given TMDB identifiers, the movies that can currently be booked
     * <p>
     * A movie can be booked when it exists in the local database and has at least one
     * upcoming active seance with available seats in a non-deleted cinema
     *
     * @param tmdbIds the TMDB movie identifiers to check
     * @return the TMDB identifiers of the bookable movies, or an empty set when there is none
     */
    public Set<Long> findBookableTmdbIds(Collection<Long> tmdbIds) {
        if (tmdbIds == null || tmdbIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(seanceRepository.findTmdbIdsWithBookableSeances(tmdbIds));
    }

    //---------------les séances d'un film---------------------
    /**
     * Retrieves upcoming active seances for a specific movie in a specific cinema<p>
     * This method is used by the public seance page. It only returns seances that
     * can still be booked: the seance must be active, scheduled in the future and
     * linked to a non-deleted movie
     *
     * @param movieId  the unique identifier of the movie
     * @param cinemaId the unique identifier of the cinema
     * @return a chronological list of available upcoming seances
     */
    public List<Seance> getByMovieAndCinema(Long movieId, Long cinemaId) {
        return seanceRepository.findUpcomingActiveByMovieAndCinema(
                movieId, cinemaId, LocalDateTime.now(ZoneId.systemDefault()));
    }


    /**
     * Retrieves existing screenings for automatic generation
     *
     * <p>Unlike the public screening search, this method
     * includes inactive screenings. It prevents generated
     * screenings from replacing intentionally disabled ones</p>
     *
     * @param movieId the movie identifier
     * @param cinemaId the cinema identifier
     * @param start the inclusive start of the generation window
     * @param endExclusive the exclusive end of the generation window
     * @return screenings in the specified date range
     */
    @Transactional(readOnly = true)
    public List<Seance> getExistingForGeneration(Long movieId, Long cinemaId, LocalDateTime start, LocalDateTime endExclusive) {
        return seanceRepository.findExistingForGeneration(
                movieId, cinemaId, start, endExclusive);
    }


    //--------------find by id------------
    /**
     * Retrieves a seance by its unique identifier
     *
     * @param id the unique identifier of the seance
     * @return an {@link Optional} containing the found {@link Seance}, or empty if no seance is found
     */
    public Optional<Seance> findById(Long id) {
        return seanceRepository.findById(id);
    }

    //-------------------créer ou modifier une séance-----------------------
    /**
     * Creates or updates a screening while enforcing reservation
     * integrity and screening lifecycle rules
     *
     * <p>Reservation integrity rules:</p>
     * <ul>
     *     <li>Available seats cannot be changed when reservations exist</li>
     *     <li>Screening date and time cannot be changed when reservations exist</li>
     *     <li>Ticket price cannot be changed when reservations exist  </li>
     *     <li>Associated movie cannot be changed when reservations exist</li>
     *     <li>Associated cinema cannot be changed when reservations exist</li>
     * </ul>
     *
     * <p>These checks are performed while holding a pessimistic write lock within the current transaction</p>

     * <p>Lifecycle rules:</p>
     * <ul>
     *     <li>New future screenings are active.</li>
     *     <li>Past screenings are inactive.</li>
     *     <li>Inactive future screenings remain inactive.</li>
     *     <li>Rescheduling a past screening to the future explicitly reactivates it</li>
     *     <li>the movie must be offered by the cinema </li>
     * </ul>
     *
     * @param id the screening ID, or null when creating a screening
     * @param dateTime the scheduled date and time
     * @param availableSeats the number of available seats
     * @param price the ticket price
     * @param movieId the movie ID
     * @param cinemaId the cinema ID
     * @return the saved screening
     * @throws java.util.NoSuchElementException if an existing screening or requested movie cannot be found
     * @throws IllegalStateException if reservation integrity or screening lifecycle rules are violated
     * @throws IllegalArgumentException if a new screening has no movie or the requested cinema does not exist
     */
    @Transactional
    public Seance save(Long id, LocalDateTime dateTime, int availableSeats, BigDecimal price, Long movieId, Long cinemaId) {
        if (id == null && movieId == null) {
            throw new IllegalArgumentException("Un film est obligatoire pour créer une séance");
        }

        BigDecimal roundedPrice = price.setScale(2, RoundingMode.HALF_UP);

        Seance seance = (id != null) ? seanceRepository.findByIdForUpdate(id).orElseThrow() : new Seance();

        if (id != null && availableSeats != seance.getAvailableSeats() && reservationRepository.countBySeanceIds(List.of(id)) > 0) {
            throw new IllegalStateException("Impossible de modifier les places d'une séance ayant déjà des réservations");
        }

        Movie movie = (movieId != null) ? movieRepository.findById(movieId).orElseThrow() : seance.getMovie();

        if (movie != null && movie.isDeleted()) {
            throw new IllegalStateException("Impossible de programmer une séance pour un film supprimé");
        }

        Cinema cinema = cinemaRepository.findById(cinemaId).orElseThrow(() -> new IllegalArgumentException("Cinéma introuvable"));

        if (cinema.isDeleted()) {
            throw new IllegalStateException("Impossible de programmer une séance dans un cinéma supprimé");
        }
        if (id != null && (!Objects.equals(seance.getMovie() != null ? seance.getMovie().getId() : null,
                movie != null ? movie.getId() : null) || !Objects.equals(seance.getCinema() != null ? seance.getCinema().getId() : null,
                cinema.getId())) && reservationRepository.countBySeanceIds(List.of(id)) > 0) {

            throw new IllegalStateException(
                    "Impossible de modifier le film ou le cinéma d'une séance ayant déjà des réservations");
        }
        if (id != null && (!Objects.equals(seance.getDateTime(), dateTime) || !samePrice(seance.getPrice(), roundedPrice))
                && reservationRepository.countBySeanceIds(List.of(id)) > 0) {
            throw new IllegalStateException("Impossible de modifier la date ou le prix d'une séance ayant déjà des réservations");
        }
        if (movie != null && !cinemaRepository.existsByIdAndMovies_Id(cinema.getId(), movie.getId())) {
            throw new IllegalStateException("Impossible de programmer une séance : ce film n'est pas associé à ce cinéma");
        }

        LocalDateTime now = LocalDateTime.now(ZoneId.systemDefault());
        boolean future = !dateTime.isBefore(now);

        boolean rescheduledFromPast = id != null
                && seance.getDateTime() != null
                && seance.getDateTime().isBefore(now)
                && future;


        boolean active = future && (id == null || seance.isActive() || rescheduledFromPast);

        seance.setDateTime(dateTime);
        seance.setActive(active);
        seance.setAvailableSeats(availableSeats);
        seance.setPrice(roundedPrice);

        if (movieId != null) {
            seance.setMovie(movie);
        }

        seance.setCinema(cinema);

        return seanceRepository.save(seance);
    }

    //-----------supprimer une séance (ajout vérification de réservation)-------------
    /**
     * Deletes a screening when it has no reservations
     *
     * <p>The screening is retrieved with a pessimistic write lock before checking its reservations. This coordinates deletion
     * with concurrent booking operations using the same lock</p>
     *
     * <p>If any reservation exists, deletion is rejected and the screening remains unchanged</p>
     *
     * @param id the identifier of the screening to delete
     * @throws java.util.NoSuchElementException if the screening does not exist
     * @throws IllegalStateException if the screening has reservations
     */
    @Transactional
    public void delete(Long id) {
        Seance seance = seanceRepository.findByIdForUpdate(id).orElseThrow();

        if (reservationRepository.countBySeanceIds(List.of(id)) > 0) {
            throw new IllegalStateException("Impossible de supprimer une séance avec des réservations");
        }

        seanceRepository.delete(seance);
    }


    //--------------recherche paginé admin avec tri et filtre-----------------
    /**
     * Searches seances for the administration page with pagination, sorting
     * and archive filtering<p>
     * Before searching, seance activity status are synchronized
     *
     * @param keyword the optional movie title keyword
     * @param cinemaId the optional cinema identifier filter
     * @param showArchived whether archived seances should be included
     * @param sortField the field used for sorting
     * @param sortDir the sorting direction, either "asc" or "desc"
     * @param page the requested page index
     * @return a paginated list of seances matching the filters
     */
    @Transactional
    public Page<Seance> searchAdmin(String keyword, Long cinemaId, boolean showArchived,String sortField,
                                    String sortDir, int page) {
        syncSeanceActivityStatus();

        Sort sort = sortDir.equalsIgnoreCase("desc")
                ? Sort.by(sortField).descending()
                : Sort.by(sortField).ascending();

        Pageable pageable = PageRequest.of(page, PAGE_SIZE_ADMIN, sort);

        return seanceRepository.searchAdmin(keyword, cinemaId, showArchived, pageable);
    }

    //---------------séances d'un film sur la fiche film---------------------
    /**
     * Retrieves the cinemas where a movie still has upcoming seances
     * <p>
     * This method is used on the public movie detail page to let visitors choose a cinema.
     * Cinemas are sorted by name. Deleted cinemas, past or inactive seances and deleted movies are ignored
     *
     * @param movieId the movie identifier
     * @return the cinemas showing the movie, or an empty list when it has no upcoming seance
     */
    public List<Cinema> getCinemasWithUpcomingSeances(Long movieId) {
        return seanceRepository.findCinemasWithUpcomingSeancesByMovie(movieId);
    }

    /**
     * Builds the schedule of a movie in a cinema for the public movie detail page
     * <p>
     * The result gives the days having upcoming seances (in chronological order), the day
     * that is displayed and the seances of that day sorted by time. When the requested day has
     * no seance (or is null), the first day with seances is displayed instead
     *
     * @param movieId  the movie identifier
     * @param cinemaId the cinema identifier
     * @param day      the requested day, or null for the first day with seances
     * @return the schedule, with no day and no seance when there is no upcoming seance
     */
    public Schedule getSchedule(Long movieId, Long cinemaId, LocalDate day) {
        List<Seance> upcoming = getByMovieAndCinema(movieId, cinemaId);

        List<LocalDate> days = upcoming.stream()
                .map(seance -> seance.getDateTime().toLocalDate())
                .distinct()
                .toList();

        if (days.isEmpty()) {
            return new Schedule(days, null, List.of());
        }

        LocalDate selectedDay = day != null && days.contains(day) ? day : days.get(0);
        List<Seance> seancesOfDay = upcoming.stream()
                .filter(seance -> seance.getDateTime().toLocalDate().equals(selectedDay))
                .toList();

        return new Schedule(days, selectedDay, seancesOfDay);
    }

    /**
     * Seances of a movie in one cinema, organised by day
     *
     * @param days        the days having upcoming seances, in chronological order
     * @param selectedDay the day whose seances are listed, or null when there is none
     * @param seances     the seances of the selected day, sorted by time
     */
    public record Schedule(List<LocalDate> days, LocalDate selectedDay, List<Seance> seances) {
        /**
         * Copies both lists so the schedule cannot be modified from outside
         */
        public Schedule {
            days = List.copyOf(days);
            seances = List.copyOf(seances);
        }
    }

    /**
     * Deletes selected screenings after acquiring pessimistic locks.
     *
     * <p>Duplicate identifiers are removed before checking reservations and performing the deletion</p>
     *
     * <p>Screenings are locked in ascending identifier order.
     * If a screening does not exist or has reservations, the deletion is aborted</p>
     *
     * @param ids the screening identifiers to delete
     * @return the number of distinct screenings deleted
     * @throws NoSuchElementException if a screening does not exist
     * @throws IllegalStateException if any screening has reservations
     */
    @Transactional
    public int deleteSelected(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }

        List<Long> distinctIds = ids.stream().distinct().toList();

        lockSeancesForDeletion(distinctIds);

        ensureSeancesHaveNoReservations(distinctIds);
        seanceRepository.deleteAllByIdInBatch(distinctIds);

        return distinctIds.size();
    }



    /**
     * Deletes all screenings matching the current admin filters.
     *
     * <p>Matching screenings are locked in ascending identifier order before checking their reservations and performing
     * the bulk deletion</p>

     * <p>The transaction uses READ_COMMITTED so that the reservation check, executed after the locks are acquired,
     * sees reservations committed while waiting for the locks</p>
     *
     * @param keyword the search keyword used in the admin page
     * @param cinemaId the selected cinema identifier, or null
     * @param showArchived whether archived screenings are included
     * @return the number of deleted screenings
     * @throws NoSuchElementException if a selected screening no longer exists
     * @throws IllegalStateException if one or more screenings have existing reservations
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int deleteByAdminFilters(String keyword, Long cinemaId, boolean showArchived) {

        syncSeanceActivityStatus();

        List<Long> ids = seanceRepository.findIdsByAdminFilters(keyword, cinemaId, showArchived);

        if (ids.isEmpty()) {
            return 0;
        }

        lockSeancesForDeletion(ids);

        ensureSeancesHaveNoReservations(ids);

        seanceRepository.deleteAllByIdInBatch(ids);

        return ids.size();
    }


    /**
     * Acquires pessimistic locks on screenings before deletion
     *
     * <p>Identifiers are deduplicated and sorted in ascending order to establish a deterministic locking protocol</p>
     *
     * <p>All locks are held until the surrounding transaction ends</p>
     *
     * @param ids the screening identifiers to lock
     * @throws NoSuchElementException if a screening does not exist
     */
    private void lockSeancesForDeletion(List<Long> ids) {
        List<Long> orderedIds = ids.stream().distinct().sorted().toList();

        for (Long id : orderedIds) {
            seanceRepository.findByIdForUpdate(id)
                    .orElseThrow(() -> new NoSuchElementException("Séance introuvable : " + id));
        }
    }


    /**
     * Ensures that none of the given seances are linked to existing reservations
     *
     * @param seanceIds the seance identifiers to check
     * @throws IllegalStateException if at least one seance has an existing reservation
     */
    private void ensureSeancesHaveNoReservations(List<Long> seanceIds) {
        if (seanceIds == null || seanceIds.isEmpty()) {
            return;
        }
        long reservationCount = reservationRepository.countBySeanceIds(seanceIds);
        if (reservationCount > 0) {
            throw new IllegalStateException("Impossible de supprimer une ou plusieurs séances car elles possèdent déjà des réservations");
        }
    }

    /**
     * Synchronizes screening activity based on the current date
     *
     * <p>Past active screenings are automatically archived</p>
     *
     * <p>Future inactive screenings are never reactivated
     * automatically. Reactivation requires an explicit
     * rescheduling operation through the service</p>
     *
     * <p>This preserves intentional deactivation and prevents
     * previously archived screenings from becoming available
     * unexpectedly</p>
     */
    public void syncSeanceActivityStatus() {
        seanceRepository.archivePastSeances(LocalDateTime.now(ZoneId.systemDefault()));
    }

    /**
     * Compares two prices by value, ignoring the scale (10.0 and 10.00 are the same price)
     */
    private static boolean samePrice(BigDecimal a, BigDecimal b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.compareTo(b) == 0;
    }
}
