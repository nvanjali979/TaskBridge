package nl.taskbridge.identity.application;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import nl.taskbridge.identity.infrastructure.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Contact details of users, for modules that connect customers and professionals. */
@Service
public class UserDirectory {

    private final UserRepository users;

    UserDirectory(UserRepository users) {
        this.users = users;
    }

    public record Contact(UUID id, String fullName, String phone) {
    }

    @Transactional(readOnly = true)
    public Map<UUID, Contact> contacts(Collection<UUID> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return users.findAllById(userIds).stream()
                .map(u -> new Contact(u.getId(), u.getFullName(), u.getPhone()))
                .collect(Collectors.toMap(Contact::id, Function.identity()));
    }
}
