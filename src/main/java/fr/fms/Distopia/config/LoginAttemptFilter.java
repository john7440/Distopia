package fr.fms.Distopia.config;

import fr.fms.Distopia.service.LoginAttemptService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Refuses the login form of a username blocked by {@link LoginAttemptService}
 * <p>
 * The filter runs before Spring Security checks the password: while the username is blocked,
 * no password is tested, so a brute force attack cannot go on. The visitor is sent back
 * to the home page with the login window open and an explanation
 */
public class LoginAttemptFilter extends OncePerRequestFilter {

    static final String LOGIN_PROCESSING_URL = "/login";
    static final String USERNAME_PARAMETER = "username";
    static final String BLOCKED_REDIRECT_URL = "/?loginBlocked";

    private final LoginAttemptService loginAttemptService;
    // URL fixe et relative à l'application : la stratégie de Spring ajoute le context path
    private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

    public LoginAttemptFilter(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (isLoginAttempt(request) && loginAttemptService.isBlocked(request.getParameter(USERNAME_PARAMETER))) {
            redirectStrategy.sendRedirect(request, response, BLOCKED_REDIRECT_URL);
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * Tells whether the request is a submission of the login form
     *
     * @param request the current request
     * @return true for a POST on the login processing URL
     */
    private static boolean isLoginAttempt(HttpServletRequest request) {
        return HttpMethod.POST.matches(request.getMethod())
                && (request.getContextPath() + LOGIN_PROCESSING_URL).equals(request.getRequestURI());
    }
}
