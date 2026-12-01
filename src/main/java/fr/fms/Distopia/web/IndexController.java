package fr.fms.Distopia.web;

import fr.fms.Distopia.tmdb.TmdbClient;
import fr.fms.Distopia.tmdb.dto.TmdbMovieDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * Controller responsible for handling requests to the main landing page of the application
 */
@Controller
public class IndexController {

    private static final Logger logger = LoggerFactory.getLogger(IndexController.class);
    private static final int HERO_MOVIES_LIMIT = 5;

    private final TmdbClient tmdbClient;

    public IndexController(TmdbClient tmdbClient){
        this.tmdbClient = tmdbClient;
    }

    /**
     * Displays the home page of the application
     * <p>
     * This method maps to both the root URL ("/") and the "/index" path.
     * It loads movies from TMDB for the homepage sections:
     * currently playing movies and upcoming movies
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
            List<TmdbMovieDto> nowPlaying = tmdbClient.getNowPlaying().stream().limit(8).toList();

            List<TmdbMovieDto> upcoming = tmdbClient.getUpcoming().stream().limit(8).toList();

            List<TmdbMovieDto> enrichedNowPlaying = tmdbClient.enrichWithDetails(nowPlaying);

            model.addAttribute("nowPlaying", enrichedNowPlaying);
            model.addAttribute("upcoming", tmdbClient.enrichWithDetails(upcoming));
            model.addAttribute("heroMovies", selectHeroMovies(enrichedNowPlaying));

        } catch (Exception e) {
            logger.error("tmdb error while loading homepage", e);
            model.addAttribute("nowPlaying", List.of());
            model.addAttribute("upcoming", List.of());
            model.addAttribute("heroMovies", List.of());
        }

        return "index";
    }

    /**
     * Selects the movies featured in the home page carousel
     * <p>
     * Only movies with a backdrop image can be featured, and the carousel is limited to
     * {@value #HERO_MOVIES_LIMIT} slides
     *
     * @param movies the now playing movies
     * @return the movies to feature, in their original order
     */
    private List<TmdbMovieDto> selectHeroMovies(List<TmdbMovieDto> movies) {
        return movies.stream().filter(movie -> movie.getBackdropPath() != null && !movie.getBackdropPath().isBlank())
                .limit(HERO_MOVIES_LIMIT).toList();
    }
}
