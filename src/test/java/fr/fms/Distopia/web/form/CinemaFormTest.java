package fr.fms.Distopia.web.form;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the validation rules of {@link CinemaForm}
 */
class CinemaFormTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private List<String> websiteErrors(String website) {
        CinemaForm form = new CinemaForm();
        form.setWebsite(website);
        return validator.validateProperty(form, "website").stream()
                .map(ConstraintViolation::getMessage)
                .toList();
    }

    //----------------------------tests for website------------------------------
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"https://www.cgrcinemas.fr", "http://cinema.fr/salle?id=1"})
    @DisplayName("website - accepts an empty value or an http(s) url")
    void website_ShouldAcceptEmptyValueOrHttpUrl(String website) {
        assertThat(websiteErrors(website)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"'https://www.cgrcinemas.fr'", "www.cgrcinemas.fr", "javascript:alert(1)", "https://cinema .fr"})
    @DisplayName("website - rejects a value that is not an http(s) url")
    void website_ShouldRejectValueThatIsNotHttpUrl(String website) {
        assertThat(websiteErrors(website))
                .containsExactly("L'URL du site web doit commencer par http:// ou https://");
    }
}