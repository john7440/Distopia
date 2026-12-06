package fr.fms.Distopia.dao;

import fr.fms.Distopia.entities.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * JPA repository used to manage {@link Reservation} entities
 * <p>
 * Provides multiples way of retrieving Reservation
 *
 */
@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    /**
     * Retrieves a list of Reservation using userId
     *
     * @param userId the user identifier
     * @return the ordered (desc) list of Reservation for the given user
     */
    List<Reservation> findByUserIdOrderByReservedAtDesc(Long userId);

    /**
     * Checks whether at least one Reservation exists for the given user and seance
     * <p>
     * Unlike a single-result query, it does not fail when old duplicate reservations exist
     *
     * @param userId the user identifier
     * @param seanceId the seance identifier
     * @return true if the user already booked the seance
     */
    boolean existsByUserIdAndSeanceId(Long userId, Long seanceId);

    /**
     * Retrieves all Reservations using userId and seanceId
     *
     * @param userId the user identifier
     * @param seanceId the seance identifier
     * @return a list of all Reservation for provided params
     */
    List<Reservation> findAllByUserIdAndSeanceId(Long userId, Long seanceId);

    /**
     * Counts reservations linked to the given seance identifiers
     *
     * @param seanceIds the seance identifiers to check
     * @return the number of reservations linked to the given seances
     */
    @Query("""
            SELECT COUNT(r)
            FROM Reservation r
            WHERE r.seance.id IN :seanceIds
            """)
    long countBySeanceIds(@Param("seanceIds") Collection<Long> seanceIds);
}
