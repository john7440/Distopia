package fr.fms.Distopia.tmdb.web;

import fr.fms.Distopia.entities.ImportType;
import fr.fms.Distopia.entities.Movie;
import fr.fms.Distopia.service.ImportLogService;
import fr.fms.Distopia.service.MovieService;
import fr.fms.Distopia.service.SeanceGeneratorService;
import fr.fms.Distopia.tmdb.TmdbClient;
import fr.fms.Distopia.tmdb.dto.TmdbMovieDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Controller responsible for TMDB movie import and TMDB-related
 * administration features
 * <p>
 * This controller allows administrators to:
 * <ul>
 *     <li>search movies from TMDB</li>
 *     <li>import TMDB movies into the local database</li>
 *     <li>generate fictional seances for imported movies</li>
 * </ul>
 */
@Controller
public class TmdbController {

    private final TmdbClient tmdbClient;
    private final MovieService movieService;
    private final SeanceGeneratorService seanceGeneratorService;
    private final ImportLogService importLogService;

    public TmdbController(TmdbClient tmdbClient, MovieService movieService, SeanceGeneratorService seanceGeneratorService,
                          ImportLogService importLogService) {
        this.tmdbClient = tmdbClient;
        this.movieService = movieService;
        this.seanceGeneratorService = seanceGeneratorService;
        this.importLogService = importLogService;
    }

    private static final Logger logger = LoggerFactory.getLogger(TmdbController.class);

    // -----------------admin import-movies---------------------
    /**
     * Displays the TMDB movie import page
     * <p>
     * If a search query is provided, movies matching the query
     * are retrieved from TMDB and added to the model
     * @param query the TMDB search keyword
     * @param model the Spring {@link Model} used to pass data to the view
     * @return the TMDB administration import page
     */
    @GetMapping("/admin/import-movies")
    public String importPage(@RequestParam(required = false)String query, Model model) {
        if (query != null && !query.isBlank()) {
            List<TmdbMovieDto> results = tmdbClient.search(query);
            model.addAttribute("results", results);
            model.addAttribute("query", query);
        }
        model.addAttribute("imgBase", TmdbClient.IMG_BASE);
        model.addAttribute("importHistory", importLogService.getLatest());
        return "admin-import-movies";
    }

