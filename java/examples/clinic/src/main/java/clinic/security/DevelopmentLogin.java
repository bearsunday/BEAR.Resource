package clinic.security;

import clinic.domain.UserQuery;
import java.util.List;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

/** Stands in for a real sign-in: whoever is chosen is let in. */
class DevelopmentLogin implements AuthenticationProvider {
    private final UserQuery users;

    DevelopmentLogin(UserQuery users) {
        this.users = users;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        var user = users.list().stream()
                .filter(one -> String.valueOf(one.id()).equals(authentication.getName()))
                .findFirst()
                .orElseThrow(() -> new BadCredentialsException("No such person"));

        return UsernamePasswordAuthenticationToken.authenticated(user, null, List.of());
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
