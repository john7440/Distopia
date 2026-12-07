package fr.fms.Distopia.tmdb;


import fr.fms.Distopia.config.CacheConfig;
import fr.fms.Distopia.tmdb.dto.TmdbMovieDto;
import fr.fms.Distopia.tmdb.dto.TmdbSearchResponse;
import fr.fms.Distopia.tmdb.dto.TmdbVideosResponse;
import fr.fms.Distopia.tmdb.dto.TmdbImageDto;
import fr.fms.Distopia.tmdb.dto.TmdbImagesResponse;
import org.springframework.web.client.RestClientException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/**
 * Client responsible for communicating with the TMDB API
 * <p>
 * This service provides methods for:
 * <ul>
 *     <li>searching movies</li>
 *     <li>retrieving movie details</li>
 *     <li>retrieving trailers</li>
 *     <li>retrieving now-playing and upcoming movies</li>
 * </ul>
 * <p>
 * Requests are authenticated with the TMDB API Read Access Token sent in the
 * <code>Authorization: Bearer</code> header, so the secret never appears in the URLs
 * (and therefore not in proxy or server logs).
 * Answers are cached for a few hours (see {@link CacheConfig})
 */
@Service
public class TmdbClient {

    private static final Logger logger = LoggerFactory.getLogger(TmdbClient.class);

    private boolean isConfigured() {
        return apiToken != null && !apiToken.isBlank();
    }

    /**
     * Adds the bearer token to every TMDB request, or warns when no token is configured
     */
    @PostConstruct
    void configureAuthentication() {
        if (!isConfigured()) {
            logger.warn("TMDB API token is not configured (TMDB_API_TOKEN): TMDB features are disabled");
            return;
        }
        restTemplate.getInterceptors().add(bearerTokenInterceptor());
    }

    /**
     * Creates the interceptor that sends the API Read Access Token in the Authorization header
     *
     * @return the interceptor adding <code>Authorization: Bearer &lt;token&gt;</code>
     */
    private ClientHttpRequestInterceptor bearerTokenInterceptor() {
        return (request, body, execution) -> {
            request.getHeaders().setBearerAuth(apiToken);
            return execution.execute(request, body);
        };
    }

    @Value("${tmdb.api.token}")
    private String apiToken;

    private static final int CONNECT_TIMEOUT_MS = 3000;
    private static final int READ_TIMEOUT_MS = 5000;

    private final RestTemplate restTemplate = createRestTemplate();


    private static final String BASE_URL = "https://api.themoviedb.org/3/";
    public static final String IMG_BASE= "https://image.tmdb.org/t/p/w500";
    public static final String BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280";
    public static final String GALLERY_THUMB_BASE = "https://image.tmdb.org/t/p/w780";

    //----------Recherche par titre-------------------
    /**
     * Searches movies on TMDB using a title keyword<p>
     * Results are retrieved in French language
     * @param query the movie title keyword
     * @return the list of matching TMDB movies / Returns an empty list when the API key is not configured
     */
    public List<TmdbMovieDto> search(String query){
        if (!isConfigured()) {
            return List.of();
        }
        String encoded =  URLEncoder.encode(query, StandardCharsets.UTF_8);
        String url = BASE_URL + "search/movie?query=" + encoded + "&language=fr-FR&page=1";
        TmdbSearchResponse response = restTemplate.getForObject(url, TmdbSearchResponse.class);
        return response !=null ? response.getResults() : List.of();
    }

    //--------------Détail d'un film------------------------------
    /**
     * Retrieves detailed information for a TMDB movie<p>
     * Returned information may include:
     * <ul>
     *     <li>title</li>
     *     <li>overview</li>
     *     <li>runtime</li>
     *     <li>genres</li>
     *     <li>poster path</li>
     *     <li>release date</li>
     * </ul>
     * @param tmdbId the TMDB movie identifier
     * @return the detailed TMDB movie information or null when the API key is not configured
     */
    @Cacheable(cacheNames = CacheConfig.TMDB_DETAILS, unless = "#result == null")
    public TmdbMovieDto getDetail(Long tmdbId){
        if (!isConfigured()) {
            return null;
        }
        String url =  BASE_URL + "movie/" + tmdbId + "?language=fr-FR";
        return restTemplate.getForObject(url, TmdbMovieDto.class);
    }

    //--------------Trailer film------------------------------
    /**
     * Retrieves the YouTube trailer URL for a TMDB movie
     * <p>
     * The method calls the TMDB videos endpoint and searches for
     * the first video where the site is YouTube and the type is Trailer.
     * A French trailer is preferred: TMDB is first asked for French videos
     * (without a language, it answers in English). When the movie has no French trailer,
     * the default (English) trailer is used instead
     *
     * @param tmdbId the TMDB movie identifier
     * @return the embeddable YouTube trailer URL, or null if no trailer is found /API key not configured
     */
    @Cacheable(CacheConfig.TMDB_TRAILERS)
    public String getTrailerUrl(Long tmdbId){
        if (!isConfigured()) {
            return null;
        }
        String baseUrl = BASE_URL + "movie/" + tmdbId + "/videos";

        return findYoutubeTrailer(baseUrl + "?language=fr-FR", true).or(() -> findYoutubeTrailer(baseUrl, false)).orElse(null);
    }

