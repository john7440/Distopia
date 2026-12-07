package fr.fms.Distopia.dao;

import fr.fms.Distopia.entities.ImportLog;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * Spring Data MongoDB repository of the import log
 */
public interface ImportLogRepository extends MongoRepository<ImportLog, String> {

    /**
     * Finds the most recent import log entries
     *
     * @return the 10 latest entries, the most recent first
     */
    List<ImportLog> findTop10ByOrderByImportedAtDesc();
}
