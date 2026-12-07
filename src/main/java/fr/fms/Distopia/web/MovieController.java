package fr.fms.Distopia.web;

import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Movie;
import fr.fms.Distopia.service.CinemaService;
import fr.fms.Distopia.service.MovieService;
import fr.fms.Distopia.service.SeanceService;
import fr.fms.Distopia.tmdb.TmdbClient;
import fr.fms.Distopia.tmdb.dto.TmdbMovieDto;
import fr.fms.Distopia.web.form.MovieForm;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

/**
 * Controller responsible for handling movie-related web requests,
 * including both public views and administrative management
 */
@Controller
public class MovieController {

    private final MovieService movieService;
    private final CinemaService cinemaService;
    private final SeanceService seanceService;
    private final TmdbClient  tmdbClient;

    public MovieController(MovieService movieService,CinemaService cinemaService,SeanceService seanceService,
                           TmdbClient tmdbClient){
        this.movieService = movieService;
        this.cinemaService = cinemaService;
        this.seanceService = seanceService;
        this.tmdbClient = tmdbClient;
    }

    //-----constantes--------------
    private static final String MOVIES = "movies";
    private static final String REDIRECT_ADMIN_MOVIES = "redirect:/admin/movies";
    private static final String MESSAGE = "message";
    private static final String ERROR = "error";
    private static final String GALLERY = "gallery";
    private static final String GALLERY_THUMB_BASE = "galleryThumbBase";
    private static final String BACKDROP_BASE = "backdropBase";
    private static final String CINEMAS = "cinemas";
    private static final String CINEMA = "cinema";

    /** Fields the public movie list can be sorted by: any other value falls back to the title */
    private static final Set<String> PUBLIC_SORT_FIELDS = Set.of("title", "releaseDate", "duration");

    /** Fields the admin movie list can be sorted by: any other value falls back to the title */
    private static final Set<String> ADMIN_SORT_FIELDS = Set.of("title", "releaseDate");

    /** Number of images displayed in the gallery of a movie page */
    private static final int GALLERY_LIMIT = 5;

    //---------------films d'un cinéma--------------------
    /**
     * Displays actives movies, optionally filtered by cinema
     * <p>
     * When a cinema is selected, only movies with at least one upcoming active seance
     * in that cinema are displayed, and the cinema is added to the model for the page header.
     * Movies can be sorted by title, release date or duration; any other sort field falls back to the title
     * @param cinemaId the selected cinema identifier
     * @param sort the sorting field
     * @param dir the sorting direction
     * @param model the Spring {@link Model} used to pass data to the view
     * @return the movies page
     */
    @GetMapping("/movies")
    public String moviesByCinema(@RequestParam(required = false) Long cinemaId,
                                 @RequestParam(defaultValue = "title") String sort,
                                 @RequestParam(defaultValue = "asc")String dir, Model model){

        // un champ de tri inconnu (URL modifiée à la main) ferait échouer la requête : on revient au titre
        String sortField = PUBLIC_SORT_FIELDS.contains(sort) ? sort : "title";
        Sort.Direction direction = dir.equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
        Sort sortObj = Sort.by(direction, sortField);

        if (cinemaId != null){
            model.addAttribute(MOVIES, movieService.getByCinemaWithUpcomingSeances(cinemaId, sortObj));
            model.addAttribute(CINEMA, cinemaService.findById(cinemaId).orElse(null));
        } else {
            model.addAttribute(MOVIES, movieService.getAllActive(sortObj));
        }
        model.addAttribute("cinemaId", cinemaId);
        model.addAttribute("sort", sortField);
        model.addAttribute("dir", direction == Sort.Direction.DESC ? "desc" : "asc");

        return MOVIES;
    }

    //--------------page de gestion des films---------------------
    /**
     * Displays the movie administration page<p>
     * Supports:
     * <ul>
     *     <li>keyword search</li>
     *     <li>pagination</li>
     *     <li>sorting</li>
     *     <li>deleted movie filtering</li>
     * </ul>
     * @param keyword the movie search keyword
     * @param page the requested page number
     * @param showDeleted whether deleted movies should be displayed
     * @param sortField the selected sorting field
     * @param sortDir the sorting direction
     * @param model the Spring {@link Model} used to pass data to the view
     * @return the movie administration page
     */
    @GetMapping("/admin/movies")
    public String adminMovies(@RequestParam(required = false) String keyword,
                              @RequestParam(defaultValue = "0")   int    page,
                              @RequestParam(defaultValue = "false") boolean showDeleted,
                              @RequestParam(defaultValue = "title")    String  sortField,
                              @RequestParam(defaultValue = "asc")      String  sortDir,
                              Model model) {
        // un tri ou une page invalide (URL modifiée à la main) ferait échouer la requête : on revient aux valeurs par défaut
        sortField = ADMIN_SORT_FIELDS.contains(sortField) ? sortField : "title";
        sortDir = "desc".equalsIgnoreCase(sortDir) ? "desc" : "asc";
        page = Math.max(page, 0);

        Page<Movie> moviePage = movieService.searchAdmin(keyword,showDeleted, sortField,sortDir,page);

        model.addAttribute("moviePage",moviePage);
        model.addAttribute(MOVIES,moviePage.getContent());
        model.addAttribute("pages", new int[moviePage.getTotalPages()]);
        model.addAttribute("currentPage", page);
        model.addAttribute("keyword", keyword);
        model.addAttribute("showDeleted",   showDeleted);
        model.addAttribute("sortField",     sortField);
        model.addAttribute("sortDir",       sortDir);
        model.addAttribute("reverseSortDir", sortDir.equals("asc") ? "desc" : "asc");
        model.addAttribute("cinemas",cinemaService.getAll());

        return "admin-movies";
    }

