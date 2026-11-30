package fr.fms.Distopia.config;

import fr.fms.Distopia.dao.UserRepository;
import fr.fms.Distopia.entities.Role;
import fr.fms.Distopia.entities.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first administrator account at application startup
 *
 * <p>The account is created only when the three settings {@code distopia.admin.username},
 * {@code distopia.admin.email} and {@code distopia.admin.password} are provided
 * (environment variables {@code ADMIN_USERNAME}, {@code ADMIN_EMAIL} and {@code ADMIN_PASSWORD}).
 * No default credential is stored in the source code</p>
 *
 * <p>The operation is idempotent: an existing account is never modified, so the password is not
 * reset at each startup and an existing user is never promoted to administrator</p>
 */
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String email;
    private final String password;

    public AdminAccountInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder, @Value("${distopia.admin.username:}") String username,
               @Value("${distopia.admin.email:}") String email, @Value("${distopia.admin.password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.email = email;
        this.password = password;
    }

    /**
     * Creates the administrator account when it is configured and does not exist yet
     *
     * @param args the application arguments, not used
     */
    @Override
    public void run(ApplicationArguments args) {
        if (isBlank(username) || isBlank(email) || isBlank(password)) {
            logger.info("Admin account is not configured (ADMIN_USERNAME, ADMIN_EMAIL, ADMIN_PASSWORD): no admin created");
            return;
        }

        if (userRepository.findByUsername(username).isPresent() || userRepository.findByEmail(email).isPresent()) {
            logger.info("Admin account not created: username or email already in use");
            return;
        }

        User admin = new User();
        admin.setUsername(username);
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);

        try {
            userRepository.save(admin);
            logger.info("Admin account '{}' created", username);
        } catch (DataIntegrityViolationException e) {
            logger.info("Admin account not created: it was created concurrently");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}