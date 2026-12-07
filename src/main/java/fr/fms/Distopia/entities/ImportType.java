package fr.fms.Distopia.entities;

/**
 * Kinds of data import recorded in the import log
 */
public enum ImportType {
    /** one movie imported from TMDB by the administrator */
    TMDB_MOVIE("Film TMDB"),
    /** movies now playing imported from TMDB, with seance generation */
    TMDB_NOW_PLAYING("Films à l'affiche"),
    /** cinemas imported from the CSV file */
    CINEMA_CSV("Cinémas CSV");

    private final String label;

    ImportType(String label) {
        this.label = label;
    }

    /**
     * @return the label displayed in the administration
     */
    public String getLabel() {
        return label;
    }
}
