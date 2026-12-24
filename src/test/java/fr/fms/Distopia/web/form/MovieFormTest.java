package fr.fms.Distopia.web.form;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the validation rules of {@link MovieForm}
 */
class MovieFormTest {

    private static final String BASE_URL = "https://a.fr/";

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private List<String> errors(String field, String value) {
        return validator.validateValue(MovieForm.class, field, value).stream().map(ConstraintViolation::getMessage).toList();
    }

    private String urlOfLength(int length) {
        return BASE_URL + "a".repeat(length - BASE_URL.length());
    }

    @Test
    @DisplayName("urls - accept the 255 characters of the database column")
    void urls_ShouldAcceptColumnLength() {
        assertThat(errors("imageUrl", urlOfLength(255))).isEmpty();
        assertThat(errors("trailerUrl", urlOfLength(255))).isEmpty();
    }

    @Test
    @DisplayName("urls - reject more than 255 characters")
    void urls_ShouldRejectMoreThanColumnLength() {
        assertThat(errors("imageUrl", urlOfLength(256))).containsExactly("L'URL de l'image ne doit pas dépasser 255 caractères");
        assertThat(errors("trailerUrl", urlOfLength(256))).containsExactly("L'URL du trailer ne doit pas dépasser 255 caractères");
    }

    @Test
    @DisplayName("trailerUrl - rejects a value that is not an http(s) url")
    void trailerUrl_ShouldRejectValueThatIsNotHttpUrl() {
        assertThat(errors("trailerUrl", "")).isEmpty();
        assertThat(errors("trailerUrl", "javascript:alert(1)")).containsExactly("L'URL du trailer doit commencer par http:// ou https://");
    }
}