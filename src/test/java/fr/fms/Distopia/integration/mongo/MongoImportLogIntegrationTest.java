package fr.fms.Distopia.integration.mongo;

import fr.fms.Distopia.dao.ImportLogRepository;
import fr.fms.Distopia.entities.ImportLog;
import fr.fms.Distopia.entities.ImportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the import log against a real MongoDB server
 *
 * <p>Started by the CI with a MongoDB service, or locally with compose.test.yaml
 * and {@code -Ddistopia.mongo.tests=true}</p>
 */
@DataMongoTest
@TestPropertySource(properties = "spring.data.mongodb.uri=mongodb://distopia_test:${DISTOPIA_TEST_MONGO_PASSWORD}@127.0.0.1:27019/distopia_test?authSource=admin")
@EnabledIfSystemProperty(named = "distopia.mongo.tests", matches = "true")
class MongoImportLogIntegrationTest {

    @Autowired
    private ImportLogRepository importLogRepository;

    @BeforeEach
    void clearCollection() {
        importLogRepository.deleteAll();
    }

    @Test
    @DisplayName("MongoDB - documents of different shapes are stored and read back as they are")
    void importLog_ShouldStoreDocumentsWithDifferentShapes() {
        ImportLog movie = log(ImportType.TMDB_MOVIE, LocalDateTime.now().minusMinutes(5),
                Map.of("tmdbId", 27205L, "title", "Inception"), List.of());
        ImportLog csv = log(ImportType.CINEMA_CSV, LocalDateTime.now(),
                Map.of("imported", 25, "skipped", 0), List.of("Ligne 12 ignorée"));
        importLogRepository.saveAll(List.of(movie, csv));

        List<ImportLog> latest = importLogRepository.findTop10ByOrderByImportedAtDesc();

        assertThat(latest).extracting(ImportLog::getType).containsExactly(ImportType.CINEMA_CSV, ImportType.TMDB_MOVIE);
        assertThat(latest.get(0).getDetails()).containsEntry("imported", 25).containsEntry("skipped", 0);
        assertThat(latest.get(0).getWarnings()).containsExactly("Ligne 12 ignorée");
        assertThat(latest.get(1).getDetails()).containsEntry("title", "Inception");
        assertThat(latest.get(0).getId()).isNotBlank();
    }

    @Test
    @DisplayName("MongoDB - only the 10 most recent imports are returned")
    void findTop10_ShouldReturnTheTenMostRecentImports() {
        LocalDateTime start = LocalDateTime.now().minusHours(1);
        importLogRepository.saveAll(IntStream.range(0, 12)
                .mapToObj(i -> log(ImportType.TMDB_NOW_PLAYING, start.plusMinutes(i), Map.of("moviesImported", i), List.of()))
                .toList());

        List<ImportLog> latest = importLogRepository.findTop10ByOrderByImportedAtDesc();

        assertThat(latest).hasSize(10);
        assertThat(latest.get(0).getDetails()).containsEntry("moviesImported", 11);
        assertThat(latest.get(9).getDetails()).containsEntry("moviesImported", 2);
    }

    /**
     * Builds an import log entry
     */
    private ImportLog log(ImportType type, LocalDateTime importedAt, Map<String, Object> details, List<String> warnings) {
        ImportLog log = new ImportLog();
        log.setType(type);
        log.setImportedAt(importedAt);
        log.setUsername("admin");
        log.setSummary(type.getLabel());
        log.getDetails().putAll(details);
        log.getWarnings().addAll(warnings);
        return log;
    }
}