    //--------------------importer film tmdb en bdd-------------------
    /**
     * Imports a TMDB movie into the local database
     * and generates fictional seances for it<p>
     * Imported data includes:
     * <ul>
     *     <li>title</li>
     *     <li>description</li>
     *     <li>runtime</li>
     *     <li>genre</li>
     *     <li>poster image</li>
     *     <li>trailer URL</li>
     *     <li>release date</li>
     * </ul><p>
     * <p>Before contacting TMDB, the controller checks whether the movie already exists locally</p>
     *
     * <p>Existing active movies cannot be imported again.
     * Soft-deleted movies must be explicitly restored by an administrator</p>
     *
     * <p>Rejected imports do not modify existing movies,
     * contact TMDB or generate additional screenings.</p>
     * @param tmdbId the TMDB movie identifier
     * @param query the optional TMDB search keyword
     * @param ra the Spring {@link RedirectAttributes} used for flash messages
     * @return a redirect to the TMDB import administration page
     */
    @PostMapping("/admin/import-movie")
    public String importMovie(@RequestParam Long tmdbId,@RequestParam(required = false)String query, RedirectAttributes ra) {
        logger.info("Starting TMDB movie import for id {}", tmdbId);

        Optional<Movie> existingMovie = movieService.findByTmdbId(tmdbId);

        if (existingMovie.isPresent()) {
            if (existingMovie.get().isDeleted()) {
                ra.addFlashAttribute("error", "Ce film a été supprimé et doit être restauré explicitement");
            } else {
                ra.addFlashAttribute("warning", "Ce film est déjà importé");
            }

            return redirectToImportMovies(query);
        }

        TmdbMovieDto detail = tmdbClient.getDetail(tmdbId);
        if (detail == null) {
            logger.warn("TMDB movie not found for id {}", tmdbId);
            ra.addFlashAttribute("error", "Film introuvable sur TMDB (id=" + tmdbId + ")!");
            return redirectToImportMovies(query);
        }
        String title       = detail.getTitle() != null ? detail.getTitle() : "Sans titre";
        String description = detail.getOverview() != null ? detail.getOverview() : "";
        int    duration    = detail.getRuntime() != null ? detail.getRuntime() : 0;
        String genre       = (detail.getGenres() != null && !detail.getGenres().isEmpty())
                ? detail.getGenres().get(0).getName() : "Inconnu";
        String imageUrl    = detail.getPosterPath() != null
                ? TmdbClient.IMG_BASE + detail.getPosterPath() : null;
        String trailerUrl  = tmdbClient.getTrailerUrl(tmdbId);

        LocalDate releaseDate  = null;
        String raw = detail.getReleaseDate();
        if (raw != null && !raw.isBlank()) {
            try { releaseDate = LocalDate.parse(raw); } catch (Exception ignored) {
                logger.info("TMDB movie release date not found for id {}", tmdbId);
            }
        }

        Movie saved = movieService.save(null,tmdbId, title, description, duration, genre, imageUrl, trailerUrl, null, releaseDate);

        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.generateForMovie(saved);

        ra.addFlashAttribute("message", String.format(
                "\"%s\" importé ! %d séances générées dans %d cinémas.",
                title, result.seancesCreated(),
                result.seancesCreated() / (SeanceGeneratorService.GENERATION_DAYS * SeanceGeneratorService.SLOTS_PER_DAY)
        ));

        // sans cinéma en base, aucune séance n'est générée : on le signale au lieu de l'ignorer
        if (result.hasErrors()) {
            ra.addFlashAttribute("warning", "Avertissements: " + String.join(" | ", result.errors()));
        }

        // journal des imports (MongoDB) : chaque type d'import garde ses propres informations
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("tmdbId", tmdbId);
        details.put("title", title);
        details.put("seancesCreated", result.seancesCreated());
        importLogService.record(ImportType.TMDB_MOVIE, "\"" + title + "\" importé", details, result.errors());

        // le titre vient de l'API TMDB : on retire les retours à la ligne pour ne pas falsifier les logs
        logger.info("Movie '{}' imported from TMDB id {} with {} generated seances",
                title.replaceAll("[\r\n]", "_"), tmdbId, result.seancesCreated());

        return redirectToImportMovies(query);
    }

    //-----------------------POST - import auto (de films à l'affiche) + génération de séances (fictives)-------------------------
    /**
     * Imports currently playing movies from TMDB and generates fake seances
     * <p>
     * This method imports now-playing movies, generates seances for them,
     * adds a success flash message, and optionally adds a warning message
     * when generation errors occur
     *
     * @param ra the Spring {@link RedirectAttributes} used to pass flash messages
     * @return a redirect to the admin seances page
     */
    @PostMapping("/admin/generate-now-playing")
    public String generateNowPlaying(RedirectAttributes ra) {
        SeanceGeneratorService.GeneratorResult result = seanceGeneratorService.importAndGenerate();

        String message = String.format("%d films importés et %d séances générées sur %d jours", result.moviesImported(), result.seancesCreated(),
                SeanceGeneratorService.GENERATION_DAYS);
        if (result.trailersUpdated() == 1) {
            message += ", 1 bande-annonce mise à jour";
        } else if (result.trailersUpdated() > 1) {
            message += String.format(", %d bandes-annonces mises à jour", result.trailersUpdated());
        }
        ra.addFlashAttribute("message", message);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("moviesImported", result.moviesImported());
        details.put("seancesCreated", result.seancesCreated());
        details.put("trailersUpdated", result.trailersUpdated());
        importLogService.record(ImportType.TMDB_NOW_PLAYING, message, details, result.errors());

        if (result.hasErrors()){
            String errors = String.join(" | ", result.errors());
            ra.addFlashAttribute("warning" , "Avertissements: " + errors);
        }
        return "redirect:/admin/seances";
    }

    /**
     * Builds the redirect URL to the TMDB import page<p>
     * If a query is provided, it is URL-encoded before being added
     * as a request parameter
     * @param query the optional search query
     * @return the redirect URL to the TMDB import page
     */
    private String redirectToImportMovies(String query) {
        if (query == null || query.isBlank()) {
            return "redirect:/admin/import-movies";
        }
        String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);

        return "redirect:/admin/import-movies?query=" + encodedQuery;
    }
}
