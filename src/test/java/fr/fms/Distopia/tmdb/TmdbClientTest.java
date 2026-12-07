package fr.fms.Distopia.tmdb;

import fr.fms.Distopia.tmdb.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClientException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
class TmdbClientTest {
    @Mock
    private RestTemplate restTemplate;
    @InjectMocks
    private TmdbClient tmdbClient;

    private TmdbMovieDto movie;

    @BeforeEach
    void setUp() {
        tmdbClient = new TmdbClient();
        restTemplate = mock(RestTemplate.class);

        movie = new TmdbMovieDto();
        movie.setId(1L);
        movie.setTitle("Inception");
        movie.setReleaseDate(LocalDate.now().toString());

        ReflectionTestUtils.setField(tmdbClient, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(tmdbClient, "apiToken", "FAKE_KEY_TEST");
    }

    @Test
    @DisplayName("TMDB client - configures HTTP timeouts")
    void tmdbClient_ShouldConfigureHttpTimeouts() {
        TmdbClient realClient = new TmdbClient();

        RestTemplate configuredRestTemplate = (RestTemplate) ReflectionTestUtils.getField(realClient, "restTemplate");

        assertThat(configuredRestTemplate).isNotNull();

        ClientHttpRequestFactory requestFactory = configuredRestTemplate.getRequestFactory();

        assertThat(requestFactory).isInstanceOf(SimpleClientHttpRequestFactory.class);
        assertThat(ReflectionTestUtils.getField(requestFactory, "connectTimeout")).isEqualTo(3000);
        assertThat(ReflectionTestUtils.getField(requestFactory, "readTimeout")).isEqualTo(5000);
    }

    @Test
    @DisplayName("TMDB client - returns empty results without calling TMDB when API token is blank")
    void tmdbClient_ShouldReturnEmptyResultsWithoutCallingTmdbWhenApiTokenIsBlank() {
        ReflectionTestUtils.setField(tmdbClient, "apiToken", "");

        assertThat(tmdbClient.search("Inception")).isEmpty();
        assertThat(tmdbClient.getNowPlaying()).isEmpty();
        assertThat(tmdbClient.getUpcoming()).isEmpty();
        assertThat(tmdbClient.getDetail(1L)).isNull();
        assertThat(tmdbClient.getTrailerUrl(1L)).isNull();
        assertThat(tmdbClient.getBackdropPaths(1L, 5)).isEmpty();

        verifyNoInteractions(restTemplate);
    }

    //-----------------tests for configureAuthentication()-----------------
    @Test
    @DisplayName("configureAuthentication() - sends the token in the Authorization header, not in the URL")
    void configureAuthentication_ShouldSendBearerTokenInHeader() {
        TmdbClient realClient = new TmdbClient();
        ReflectionTestUtils.setField(realClient, "apiToken", "FAKE_TOKEN");
        RestTemplate realRestTemplate = (RestTemplate) ReflectionTestUtils.getField(realClient, "restTemplate");
        realClient.configureAuthentication();

        MockRestServiceServer server = MockRestServiceServer.bindTo(realRestTemplate).build();
        server.expect(requestTo("https://api.themoviedb.org/3/movie/now_playing?language=fr-FR&region=FR&page=1"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer FAKE_TOKEN"))
                .andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));

        assertThat(realClient.getNowPlaying()).isEmpty();
        server.verify();
    }

    @Test
    @DisplayName("configureAuthentication() - adds no authentication when the token is blank")
    void configureAuthentication_ShouldAddNothingWhenTokenIsBlank() {
        TmdbClient realClient = new TmdbClient();
        ReflectionTestUtils.setField(realClient, "apiToken", " ");
        RestTemplate realRestTemplate = (RestTemplate) ReflectionTestUtils.getField(realClient, "restTemplate");

        realClient.configureAuthentication();

        assertThat(realRestTemplate.getInterceptors()).isEmpty();
    }

    //-----------------tests for search()-----------------
    @Test
    @DisplayName("search() - returns a list of movies when TMDB responds")
    void search_ShouldReturnMoviesWhenTmdbResponds() {
        TmdbSearchResponse response = new TmdbSearchResponse();
        response.setResults(List.of(movie));

        when(restTemplate.getForObject(contains("search/movie"), eq(TmdbSearchResponse.class))).thenReturn(response);

        List<TmdbMovieDto> results = tmdbClient.search("Inception");

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getTitle()).isEqualTo("Inception");
    }

