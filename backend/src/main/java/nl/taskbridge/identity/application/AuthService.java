package nl.taskbridge.identity.application;

import java.time.Clock;
import java.util.UUID;

import nl.taskbridge.identity.domain.Role;
import nl.taskbridge.identity.domain.User;
import nl.taskbridge.identity.domain.WorkerRegistered;
import nl.taskbridge.identity.infrastructure.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /**
     * Compared against when the email is unknown, so a login for a missing account takes as long
     * as one with a wrong password and does not reveal which emails are registered.
     */
    private final String dummyHash;

    AuthService(UserRepository users, PasswordEncoder passwordEncoder, ApplicationEventPublisher events, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public User registerCustomer(String email, String password, String fullName, String phone) {
        return register(email, password, fullName, phone, Role.CUSTOMER);
    }

    @Transactional
    public User registerWorker(String email, String password, String fullName, String phone) {
        User user = register(email, password, fullName, phone, Role.WORKER);
        events.publishEvent(new WorkerRegistered(user.getId()));
        return user;
    }

    @Transactional
    public User registerAdmin(String email, String password, String fullName) {
        return register(email, password, fullName, null, Role.ADMIN);
    }

    @Transactional(readOnly = true)
    public User authenticate(String email, String password) {
        User user = users.findByEmail(User.normaliseEmail(email)).orElse(null);
        if (user == null) {
            passwordEncoder.matches(password, dummyHash);
            throw new AuthExceptions.InvalidCredentials();
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new AuthExceptions.InvalidCredentials();
        }
        if (!user.isActive()) {
            throw new AuthExceptions.AccountSuspended();
        }
        return user;
    }

    @Transactional(readOnly = true)
    public User getUser(UUID id) {
        return users.findById(id).orElseThrow(AuthExceptions.UserNotFound::new);
    }

    @Transactional(readOnly = true)
    public boolean emailExists(String email) {
        return users.existsByEmail(User.normaliseEmail(email));
    }

    private User register(String email, String password, String fullName, String phone, Role role) {
        if (users.existsByEmail(User.normaliseEmail(email))) {
            throw new AuthExceptions.EmailAlreadyRegistered();
        }
        User user = User.register(email, passwordEncoder.encode(password), fullName, phone, role, clock.instant());
        return users.saveAndFlush(user);
    }
}
