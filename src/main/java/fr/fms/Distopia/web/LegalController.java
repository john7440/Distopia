package fr.fms.Distopia.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller responsible for the legal pages linked in the footer:
 * the legal notice (with the credits) and the privacy policy
 */
@Controller
public class LegalController {

    //-------------mentions légales et crédits-----------------
    /**
     * Displays the legal notice page, including the data sources and image credits
     * @return the view name "legal-notice"
     */
    @GetMapping("/mentions-legales")
    public String legalNotice() {
        return "legal-notice";
    }

    //-------------politique de confidentialité-----------------
    /**
     * Displays the privacy policy page: collected data, cookies and third-party services
     * @return the view name "privacy-policy"
     */
    @GetMapping("/confidentialite")
    public String privacyPolicy() {
        return "privacy-policy";
    }
}