    @Test
    @DisplayName("search() - return an empty list when tmdb responds null")
    void search_ShouldReturnEmptyListWhenTmdbRespondsNull() {
        when(restTemplate.getForObject(contains("search/movie"), eq(TmdbSearchResponse.class))).thenReturn(null);
        List<TmdbMovieDto> results = tmdbClient.search("film inexistant");

        assertThat(results).isEmpty();
    }

    @Test
    @DisplayName("search() - url contains the correct language(fr-FR)")
    void search_ShouldCallApiWithFrenchLanguage() {
        TmdbSearchResponse emptyResponse = new TmdbSearchResponse();
        emptyResponse.setResults(List.of());
        when(restTemplate.getForObject(anyString(), eq(TmdbSearchResponse.class)))
                .thenReturn(emptyResponse);

        tmdbClient.search("Inception");

        verify(restTemplate).getForObject(argThat((String url) -> url.contains("language=fr-FR")), eq(TmdbSearchResponse.class));
    }

    //------------------------------------tests for getDetail()-------------------------

    @Test
    @DisplayName("getDetail() - returns the movie with runtime and genres")
    void getDetail_ShouldReturnMovieWithRuntimeAndGenres() {
        TmdbGenreDto genre =  new TmdbGenreDto();
        genre.setName("Sci-Fi");

        movie.setId(26L);
        movie.setTitle("Inception");
        movie.setRuntime(148);
        movie.setGenres(List.of(genre));

        when(restTemplate.getForObject(contains("/movie/26"), eq(TmdbMovieDto.class))).thenReturn(movie);
        TmdbMovieDto result = tmdbClient.getDetail(26L);

        assertThat(result).isNotNull();
        assertThat(result.getRuntime()).isEqualTo(148);
        assertThat(result.getGenres()).hasSize(1);
        assertThat(result.getGenres().get(0).getName()).isEqualTo("Sci-Fi");
    }

    @Test
    @DisplayName("getDetail() - returns null if the movie is not found on tmdb")
    void getDetail_ShouldReturnsNullIfMovieWithNotFound() {
        when(restTemplate.getForObject(contains("/movie/999"), eq(TmdbMovieDto.class))).thenReturn(null);

        assertThat(tmdbClient.getDetail(999L)).isNull();
    }

    //-----------------------tests for getTrailerUrl()----------------
    @Test
    @DisplayName("getTrailerUrl() - returns embed Youtube trailer url")
    void getTrailerUrl_ShouldReturnEmbedTrailerUrl() {
        TmdbVideoDto trailer =  new TmdbVideoDto();
        trailer.setKey("s5CkFFnFuWs");
        trailer.setSite("YouTube");
        trailer.setType("Trailer");

        TmdbVideosResponse response =  new TmdbVideosResponse();
        response.setResults(List.of(trailer));

        when(restTemplate.getForObject(contains("/videos"), eq(TmdbVideosResponse.class))).thenReturn(response);

        String url =  tmdbClient.getTrailerUrl(27205L);

        assertThat(url).isEqualTo("https://www.youtube.com/embed/s5CkFFnFuWs");
    }

    //-----------------------tests for getBackdropPaths()----------------
    private TmdbImageDto image(String filePath) {
        return image(filePath, null);
    }

    private TmdbImageDto image(String filePath, String language) {
        TmdbImageDto image = new TmdbImageDto();
        image.setFilePath(filePath);
        image.setLanguage(language);
        return image;
    }

