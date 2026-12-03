package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.CinemaRepository;
import fr.fms.Distopia.dao.TownRepository;
import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Town;
import fr.fms.Distopia.exceptions.ImportFailException;
import jakarta.transaction.Transactional;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Service responsible for importing cinemas from a CSV file
 * <p>
 * This service reads cinema data from the configured CSV resource,
 * creates missing towns when necessary,
 * and stores imported cinemas in the database
 * <p>
 * Duplicate cinemas are ignored based on cinema name and town
 */
@Service
public class CinemaCsvImporter {

    private final CinemaRepository cinemaRepository;
    private final TownRepository townRepository;

    public CinemaCsvImporter(CinemaRepository cinemaRepository, TownRepository townRepository) {
        this.cinemaRepository = cinemaRepository;
        this.townRepository = townRepository;
    }

    private static final Logger logger = LoggerFactory.getLogger(CinemaCsvImporter.class);

    @Value("classpath:data/cinemas.csv")
    private Resource csvFile;

    /**
     * Imports cinemas from the configured CSV file
     * <p>
     * For each valid row:<ul>
     *     <li>the town is extracted from the address</li>
     *     <li>a new town is created if necessary</li>
     *     <li>the cinema is saved in the database</li>
     * </ul>
     * <p>
     * <p>Rows with a blank cinema name or address are skipped before any database operation</p>
     *
     * <p>Cinemas already present with the same name and town are
     * skipped, including soft-deleted cinemas. Importing never
     * restores deleted cinemas automatically</p>
     *
     * <p>Invalid GPS coordinates are stored as null without rejecting the cinema.
     * Latitude is restricted to [-90, 90] and longitude to [-180, 180]. Non-finite values are
     * also rejected</p>
     *
     * <p>Cinemas already present with the same name and town are skipped, including soft-deleted cinemas.
     * The import never restores previously deleted cinemas automatically</p>
     *
     * Invalid or duplicate cinemas are skipped
     *
     * @return an {@link ImportResult} containing import statistics
     * @throws ImportFailException if the CSV file cannot be read
     */
    @Transactional
    public ImportResult importFromCsv() throws ImportFailException {
        logger.info("Starting cinema CSV import");
        int imported = 0;
        int skipped = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(csvFile.getInputStream(), StandardCharsets.UTF_8))) {

            CSVParser parser = CSVFormat.DEFAULT.builder()
                    .setDelimiter(',')
                    .setHeader()
                    .setSkipHeaderRecord(true)
                    .setIgnoreEmptyLines(true)
                    .setTrim(true)
                    .build()
                    .parse(reader);

            for (CSVRecord row : parser) {
                String name = row.get("name");
                String address = row.get("address");
                String comNom = parseTownFromAddress(address);

                if (name == null || name.isBlank() || address == null || address.isBlank()
                        || cinemaRepository.existsByNameAndAddress(name, address)) {
                    skipped++;
                    continue;
                }

                Town town = townRepository.findByName(comNom).orElseGet(() -> townRepository.save(newTown(comNom)));

                Cinema cinema = new Cinema();
                cinema.setName(name);
                cinema.setAddress(address);
                cinema.setWebsite(row.isMapped("website") ? cleanUrl(row.get("website")) : null);
                cinema.setLatitude(row.isMapped("latitude") ? parseCoordinate(row.get("latitude"), -90.0, 90.0) : null);
                cinema.setLongitude(row.isMapped("longitude") ? parseCoordinate(row.get("longitude"), -180.0, 180.0) : null);
                cinema.setImageUrl(row.isMapped("imageUrl") ? row.get("imageUrl") : null);
                cinema.setDepartment(row.isMapped("department") ? row.get("department") : null);
                cinema.setTown(town);

                cinemaRepository.save(cinema);
                imported++;
            }
        } catch (IOException e) {
            throw new ImportFailException("Erreur d'import csv: " + e.getMessage());
        }
        logger.info("Cinema CSV import completed: {} imported, {} skipped", imported,skipped);

        return new ImportResult(imported, skipped);
    }

    /**
     * Creates a new town entity
     * @param name the town name
     * @return the created town entity
     */
    private Town newTown(String name) {
        Town t = new Town();
        t.setName(name != null ? name : "Inconnue");
        return t;
    }

    /**
     * Extracts and cleans a website URL
     * <p>
     * If the raw value contains a URL inside parentheses, only the URL part is returned.
     * Quotes around the value ('https://…' or "https://…") are removed: otherwise the browser
     * treats the link as a relative path of the application
     * @param raw the raw website value
     * @return the cleaned URL, or null if the value is blank
     */
    private String cleanUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        Matcher m = Pattern.compile("\\(([^)]+)\\)").matcher(raw);
        String url = m.find() ? m.group(1) : raw;
        url = url.strip().replaceAll("^['\"]+|['\"]+$", "").strip();
        return url.isEmpty() ? null : url;
    }

    /**
     * Parses a string into a Double
     * @param val the string value to parse
     * @return the parsed double value, or null if parsing fails
     */
    private Double parseDouble(String val) {
        try { return (val != null && !val.isBlank()) ? Double.parseDouble(val) : null; }
        catch (NumberFormatException e) { return null; }
    }


    /**
     * Parses and validates a geographic coordinate
     *
     * <p>Invalid, non-finite or out-of-range values are rejected and represented as {@code null}.
     * Both range boundaries are inclusive</p>
     *
     * @param value the raw coordinate from the CSV file
     * @param min the minimum allowed value
     * @param max the maximum allowed value
     * @return the validated coordinate, or null if invalid
     */
    private Double parseCoordinate(String value, double min, double max) {
        Double coordinate = parseDouble(value);

        if (coordinate == null || !Double.isFinite(coordinate) || coordinate < min || coordinate > max) {
            return null;
        }
        return coordinate;
    }


    /**
     * Extracts the town name from an address
     * <p>
     * The method assumes the town is located
     * after the last comma in the address
     * and removes the postal code if present
     * @param address the full cinema address
     * @return the extracted town name, or "Inconnue" if unavailable
     */
    private String parseTownFromAddress(String address) {
        if (address == null || address.isBlank()) return "Inconnue";
        String[] parts = address.split(",");
        String last = parts[parts.length - 1].trim();
        return last.replaceFirst("^\\d{5}\\s*", "").trim();
    }

    /**
     * Import result statistics
     * @param imported the number of successfully imported cinemas
     * @param skipped the number of skipped cinemas
     */
    public record ImportResult(int imported, int skipped) {}
}

