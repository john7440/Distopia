package fr.fms.Distopia.web;

import fr.fms.Distopia.exceptions.NoSeatsAvailableException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import java.io.IOException;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    //--------------------tests handleConstraintViolationException()----------------------------

    @Test
    @DisplayName("handleConstraintViolationException() - should add validation message and redirect to index")
    void handleConstraintViolationException_ShouldAddValidationMessageAndRedirectToIndex() {
        RedirectAttributes ra = mock(RedirectAttributes.class);

        ConstraintViolation<?> violation = mock(ConstraintViolation.class);
        when(violation.getMessage()).thenReturn("Nom obligatoire");

        ConstraintViolationException exception = new ConstraintViolationException(Set.of(violation));

        String view = handler.handleConstraintViolationException(exception, ra);

        assertThat(view).isEqualTo("redirect:/index");
        verify(ra).addFlashAttribute("error", "Nom obligatoire");
    }

    @Test
    @DisplayName("handleConstraintViolationException() - should use default message when no violation exists")
    void handleConstraintViolationException_ShouldUseDefaultMessageWhenNoViolationExists() {
        RedirectAttributes ra = mock(RedirectAttributes.class);

        ConstraintViolationException exception = new ConstraintViolationException(Set.of());

        String view = handler.handleConstraintViolationException(exception, ra);

        assertThat(view).isEqualTo("redirect:/index");

        verify(ra).addFlashAttribute("error", "Données invalides");
    }

    //--------------------test handleNoSeatsAvailable()---------------------

    @Test
    @DisplayName("handleNoSeatsAvailable() - should add error message and redirect to reservations")
    void handleNoSeatsAvailable_ShouldAddErrorMessageAndRedirectToReservations() {
        RedirectAttributes ra = mock(RedirectAttributes.class);

        NoSeatsAvailableException exception = new NoSeatsAvailableException("Plus de places disponibles");

        String view = handler.handleNoSeatsAvailable(exception, ra);

        assertThat(view).isEqualTo("redirect:/my-reservations");

        verify(ra).addFlashAttribute("error", "Plus de places disponibles");
    }

    //--------------------tests handleInvalidRequestParameter()-----------------

    @Test
    @DisplayName("handleInvalidRequestParameter() - should add error message and redirect to index when a parameter is missing")
    void handleInvalidRequestParameter_ShouldAddErrorMessageAndRedirectToIndexWhenParameterIsMissing() {
        RedirectAttributes ra = mock(RedirectAttributes.class);

        MissingServletRequestParameterException exception = new MissingServletRequestParameterException("id", "Long");

        String view = handler.handleInvalidRequestParameter(exception, ra);

        assertThat(view).isEqualTo("redirect:/index");
        verify(ra).addFlashAttribute("error", "Requête invalide : paramètre manquant ou incorrect");
    }

    @Test
    @DisplayName("handleInvalidRequestParameter() - should add error message and redirect to index when a parameter has the wrong type")
    void handleInvalidRequestParameter_ShouldAddErrorMessageAndRedirectToIndexWhenParameterHasWrongType() {
        RedirectAttributes ra = mock(RedirectAttributes.class);

        MethodArgumentTypeMismatchException exception = mock(MethodArgumentTypeMismatchException.class);

        String view = handler.handleInvalidRequestParameter(exception, ra);

        assertThat(view).isEqualTo("redirect:/index");
        verify(ra).addFlashAttribute("error", "Requête invalide : paramètre manquant ou incorrect");
    }

    //--------------------test for handleNotFound()-----------------
    @Test
    @DisplayName("handleNotFound() - should send a 404 status")
    void handleNotFound_ShouldSendNotFoundStatus() throws IOException {
        HttpServletResponse response = mock(HttpServletResponse.class);
        NoResourceFoundException exception = mock(NoResourceFoundException.class);

        handler.handleNotFound(exception, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    //--------------------test for  handleGenericException()-----------------
    @Test
    @DisplayName("handleGenericException() - should add generic error message and redirect to index")
    void handleGenericException_ShouldAddGenericErrorMessageAndRedirectToIndex() {
        RedirectAttributes ra = mock(RedirectAttributes.class);

        Exception exception = new RuntimeException("unexpected error");

        String view = handler.handleGenericException(exception, ra);

        assertThat(view).isEqualTo("redirect:/index");

        verify(ra).addFlashAttribute("error", "Une erreur inattendue est survenue");
    }
}
