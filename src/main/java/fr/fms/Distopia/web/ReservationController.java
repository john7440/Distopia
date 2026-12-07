package fr.fms.Distopia.web;

import fr.fms.Distopia.entities.Seance;
import fr.fms.Distopia.entities.User;
import fr.fms.Distopia.exceptions.NoSeatsAvailableException;
import fr.fms.Distopia.service.ReservationService;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.format.DateTimeFormatter;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Controller responsible for handling user reservations and related web requests
 */
@Controller
@Validated
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService){
        this.reservationService = reservationService;
    }

    //----affichage mes reservations-------------------
    /**
     * Displays the personal reservations page for the currently logged-in user
     * <p>
     * <strong>Security:</strong> This endpoint requires an active user session.
     * If the user is not authenticated, they are automatically redirected to the login page
     *
     * @param user the currently authenticated user
     * <p>
     * Reservations are split between upcoming seances and past seances
     *
     * @param model the Spring {@link Model} used to pass data to the view
     * @return the view name "my-reservations", or a redirection URL to the login page if unauthenticated
     */
    @GetMapping("/my-reservations")
    public String myReservations(@AuthenticationPrincipal User user, Model model){
        model.addAttribute("history", reservationService.getHistoryByUser(user.getId()));
        return "my-reservations";
    }

    //----------------------faire une réservation--------------------------
    /**
     * Processes a reservation request for a specific seance
     * <p>
     * <strong>Security:</strong> This endpoint requires an active user session
     * <p>
     * <strong>Business Logic:</strong> This method attempts to book the requested number of seats.
     * It intercepts any {@link NoSeatsAvailableException} thrown by the service layer (if there
     * are not enough seats left) and utilizes flash attributes to display a temporary success or
     * error message to the user after the redirection.
     *
     * @param seanceId           the unique identifier of the seance being booked
     * @param quantity           the number of seats to reserve (defaults to 1 if not explicitly provided)
     * @param confirmed          whether the user confirmed adding seats to an existing reservation
     * @param user               the currently authenticated user
     * @param redirectAttributes the Spring {@link RedirectAttributes} used to pass flash messages across the redirect
     * @return a redirection URL to the movie page when the seance is already booked (to confirm the added seats),
     * otherwise to the user's reservations page
     */
    @SuppressWarnings("SpringMVCViewInspection")
    @PostMapping("/reserve")
    public String reserveSeance(@RequestParam Long seanceId,
                                @Min(value = 1, message = "La quantité doit être au moins de 1")
                                @RequestParam(defaultValue = "1") int quantity,
                                @RequestParam(required = false) Boolean confirmed,
                                @AuthenticationPrincipal User user,RedirectAttributes redirectAttributes){

        boolean alreadyBooked = reservationService.existsByUserAndSeance(user.getId(), seanceId);

        if (alreadyBooked && (confirmed == null || !confirmed)){
            Optional<Seance> seance = reservationService.findSeance(seanceId);
            if (seance.isEmpty()) {
                redirectAttributes.addFlashAttribute("error", "La séance n'est plus disponible");
                return "redirect:/my-reservations";
            }
            redirectAttributes.addFlashAttribute("confirmNeeded", true);
            redirectAttributes.addFlashAttribute("pendingSeanceId", seanceId);
            redirectAttributes.addFlashAttribute("pendingQuantity", quantity);
            redirectAttributes.addFlashAttribute("pendingSeanceTime",
                    seance.get().getDateTime().format(DateTimeFormatter.ofPattern("HH:mm")));
            return redirectToMovieSeances(seance.get());
        }

        try {
            reservationService.createReservation(seanceId, user.getId(), quantity);
            redirectAttributes.addFlashAttribute("message", "Reservation bien enregistrée");
        } catch (NoSeatsAvailableException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        } catch (NoSuchElementException e) {
            redirectAttributes.addFlashAttribute("error", "La séance ou le compte utilisateur n'est plus disponible");
        }

        return "redirect:/my-reservations";
    }

    /**
     * Builds the redirection to the seances of the movie page, on the cinema and the day of the given seance
     * @param seance the seance the user wants to book
     * @return the redirection URL, anchored on the seances section
     */
    private String redirectToMovieSeances(Seance seance) {
        return "redirect:/movie?id=" + seance.getMovie().getId()
                + "&cinemaId=" + seance.getCinema().getId()
                + "&date=" + seance.getDateTime().toLocalDate()
                + "#seances";
    }
}
