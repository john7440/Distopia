package fr.fms.Distopia.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * Data Transfer Object representing a TMDB trailer
 * <p>
 * Used to deserialize trailer returned by the TMDB API
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@Getter
@Setter
public class TmdbVideoDto {

    private String key;
    private String site;
    private String type;

    @JsonProperty("iso_639_1")
    private String language;
}
