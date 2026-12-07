package fr.fms.Distopia.config;

import fr.fms.Distopia.dao.UserRepository;
import fr.fms.Distopia.entities.Role;
import fr.fms.Distopia.entities.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAccountInitializerTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private final ApplicationArguments arguments = new DefaultApplicationArguments();

    private AdminAccountInitializer initializer(String username, String email, String password) {
        return new AdminAccountInitializer(userRepository, passwordEncoder, username, email, password);
    }

    @Test
    @DisplayName("run() - creates an administrator with a hashed password")
    void run_ShouldCreateAdministratorWithHashedPassword() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("admin@test.fr")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("secret-pass")).thenReturn("hashed-pass");

        initializer("admin", "admin@test.fr", "secret-pass").run(arguments);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        User saved = captor.getValue();
        assertThat(saved.getUsername()).isEqualTo("admin");
        assertThat(saved.getEmail()).isEqualTo("admin@test.fr");
        assertThat(saved.getPassword()).isEqualTo("hashed-pass");
        assertThat(saved.getRole()).isEqualTo(Role.ADMIN);
    }

    @ParameterizedTest
    @CsvSource({"'',admin@test.fr,secret-pass", "admin,'',secret-pass", "admin,admin@test.fr,''"})
    @DisplayName("run() - does nothing when the configuration is incomplete")
    void run_ShouldDoNothingWhenConfigurationIsIncomplete(String username, String email, String password) {
        initializer(username, email, password).run(arguments);

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("run() - never touches an existing username")
    void run_ShouldNotCreateAdministratorWhenUsernameExists() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(new User()));

        initializer("admin", "admin@test.fr", "secret-pass").run(arguments);

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("run() - never reuses an existing email")
    void run_ShouldNotCreateAdministratorWhenEmailExists() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("admin@test.fr")).thenReturn(Optional.of(new User()));

        initializer("admin", "admin@test.fr", "secret-pass").run(arguments);

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("run() - survives a concurrent creation of the same account")
    void run_ShouldSurviveConcurrentCreation() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("admin@test.fr")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatCode(() -> initializer("admin", "admin@test.fr", "secret-pass").run(arguments))
                .doesNotThrowAnyException();
    }
}