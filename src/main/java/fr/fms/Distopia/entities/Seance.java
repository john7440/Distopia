package fr.fms.Distopia.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;

/**
 * Represents a Seance (screening) entity in the application
 * <p>
 * This class models a specific scheduled showtime for a movie. It holds
 * crucial business data such as the date and time of the screening, the ticket
 * price, the real-time count of available seats, and the cinema concerned
 * <p>
 * <strong>Note on Lombok:</strong> This class uses Lombok annotations
 * ({@code @Getter},{@code @Setter}, {@code @AllArgsConstructor}, {@code @NoArgsConstructor})
 * to automatically generate getters, setters, and constructors
 * Database integrity rule:
 * A movie cannot have multiple screenings at the exact same
 * date and time in the same cinema
 *
 * <p>The unique database constraint protects screening generation
 * against duplicate insertions, including concurrent requests</p>
 */
@Entity
@Table(name = "seance", uniqueConstraints =
@UniqueConstraint(name = "uk_seance_movie_cinema_datetime", columnNames = {"movie_id", "cinema_id", "date_time"}))
@Getter
@Setter
@AllArgsConstructor @NoArgsConstructor
public class Seance implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime dateTime;

    @Min(value = 0, message = "Le nombre de places disponibles ne peut pas être négatif")
    @Max(value = 500, message = "Le nombre de places disponibles ne peut pas dépasser 500")
    private int availableSeats;

    @NotNull(message = "Le prix est obligatoire")
    @DecimalMin(value = "0.0", inclusive = false, message = "Le prix doit être supérieur à 0")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private boolean active = true;

    @ManyToOne
    @JoinColumn(name = "movie_id", nullable = false)
    private Movie movie;

    @OneToMany(mappedBy = "seance")
    private List<Reservation> reservations = new ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "cinema_id", nullable = false)
    private Cinema cinema;
}
