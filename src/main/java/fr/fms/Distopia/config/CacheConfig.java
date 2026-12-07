package fr.fms.Distopia.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * In-memory cache configuration for the answers of the TMDB API
 * <p>
 * TMDB data (movies now playing, details, trailers, images) changes a few times a day at most,
 * so it is kept in a Caffeine cache for {@link #TMDB_CACHE_TTL} instead of being fetched again
 * on every page view. The number of entries per cache is bounded by {@link #TMDB_CACHE_MAX_ENTRIES}
 * <p>
 * Hits and misses are recorded, so the administrator can check the cache through
 * <code>/actuator/caches</code> and <code>/actuator/metrics/cache.gets</code>
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String TMDB_NOW_PLAYING = "tmdbNowPlaying";
    public static final String TMDB_UPCOMING = "tmdbUpcoming";
    public static final String TMDB_ENRICHED_MOVIES = "tmdbEnrichedMovies";
    public static final String TMDB_DETAILS = "tmdbDetails";
    public static final String TMDB_TRAILERS = "tmdbTrailers";
    public static final String TMDB_BACKDROPS = "tmdbBackdrops";

    static final Duration TMDB_CACHE_TTL = Duration.ofHours(6);
    static final long TMDB_CACHE_MAX_ENTRIES = 500;

    /**
     * Creates the cache manager holding the TMDB caches
     * <p>
     * Every entry expires {@link #TMDB_CACHE_TTL} after it was written, so new releases
     * still appear on the same day
     *
     * @return the Caffeine cache manager
     */
    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager(
                TMDB_NOW_PLAYING, TMDB_UPCOMING, TMDB_ENRICHED_MOVIES,
                TMDB_DETAILS, TMDB_TRAILERS, TMDB_BACKDROPS);
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(TMDB_CACHE_TTL)
                .maximumSize(TMDB_CACHE_MAX_ENTRIES)
                // compte les succès et les échecs du cache, visibles dans /actuator/metrics
                .recordStats());
        return cacheManager;
    }
}
