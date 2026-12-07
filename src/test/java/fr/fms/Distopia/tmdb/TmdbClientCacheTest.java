package fr.fms.Distopia.tmdb;

import fr.fms.Distopia.config.CacheConfig;
import fr.fms.Distopia.tmdb.dto.TmdbMovieDto;
import fr.fms.Distopia.tmdb.dto.TmdbSearchResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Checks that the TMDB answers are served from the cache instead of calling TMDB again
 */
@SpringJUnitConfig({CacheConfig.class, TmdbClient.class})
@TestPropertySource(properties = "tmdb.api.token=FAKE_TOKEN")
class TmdbClientCacheTest {

    @Autowired
    private TmdbClient tmdbClient;
    @Autowired
    private CacheManager cacheManager;

    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        TmdbClient target = AopTestUtils.getTargetObject(tmdbClient);
        ReflectionTestUtils.setField(target, "restTemplate", restTemplate);
        cacheManager.getCacheNames().stream()
                .map(cacheManager::getCache)
                .filter(Objects::nonNull)
                .forEach(Cache::clear);
    }

    private static TmdbMovieDto movie(long id) {
        TmdbMovieDto movie = new TmdbMovieDto();
        movie.setId(id);
        movie.setTitle("Film " + id);
        return movie;
    }

    //-----tests for getDetail()-----
    @Test
    @DisplayName("getDetail() - calls TMDB only once for the same movie")
    void getDetail_ShouldBeCached() {
        when(restTemplate.getForObject(contains("/movie/26"), eq(TmdbMovieDto.class))).thenReturn(movie(26));

        tmdbClient.getDetail(26L);
        TmdbMovieDto second = tmdbClient.getDetail(26L);

        assertThat(second.getTitle()).isEqualTo("Film 26");
        verify(restTemplate, times(1)).getForObject(contains("/movie/26"), eq(TmdbMovieDto.class));
    }

    @Test
    @DisplayName("getDetail() - does not cache a missing answer")
    void getDetail_ShouldNotCacheNull() {
        when(restTemplate.getForObject(contains("/movie/999"), eq(TmdbMovieDto.class))).thenReturn(null);

        tmdbClient.getDetail(999L);
        tmdbClient.getDetail(999L);

        verify(restTemplate, times(2)).getForObject(contains("/movie/999"), eq(TmdbMovieDto.class));
    }

    //-----tests for getNowPlaying()-----
    @Test
    @DisplayName("getNowPlaying() - calls TMDB only once for several page views")
    void getNowPlaying_ShouldBeCached() {
        TmdbSearchResponse response = new TmdbSearchResponse();
        response.setResults(List.of(movie(1)));
        when(restTemplate.getForObject(contains("now_playing"), eq(TmdbSearchResponse.class))).thenReturn(response);

        tmdbClient.getNowPlaying();
        tmdbClient.getNowPlaying();

        verify(restTemplate, times(1)).getForObject(contains("now_playing"), eq(TmdbSearchResponse.class));
    }

    @Test
    @DisplayName("getNowPlaying() - does not cache an empty answer")
    void getNowPlaying_ShouldNotCacheEmptyAnswer() {
        when(restTemplate.getForObject(contains("now_playing"), eq(TmdbSearchResponse.class))).thenReturn(null);

        tmdbClient.getNowPlaying();
        tmdbClient.getNowPlaying();

        verify(restTemplate, times(2)).getForObject(contains("now_playing"), eq(TmdbSearchResponse.class));
    }

    //-----tests for enrichWithDetails()-----
    @Test
    @DisplayName("enrichWithDetails() - fetches the details once for the same list of movies")
    void enrichWithDetails_ShouldBeCachedByMovieIds() {
        TmdbMovieDto detail = movie(1);
        detail.setRuntime(148);
        when(restTemplate.getForObject(contains("/movie/1?"), eq(TmdbMovieDto.class))).thenReturn(detail);

        tmdbClient.enrichWithDetails(List.of(movie(1)));
        List<TmdbMovieDto> second = tmdbClient.enrichWithDetails(List.of(movie(1)));

        assertThat(second).singleElement().extracting(TmdbMovieDto::getRuntime).isEqualTo(148);
        verify(restTemplate, times(1)).getForObject(contains("/movie/1?"), eq(TmdbMovieDto.class));
    }
}