    @Test
    @DisplayName("getBackdropPaths() - returns the backdrop paths limited to the requested number")
    void getBackdropPaths_ShouldReturnBackdropPathsLimitedToRequestedNumber() {
        TmdbImagesResponse response = new TmdbImagesResponse();
        response.setBackdrops(List.of(image("/a.jpg"), image("/b.jpg"), image("/c.jpg")));

        when(restTemplate.getForObject(contains("/movie/27205/images"), eq(TmdbImagesResponse.class))).thenReturn(response);

        assertThat(tmdbClient.getBackdropPaths(27205L, 2)).containsExactly("/a.jpg", "/b.jpg");
    }

    @Test
    @DisplayName("getBackdropPaths() - keeps only images without text or with French text")
    void getBackdropPaths_ShouldKeepOnlyImagesWithoutTextOrWithFrenchText() {
        TmdbImagesResponse response = new TmdbImagesResponse();
        response.setBackdrops(List.of(image("/en.jpg", "en"), image("/none.jpg", null),
                image("/blank.jpg", " "), image("/fr.jpg", "fr"), image("/de.jpg", "de")));

        when(restTemplate.getForObject(contains("/images"), eq(TmdbImagesResponse.class))).thenReturn(response);

        assertThat(tmdbClient.getBackdropPaths(27205L, 5)).containsExactly("/none.jpg", "/blank.jpg", "/fr.jpg");
    }

    @Test
    @DisplayName("getBackdropPaths() - ignores images without file path")
    void getBackdropPaths_ShouldIgnoreImagesWithoutFilePath() {
        TmdbImagesResponse response = new TmdbImagesResponse();
        response.setBackdrops(List.of(image(null), image(" "), image("/a.jpg")));

        when(restTemplate.getForObject(contains("/images"), eq(TmdbImagesResponse.class))).thenReturn(response);

        assertThat(tmdbClient.getBackdropPaths(27205L, 5)).containsExactly("/a.jpg");
    }

    @Test
    @DisplayName("getBackdropPaths() - returns an empty list when tmdb returns null or no backdrops")
    void getBackdropPaths_ShouldReturnEmptyListWhenTmdbReturnsNullOrNoBackdrops() {
        when(restTemplate.getForObject(contains("/images"), eq(TmdbImagesResponse.class))).thenReturn(null).thenReturn(new TmdbImagesResponse());

        assertThat(tmdbClient.getBackdropPaths(27205L, 5)).isEmpty();
        assertThat(tmdbClient.getBackdropPaths(27205L, 5)).isEmpty();
    }

    @Test
    @DisplayName("getBackdropPaths() - returns an empty list when tmdb is unavailable")
    void getBackdropPaths_ShouldReturnEmptyListWhenTmdbIsUnavailable() {
        when(restTemplate.getForObject(contains("/images"), eq(TmdbImagesResponse.class))).thenThrow(new RestClientException("timeout"));

        assertThat(tmdbClient.getBackdropPaths(27205L, 5)).isEmpty();
    }

