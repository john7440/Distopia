package fr.fms.Distopia.dao;

import fr.fms.Distopia.entities.Cinema;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * JPA repository used to manage {@link Cinema} entities
 * <p>
 * Provides CRUD operations as well as custom search
 * and filtering queries for public and administrative views
 */
@Repository
public interface CinemaRepository extends JpaRepository<Cinema,Long> {

    /**
     * Checks whether a non-deleted cinema already exists
     * using its name and town name
     *
     * @param name the cinema name
     * @param townName the town name
     * @return true if the cinema already exists and is not deleted, otherwise false
     */
    boolean existsByNameAndTown_NameAndDeletedFalse(String name, String townName);


    /**
     * Checks whether a cinema already exists with the given name and town, regardless of its soft-delete status
     *
     * <p>This prevents CSV imports from recreating cinemas that have been soft-deleted. Restoration must
     * remain an explicit administrator operation</p>
     *
     * @param name the cinema name
     * @param townName the town name
     * @return true if a matching cinema exists, including deleted ones
     */
    boolean existsByNameAndTown_Name(String name, String townName);

    /**
     * Checks whether a cinema already exists with the given name and address, regardless of its soft-delete status
     *
     * <p>Matches the database unique constraint (name, address). Including deleted cinemas prevents CSV
     * imports from recreating soft-deleted cinemas; restoration must remain an explicit administrator operation</p>
     *
     * @param name the cinema name
     * @param address the cinema address
     * @return true if a matching cinema exists, including deleted ones
     */
    boolean existsByNameAndAddress(String name, String address);

    /**
     * Checks whether a cinema offers a movie, using the cinema_movie association table
     *
     * <p>Used to ensure that a screening is only scheduled for a movie the cinema actually offers</p>
     *
     * @param cinemaId the cinema identifier
     * @param movieId the movie identifier
     * @return true if the movie is associated with the cinema
     */
    boolean existsByIdAndMovies_Id(Long cinemaId, Long movieId);

    /**
     * Finds the cinema with the given name and address, regardless of its soft-delete status
     *
     * @param name the cinema name
     * @param address the cinema address
     * @return the matching cinema, or empty if none exists
     */
    Optional<Cinema> findByNameAndAddress(String name, String address);


    /**
     * Retrieves all non-deleted cinemas
     *
     * @return the list of available cinemas
     */
    List<Cinema> findByDeletedFalse();

    /**
     * Retrieves non-deleted cinemas with pagination
     *
     * @param pageable the pagination configuration
     * @return a paginated list of available cinemas
     */
    Page<Cinema> findByDeletedFalse(Pageable pageable);

    /**
     * Searches non-deleted cinemas for the administration dashboard
     * <p>
     * Matches cinemas using cinema name or town name
     *
     * @param keyword the keyword used for the search
     * @param pageable the pagination configuration
     * @return a paginated list of matching cinemas
     */
    @Query("""
        SELECT c
        FROM Cinema c
        LEFT JOIN c.town t
        WHERE c.deleted = false
        AND (LOWER(c.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(t.name) LIKE LOWER(CONCAT('%', :keyword, '%')))
        """)
    Page<Cinema> searchAdmin(@Param("keyword") String keyword, Pageable pageable);


    /**
     * Searches cinemas by name or town, including soft-deleted cinemas
     *
     * <p>Unlike {@link #searchAdmin(String, Pageable)}, this query does not filter on the cinema's deleted status</p>
     *
     * <p>This method is intended for administrative use only</p>
     *
     * @param keyword the cinema or town search keyword
     * @param pageable the pagination and sorting configuration
     * @return a page of matching cinemas, including deleted ones
     */
    @Query("""
    SELECT c FROM Cinema c LEFT JOIN c.town t WHERE LOWER(c.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
    OR LOWER(t.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
    """)
    Page<Cinema> searchAdminIncludingDeleted(
            @Param("keyword") String keyword,
            Pageable pageable);

    /**
     * Retrieves cinemas belonging to a specific town
     *
     * @param townId the town identifier
     * @param pageable the pagination configuration
     * @return a paginated list of cinemas in the given town
     */
    @Query("SELECT c FROM Cinema c WHERE c.deleted = false AND c.town.id = :townId")
    Page<Cinema> findByTownId(@Param("townId") Long townId, Pageable pageable);

