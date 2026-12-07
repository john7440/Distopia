package fr.fms.Distopia.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Represents a Movie entity in the application
 * <p>
 * This class holds the details of a film, such as its title, duration, and genre.
 * It also manages the relationships with the cinemas where it is screened and
 * its specific scheduled seances
 * <p>
 * <strong>Note on Lombok:</strong> This class uses Lombok annotations
 * ({@code @Getter},{@code @Setter}, {@code @AllArgsConstructor}, {@code @NoArgsConstructor})
 * to automatically generate getters, setters, and constructors
 */
@Entity
@Getter
@Setter
@AllArgsConstructor @NoArgsConstructor
public class Movie implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Positive(message = "L'identifiant TMDB doit être positif")
    @Column(unique = true)
    private Long tmdbId;

    @NotBlank(message = "Le titre est obligatoire")
    @Size(min = 1, max = 150, message = "Le titre ne doit pas dépasser 150 caractères")
    @Column(nullable = false)
    private String title;

    @Size(max = 5000, message = "La description ne doit pas dépasser 5000 caractères")
    @Column(columnDefinition = "TEXT")
    private String description;

    @Min(value = 0, message = "La durée ne peut pas être négative")
    @Max(value = 600, message = "La durée ne peut pas dépasser 600 minutes")
    private int duration;

    @Size(max = 80, message = "Le genre ne doit pas dépasser 80 caractères")
    private String genre;

    @Column(nullable = false)
    private boolean deleted = false;

    private String imageUrl;

    private String trailerUrl;

    @Column(name = "release_date")
    private LocalDate releaseDate;

    @ManyToMany(mappedBy = "movies")
    private Set<Cinema> cinemas =  new LinkedHashSet<>();

    @OneToMany(mappedBy = "movie", cascade = CascadeType.ALL)
    private List<Seance> seances = new ArrayList<>();

    /**
     * Returns a readable duration for display, for example "1h 43min"
     *
     * @return the formatted duration, or "Durée inconnue" when the duration is not set
     */
    public String getFormattedDuration() {
        if (duration <= 0) {
            return "Durée inconnue";
        }

        int hours = duration / 60;
        int minutes = duration % 60;

        if (hours == 0) {
            return minutes + "min";
        }
        if (minutes == 0) {
            return hours + "h";
        }
        return hours + "h " + minutes + "min";
    }

    /**
     * Returns a short release date for display, for example "4 déc. 2026"
     *
     * @return the short release date, or "Date inconnue" when the release date is not set
     */
    public String getShortReleaseDate() {
        if (releaseDate == null) {
            return "Date inconnue";
        }
        return releaseDate.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH));
    }
}
