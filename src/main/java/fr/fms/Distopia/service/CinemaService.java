package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.CinemaRepository;
import fr.fms.Distopia.dao.TownRepository;
import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Town;

import jakarta.transaction.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * Service responsible for cinema business operations.
 * <p>
 * It centralizes public and administrative searches, cinema persistence,
 * department listing and deletion rules.
 */
@Service
public class CinemaService {

    private static final int PAGE_SIZE_PUBLIC = 12;

    private final CinemaRepository cinemaRepository;
    private final TownRepository townRepository;

    public CinemaService(CinemaRepository cinemaRepository, TownRepository townRepository) {
        this.cinemaRepository = cinemaRepository;
        this.townRepository = townRepository;
    }

    //-------find by id--------------
    /**
     * Retrieves a cinema by its unique identifier
     *
     * @param id the unique identifier of the cinema
     * @return an {@link Optional} containing the found {@link Cinema}, or empty if no cinema is found
     */
    public Optional<Cinema> findById(Long id) {
        return cinemaRepository.findById(id);
    }

    //-----------------rechercher par mot-clé (nom ou adresse)-------------------------
    /**
     * Searches cinemas visible to visitors using optional filters
     * <p>
     * This method supports combinations of:
     * <ul>
     *     <li>keyword search (name or address)</li>
     *     <li>town filter</li>
     *     <li>department filter</li>
     * </ul>
     * Results are paginated and sorted alphabetically by cinema name
     *
     * @param keyword    the keyword used to search cinemas by name or address
     * @param townId     the identifier of the selected town
     * @param department the department code filter
     * @param page       the requested page number
     * @return a paginated list of matching cinemas
     */
    public Page<Cinema> searchPublic(String keyword, Long townId, String department, int page) {
        Pageable pageable = PageRequest.of(page, PAGE_SIZE_PUBLIC, Sort.by("name").ascending());

        boolean hasK = keyword != null && !keyword.isBlank();
        boolean hasTown= townId != null;
        boolean hasDept = department != null && !department.isBlank();

        if (hasK && hasTown && hasDept)
            return cinemaRepository.searchByAllFilters(townId, department, keyword, pageable);
        if (hasK && hasTown)
            return cinemaRepository.searchByTownAndKeyword(townId, keyword, pageable);
        if (hasK && hasDept)
            return cinemaRepository.searchByDepartmentAndKeyword(department, keyword, pageable);
        if (hasTown && hasDept)
            return cinemaRepository.findByTownIdAndDepartment(townId, department, pageable);
        if (hasK)
            return cinemaRepository.searchPublic(keyword, pageable);
        if (hasTown)
            return cinemaRepository.findByTownId(townId, pageable);
        if (hasDept)
            return cinemaRepository.findByDepartmentAndDeletedFalse(department, pageable);

        return cinemaRepository.findByDeletedFalse(pageable);
    }

    //------------------recherche admin--------------------------
    /**
     * Searches active cinemas for the administration dashboard.
     *
     * <p>Soft-deleted cinemas are excluded by default to preserve
     * the existing administration behavior.</p>
     *
     * @param keyword the optional search keyword
     * @param sortField the field used for sorting
     * @param sortDir the sorting direction
     * @param page the requested page number
     * @return a page of non-deleted cinemas
     */
    public Page<Cinema> searchAdmin(String keyword, String sortField, String sortDir, int page) {
        return searchAdmin(keyword, sortField, sortDir, page, false);
    }


    /**
     * Searches cinemas for the administration dashboard with
     * optional inclusion of soft-deleted cinemas.
     *
     * <p>When {@code includeDeleted} is false, only active cinemas
     * are returned. When true, both active and deleted cinemas
     * are included, including during keyword searches.</p>
     *
     * <p>Pagination and sorting are applied consistently in
     * both modes. Public cinema searches are unaffected.</p>
     *
     * @param keyword the optional cinema or town search keyword
     * @param sortField the field used for sorting
     * @param sortDir the sorting direction (asc or desc)
     * @param page the requested page number
     * @param includeDeleted whether to include soft-deleted cinemas
     * @return a page of cinemas matching the requested filters
     */
    public Page<Cinema> searchAdmin(String keyword, String sortField, String sortDir, int page, boolean includeDeleted) {
        Sort sort = Sort.by(Sort.Direction.fromString(sortDir), sortField);

        Pageable pageable = PageRequest.of(page, 12, sort);

        if (keyword != null && !keyword.isBlank()) {
            return includeDeleted ? cinemaRepository.searchAdminIncludingDeleted(keyword, pageable)
                    : cinemaRepository.searchAdmin(keyword, pageable);
        }

        return includeDeleted ? cinemaRepository.findAll(pageable) : cinemaRepository.findByDeletedFalse(pageable);
    }


    //-----------afficher tous les cinémas-------------
    /**
     * Retrieves all non-deleted cinemas
     *
     * @return a list of all {@link Cinema} objects in the database
     */
    public List<Cinema> getAll() {
        return cinemaRepository.findByDeletedFalse();
    }

