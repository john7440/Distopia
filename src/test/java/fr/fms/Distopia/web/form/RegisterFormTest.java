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
 * Unit tests for the validation rules of {@link RegisterForm}
 */
class RegisterFormTest {

    private static final String TOO_LONG = "Le mot de passe est trop long (72 caractères max)";

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private List<String> errorsWithPassword(String password) {
        RegisterForm form = new RegisterForm();
        form.setUsername("alice");
        form.setEmail("alice@test.fr");
        form.setPassword(password);
        return validator.validate(form).stream()
                .map(ConstraintViolation::getMessage)
                .toList();
    }

    //----------------------------tests for password------------------------------
    @Test
    @DisplayName("password - rejects less than 6 characters")
    void password_ShouldRejectLessThanSixCharacters() {
        assertThat(errorsWithPassword("a".repeat(5)))
                .containsExactly("Le mot de passe doit contenir au moins 6 caractères");
    }

    @Test
    @DisplayName("password - accepts the length boundaries")
    void password_ShouldAcceptLengthBoundaries() {
        assertThat(errorsWithPassword("a".repeat(6))).isEmpty();
        assertThat(errorsWithPassword("a".repeat(72))).isEmpty();
    }

    @Test
    @DisplayName("password - rejects more than 72 bytes (bcrypt limit)")
    void password_ShouldRejectMoreThanSeventyTwoBytes() {
        assertThat(errorsWithPassword("a".repeat(73))).containsExactly(TOO_LONG);
        assertThat(errorsWithPassword("é".repeat(37))).containsExactly(TOO_LONG);
    }
}