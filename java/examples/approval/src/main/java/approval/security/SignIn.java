package approval.security;

import approval.domain.User;
import approval.domain.UserCommand;
import approval.domain.UserQuery;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Finds who an identity of a provider is. The first sign-in binds the identity to the user of that email. */
@Component
class SignIn {
    private final UserQuery users;
    private final UserCommand command;

    SignIn(UserQuery users, UserCommand command) {
        this.users = users;
        this.command = command;
    }

    Optional<User> as(String provider, String subject, String email) {
        var known = users.bySubject(provider, subject);
        if (known.isPresent()) {
            return known;
        }

        users.byEmail(email).ifPresent(user -> command.bind(user.id(), provider, subject));

        return users.bySubject(provider, subject);
    }
}
