package fr.fms.Distopia.entities;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class MovieTest {

    //-------------------tests for getFormattedDuration() --------------------
    @ParameterizedTest(name = "Test duration= {0} -> {1}")
    @CsvSource({
            "45, 45min",
            "60, 1h",
            "103, 1h 43min",
            "148, 2h 28min"
    })
    @DisplayName("getFormattedDuration() - should return a readable duration")
    void getFormattedDuration_ShouldReturnReadableDuration(int duration, String expected) {
        Movie movie = new Movie();
        movie.setDuration(duration);

        assertThat(movie.getFormattedDuration()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -5})
    @DisplayName("getFormattedDuration() - should return Durée inconnue when duration is not positive")
    void getFormattedDuration_ShouldReturnUnknownDurationWhenDurationIsNotPositive(int duration) {
        Movie movie = new Movie();
        movie.setDuration(duration);

        assertThat(movie.getFormattedDuration()).isEqualTo("Durée inconnue");
    }

    //-------------------tests for getShortReleaseDate() ----------------------------
    @Test
    @DisplayName("getShortReleaseDate() - should return a short french release date")
    void getShortReleaseDate_ShouldReturnShortFrenchReleaseDate() {
        Movie movie = new Movie();
        movie.setReleaseDate(LocalDate.of(2026, 12, 4));

        assertThat(movie.getShortReleaseDate()).isEqualTo("4 déc. 2026");
    }

    @Test
    @DisplayName("getShortReleaseDate() - should return Date inconnue when release date is null")
    void getShortReleaseDate_ShouldReturnUnknownDateWhenReleaseDateIsNull() {
        Movie movie = new Movie();

        assertThat(movie.getShortReleaseDate()).isEqualTo("Date inconnue");
    }
}
