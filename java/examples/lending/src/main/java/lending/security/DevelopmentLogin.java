package lending.security;

import java.util.List;
import java.util.Optional;
import lending.domain.UserQuery;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

/** Stands in for the sign-in of the town: the id chosen is the user. */
class DevelopmentLogin implements AuthenticationProvider {
    private final UserQuery users;

    DevelopmentLogin(UserQuery users) {
        this.users = users;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        var user = Optional.of(authentication.getName())
                .filter(id -> id.matches("\\d{1,9}"))
                .flatMap(id -> users.item(Integer.parseInt(id)))
                .orElseThrow(() -> new BadCredentialsException("No such person"));

        return UsernamePasswordAuthenticationToken.authenticated(user, null, List.of());
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
