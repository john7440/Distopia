package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.ReservationRepository;
import fr.fms.Distopia.dao.SeanceRepository;
import fr.fms.Distopia.dao.UserRepository;
import fr.fms.Distopia.entities.Reservation;
import fr.fms.Distopia.entities.Seance;
import fr.fms.Distopia.entities.User;
import fr.fms.Distopia.exceptions.NoSeatsAvailableException;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Service responsible for reservation business operations.
 * <p>
 * It retrieves user reservations and creates bookings while protecting seat
 * updates with a pessimistic lock.
 */
@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final SeanceRepository seanceRepository;

    public  ReservationService(ReservationRepository reservationRepository, UserRepository userRepository,
                               SeanceRepository seanceRepository) {
        this.reservationRepository = reservationRepository;
        this.userRepository = userRepository;
        this.seanceRepository = seanceRepository;
    }

    private static final Logger logger = LoggerFactory.getLogger(ReservationService.class);

    //--------reservations d'un utilisateur--------
    /**
     * Retrieves all reservations made by a specific user
     * <p>
     * The results are ordered chronologically by the reservation date in descending order
     * (the most recent reservations are returned first)
     *
     * @param userId the unique identifier of the user
     * @return a list of {@link Reservation} objects belonging to the specified user
     */
    public List<Reservation> getByUser(Long userId){
        return reservationRepository.findByUserIdOrderByReservedAtDesc(userId);
    }

    /**
     * Retrieves the reservations of a user, split between upcoming and past seances
     * <p>
     * Upcoming reservations are sorted by seance date (the next one first), past reservations
     * by seance date in descending order (the most recent one first)
     *
     * @param userId the unique identifier of the user
     * @return the upcoming and past reservations of the user
     */
    public ReservationHistory getHistoryByUser(Long userId) {
        LocalDateTime now = LocalDateTime.now(ZoneId.systemDefault());
        Comparator<Reservation> bySeanceDate = Comparator.comparing(reservation -> reservation.getSeance().getDateTime());

        List<Reservation> reservations = getByUser(userId);

        List<Reservation> upcoming = reservations.stream()
                .filter(reservation -> reservation.getSeance().getDateTime().isAfter(now))
                .sorted(bySeanceDate)
                .toList();

        List<Reservation> past = reservations.stream()
                .filter(reservation -> !reservation.getSeance().getDateTime().isAfter(now))
                .sorted(bySeanceDate.reversed())
                .toList();

        return new ReservationHistory(upcoming, past);
    }

    /**
     * Reservations of a user, split by seance date
     *
     * @param upcoming the reservations of seances still to come, the next one first
     * @param past     the reservations of seances already played, the most recent one first
     */
    public record ReservationHistory(List<Reservation> upcoming, List<Reservation> past) {
        /**
         * Copies both lists so the history cannot be modified from outside
         */
        public ReservationHistory {
            upcoming = List.copyOf(upcoming);
            past = List.copyOf(past);
        }

        /**
         * @return the total number of reservations
         */
        public int total() {
            return upcoming.size() + past.size();
        }
    }

    //------------------créer une réservation---------------
    /**
     * Creates or updates a reservation for a specific seance and user<p>
     * <strong>Concurrency handling:</strong> the seance is retrieved with a pessimistic
     * write lock to prevent two concurrent reservations from overselling the same seats
     * <p>
     * <strong>Business rules:</strong> a reservation is refused if the requested quantity
     * is invalid, if the seance is inactive, if the seance is already past, if the movie
     * is soft-deleted or if there are not enough seats available.
     * <p>
     * If the user already has a reservation for the same seance, the existing reservation
     * quantity is increased instead of creating a duplicate reservation.
     *
     * <p>Pricing rules:</p>
     * <ul>
     *     <li>The current screening price is captured when a new reservation is created</li>
     *     <li>The historical unit price is stored with two decimal places using BigDecimal</li>
     *     <li>When additional seats are booked, the original unit price remains unchanged</li>
     * </ul>
     * <p>When multiple reservations exist for the same user and screening, their historical unit prices must be numerically
     * identical before consolidation</p>
     *
     * <p>Reservations with different or missing historical prices cannot be merged .
     * Validation happens before changing available seats or modifying reservation records</p>
     *
     * <p>The total reservation amount can be calculated by multiplying the historical unit price by the quantity</p>
     *
     * @param seanceId the unique identifier of the seance to book
     * @param userId   the unique identifier of the user making the reservation
     * @param quantity the number of seats being reserved
     * @return the created or updated {@link Reservation} entity
     * @throws java.util.NoSuchElementException if either the seance or the user is not found
     * @throws IllegalStateException if the seance is no longer available for reservation
     * @throws IllegalArgumentException if the requested quantity is less than one
     * @throws NoSeatsAvailableException if the requested quantity is greater than the available seats
     * @throws IllegalStateException if duplicate reservations have inconsistent historical prices
     */
    @Transactional
    public Reservation createReservation(Long seanceId, Long userId, int quantity){
        Seance seance = seanceRepository.findByIdForUpdate(seanceId).orElseThrow();
        User user = userRepository.findById(userId).orElseThrow();

        validateReservationRequest(seance, quantity);

        List<Reservation> existingList = reservationRepository.findAllByUserIdAndSeanceId(userId, seanceId);

        if (existingList.size() > 1) {
            BigDecimal referencePrice = existingList.get(0).getUnitPriceAtBooking();

            boolean inconsistentPrices = referencePrice == null || existingList.stream().anyMatch(reservation ->
                    reservation.getUnitPriceAtBooking() == null || referencePrice.compareTo(reservation.getUnitPriceAtBooking()) != 0);

            if (inconsistentPrices) {
                throw new IllegalStateException("Impossible de fusionner des réservations avec des prix historiques incohérents");
            }
        }

        seance.setAvailableSeats(seance.getAvailableSeats() - quantity);
        seanceRepository.save(seance);

        if (!existingList.isEmpty()) {
            Reservation resa = existingList.get(0);
            int existingQuantity = existingList.stream().mapToInt(Reservation::getQuantity).sum();

            if (existingList.size() > 1) {
                reservationRepository.deleteAll(existingList.subList(1, existingList.size()));
            }
            resa.setQuantity(existingQuantity + quantity);

            return reservationRepository.save(resa);
        }


        Reservation reservation = new Reservation();
        reservation.setReservedAt(LocalDateTime.now(ZoneId.systemDefault()));
        reservation.setSeance(seance);
        reservation.setUser(user);
        reservation.setQuantity(quantity);
        reservation.setUnitPriceAtBooking(seance.getPrice().setScale(2, RoundingMode.HALF_UP));

        logger.info("Reservation created: userId={}, seanceId={}, quantity={}", userId, seanceId, quantity);

        return reservationRepository.save(reservation);
    }

    /**
     * Validates that a reservation request can be accepted for the selected seance<p>
     * A reservation is considered valid only when the requested quantity is positive,
     * the seance is active, the seance is scheduled in the future, the related movie
     * is not soft-deleted and enough seats are still available.
     *
     * @param seance the seance selected for reservation
     * @param quantity the requested number of seats
     * @throws IllegalArgumentException if the requested quantity is less than one
     * @throws IllegalStateException if the seance or movie is no longer available
     * @throws NoSeatsAvailableException if the requested quantity exceeds available seats
     */
    private void validateReservationRequest(Seance seance, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("La quantité doit être supérieure à 0");
        }
        if (!seance.isActive() || seance.getDateTime().isBefore(LocalDateTime.now(ZoneId.systemDefault()))) {
            throw new IllegalStateException("Cette séance n'est plus disponible à la réservation");
        }
        if (seance.getMovie() == null || seance.getMovie().isDeleted()) {
            throw new IllegalStateException("Ce film n'est plus disponible à la réservation");
        }
        if (seance.getCinema() == null || seance.getCinema().isDeleted()) {
            throw new IllegalStateException("Ce cinéma n'est plus disponible à la réservation");
        }
        if (seance.getAvailableSeats() < quantity){
            throw new NoSeatsAvailableException("Seulement " + seance.getAvailableSeats() + " places disponibles");
        }
    }

    /**
     * Checks whether a user already has a reservation
     * for a specific seance
     *
     * @param userId the user identifier
     * @param seanceId the seance identifier
     * @return true if the reservation already exists, otherwise false
     */
    public boolean existsByUserAndSeance(Long userId, Long seanceId) {
        return reservationRepository.existsByUserIdAndSeanceId(userId, seanceId);
    }

    /**
     * Retrieves a seance, to send the user back to the page where it can be booked
     * @param seanceId the seance identifier
     * @return the seance, or empty if it does not exist
     */
    public Optional<Seance> findSeance(Long seanceId) {
        return seanceRepository.findById(seanceId);
    }
}