    /**
     * Searches cinemas visible to visitors
     * <p>
     * Matches cinemas using:
     * <ul>
     *     <li>cinema name</li>
     *     <li>cinema address</li>
     *     <li>town name</li>
     * </ul>
     *
     * @param k the keyword used for the search
     * @param pageable the pagination configuration
     * @return a paginated list of matching cinemas
     */
    @Query("""
        SELECT c
        FROM Cinema c
        LEFT JOIN c.town t
        WHERE c.deleted = false
        AND (LOWER(c.name) LIKE LOWER(CONCAT('%', :k, '%'))
            OR LOWER(c.address) LIKE LOWER(CONCAT('%', :k, '%'))
            OR LOWER(t.name) LIKE LOWER(CONCAT('%', :k, '%')))
        """)
    Page<Cinema> searchPublic(@Param("k") String k, Pageable pageable);

    /**
     * Searches non-deleted cinemas using both town and keyword filters
     *
     * @param townId the town identifier
     * @param k the keyword used for the search
     * @param pageable the pagination configuration
     * @return a paginated list of matching cinemas
     */
    @Query("SELECT c FROM Cinema c LEFT JOIN c.town t " +
            "WHERE c.deleted = false AND c.town.id = :townId " +
            "AND (LOWER(c.name) LIKE LOWER(CONCAT('%', :k, '%')) " +
            "OR LOWER(c.address) LIKE LOWER(CONCAT('%', :k, '%')))")
    Page<Cinema> searchByTownAndKeyword(@Param("townId") Long townId,
                                        @Param("k") String k,
                                        Pageable pageable);

    /**
     * Retrieves cinemas belonging to a department
     *
     * @param department the department code
     * @param pageable the pagination configuration
     * @return a paginated list of cinemas in the department
     */
    Page<Cinema> findByDepartmentAndDeletedFalse(String department, Pageable pageable);

    /**
     * Searches non-deleted cinemas using both department and keyword filters
     *
     * @param dept the department code
     * @param k the keyword used for the search
     * @param pageable the pagination configuration
     * @return a paginated list of matching cinemas
     */
    @Query("SELECT c FROM Cinema c LEFT JOIN c.town t " +
            "WHERE c.deleted = false AND c.department = :dept " +
            "AND (LOWER(c.name) LIKE LOWER(CONCAT('%', :k, '%')) " +
            "OR LOWER(c.address) LIKE LOWER(CONCAT('%', :k, '%')) " +
            "OR LOWER(t.name) LIKE LOWER(CONCAT('%', :k, '%')))")
    Page<Cinema> searchByDepartmentAndKeyword(@Param("dept") String dept,
                                              @Param("k") String k,
                                              Pageable pageable);

    /**
     * Retrieves non-deleted cinemas matching both town and department filters
     *
     * @param townId the town identifier
     * @param dept the department code
     * @param pageable the pagination configuration
     * @return a paginated list of matching cinemas
     */
    @Query("SELECT c FROM Cinema c " +
            "WHERE c.deleted = false AND c.town.id = :townId AND c.department = :dept")
    Page<Cinema> findByTownIdAndDepartment(@Param("townId") Long townId,
                                           @Param("dept") String dept,
                                           Pageable pageable);

    /**
     * Retrieves all distinct (non-deleted) cinema departments
     *
     * @return the list of unique department codes
     */
    @Query("SELECT DISTINCT c.department FROM Cinema c " +
            "WHERE c.deleted = false AND c.department IS NOT NULL ORDER BY c.department")
    List<String> findDistinctDepartments();

    /**
     * Searches non-deleted cinemas using town, department
     * and keyword filters simultaneously
     *
     * @param townId the town identifier
     * @param dept the department code
     * @param k the keyword used for the search
     * @param pageable the pagination configuration
     * @return a paginated list of matching cinemas
     */
    @Query("SELECT c FROM Cinema c LEFT JOIN c.town t " +
            "WHERE c.deleted = false " +
            "AND c.town.id = :townId "+
            "AND c.department = :dept " +
            "AND (LOWER(c.name) LIKE LOWER(CONCAT('%', :k, '%')) " +
            "OR LOWER(c.address) LIKE LOWER(CONCAT('%', :k, '%')))")
    Page<Cinema> searchByAllFilters(@Param("townId") Long townId,
                                    @Param("dept") String dept,
                                    @Param("k") String k,
                                    Pageable pageable);
}

