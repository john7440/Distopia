package fr.fms.Distopia.tmdb.web;

import fr.fms.Distopia.entities.ImportType;
import fr.fms.Distopia.entities.Movie;
import fr.fms.Distopia.service.ImportLogService;
import fr.fms.Distopia.service.MovieService;
import fr.fms.Distopia.service.SeanceGeneratorService;
import fr.fms.Distopia.tmdb.TmdbClient;
import fr.fms.Distopia.tmdb.dto.TmdbGenreDto;
import fr.fms.Distopia.tmdb.dto.TmdbMovieDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TmdbControllerTest {

    @Mock
    private TmdbClient tmdbClient;
    @Mock
    private MovieService movieService;
    @Mock
    private Model model;
    @Mock
    private RedirectAttributes redirectAttributes;
    @Mock
    private SeanceGeneratorService seanceGeneratorService;
    @Mock
    private ImportLogService importLogService;
    @InjectMocks
    private TmdbController tmdbController;

    private TmdbMovieDto validDetail;

    @BeforeEach
    void setUp() {
        TmdbGenreDto genre = new  TmdbGenreDto();
        genre.setName("Sci-Fi");

        validDetail = new TmdbMovieDto();
        validDetail.setId(1L);
        validDetail.setTitle("Inception");
        validDetail.setOverview("Description Inception");
        validDetail.setRuntime(148);
        validDetail.setPosterPath("/inception.jpg");
        validDetail.setGenres(List.of(genre));
    }

    //-------------------------------tests for importPage()--------------
    @Test
    @DisplayName("importPage() - returns admin-import-movies view")
    void importPage_ShouldReturnAdminImportMovieView() {
        String view = tmdbController.importPage(null,model);

        assertThat(view).isEqualTo("admin-import-movies");
    }

    @Test
    @DisplayName("importPage() - does not call tmdb if the query is null")
    void importPage_ShouldNotCallTmdb_WhenQueryIsNull() {
        tmdbController.importPage(null,model);

        verify(tmdbClient, never()).search(any());
    }

    @Test
    @DisplayName("importPage() - calls tmdb and add result to model if there is a query")
    void importPage_ShouldCallTmdbAndAddResultToModel() {
        TmdbMovieDto movie =  new TmdbMovieDto();
        movie.setTitle("Inception");
        when(tmdbClient.search("Inception")).thenReturn(List.of(movie));

        tmdbController.importPage("Inception",model);

        verify(tmdbClient).search("Inception");
        verify(model).addAttribute("results",List.of(movie));
        verify(model).addAttribute("query","Inception");
    }

    @Test
    @DisplayName("importPage() - always adds imgBase to the model")
    void importPage_ShouldAlwaysAddImgBaseToModel() {
        tmdbController.importPage(null,model);

        verify(model).addAttribute("imgBase",TmdbClient.IMG_BASE);
    }

    @Test
    @DisplayName("importPage() - adds the latest imports to the model")
    void importPage_ShouldAddImportHistoryToModel() {
        ImportLogService.ImportHistory history = new ImportLogService.ImportHistory(List.of(), true);
        when(importLogService.getLatest()).thenReturn(history);

        tmdbController.importPage(null, model);

        verify(model).addAttribute("importHistory", history);
    }

    //-------------------------test for importMovie()--------------------------------
    @Test
    @DisplayName("importMovie() - imports movie and redirect with success message")
    void importMovie_ShouldImportMovieAndRedirectWithSuccessMessage() {
        when(tmdbClient.getDetail(1L)).thenReturn(validDetail);
        when(tmdbClient.getTrailerUrl(1L)).thenReturn("https://www.youtube.com/embed/test");
        when(movieService.save(any(),any(),any(),any(),anyInt(),any(),any(),any(), any(), any())).thenReturn(new Movie());
        when(seanceGeneratorService.generateForMovie(any()))
                .thenReturn(new SeanceGeneratorService.GeneratorResult(1, 3, List.of()));

        String view = tmdbController.importMovie(1L, null, redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/import-movies");
        verify(redirectAttributes).addFlashAttribute(eq("message"), contains("Inception"));
    }

    @Test
    @DisplayName("importMovie() - records the import in the import log")
    void importMovie_ShouldRecordImportInImportLog() {
        when(tmdbClient.getDetail(1L)).thenReturn(validDetail);
        when(movieService.save(any(),any(),any(),any(),anyInt(),any(),any(),any(), any(), any())).thenReturn(new Movie());
        when(seanceGeneratorService.generateForMovie(any()))
                .thenReturn(new SeanceGeneratorService.GeneratorResult(1, 21, List.of()));

        tmdbController.importMovie(1L, null, redirectAttributes);

        verify(importLogService).record(eq(ImportType.TMDB_MOVIE), eq("\"Inception\" importé"),
                argThat(details -> details.get("tmdbId").equals(1L) && details.get("seancesCreated").equals(21)),
                eq(List.of()));
    }

    @Test
    @DisplayName("importMovie() - does not record anything when the movie is already imported")
    void importMovie_ShouldNotRecordWhenMovieAlreadyImported() {
        when(movieService.findByTmdbId(1L)).thenReturn(Optional.of(new Movie()));

        tmdbController.importMovie(1L, null, redirectAttributes);

        verifyNoInteractions(importLogService);
    }

    @Test
    @DisplayName("importMovie() - adds a warning when no seance could be generated")
    void importMovie_ShouldAddWarningWhenGenerationHasErrors() {
        when(tmdbClient.getDetail(1L)).thenReturn(validDetail);
        when(movieService.save(any(),any(),any(),any(),anyInt(),any(),any(),any(), any(), any())).thenReturn(new Movie());
        when(seanceGeneratorService.generateForMovie(any()))
                .thenReturn(new SeanceGeneratorService.GeneratorResult(0, 0, List.of("Aucun cinéma en base !")));

        tmdbController.importMovie(1L, null, redirectAttributes);

        verify(redirectAttributes).addFlashAttribute("warning", "Avertissements: Aucun cinéma en base !");
    }

    @Test
    @DisplayName("importMovie() - adds flash error and message when tmdb returns null")
    void importMovie_ShouldAddFlashErrorWhenTmdbReturnsNull() {
        when(tmdbClient.getDetail(99L)).thenReturn(null);

        String view = tmdbController.importMovie(99L, "avatar", redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/import-movies?query=avatar");
        verify(redirectAttributes).addFlashAttribute("error", "Film introuvable sur TMDB (id=99)!");
        verify(movieService, never()).save(any(), any(), any(), any(), anyInt(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("importMovie() - use 'Inconnu' when genres are null")
    void importMovie_ShouldUseInconnuWhenGenresAreNull() {
        validDetail.setGenres(null);
        when(tmdbClient.getDetail(1L)).thenReturn(validDetail);
        when(tmdbClient.getTrailerUrl(1L)).thenReturn(null);
        when(movieService.save(any(), any(), any(), any(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(new Movie());
        when(seanceGeneratorService.generateForMovie(any()))
                .thenReturn(new SeanceGeneratorService.GeneratorResult(1, 3, List.of()));

        tmdbController.importMovie(1L,null,redirectAttributes);

        verify(movieService).save(isNull(),any(), anyString(),anyString(),anyInt(),eq("Inconnu"),any(), any(), isNull(), any());
    }

    @Test
    @DisplayName("importMovie() - should use zero duration when runtime is null")
    void importMovie_ShouldUseZeroDurationWhenRuntimeIsNull() {
        validDetail.setRuntime(null);
        when(tmdbClient.getDetail(1L)).thenReturn(validDetail);
        when(tmdbClient.getTrailerUrl(1L)).thenReturn(null);
        when(movieService.save(any(), any(), any(), any(), anyInt(), any(), any(), any(), any(), any())).thenReturn(new Movie());
        when(seanceGeneratorService.generateForMovie(any()))
                .thenReturn(new SeanceGeneratorService.GeneratorResult(1, 3, List.of()));

        tmdbController.importMovie(1L,null,redirectAttributes);

        verify(movieService).save(isNull(),
                any(), anyString(), anyString(), eq(0), any(), any(), any(), isNull(), any());
    }

    @Test
    @DisplayName("importMovie() - keep query in redirection when query provided")
    void importMovie_ShouldKeepQueryInRedirectionWhenQueryProvided() {
        when(tmdbClient.getDetail(1L)).thenReturn(validDetail);
        when(tmdbClient.getTrailerUrl(1L)).thenReturn(null);
        when(movieService.save(any(), any(), any(), any(), anyInt(), any(), any(), any(), any(), any())).thenReturn(new Movie());
        when(seanceGeneratorService.generateForMovie(any()))
                .thenReturn(new SeanceGeneratorService.GeneratorResult(1, 3, List.of()));

        String view = tmdbController.importMovie(1L,"Inception",redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/import-movies?query=Inception");
    }

    @Test
    @DisplayName("importMovie() - should ignore invalid release date")
    void importMovie_ShouldIgnoreInvalidReleaseDate() {
        TmdbMovieDto detail = new TmdbMovieDto();
        detail.setId(1L);
        detail.setTitle("Inception");
        detail.setReleaseDate("invalid-date");

        when(tmdbClient.getDetail(1L)).thenReturn(detail);
        when(tmdbClient.getTrailerUrl(1L)).thenReturn(null);
        when(seanceGeneratorService.generateForMovie(any()))
                .thenReturn(new SeanceGeneratorService.GeneratorResult(1, 3, List.of()));

        String view = tmdbController.importMovie(1L, null, redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/import-movies");
        verify(movieService).save(any(), any(), any(),any(), anyInt(), any(), any(), any(), isNull(), any());
    }

    @Test
    @DisplayName("importMovie() - rejects previously deleted TMDB movie")
    void importMovie_ShouldRejectPreviouslyDeletedMovie() {
        Movie deletedMovie = new Movie();
        deletedMovie.setId(7L);
        deletedMovie.setTmdbId(1L);
        deletedMovie.setDeleted(true);

        when(movieService.findByTmdbId(1L)).thenReturn(Optional.of(deletedMovie));

        String view = tmdbController.importMovie(1L, null, redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/import-movies");

        verify(movieService).findByTmdbId(1L);
        verify(redirectAttributes).addFlashAttribute("error", "Ce film a été supprimé et doit être restauré explicitement");
        verifyNoInteractions(tmdbClient, seanceGeneratorService);
        verify(movieService, never()).save(any(), any(), any(), any(), anyInt(),any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("importMovie() - rejects already imported active movie")
    void importMovie_ShouldRejectAlreadyImportedMovie() {
        Movie existingMovie = new Movie();
        existingMovie.setId(7L);
        existingMovie.setTmdbId(1L);
        existingMovie.setDeleted(false);

        when(movieService.findByTmdbId(1L)).thenReturn(Optional.of(existingMovie));

        String view = tmdbController.importMovie(1L, "avatar", redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/import-movies?query=avatar");

        verify(redirectAttributes).addFlashAttribute("warning", "Ce film est déjà importé");
        verifyNoInteractions(tmdbClient, seanceGeneratorService);
        verify(movieService, never()).save(any(), any(), any(), any(), anyInt(), any(), any(), any(), any(), any());
        verify(redirectAttributes, never()).addFlashAttribute(eq("message"), any());
    }

    //------------------   tests for generateNowPlaying() ---------------------------

    @Test
    @DisplayName("generateNowPlaying() - records the import with its warnings in the import log")
    void generateNowPlaying_ShouldRecordImportInImportLog() {
        when(seanceGeneratorService.importAndGenerate())
                .thenReturn(new SeanceGeneratorService.GeneratorResult(2, 42, 1, List.of("Film 7 ignoré")));

        tmdbController.generateNowPlaying(redirectAttributes);

        verify(importLogService).record(eq(ImportType.TMDB_NOW_PLAYING), contains("2 films importés"),
                argThat(details -> details.get("moviesImported").equals(2) && details.get("trailersUpdated").equals(1)),
                eq(List.of("Film 7 ignoré")));
    }

    @Test
    @DisplayName("generateNowPlaying() - adds success message and redirects to admin seances")
    void generateNowPlaying_ShouldAddSuccessMessageAndRedirectToAdminSeances() {
        SeanceGeneratorService.GeneratorResult result = new SeanceGeneratorService.GeneratorResult(
                2, 42, List.of());

        when(seanceGeneratorService.importAndGenerate()).thenReturn(result);

        String view = tmdbController.generateNowPlaying(redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/seances");
        verify(redirectAttributes).addFlashAttribute("message",
                "2 films importés et 42 séances générées sur 7 jours");
        verify(redirectAttributes, never()).addFlashAttribute(eq("warning"), any());
    }

    @Test
    @DisplayName("generateNowPlaying() - mentions the updated trailers in the success message")
    void generateNowPlaying_ShouldMentionUpdatedTrailersInSuccessMessage() {
        SeanceGeneratorService.GeneratorResult result = new SeanceGeneratorService.GeneratorResult(
                2, 42, 5, List.of());

        when(seanceGeneratorService.importAndGenerate()).thenReturn(result);

        tmdbController.generateNowPlaying(redirectAttributes);

        verify(redirectAttributes).addFlashAttribute("message",
                "2 films importés et 42 séances générées sur 7 jours, 5 bandes-annonces mises à jour");
    }

    @Test
    @DisplayName("generateNowPlaying() - uses the singular when a single trailer is updated")
    void generateNowPlaying_ShouldUseSingularWhenSingleTrailerUpdated() {
        SeanceGeneratorService.GeneratorResult result = new SeanceGeneratorService.GeneratorResult(
                0, 21, 1, List.of());

        when(seanceGeneratorService.importAndGenerate()).thenReturn(result);

        tmdbController.generateNowPlaying(redirectAttributes);

        verify(redirectAttributes).addFlashAttribute("message",
                "0 films importés et 21 séances générées sur 7 jours, 1 bande-annonce mise à jour");
    }

    @Test
    @DisplayName("generateNowPlaying() - adds warning message when generation has errors")
    void generateNowPlaying_ShouldAddWarningMessageWhenGenerationHasErrors() {
        SeanceGeneratorService.GeneratorResult result = new SeanceGeneratorService.GeneratorResult(
                1, 21, List.of("Erreur cinéma", "Erreur séance")
                );
        when(seanceGeneratorService.importAndGenerate()).thenReturn(result);

        String view = tmdbController.generateNowPlaying(redirectAttributes);

        assertThat(view).isEqualTo("redirect:/admin/seances");
        verify(redirectAttributes).addFlashAttribute("message",
                "1 films importés et 21 séances générées sur 7 jours");
        verify(redirectAttributes).addFlashAttribute("warning",
                        "Avertissements: Erreur cinéma | Erreur séance");
    }
}
