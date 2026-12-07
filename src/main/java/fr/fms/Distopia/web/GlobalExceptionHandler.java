package fr.fms.Distopia.web;

import fr.fms.Distopia.exceptions.NoSeatsAvailableException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import java.io.IOException;

/**
 * Global exception handler for web controllers<p>
 * Centralizes common exception handling and redirects users
 * with appropriate flash messages instead of displaying technical errors
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String ERROR = "error";

    /**
     * Handles validation errors on request parameters<p>
     * Useful for controller-level validation
     * such as {@code @Min}, {@code @Max} or {@code @NotBlank}
     *
     * @param e the validation exception
     * @param ra the Spring {@link RedirectAttributes}
     * used to send flash messages
     * @return a redirect to the home page
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public String handleConstraintViolationException(ConstraintViolationException e, RedirectAttributes ra) {
        logger.warn("Validation error: {}",e.getMessage());

        String message = e.getConstraintViolations()
                .stream().findFirst()
                .map(ConstraintViolation::getMessage)
                .orElse("Données invalides");

        ra.addFlashAttribute(ERROR, message);

        return "redirect:/index";
    }

    /**
     * Handles reservation errors when no seats are available
     *
     * @param e the no seats available exception
     * @param ra the Spring {@link RedirectAttributes}
     * used to send flash messages
     * @return a redirect to the user's reservations page
     */
    @ExceptionHandler(NoSeatsAvailableException.class)
    public String handleNoSeatsAvailable(NoSeatsAvailableException e, RedirectAttributes ra){
        logger.warn("Reservation failed: {}",e.getMessage());

        ra.addFlashAttribute(ERROR, e.getMessage());

        return "redirect:/my-reservations";
    }

    /**
     * Handles requests with a missing or malformed parameter
     * (for example {@code /movie} without {@code id}, or {@code /movie?id=abc})<p>
     * This is a client error, not an application failure: it is logged as a
     * warning without stack trace and the user is redirected with a clear message
     *
     * @param e the missing parameter or type mismatch exception
     * @param ra the Spring {@link RedirectAttributes}
     * used to send flash messages
     * @return a redirect to the home page
     */
    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public String handleInvalidRequestParameter(Exception e, RedirectAttributes ra) {
        logger.warn("Invalid request parameter: {}", e.getMessage());
        ra.addFlashAttribute(ERROR, "Requête invalide : paramètre manquant ou incorrect");

        return "redirect:/index";
    }

    /**
     * Handles requests for unknown URLs or static resources<p>
     * Answers with a real HTTP 404 so that the error page ({@code error/404.html})
     * is displayed, instead of redirecting to the home page with a misleading
     * "unexpected error" message
     *
     * @param e the exception thrown when no handler or resource matches the request
     * @param response the HTTP response
     * @throws IOException if the error status cannot be sent
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public void handleNotFound(NoResourceFoundException e, HttpServletResponse response) throws IOException {
        logger.warn("Resource not found: {}", e.getResourcePath());
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    /**
     * Handles unexpected errors
     *
     * @param e the unexpected exception
     * @param ra the Spring {@link RedirectAttributes}
     * used to send flash messages
     * @return a redirect to the home page
     */
    @ExceptionHandler(Exception.class)
    public String handleGenericException(Exception e, RedirectAttributes ra) {
        logger.error("Unexpected app error",e);
        ra.addFlashAttribute(ERROR, "Une erreur inattendue est survenue");

        return "redirect:/index";
    }
}