    @Test
    @DisplayName("getBackdropPaths() - does not call tmdb when id is null or limit is not positive")
    void getBackdropPaths_ShouldNotCallTmdbWhenIdIsNullOrLimitIsNotPositive() {
        assertThat(tmdbClient.getBackdropPaths(null, 5)).isEmpty();
        assertThat(tmdbClient.getBackdropPaths(27205L, 0)).isEmpty();

        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("getTrailerUrl() - returns null if no trailer found")
    void getTrailerUrl_ShouldReturnNullIfNoTrailerFound() {
        TmdbVideoDto teaser =  new TmdbVideoDto();
        teaser.setKey("test123");
        teaser.setSite("Vimeo");
        teaser.setType("Teaser");

        TmdbVideosResponse response =  new TmdbVideosResponse();
        response.setResults(List.of(teaser));

        when(restTemplate.getForObject(contains("/videos"), eq(TmdbVideosResponse.class))).thenReturn(response);

        assertThat(tmdbClient.getTrailerUrl(27205L)).isNull();
    }

    @Test
    @DisplayName("getTrailerUrl() - returns null if tmdb returns null")
    void getTrailerUrl_shouldReturnNullIfTmdbReturnsNull() {
        when(restTemplate.getForObject(contains("/videos"), eq(TmdbVideosResponse.class)))
                .thenReturn(null);

        assertThat(tmdbClient.getTrailerUrl(27205L)).isNull();
    }

    @Test
    @DisplayName("getTrailerUrl() - ignore Vimeo videos and accept only YouTube's one")
    void getTrailerUrl_ShouldIgnoreOtherVideoThanYoutube() {
        TmdbVideoDto vimeo =  new TmdbVideoDto();
        vimeo.setKey("vimeo123");
        vimeo.setSite("Vimeo");
        vimeo.setType("Trailer");

        TmdbVideoDto youtube =  new TmdbVideoDto();
        youtube.setKey("youtube123");
        youtube.setSite("YouTube");
        youtube.setType("Trailer");

        TmdbVideosResponse response =  new TmdbVideosResponse();
        response.setResults(List.of(vimeo,youtube));

        when(restTemplate.getForObject(contains("/videos"), eq(TmdbVideosResponse.class)))
            .thenReturn(response);

        assertThat(tmdbClient.getTrailerUrl(1L)).isEqualTo("https://www.youtube.com/embed/youtube123");
    }

    private TmdbVideoDto video(String key, String site, String type, String language) {
        TmdbVideoDto video = new TmdbVideoDto();
        video.setKey(key);
        video.setSite(site);
        video.setType(type);
        video.setLanguage(language);
        return video;
    }

    @Test
    @DisplayName("getTrailerUrl() - asks tmdb for French videos and prefers the French trailer")
    void getTrailerUrl_ShouldPreferFrenchTrailer() {
        TmdbVideosResponse response = new TmdbVideosResponse();
        response.setResults(List.of(video("en123", "YouTube", "Trailer", "en"),
                video("fr123", "YouTube", "Trailer", "fr")));

        when(restTemplate.getForObject(contains("language=fr-FR"), eq(TmdbVideosResponse.class))).thenReturn(response);

        assertThat(tmdbClient.getTrailerUrl(27205L)).isEqualTo("https://www.youtube.com/embed/fr123");
        verify(restTemplate, times(1)).getForObject(anyString(), eq(TmdbVideosResponse.class));
    }

    @Test
    @DisplayName("getTrailerUrl() - falls back to the default trailer when there is no French trailer")
    void getTrailerUrl_ShouldFallBackToDefaultTrailerWhenThereIsNoFrenchTrailer() {
        TmdbVideosResponse french = new TmdbVideosResponse();
        french.setResults(List.of(video("en123", "YouTube", "Trailer", "en"),
                video("fr456", "YouTube", "Teaser", "fr")));

        TmdbVideosResponse fallback = new TmdbVideosResponse();
        fallback.setResults(List.of(video("us789", "YouTube", "Trailer", "en")));

        when(restTemplate.getForObject(contains("language=fr-FR"), eq(TmdbVideosResponse.class))).thenReturn(french);
        when(restTemplate.getForObject(argThat((String url) -> !url.contains("language=")), eq(TmdbVideosResponse.class))).thenReturn(fallback);

        assertThat(tmdbClient.getTrailerUrl(27205L)).isEqualTo("https://www.youtube.com/embed/us789");
    }

    @Test
    @DisplayName("TmdbVideoDto - maps the iso_639_1 field to the language")
    void tmdbVideoDto_ShouldMapIso639ToLanguage() throws Exception {
        String json = "{\"key\":\"abc\",\"site\":\"YouTube\",\"type\":\"Trailer\",\"iso_639_1\":\"fr\",\"iso_3166_1\":\"FR\"}";

        TmdbVideoDto video = new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, TmdbVideoDto.class);

        assertThat(video.getLanguage()).isEqualTo("fr");
        assertThat(video.getKey()).isEqualTo("abc");
    }