    /**
     * Looks for a YouTube trailer in the videos returned by TMDB for the given URL
     *
     * @param url        the TMDB videos URL
     * @param frenchOnly true to keep only the trailers whose language is French
     * @return the embeddable YouTube trailer URL, or empty when there is none
     */
    private Optional<String> findYoutubeTrailer(String url, boolean frenchOnly) {
        TmdbVideosResponse response = restTemplate.getForObject(url, TmdbVideosResponse.class);
        if (response == null || response.getResults() == null) {
            return Optional.empty();
        }
        return response.getResults().stream()
                .filter(v -> "YouTube".equals(v.getSite()) && "Trailer".equals(v.getType()))
                .filter(v -> !frenchOnly || "fr".equalsIgnoreCase(v.getLanguage()))
                .findFirst()
                .map(v -> "https://www.youtube.com/embed/" + v.getKey());
    }

    //--------------Galerie d'images------------------------------
    /**
     * Retrieves the backdrop images of a TMDB movie for the gallery of the movie detail page
     * <p>
     * Only images without text or with French text are kept, so the gallery does not show
     * titles in other languages.
     * The gallery is optional: when TMDB cannot be reached,
     * an empty list is returned instead of an error, so the movie page stays available
     *
     * @param tmdbId the TMDB movie identifier
     * @param limit  the maximum number of images to return
     * @return the file paths of the backdrops, or an empty list when none is found,
     * TMDB is unavailable or the API key is not configured
     */
    @Cacheable(cacheNames = CacheConfig.TMDB_BACKDROPS, unless = "#result.isEmpty()")
    public List<String> getBackdropPaths(Long tmdbId, int limit) {
        if (!isConfigured() || tmdbId == null || limit <= 0) {
            return List.of();
        }
        String url = BASE_URL + "movie/" + tmdbId + "/images?language=fr&include_image_language=fr,null";
        try {
            TmdbImagesResponse response = restTemplate.getForObject(url, TmdbImagesResponse.class);
            if (response == null || response.getBackdrops() == null) {
                return List.of();
            }
            return response.getBackdrops().stream()
                    .filter(TmdbClient::isTextlessOrFrench)
                    .map(TmdbImageDto::getFilePath)
                    .filter(path -> path != null && !path.isBlank())
                    .limit(limit)
                    .toList();
        } catch (RestClientException e) {
            logger.warn("tmdb images unavailable for movie {}: {}", tmdbId, e.getMessage());
            return List.of();
        }
    }

    /**
     * Tells whether an image can be displayed on a French page: it has no text, or its text is in French
     *
     * @param image the TMDB image
     * @return true when the image has no language or is in French
     */
    private static boolean isTextlessOrFrench(TmdbImageDto image) {
        String language = image.getLanguage();
        return language == null || language.isBlank() || "fr".equalsIgnoreCase(language);
    }

    //-------------Films a l'affiche en France-----------------------------------
    /**
     * Retrieves movies currently playing in French cinemas from TMDB
     *
     * @return a list of movies currently playing in France, or an empty list if no response is returned or
     *          Returns an empty list when the API key is not configured
     */
    @Cacheable(cacheNames = CacheConfig.TMDB_NOW_PLAYING, unless = "#result.isEmpty()")
    public List<TmdbMovieDto> getNowPlaying(){
        if (!isConfigured()) {
            return List.of();
        }
        String url = BASE_URL + "movie/now_playing?language=fr-FR&region=FR&page=1";
        TmdbSearchResponse response = restTemplate.getForObject(url, TmdbSearchResponse.class);
        return response !=null ? response.getResults() : List.of();
    }

    //------------- les prochaines sorties---------------------------------
    /**
     * Retrieves upcoming movies in France from TMDB
     *
     * @return a list of upcoming movies, or an empty list if no response is returned or Returns an empty list when the
     * API key is not configured
     */
    @Cacheable(cacheNames = CacheConfig.TMDB_UPCOMING, unless = "#result.isEmpty()")
    public List<TmdbMovieDto> getUpcoming() {
        if (!isConfigured()) {
            return List.of();
        }
        String url = BASE_URL + "movie/upcoming?language=fr-FR&region=FR&page=1";
        TmdbSearchResponse response = restTemplate.getForObject(url, TmdbSearchResponse.class);
        return response != null ? response.getResults() : List.of();
    }

    /**
     * Enriches TMDB movie summaries with detailed movie information<p>
     * This method fetches each movie detail to complete the
     * displayed data
     *
     * <p>
     * The result is cached by list of movie identifiers: the home page then calls TMDB
     * once every few hours instead of once per movie and per page view
     *
     * @param movies the TMDB movie summaries to enrich
     * @return the enriched movie list
     */
    @Cacheable(cacheNames = CacheConfig.TMDB_ENRICHED_MOVIES, key = "#movies == null ? 'none' : #movies.![id]",
            unless = "#result.isEmpty()")
    public List<TmdbMovieDto> enrichWithDetails(List<TmdbMovieDto> movies) {
        if (movies == null || movies.isEmpty()) {
            return List.of();
        }
        return movies.stream()
                .map(movie -> {
                    try {
                        TmdbMovieDto detail = getDetail(movie.getId());
                        movie.setRuntime(detail.getRuntime());
                        movie.setGenres(detail.getGenres());
                        if (movie.getOverview() == null || movie.getOverview().isBlank()) {
                            movie.setOverview(detail.getOverview());
                        }
                        if (movie.getPosterPath() == null || movie.getPosterPath().isBlank()) {
                            movie.setPosterPath(detail.getPosterPath());
                        }

                        return movie;

                    } catch (Exception e) {
                        return movie;
                    }}).toList();
    }


    /**
     * Creates the HTTP client used for TMDB API requests
     *
     * <p>Explicit connection and read timeouts prevent external network operations from blocking indefinitely</p>
     *
     * @return a RestTemplate configured with bounded HTTP timeouts
     */
    private static RestTemplate createRestTemplate() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        requestFactory.setReadTimeout(READ_TIMEOUT_MS);

        return new RestTemplate(requestFactory);
    }
}