    //----------créer ou modifier un film-----------------------------
    /**
     * Creates or updates a movie<p>
     * The submitted movie form is validated before saving.
     * If validation fails, the user is redirected back to the movie administration page
     * with an error message stored in flash attributes<p>
     * This endpoint is used both by the manual movie creation modal and by the movie
     * edition modal
     * @param form the validated movie form containing movie data
     * @param bindingResult the validation result for the submitted form
     * @param redirectAttributes the Spring {@link RedirectAttributes} used to pass flash messages
     * @return a redirect to the movie administration page
     */
    @PostMapping("/admin/saveMovie")
    public String saveMovie(@Valid @ModelAttribute MovieForm form,
                            BindingResult bindingResult,
                            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            String errorMessage = bindingResult.getAllErrors().isEmpty()
                    ? "Données invalides"
                    : bindingResult.getAllErrors().get(0).getDefaultMessage();
            redirectAttributes.addFlashAttribute(ERROR, errorMessage);

            return REDIRECT_ADMIN_MOVIES;
        }
        try {
            movieService.save(form.getId(), form.getTmdbId(), form.getTitle(), form.getDescription(), form.getDuration(),
                    form.getGenre(), form.getImageUrl(), form.getTrailerUrl(), form.getCinemaIds(), form.getReleaseDate());
            redirectAttributes.addFlashAttribute(MESSAGE, form.getId() == null ? "Film ajouté avec succès" : "Film modifié avec succès");

        } catch (NoSuchElementException e) {
            redirectAttributes.addFlashAttribute(ERROR, "Ce film n'existe pas ou a été supprimé");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute(ERROR, e.getMessage());
        } catch (IllegalArgumentException e) {
            String errorMessage;
            if ("Le cinéma sélectionné est supprimé".equals(e.getMessage())) {
                errorMessage = "Le cinéma sélectionné est supprimé";
            } else if ("Le cinéma sélectionné n'existe pas".equals(e.getMessage())) {
                errorMessage = "Le cinéma sélectionné n'existe pas";
            } else {
                errorMessage = "La sélection du cinéma est invalide";
            }
            redirectAttributes.addFlashAttribute(ERROR, errorMessage);
        }
        return REDIRECT_ADMIN_MOVIES;
    }

    //--------suppression d'un film --------------
    /**
     * Performs a soft deletion of a movie
     * <p>
     * <strong>Security:</strong> This endpoint is restricted to administrators
     * <p>
     * <strong>Note:</strong> Instead of physically removing the movie from the database,
     * this method delegates to {@link MovieService#softDelete(Long)}, which marks the movie
     * as deleted and disables its upcoming scheduled seances.
     *
     * @param id      the unique identifier of the movie to soft-delete
     * @param redirectAttributes flash messages for the admin page
     * @return a redirection URL to the admin movies page, or the default redirection if unauthorized
     */
    @PostMapping("/admin/deleteMovie")
    public String deleteMovie(@RequestParam Long id, RedirectAttributes redirectAttributes){
        movieService.softDelete(id);
        redirectAttributes.addFlashAttribute(MESSAGE, "Film supprimé avec succès");
        return REDIRECT_ADMIN_MOVIES;
    }


    /**
     * Restores a previously soft-deleted movie
     *
     * <p>The operation is restricted to administrators through the Spring Security rules protecting /admin/**</p>
     *
     * <p>Restoring a movie does not reactivate its screenings.
     * An already active movie remains unchanged</p>
     *
     * @param id the identifier of the movie to restore
     * @param redirectAttributes flash messages for the admin page
     * @return a redirect to the movie administration page
     */
    @PostMapping("/admin/restoreMovie")
    public String restoreMovie(@RequestParam Long id, RedirectAttributes redirectAttributes) {
        try {
            boolean restored = movieService.restore(id);

            if (restored) {
                redirectAttributes.addFlashAttribute(MESSAGE, "Film restauré avec succès");
            } else {
                redirectAttributes.addFlashAttribute(MESSAGE, "Film déjà actif : aucune modification effectuée");
            }
        } catch (NoSuchElementException e) {
            redirectAttributes.addFlashAttribute(ERROR, "Film introuvable");
        }
        return REDIRECT_ADMIN_MOVIES;
    }

    /**
     * Displays the detail page of a movie<p>
     * The upcoming seances are shown for one cinema and one day at a time: the visitor picks
     * a cinema among those showing the movie, then a day among those having seances.
     * When the cinema is not given (or is not showing the movie), the first one in alphabetical
     * order is used. When the day is not given (or has no seance), the first day with seances is used<p>
     * When the movie is linked to TMDB, its image gallery is added too
     *
     * @param id the movie identifier
     * @param cinemaId the requested cinema identifier (optional)
     * @param date the requested day (optional, ISO format yyyy-MM-dd)
     * @param model the Spring {@link Model} used to pass data to the view
     * @return the movie detail page
     */
    @GetMapping("/movie")
    public String movieDetail(@RequestParam Long id,
                              @RequestParam(required = false) Long cinemaId,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                              Model model){
        Movie movie = movieService.getById(id);

        if (movie == null || movie.isDeleted()) {
            return "redirect:/movies";
        }

        List<Cinema> cinemas = seanceService.getCinemasWithUpcomingSeances(id);
        Cinema cinema = chooseCinema(cinemas, cinemaId);

        model.addAttribute("movie", movie);
        model.addAttribute(CINEMAS, cinemas);
        model.addAttribute(CINEMA, cinema);

        if (cinema != null) {
            SeanceService.Schedule schedule = seanceService.getSchedule(id, cinema.getId(), date);
            model.addAttribute("days", schedule.days());
            model.addAttribute("selectedDay", schedule.selectedDay());
            model.addAttribute("seances", schedule.seances());
        }

        addGallery(model, movie.getTmdbId());

        return "movie-detail";
    }

    /**
     * Chooses the cinema whose seances are displayed
     *
     * @param cinemas  the cinemas showing the movie, sorted by name
     * @param cinemaId the requested cinema identifier, or null
     * @return the requested cinema when it shows the movie, otherwise the first one, or null when there is none
     */
    private Cinema chooseCinema(List<Cinema> cinemas, Long cinemaId) {
        return cinemas.stream()
                .filter(cinema -> cinema.getId().equals(cinemaId))
                .findFirst()
                .orElse(cinemas.isEmpty() ? null : cinemas.get(0));
    }

    /**
     * Displays the TMDB movie detail page
     * <p>
     * If the movie already exists in the local database
     * (matched using its TMDB identifier), the user is redirected
     * to the standard movie detail page with available seances
     * <p>
     * Otherwise, the method displays a fallback TMDB-only page
     * containing movie information and trailer data
     *
     * @param tmdbId the TMDB movie identifier
     * @param model  the Spring {@link Model} used to pass data to the view
     * @return the TMDB fallback detail page, a redirect to the local movie page,
     * or the homepage if the movie cannot be found on TMDB
     */
    @GetMapping("/movie/tmdb/{tmdbId}")
    public String movieDetailTmdb(@PathVariable Long tmdbId, Model model) {
        Optional<Movie> existing =
                movieService.findByTmdbId(tmdbId);
        if (existing.isPresent()) {
            return "redirect:/movie?id=" + existing.get().getId();
        }
        TmdbMovieDto tmdbMovie =
                tmdbClient.getDetail(tmdbId);
        if (tmdbMovie == null) {
            return "redirect:/";
        }

        // fallback tmdb
        model.addAttribute("tmdbMovie", tmdbMovie);
        model.addAttribute("imgBase", TmdbClient.IMG_BASE);
        model.addAttribute("trailerUrl", tmdbClient.getTrailerUrl(tmdbId));
        addGallery(model, tmdbId);

        return "movie-detail-tmdb";
    }

    /**
     * Adds the image gallery of a movie to the model
     * <p>
     * A movie that is not linked to TMDB has no gallery. The gallery is optional:
     * when TMDB cannot provide images, the list is empty and the page is displayed without it
     *
     * @param model  the Spring {@link Model} used to pass data to the view
     * @param tmdbId the TMDB identifier of the movie, or null when the movie is not linked to TMDB
     */
    private void addGallery(Model model, Long tmdbId) {
        List<String> gallery = tmdbId == null ? List.of() : tmdbClient.getBackdropPaths(tmdbId, GALLERY_LIMIT);

        model.addAttribute(GALLERY, gallery);
        model.addAttribute(GALLERY_THUMB_BASE, TmdbClient.GALLERY_THUMB_BASE);
        model.addAttribute(BACKDROP_BASE, TmdbClient.BACKDROP_BASE);
    }
}
