package fr.fms.Distopia.service;

import fr.fms.Distopia.dao.CinemaRepository;
import fr.fms.Distopia.dao.TownRepository;
import fr.fms.Distopia.entities.Cinema;
import fr.fms.Distopia.entities.Town;
import fr.fms.Distopia.exceptions.ImportFailException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CinemaCsvImporterTest {

    private CinemaCsvImporter cinemaCsvImporter;

    private CinemaRepository cinemaRepository;
    private TownRepository townRepository;

    @BeforeEach
    void setUp() {
        cinemaRepository = mock(CinemaRepository.class);
        townRepository = mock(TownRepository.class);

        cinemaCsvImporter = new CinemaCsvImporter(cinemaRepository, townRepository);

        ReflectionTestUtils.setField(cinemaCsvImporter, "cinemaRepository", cinemaRepository);
        ReflectionTestUtils.setField(cinemaCsvImporter, "townRepository", townRepository);
    }

    //---------------------tests for importFromCsv() ----------------------------------
    @Test
    @DisplayName("importFromCsv() - imports cinema when csv row is valid")
    void importFromCsv_ShouldImportCinemaWhenRowIsValid() throws ImportFailException {
        String csv = """
                name,address,website,latitude,longitude,imageUrl,department
                Cinema Test,"12 rue test, 40100 Dax","Site (https://cinema.fr)",43.7102,-1.0536,/img/cinema.jpg,40
                """;
        setCsvFile(csv);

        Town town = new Town();
        town.setName("Dax");

        when(cinemaRepository.existsByNameAndAddress("Cinema Test", "12 rue test, 40100 Dax")).thenReturn(false);
        when(townRepository.findByName("Dax")).thenReturn(Optional.of(town));

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isEqualTo(1);
        assertThat(result.skipped()).isZero();

        verify(cinemaRepository).save(any(Cinema.class));
    }

    @Test
    @DisplayName("importFromCsv() - creates town when town does not exist")
    void importFromCsv_ShouldCreateTownWhenTownDoesNotExist() throws ImportFailException {
        String csv = """
                name,address,website,latitude,longitude
                Cinema Dax,"10 avenue test, 40100 Dax",https://cinema.fr,43.7,-1.0
                """;

        setCsvFile(csv);
        when(cinemaRepository.existsByNameAndAddress("Cinema Dax", "10 avenue test, 40100 Dax")).thenReturn(false);
        when(townRepository.findByName("Dax")).thenReturn(Optional.empty());
        when(townRepository.save(any(Town.class))).thenAnswer(i-> i.getArgument(0));

        cinemaCsvImporter.importFromCsv();

        ArgumentCaptor<Town> townCaptor = ArgumentCaptor.forClass(Town.class);

        verify(townRepository).save(townCaptor.capture());
        assertThat(townCaptor.getValue().getName()).isEqualTo("Dax");
    }

    @Test
    @DisplayName("importFromCsv() - skips cinema when name is blank")
    void importFromCsv_ShouldSkipCinemaWhenNameIsBlank() throws ImportFailException {
        String csv = """
                name,address,website,latitude,longitude
                ,"10 avenue test, 40100 Dax",https://cinema.fr,43.7,-1.0
                """;

        setCsvFile(csv);

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isZero();
        assertThat(result.skipped()).isEqualTo(1);
        verify(cinemaRepository, never()).save(any(Cinema.class));
    }

    @Test
    @DisplayName("importFromCsv() - skips cinema when cinema already exists in town")
    void importFromCsv_ShouldSkipCinemaWhenCinemaAlreadyExists() throws ImportFailException {
        String csv = """
                name,address,website,latitude,longitude
                Cinema Test,"10 avenue test, 40100 Dax",https://cinema.fr,43.7,-1.0
                """;
        setCsvFile(csv);

        when(cinemaRepository.existsByNameAndAddress("Cinema Test", "10 avenue test, 40100 Dax")).thenReturn(true);

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isZero();
        assertThat(result.skipped()).isEqualTo(1);
        verify(cinemaRepository, never()).save(any(Cinema.class));
    }

    @Test
    @DisplayName("importFromCsv() - cleans website url when value contains parentheses")
    void importFromCsv_ShouldCleanWebsiteUrlWhenValueContainsParentheses() throws ImportFailException {
        String csv = """
                name,address,website,latitude,longitude
                Cinema Test,"10 avenue test, 40100 Dax","Site officiel (https://cinema.fr)",43.7,-1.0
                """;
        setCsvFile(csv);

        Town town = new Town();
        town.setName("Dax");

        when(cinemaRepository.existsByNameAndAddress("Cinema Test", "10 avenue test, 40100 Dax")).thenReturn(false);
        when(townRepository.findByName("Dax")).thenReturn(Optional.of(town));

        cinemaCsvImporter.importFromCsv();

        ArgumentCaptor<Cinema> cinemaCaptor = ArgumentCaptor.forClass(Cinema.class);

        verify(cinemaRepository).save(cinemaCaptor.capture());
        assertThat(cinemaCaptor.getValue().getWebsite()).isEqualTo("https://cinema.fr");
    }

    @Test
    @DisplayName("importFromCsv() - removes quotes around the website url")
    void importFromCsv_ShouldRemoveQuotesAroundWebsiteUrl() throws ImportFailException {
        String csv = """
                name,address,website,latitude,longitude
                Cinema Test,"10 avenue test, 40100 Dax",'https://www.cgrcinemas.fr',43.7,-1.0
                """;
        setCsvFile(csv);

        Town town = new Town();
        town.setName("Dax");

        when(cinemaRepository.existsByNameAndAddress("Cinema Test", "10 avenue test, 40100 Dax")).thenReturn(false);
        when(townRepository.findByName("Dax")).thenReturn(Optional.of(town));

        cinemaCsvImporter.importFromCsv();

        ArgumentCaptor<Cinema> cinemaCaptor = ArgumentCaptor.forClass(Cinema.class);

        verify(cinemaRepository).save(cinemaCaptor.capture());
        assertThat(cinemaCaptor.getValue().getWebsite()).isEqualTo("https://www.cgrcinemas.fr");
    }

    @Test
    @DisplayName("importFromCsv() - sets latitude and longitude to null when values are invalid")
    void importFromCsv_ShouldSetCoordinatesToNullWhenValuesAreInvalid() throws ImportFailException {
        String csv = """
                name,address,website,latitude,longitude
                Cinema Test,"10 avenue test, 40100 Dax",https://cinema.fr,wrong,bad
                """;

        setCsvFile(csv);

        Town town = new Town();
        town.setName("Dax");

        when(cinemaRepository.existsByNameAndAddress("Cinema Test", "10 avenue test, 40100 Dax")).thenReturn(false);
        when(townRepository.findByName("Dax")).thenReturn(Optional.of(town));

        cinemaCsvImporter.importFromCsv();

        ArgumentCaptor<Cinema> cinemaCaptor = ArgumentCaptor.forClass(Cinema.class);

        verify(cinemaRepository).save(cinemaCaptor.capture());

        assertThat(cinemaCaptor.getValue().getLatitude()).isNull();
        assertThat(cinemaCaptor.getValue().getLongitude()).isNull();
    }


    @Test
    @DisplayName("importFromCsv() - skips whitespace-only addresses")
    void importFromCsv_ShouldSkipWhitespaceOnlyAddress()
            throws ImportFailException {

        String csv = """
            name,address,website,latitude,longitude
            Cinema Test,"   ",https://cinema.fr,43.7,-1.0
            """;

        setCsvFile(csv);

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isZero();
        assertThat(result.skipped()).isEqualTo(1);

        verifyNoInteractions(cinemaRepository, townRepository);
    }


    @Test
    @DisplayName("importFromCsv() - throws ImportFailException when csv file cannot be read")
    void importFromCsv_ShouldThrowImportFailExceptionWhenCsvFileCannotBeRead() throws IOException {
        Resource resource = mock(Resource.class);

        when(resource.getInputStream()).thenThrow(new IOException("file error"));

        ReflectionTestUtils.setField(cinemaCsvImporter, "csvFile", resource);

        assertThatThrownBy(() -> cinemaCsvImporter.importFromCsv())
                .isInstanceOf(ImportFailException.class)
                .hasMessageContaining("Erreur d'import csv");
    }

    @Test
    @DisplayName("importFromCsv() - skips an existing deleted cinema")
    void importFromCsv_ShouldSkipExistingDeletedCinema()
            throws ImportFailException {

        String csv = """
            name,address,website,latitude,longitude
            Cinema Test,"10 avenue test, 40100 Dax",https://cinema.fr,43.7,-1.0
            """;

        setCsvFile(csv);

        when(cinemaRepository.existsByNameAndAddress("Cinema Test", "10 avenue test, 40100 Dax")).thenReturn(true);

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isZero();
        assertThat(result.skipped()).isEqualTo(1);
        verify(cinemaRepository, never()).save(any(Cinema.class));
        verifyNoInteractions(townRepository);
    }


    /**
     * Verifies that CSV rows with a blank address are skipped
     * instead of creating invalid cinema entities.
     */
    @Test
    @DisplayName("importFromCsv() - skips cinemas with blank address")
    void importFromCsv_ShouldSkipCinemaWhenAddressIsBlank()
            throws ImportFailException {

        String csv = """
            name,address,website,latitude,longitude
            Cinema Test,,https://cinema.fr,43.7,-1.0
            """;

        setCsvFile(csv);

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isZero();
        assertThat(result.skipped()).isEqualTo(1);

        verifyNoInteractions(cinemaRepository, townRepository);
    }


    @Test
    @DisplayName("importFromCsv() - rejects out-of-range coordinates")
    void importFromCsv_ShouldRejectOutOfRangeCoordinates()
            throws ImportFailException {

        String csv = """
            name,address,website,latitude,longitude
            Cinema Test,"10 avenue test, 40100 Dax",https://cinema.fr,95.0,200.0
            """;

        setCsvFile(csv);

        Town town = new Town();
        town.setName("Dax");

        when(townRepository.findByName("Dax")).thenReturn(Optional.of(town));

        CinemaCsvImporter.ImportResult result =
                cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isEqualTo(1);
        assertThat(result.skipped()).isZero();

        ArgumentCaptor<Cinema> captor = ArgumentCaptor.forClass(Cinema.class);

        verify(cinemaRepository).save(captor.capture());

        Cinema importedCinema = captor.getValue();

        assertThat(importedCinema.getLatitude()).isNull();
        assertThat(importedCinema.getLongitude()).isNull();
        assertThat(importedCinema.getName()).isEqualTo("Cinema Test");
    }

    @Test
    @DisplayName("importFromCsv() - accepts coordinate boundary values")
    void importFromCsv_ShouldAcceptCoordinateBoundaries()
            throws ImportFailException {

        String csv = """
            name,address,website,latitude,longitude
            Cinema Test,"10 avenue test, 40100 Dax",https://cinema.fr,90.0,-180.0
            """;

        setCsvFile(csv);

        Town town = new Town();
        town.setName("Dax");

        when(townRepository.findByName("Dax")).thenReturn(Optional.of(town));

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isEqualTo(1);

        ArgumentCaptor<Cinema> captor = ArgumentCaptor.forClass(Cinema.class);

        verify(cinemaRepository).save(captor.capture());
        assertThat(captor.getValue().getLatitude()).isEqualTo(90.0);
        assertThat(captor.getValue().getLongitude()).isEqualTo(-180.0);
    }


    /**
     * Verifies that NaN and infinity cannot be stored
     * as geographic coordinates.
     */
    @Test
    @DisplayName("importFromCsv() - rejects non-finite coordinates")
    void importFromCsv_ShouldRejectNonFiniteCoordinates()
            throws ImportFailException {

        String csv = """
            name,address,website,latitude,longitude
            Cinema Test,"10 avenue test, 40100 Dax",https://cinema.fr,NaN,Infinity
            """;

        setCsvFile(csv);
        Town town = new Town();
        town.setName("Dax");

        when(townRepository.findByName("Dax")).thenReturn(Optional.of(town));

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isEqualTo(1);
        assertThat(result.skipped()).isZero();

        ArgumentCaptor<Cinema> captor = ArgumentCaptor.forClass(Cinema.class);

        verify(cinemaRepository).save(captor.capture());
        assertThat(captor.getValue().getLatitude()).isNull();
        assertThat(captor.getValue().getLongitude()).isNull();
    }

    @Test
    @DisplayName(" importFromCsv() - accepts missing website column")
    void importFromCsv_ShouldAcceptMissingWebsiteColumn()
            throws ImportFailException {

        String csv = """
            name,address,latitude,longitude
            Cinema Test,"10 avenue test, 40100 Dax",43.7,-1.0
            """;

        setCsvFile(csv);

        Town town = new Town();
        town.setName("Dax");

        when(townRepository.findByName("Dax")).thenReturn(Optional.of(town));

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isEqualTo(1);
        assertThat(result.skipped()).isZero();

        ArgumentCaptor<Cinema> captor = ArgumentCaptor.forClass(Cinema.class);

        verify(cinemaRepository).save(captor.capture());
        assertThat(captor.getValue().getWebsite()).isNull();
    }


    /**
     * Verifies that a cinema can be imported when the
     * optional latitude and longitude columns are absent.
     */
    @Test
    @DisplayName("importFromCsv() - accepts missing GPS columns")
    void importFromCsv_ShouldAcceptMissingGpsColumns()
            throws ImportFailException {

        String csv = """
            name,address
            Cinema Test,"10 avenue test, 40100 Dax"
            """;

        setCsvFile(csv);

        Town town = new Town();
        town.setName("Dax");

        when(townRepository.findByName("Dax")).thenReturn(Optional.of(town));

        CinemaCsvImporter.ImportResult result = cinemaCsvImporter.importFromCsv();

        assertThat(result.imported()).isEqualTo(1);
        assertThat(result.skipped()).isZero();

        ArgumentCaptor<Cinema> captor = ArgumentCaptor.forClass(Cinema.class);

        verify(cinemaRepository).save(captor.capture());

        assertThat(captor.getValue().getLatitude()).isNull();
        assertThat(captor.getValue().getLongitude()).isNull();
    }


    //-------------------------helper------------------------
    private void setCsvFile(String csvContent) {
        ByteArrayResource resource = new ByteArrayResource(
                csvContent.getBytes(StandardCharsets.UTF_8)
        );

        ReflectionTestUtils.setField(cinemaCsvImporter, "csvFile", resource);
    }
}