    //------------------------tests for getNowPlaying()------------------------
    @Test
    @DisplayName("getNowPlaying() - returns movies when response exists")
    void getNowPlaying_ShouldReturnMoviesWhenResponseExists() {
        TmdbSearchResponse response =  new TmdbSearchResponse();
        response.setResults(List.of(movie));

        when(restTemplate.getForObject(anyString(), eq(TmdbSearchResponse.class)))
            .thenReturn(response);

        List<TmdbMovieDto> result = tmdbClient.getNowPlaying();

        assertThat(result).containsExactly(movie);
    }

    @Test
    @DisplayName("getNowPlaying() - returns empty list when response is null")
    void getNowPlaying_ShouldReturnEmptyListWhenResponseIsNull() {
        when(restTemplate.getForObject(anyString(), eq(TmdbSearchResponse.class))).thenReturn(null);

        List<TmdbMovieDto> result = tmdbClient.getNowPlaying();

        assertThat(result).isEmpty();
    }

    //------------------tests for getUpcoming() ---------------------------

    @Test
    @DisplayName("getUpcoming() - returns upcoming movies when response exists")
    void getUpcoming_ShouldReturnUpcomingMoviesWhenResponseExists() {
        TmdbSearchResponse response =  new TmdbSearchResponse();
        response.setResults(List.of(movie));

        when(restTemplate.getForObject(anyString(), eq(TmdbSearchResponse.class))).thenReturn(response);

        List<TmdbMovieDto> result = tmdbClient.getUpcoming();

        assertThat(result).containsExactly(movie);
    }

    @Test
    @DisplayName("getUpcoming() - returns empty list when response is null")
    void getUpcoming_ShouldReturnEmptyListWhenResponseIsNull() {
        when(restTemplate.getForObject(anyString(), eq(TmdbSearchResponse.class)))
                .thenReturn(null);

        List<TmdbMovieDto> result = tmdbClient.getUpcoming();

        assertThat(result).isEmpty();
    }

