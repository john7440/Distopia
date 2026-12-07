package fr.fms.Distopia.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LegalControllerTest {

    private final LegalController legalController = new LegalController();

    //-----tests for legalNotice()-----
    @Test
    @DisplayName("legalNotice() - returns the 'legal-notice' view")
    void legalNotice_ShouldReturnLegalNoticeView() {
        assertThat(legalController.legalNotice()).isEqualTo("legal-notice");
    }

    //-----tests for privacyPolicy()-----
    @Test
    @DisplayName("privacyPolicy() - returns the 'privacy-policy' view")
    void privacyPolicy_ShouldReturnPrivacyPolicyView() {
        assertThat(legalController.privacyPolicy()).isEqualTo("privacy-policy");
    }
}
