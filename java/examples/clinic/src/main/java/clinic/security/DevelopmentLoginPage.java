package clinic.security;

import clinic.domain.UserQuery;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@Profile("dev-login")
class DevelopmentLoginPage {
    private final UserQuery users;

    DevelopmentLoginPage(UserQuery users) {
        this.users = users;
    }

    @GetMapping("/login")
    String login(Model model) {
        model.addAttribute("people", users.list());

        return "login";
    }
}
