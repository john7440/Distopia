package fr.fms.Distopia.web;

import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.ImportType;
import fr.fms.Distopia.service.CinemaCsvImporter;
import fr.fms.Distopia.service.CinemaService;
import fr.fms.Distopia.service.ImportLogService;
import fr.fms.Distopia.service.TownService;

import fr.fms.Distopia.web.form.CinemaForm;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;

import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * Controller responsible for handling cinema-related web requests,
 * including both public views and administrative management
 */
@Controller
public class CinemaController {

    private final CinemaService cinemaService;
    private final TownService townService;
    private final CinemaCsvImporter cinemaCsvImporter;
    private final ImportLogService importLogService;

    public CinemaController(CinemaService cinemaService, TownService townService, CinemaCsvImporter cinemaCsvImporter,
                            ImportLogService importLogService) {
        this.cinemaService = cinemaService;
        this.townService = townService;
        this.cinemaCsvImporter = cinemaCsvImporter;
        this.importLogService = importLogService;
    }

    private static final String CINEMAS = "cinemas";
    private static final String ADMIN_REDIRECT = "redirect:/admin/cinemas";
    private static final String ERROR = "error";
    private static final String MESSAGE = "message";

    /** Fields the admin cinema list can be sorted by: any other value falls back to the name */
    private static final Set<String> ADMIN_SORT_FIELDS = Set.of("name", "town.name");

    //---------pour visiteur — cinémas d'une ville-----------------
    /**
     * Displays public cinemas with optional filters<p>
     * Supported filters:
     * <ul>
     *     <li>town</li>
     *     <li>keyword</li>
     *     <li>department</li>
     * </ul><p>
     * Note: results are paginated
     *
     * @param townId the selected town identifier
     * @param keyword the keyword used for cinema search
     * @param department the selected department code
     * @param page the requested page number
     * @param model the Spring {@link Model} used to pass data to the view
     * @return the public cinemas page
     */
    @GetMapping("/cinemas")
    public String cinemasByTown(@RequestParam(required = false)Long townId,
                                @RequestParam(required = false) String keyword,
                                @RequestParam(required = false) String department,
                                @RequestParam(defaultValue = "0") int page,Model model){

        // une page négative ferait échouer la pagination : on revient à la première page
        page = Math.max(page, 0);
        Page<Cinema> cinemaPage = cinemaService.searchPublic(keyword, townId,department, page);
        List<String> departments = cinemaService.getAllDepartments();

        model.addAttribute("towns", townService.getAll());
        model.addAttribute(CINEMAS,cinemaPage.getContent());
        model.addAttribute("cinemaPage", cinemaPage);
        model.addAttribute("pages", new int[cinemaPage.getTotalPages()]);
        model.addAttribute("currentPage", page);
        model.addAttribute("selectedTownId",townId);
        model.addAttribute("keyword",keyword != null ? keyword : "");
        model.addAttribute("departments", departments);
        model.addAttribute("selectedDepartment", department);
        return CINEMAS;
    }

    //--------------importer cinémas----------------------------------------
    /**
     * Imports cinemas from the configured CSV file<p>
     * Import statistics are stored as flash messages
     * @param redirectAttributes the Spring {@link RedirectAttributes} used for flash messages
     * @return a redirect to the cinema administration page
     */
    @PostMapping("/admin/import-cinemas")
    public String importCinemas(RedirectAttributes redirectAttributes){
        try {
            CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();
            String summary = result.imported() + " cinémas importés, " + result.skipped() + " ignorés";
            redirectAttributes.addFlashAttribute(MESSAGE, summary);
            importLogService.record(ImportType.CINEMA_CSV, summary,
                    Map.of("imported", result.imported(), "skipped", result.skipped()), List.of());
        }catch (Exception e){
            redirectAttributes.addFlashAttribute(ERROR, "Erreur import : " + e.getMessage());
            // un échec est aussi journalisé, pour garder la trace de la tentative
            importLogService.record(ImportType.CINEMA_CSV, "Échec de l'import", Map.of(), List.of(String.valueOf(e.getMessage())));
        }
        return ADMIN_REDIRECT;
    }

