package fr.fms.Distopia.web;

import fr.fms.Distopia.service.SeanceService;
import fr.fms.Distopia.tmdb.TmdbClient;
import fr.fms.Distopia.tmdb.dto.TmdbMovieDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Controller responsible for handling requests to the main landing page of the application
 */
@Controller
public class IndexController {

    private static final Logger logger = LoggerFactory.getLogger(IndexController.class);

    private static final int HERO_MOVIES_LIMIT = 5;
    private static final int HOME_MOVIES_LIMIT = 12;

    private final TmdbClient tmdbClient;
    private final SeanceService seanceService;

    public IndexController(TmdbClient tmdbClient, SeanceService seanceService){
        this.tmdbClient = tmdbClient;
        this.seanceService = seanceService;
    }

    /**
     * Displays the home page of the application
     * <p>
     * This method maps to both the root URL ("/") and the "/index" path.
     * It loads movies from TMDB for the homepage tabs:
     * currently playing movies and upcoming movies, each one limited to
     * {@value #HOME_MOVIES_LIMIT} movies
     * <p>
     * Only the currently playing movies are enriched with their details (runtime, genres),
     * because the upcoming movies are displayed with their poster, title and release date only
     * <p>
     * If the TMDB API cannot be reached or returns an error,
     * empty lists are added to the model to keep the homepage available
     *
     * @param model the Spring {@link Model} used to pass data to the view
     * @return the view name "index"
     */
    @GetMapping({"/", "/index"})
    public String index(Model model) {
        model.addAttribute("imgBase", TmdbClient.IMG_BASE);
        model.addAttribute("backdropBase", TmdbClient.BACKDROP_BASE);

        try {
            List<TmdbMovieDto> nowPlaying = tmdbClient.getNowPlaying().stream()
                    .limit(HOME_MOVIES_LIMIT).toList();

            List<TmdbMovieDto> upcoming = tmdbClient.getUpcoming().stream()
                    .limit(HOME_MOVIES_LIMIT).toList();

            List<TmdbMovieDto> enrichedNowPlaying = tmdbClient.enrichWithDetails(nowPlaying);

            Set<Long> bookableTmdbIds = seanceService.findBookableTmdbIds(
                    enrichedNowPlaying.stream().map(TmdbMovieDto::getId).filter(Objects::nonNull).toList());

            model.addAttribute("nowPlaying", enrichedNowPlaying);
            model.addAttribute("upcoming", upcoming);
            model.addAttribute("bookableTmdbIds", bookableTmdbIds);
            model.addAttribute("heroMovies", selectHeroMovies(enrichedNowPlaying, bookableTmdbIds));

        } catch (Exception e) {
            logger.error("tmdb error while loading homepage", e);
            model.addAttribute("nowPlaying", List.of());
            model.addAttribute("upcoming", List.of());
            model.addAttribute("bookableTmdbIds", Set.of());
            model.addAttribute("heroMovies", List.of());
        }

        return "index";
    }

    /**
     * Selects the movies featured in the home page carousel
     * <p>
     * Only movies with a backdrop image can be featured. Movies that can be booked come first,
     * the other ones complete the carousel, so it is always filled. The carousel is limited to
     * {@value #HERO_MOVIES_LIMIT} slides and the original order is kept inside each group
     *
     * @param movies          the now playing movies
     * @param bookableTmdbIds the TMDB identifiers of the movies that have bookable seances
     * @return the movies to feature
     */
    private List<TmdbMovieDto> selectHeroMovies(List<TmdbMovieDto> movies, Set<Long> bookableTmdbIds) {
        return movies.stream()
                .filter(movie -> movie.getBackdropPath() != null && !movie.getBackdropPath().isBlank())
                .sorted(Comparator.comparing((TmdbMovieDto movie) -> !bookableTmdbIds.contains(movie.getId())))
                .limit(HERO_MOVIES_LIMIT).toList();
    }
}