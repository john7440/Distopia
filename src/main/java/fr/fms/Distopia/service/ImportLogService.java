package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.ImportLogRepository;
import fr.fms.Distopia.entities.ImportLog;
import fr.fms.Distopia.entities.ImportType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * Service recording and reading the import log stored in MongoDB
 * <p>
 * The log is a side feature: a MongoDB failure never stops an import.
 * The error is written to the application logs and the import goes on
 */
@Service
public class ImportLogService {

    private static final Logger logger = LoggerFactory.getLogger(ImportLogService.class);

    static final String UNKNOWN_USER = "inconnu";

    private final ImportLogRepository importLogRepository;

    public ImportLogService(ImportLogRepository importLogRepository) {
        this.importLogRepository = importLogRepository;
    }

    /**
     * Latest entries of the import log
     *
     * @param entries   the latest entries, the most recent first
     * @param available false when MongoDB could not be read
     */
    public record ImportHistory(List<ImportLog> entries, boolean available) {
        /**
         * Copies the list so the history cannot be modified from outside
         */
        public ImportHistory {
            entries = List.copyOf(entries);
        }
    }

    //---------------enregistrer un import----------------
    /**
     * Records an import in the log, for the currently authenticated user
     * <p>
     * Any MongoDB error is caught and logged: the import itself is never cancelled
     *
     * @param type     the kind of import
     * @param summary  a one-line summary displayed in the administration
     * @param details  the information specific to this kind of import
     * @param warnings the warnings raised during the import
     */
    public void record(ImportType type, String summary, Map<String, Object> details, List<String> warnings) {
        ImportLog log = new ImportLog();
        log.setType(type);
        log.setImportedAt(LocalDateTime.now(ZoneId.systemDefault()));
        log.setUsername(currentUsername());
        log.setSummary(summary);
        log.getDetails().putAll(details);
        log.getWarnings().addAll(warnings);

        try {
            importLogRepository.save(log);
        } catch (RuntimeException e) {
            // MongoDB indisponible : l'import est fait, seule la ligne de journal est perdue
            logger.warn("Import log not saved ({}): {}", type, e.getMessage());
        }
    }

    //---------------lire les derniers imports----------------
    /**
     * Reads the latest entries of the import log
     *
     * @return the latest entries, or an empty unavailable history when MongoDB cannot be read
     */
    public ImportHistory getLatest() {
        try {
            return new ImportHistory(importLogRepository.findTop10ByOrderByImportedAtDesc(), true);
        } catch (RuntimeException e) {
            logger.warn("Import log not available: {}", e.getMessage());
            return new ImportHistory(List.of(), false);
        }
    }

    /**
     * @return the name of the authenticated user, or a placeholder when there is none
     */
    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null ? authentication.getName() : UNKNOWN_USER;
    }
}