    //-----------------------tests for enrichWithDetails()------------------
    @Test
    @DisplayName("enrichWithDetails() - should return empty list when movies are null")
    void enrichWithDetails_ShouldReturnEmptyListWhenMoviesAreNull() {
        List<TmdbMovieDto> result = tmdbClient.enrichWithDetails(null);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("enrichWithDetails() - should return empty list when movies are empty")
    void enrichWithDetails_ShouldReturnEmptyListWhenMoviesAreEmpty() {
        List<TmdbMovieDto> result = tmdbClient.enrichWithDetails(List.of());

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("enrichWithDetails() - should enrich movie with runtime and genres")
    void enrichWithDetails_ShouldEnrichMovieWithRuntimeAndGenres() {
        movie.setId(1L);
        movie.setTitle("Inception");

        TmdbGenreDto genre = new TmdbGenreDto();
        genre.setName("Science-Fiction");

        TmdbMovieDto detail = new TmdbMovieDto();
        detail.setRuntime(148);
        detail.setGenres(List.of(genre));

        when(tmdbClient.getDetail(1L)).thenReturn(detail);

        List<TmdbMovieDto> result = tmdbClient.enrichWithDetails(List.of(movie));

        assertThat(result).hasSize(1);

        TmdbMovieDto enrichedMovie = result.get(0);

        assertThat(enrichedMovie.getRuntime()).isEqualTo(148);
        assertThat(enrichedMovie.getGenres())
                .extracting(TmdbGenreDto::getName)
                .containsExactly("Science-Fiction");
    }

    @Test
    @DisplayName("enrichWithDetails() - should enrich overview when missing")
    void enrichWithDetails_ShouldEnrichOverviewWhenMissing() {
        movie.setId(1L);
        movie.setOverview(null);

        TmdbMovieDto detail = new TmdbMovieDto();
        detail.setOverview("test overview");

        when(tmdbClient.getDetail(1L)).thenReturn(detail);

        List<TmdbMovieDto> result = tmdbClient.enrichWithDetails(List.of(movie));

        assertThat(result.get(0).getOverview()).isEqualTo("test overview");
    }

    @Test
    @DisplayName("enrichWithDetails() - should not overwrite existing overview")
    void enrichWithDetails_ShouldNotOverwriteExistingOverview() {
        movie.setId(1L);
        movie.setOverview("Existing overview");

        TmdbMovieDto detail = new TmdbMovieDto();
        detail.setOverview("Detailed overview");

        when(tmdbClient.getDetail(1L)).thenReturn(detail);

        List<TmdbMovieDto> result = tmdbClient.enrichWithDetails(List.of(movie));

        assertThat(result.get(0).getOverview()).isEqualTo("Existing overview");
    }

    @Test
    @DisplayName("enrichWithDetails() - should enrich poster path when missing")
    void enrichWithDetails_ShouldEnrichPosterPathWhenMissing() {
        TmdbMovieDto movie = new TmdbMovieDto();
        movie.setId(1L);
        movie.setPosterPath(null);

        TmdbMovieDto detail = new TmdbMovieDto();
        detail.setPosterPath("/poster.jpg");

        when(tmdbClient.getDetail(1L)).thenReturn(detail);

        List<TmdbMovieDto> result = tmdbClient.enrichWithDetails(List.of(movie));

        assertThat(result.get(0).getPosterPath()).isEqualTo("/poster.jpg");
    }

    @Test
    @DisplayName("enrichWithDetails() - should not overwrite existing poster path")
    void enrichWithDetails_ShouldNotOverwriteExistingPosterPath() {
        TmdbMovieDto movie = new TmdbMovieDto();
        movie.setId(1L);
        movie.setPosterPath("/existing.jpg");

        TmdbMovieDto detail = new TmdbMovieDto();
        detail.setPosterPath("/detail.jpg");

        when(tmdbClient.getDetail(1L)).thenReturn(detail);

        List<TmdbMovieDto> result = tmdbClient.enrichWithDetails(List.of(movie));

        assertThat(result.get(0).getPosterPath()).isEqualTo("/existing.jpg");
    }

    @Test
    @DisplayName("enrichWithDetails() - should return original movie when getDetail throws exception")
    void enrichWithDetails_ShouldReturnOriginalMovieWhenGetDetailThrowsException() {
        movie.setId(1L);
        movie.setTitle("Inception");

        when(tmdbClient.getDetail(1L)).thenThrow(new RuntimeException("tmdb error"));

        List<TmdbMovieDto> result = tmdbClient.enrichWithDetails(List.of(movie));

        assertThat(result).hasSize(1);

        TmdbMovieDto returnedMovie = result.get(0);

        assertThat(returnedMovie.getTitle()).isEqualTo("Inception");
        assertThat(returnedMovie.getRuntime()).isNull();
        assertThat(returnedMovie.getGenres()).isNull();
    }

    @Test
    @DisplayName("enrichWithDetails() - should enrich multiple movies")
    void enrichWithDetails_ShouldEnrichMultipleMovies() {
        TmdbMovieDto movie1 = new TmdbMovieDto();
        movie1.setId(1L);
        movie1.setTitle("Movie 1");

        TmdbMovieDto movie2 = new TmdbMovieDto();
        movie2.setId(2L);
        movie2.setTitle("Movie 2");

        TmdbMovieDto detail1 = new TmdbMovieDto();
        detail1.setRuntime(120);

        TmdbMovieDto detail2 = new TmdbMovieDto();
        detail2.setRuntime(95);

        when(tmdbClient.getDetail(1L)).thenReturn(detail1);
        when(tmdbClient.getDetail(2L)).thenReturn(detail2);

        List<TmdbMovieDto> result = tmdbClient.enrichWithDetails(List.of(movie1, movie2));

        assertThat(result).hasSize(2);

        assertThat(result.get(0).getRuntime()).isEqualTo(120);
        assertThat(result.get(1).getRuntime()).isEqualTo(95);
    }
}
