package fr.fms.Distopia.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * Data Transfer Object representing a TMDB image
 * <p>
 * Used to deserialize images (backdrops, posters...)returned by the TMDB API
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@Getter
@Setter
public class TmdbImageDto {
    @JsonProperty("file_path")
    private String filePath;

    /** Language of the text on the image, or null when the image has no text */
    @JsonProperty("iso_639_1")
    private String language;
}
