package approval.security;

import approval.domain.SampleData;
import java.util.List;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

/** Stands in for the OAuth of the company: the email chosen is the identity. */
class DevelopmentLogin implements AuthenticationProvider {
    private final SignIn signIn;
    private final SampleData data;

    DevelopmentLogin(SignIn signIn, SampleData data) {
        this.signIn = signIn;
        this.data = data;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        var email = authentication.getName();
        var user = data.people().stream()
                .filter(person -> person.email().equals(email))
                .findFirst()
                .flatMap(person -> signIn.as("dev", email, email))
                .orElseThrow(() -> new BadCredentialsException("No such person"));

        return UsernamePasswordAuthenticationToken.authenticated(user, null, List.of());
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