    //------------pour admin - page de gestion des cinémas-------------
    /**
     * Displays the cinema administration page
     * <p>
     * Supports:
     * <ul>
     *     <li>keyword search</li>
     *     <li>pagination</li>
     *     <li>sorting</li>
     *     <li>cinema edition</li>
     * </ul>
     *
     * @param keyword the search keyword
     * @param page the requested page number
     * @param sortField the selected sorting field
     * @param sortDir the sorting direction
     * @param editId the identifier of the cinema being edited
     * @param includeDeleted whether to include soft-deleted cinemas
     * @param model the Spring {@link Model} used to pass data to the view
     * @return the cinema administration page
     */
    @GetMapping("/admin/cinemas")
    public String adminCinemas(@RequestParam(required = false) String keyword,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "name") String sortField,
                               @RequestParam(defaultValue = "asc")String sortDir,
                               @RequestParam(required = false) Long editId,
                               @RequestParam(defaultValue = "false") boolean includeDeleted,
                               Model model) {

        // un tri ou une page invalide (URL modifiée à la main) ferait échouer la requête : on revient aux valeurs par défaut
        sortField = ADMIN_SORT_FIELDS.contains(sortField) ? sortField : "name";
        sortDir = "desc".equalsIgnoreCase(sortDir) ? "desc" : "asc";
        page = Math.max(page, 0);

        Page<Cinema> cinemaPage = cinemaService.searchAdmin(keyword, sortField, sortDir, page, includeDeleted);

        Cinema cinemaToEdit = (editId != null) ? cinemaService.findById(editId).orElse(new Cinema()) : new Cinema();

        model.addAttribute("cinemaPage",    cinemaPage);
        model.addAttribute(CINEMAS,cinemaPage.getContent());
        model.addAttribute("pages",         new int[cinemaPage.getTotalPages()]);
        model.addAttribute("currentPage",   page);
        model.addAttribute("keyword",       keyword);
        model.addAttribute("sortField",     sortField);
        model.addAttribute("sortDir",       sortDir);
        model.addAttribute("reverseSortDir", sortDir.equals("asc") ? "desc" : "asc");
        model.addAttribute("towns",         townService.getAll());
        model.addAttribute("cinemaToEdit",   cinemaToEdit);
        model.addAttribute("includeDeleted", includeDeleted);

        return "admin-cinemas";
    }

    //--------------créer ou modifier un cinéma -----------------------
    /**
     * Creates or updates a cinema <p>
     * The submitted cinema form is validated before saving.
     * If validation fails, the user is redirected back to the cinema administration page
     * with an error message stored in flash attributes
     *
     * <p>If an update targets a cinema that no longer exists, the controller handles the exception locally and redirects
     * to the administration page with an appropriate error message </p>
     *
     * @param form the validated cinema form containing cinema data
     * @param bindingResult the validation result for the submitted form
     * @param ra the Spring {@link RedirectAttributes} used to pass flash messages
     * @return a redirect to the cinema administration page
     */
    @PostMapping("/admin/saveCinema")
    public String saveCinema(@Valid @ModelAttribute CinemaForm form, BindingResult bindingResult, RedirectAttributes ra){

        if (bindingResult.hasErrors()) {
            String errorMessage = bindingResult.getAllErrors().isEmpty() ? "Données invalides"
                    : bindingResult.getAllErrors().get(0).getDefaultMessage();

            ra.addFlashAttribute(ERROR, errorMessage);

            return ADMIN_REDIRECT;
        }


        try {
            cinemaService.save(form.getId(), form.getName(), form.getAddress(), form.getTownId(), form.getWebsite(),
                    form.getLatitude(), form.getLongitude(), form.getImageUrl(), form.getDepartment());
            ra.addFlashAttribute(MESSAGE, form.getId() == null ? "Cinéma ajouté avec succès" : "Cinéma modifié avec succès");
        } catch (NoSuchElementException e) {
            ra.addFlashAttribute(ERROR, "Ce cinéma n'existe pas ou a été supprimé");
        } catch (IllegalStateException e) {
            ra.addFlashAttribute(ERROR, e.getMessage());
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute(ERROR, "La ville sélectionnée n'existe pas"
            );
        }
        return ADMIN_REDIRECT;
    }

    /**
     * Deletes a cinema from the database when it is not linked to any seance<p>
     * If the cinema still has associated seances, the deletion is refused and an
     * error message is displayed on the administration page.
     *
     * @param id the unique identifier of the cinema to delete
     * @param ra the Spring {@link RedirectAttributes} used to pass flash messages
     * @return a redirection URL to the admin cinemas page
     */
    @PostMapping("/admin/deleteCinema")
    public String deleteCinema(@RequestParam Long id, RedirectAttributes ra){
        try {
            cinemaService.delete(id);
            ra.addFlashAttribute(MESSAGE, "Cinéma supprimé avec succès");
        } catch (IllegalStateException e) {
            ra.addFlashAttribute(ERROR, e.getMessage());
        }
        return ADMIN_REDIRECT;
    }


    /**
     * Restores a previously soft-deleted cinema
     *
     * <p>This administrator-only operation delegates to the cinema service and does not reactivate associated screenings</p>
     *
     * <p>An already active cinema remains unchanged. Unknown cinema identifiers produce an error flash message</p>
     *
     * @param id the identifier of the cinema to restore
     * @param ra the redirect attributes used for flash messages
     * @return a redirect to the cinema administration page
     */
    @PostMapping("/admin/restoreCinema")
    public String restoreCinema(@RequestParam Long id, RedirectAttributes ra) {

        try {
            boolean restored = cinemaService.restore(id);

            if (restored) {
                ra.addFlashAttribute(MESSAGE, "Cinéma restauré avec succès");
            } else {
                ra.addFlashAttribute(MESSAGE, "Cinéma déjà actif");
            }

        } catch (NoSuchElementException e) {
            ra.addFlashAttribute(ERROR, "Cinéma introuvable");
        }

        return ADMIN_REDIRECT;
    }

}