    //-----------------------créer ou modifier un cinéma----------------
    /**
     * Creates a new cinema or updates an existing one
     * <p>
     * If an ID is provided, the method attempts to fetch and update the existing cinema.
     * If the ID is null or the cinema is not found, a new {@link Cinema} instance is created
     *
     * <p>Soft-delete lifecycle:</p>
     * <ul>
     *     <li>New cinemas are active by default</li>
     *     <li>Updating an active cinema preserves its active status</li>
     *     <li>Updating a soft-deleted cinema preserves its deleted status</li>
     *     <li>Restoring a deleted cinema requires an explicit restoration operation</li>
     * </ul>
     *
     * <p>Regular updates never change the cinema's soft-delete state</p>
     *
     *
     * @param id the unique identifier of the cinema to update, or null to create a new one
     * @param name the name of the cinema
     * @param address the address of the cinema
     * @param townId the identifier of the town where the cinema is located
     * @param website the website URL
     * @param latitude the latitude of the cinema
     * @param longitude the longitude of the cinemas
     * @param imageUrl an image URL about the cinema
     * @param department the departement where the cinemas are located
     * @return the saved or updated {@link Cinema} entity
     * @throws java.util.NoSuchElementException if the provided identifier does not match an existing cinema
     * @throws IllegalArgumentException if the requested town identifier does not match an existing town
     * @throws IllegalStateException if another cinema already uses the same name and address
     */
    public Cinema save(Long id, String name, String address, Long townId, String website, Double latitude, Double longitude,
                       String imageUrl, String department) {

        Cinema cinema = (id != null) ? cinemaRepository.findById(id).orElseThrow() : new Cinema();

        Town selectedTown = null;

        if (townId != null) {
            selectedTown = townRepository.findById(townId).orElseThrow(() -> new IllegalArgumentException("La ville sélectionnée n'existe pas"));
        }

        Optional<Cinema> sameNameAndAddress = cinemaRepository.findByNameAndAddress(name, address);

        if (sameNameAndAddress.isPresent() && !sameNameAndAddress.get().getId().equals(id)) {
            throw new IllegalStateException(sameNameAndAddress.get().isDeleted()
                    ? "Un cinéma supprimé porte déjà ce nom et cette adresse : restaurez-le plutôt que d'en créer un nouveau"
                    : "Un cinéma avec ce nom et cette adresse existe déjà");
        }

        cinema.setName(name);
        cinema.setAddress(address);
        cinema.setWebsite(website);
        cinema.setLatitude(latitude);
        cinema.setLongitude(longitude);
        cinema.setImageUrl(imageUrl);
        cinema.setDepartment(department);
        cinema.setTown(selectedTown);

        return cinemaRepository.save(cinema);
    }


    /**
     * Retrieves all distinct cinema departments stored in the database
     *
     * @return a list of unique department codes
     */
    public List<String> getAllDepartments() {
        return cinemaRepository.findDistinctDepartments();
    }

    //--------------soft delete cinéma ----------------
    /**
     * Soft-deletes a cinema and deactivates its future screenings
     *
     * <p>The cinema remains in the database to preserve its relationships and reservation history</p>
     *
     * <p>Future screenings are marked as inactive to prevent new reservations.
     * Their available seat counts are preserved</p>
     *
     * <p>Past screenings and screenings without a scheduled date are left unchanged</p>
     *
     * <p>The operation is transactional so that the cinema deletion
     * flag and changes to managed screenings belong to the same
     * transaction</p>
     *
     * @param id the identifier of the cinema to soft-delete
     */
    @Transactional
    public void delete(Long id) {
        cinemaRepository.findById(id).ifPresent(cinema -> {
            cinema.setDeleted(true);

            if (cinema.getSeances() != null) {
                cinema.getSeances().forEach(seance -> {
                    if (seance.getDateTime() != null && seance.getDateTime().isAfter(LocalDateTime.now(ZoneId.systemDefault()))) {
                        seance.setActive(false);
                    }
                });
            }
            cinemaRepository.save(cinema);
        });
    }


    /**
     * Explicitly restores a previously soft-deleted cinema
     *
     * <p>Restoration clears the cinema's deleted flag without modifying associated screenings, their activation states
     * or their remaining seat counts</p>
     *
     * <p>The operation is idempotent: restoring an already active cinema does not perform another database update </p>
     *
     * @param id the identifier of the cinema to restore
     * @return true if the cinema was restored, false if already active
     * @throws java.util.NoSuchElementException if the cinema does not exist
     */
    @Transactional
    public boolean restore(Long id) {
        Cinema cinema = cinemaRepository.findById(id).orElseThrow();

        if (!cinema.isDeleted()) {
            return false;
        }

        cinema.setDeleted(false);
        cinemaRepository.save(cinema);

        return true;
    }

}
