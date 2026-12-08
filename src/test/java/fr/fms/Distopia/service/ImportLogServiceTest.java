package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.ImportLogRepository;
import fr.fms.Distopia.entities.ImportLog;
import fr.fms.Distopia.entities.ImportType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImportLogServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    @Mock
    private ImportLogRepository importLogRepository;
    @InjectMocks
    private ImportLogService importLogService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    //------------test record()----------------
    @Test
    @DisplayName("record() - saves a document with the type, the details, the warnings and the current admin")
    void record_ShouldSaveDocumentWithCurrentUser() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, List.of()));

        importLogService.record(ImportType.TMDB_MOVIE, "\"Inception\" importé",
                Map.of("tmdbId", 27205L, "seancesCreated", 21), List.of("Aucun cinéma en base !"));

        ArgumentCaptor<ImportLog> captor = ArgumentCaptor.forClass(ImportLog.class);
        verify(importLogRepository).save(captor.capture());
        ImportLog saved = captor.getValue();

        assertThat(saved.getType()).isEqualTo(ImportType.TMDB_MOVIE);
        assertThat(saved.getUsername()).isEqualTo("admin");
        assertThat(saved.getSummary()).isEqualTo("\"Inception\" importé");
        assertThat(saved.getDetails()).containsEntry("tmdbId", 27205L).containsEntry("seancesCreated", 21);
        assertThat(saved.getWarnings()).containsExactly("Aucun cinéma en base !");
        assertThat(saved.getImportedAt()).isNotNull();
    }

    @Test
    @DisplayName("record() - uses a placeholder name when nobody is authenticated")
    void record_ShouldUsePlaceholderWhenNoUser() {
        importLogService.record(ImportType.CINEMA_CSV, "25 cinémas importés, 0 ignorés", Map.of(), List.of());

        ArgumentCaptor<ImportLog> captor = ArgumentCaptor.forClass(ImportLog.class);
        verify(importLogRepository).save(captor.capture());

        assertThat(captor.getValue().getUsername()).isEqualTo(ImportLogService.UNKNOWN_USER);
    }

    @Test
    @DisplayName("record() - does not throw when MongoDB is down, the import goes on")
    void record_ShouldNotThrowWhenMongoIsDown() {
        when(importLogRepository.save(any())).thenThrow(new DataAccessResourceFailureException("timeout"));

        assertThatCode(() -> importLogService.record(ImportType.CINEMA_CSV, "Échec", Map.of(), List.of()))
                .doesNotThrowAnyException();
    }

    //------------test getLatest()----------------
    @Test
    @DisplayName("getLatest() - returns the latest entries as an available history")
    void getLatest_ShouldReturnLatestEntries() {
        ImportLog log = new ImportLog();
        when(importLogRepository.findTop10ByOrderByImportedAtDesc()).thenReturn(List.of(log));

        ImportLogService.ImportHistory history = importLogService.getLatest();

        assertThat(history.available()).isTrue();
        assertThat(history.entries()).containsExactly(log);
        assertThatThrownBy(() -> history.entries().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("getLatest() - returns an unavailable empty history when MongoDB is down")
    void getLatest_ShouldReturnUnavailableHistoryWhenMongoIsDown() {
        when(importLogRepository.findTop10ByOrderByImportedAtDesc())
                .thenThrow(new DataAccessResourceFailureException("timeout"));

        ImportLogService.ImportHistory history = importLogService.getLatest();

        assertThat(history.available()).isFalse();
        assertThat(history.entries()).isEmpty();
    }

    @Test
    @DisplayName("getLatest() - does not query MongoDB again during the retry delay after a failure")
    void getLatest_ShouldSkipMongoDuringRetryDelay() {
        importLogService.setClock(Clock.fixed(NOW, ZoneOffset.UTC));
        when(importLogRepository.findTop10ByOrderByImportedAtDesc())
                .thenThrow(new DataAccessResourceFailureException("timeout"));

        importLogService.getLatest();
        importLogService.setClock(Clock.fixed(NOW.plusSeconds(30), ZoneOffset.UTC));
        ImportLogService.ImportHistory history = importLogService.getLatest();

        assertThat(history.available()).isFalse();
        verify(importLogRepository, times(1)).findTop10ByOrderByImportedAtDesc();
    }

    @Test
    @DisplayName("getLatest() - queries MongoDB again once the retry delay is over")
    void getLatest_ShouldQueryMongoAgainAfterRetryDelay() {
        importLogService.setClock(Clock.fixed(NOW, ZoneOffset.UTC));
        ImportLog log = new ImportLog();
        when(importLogRepository.findTop10ByOrderByImportedAtDesc())
                .thenThrow(new DataAccessResourceFailureException("timeout"))
                .thenReturn(List.of(log));

        importLogService.getLatest();
        importLogService.setClock(Clock.fixed(NOW.plus(ImportLogService.RETRY_DELAY), ZoneOffset.UTC));
        ImportLogService.ImportHistory history = importLogService.getLatest();

        assertThat(history.available()).isTrue();
        assertThat(history.entries()).containsExactly(log);
        verify(importLogRepository, times(2)).findTop10ByOrderByImportedAtDesc();
    }
}
