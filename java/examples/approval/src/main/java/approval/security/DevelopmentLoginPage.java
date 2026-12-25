package approval.security;

import approval.domain.SampleData;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@Profile("dev-login")
class DevelopmentLoginPage {
    private final SampleData data;

    DevelopmentLoginPage(SampleData data) {
        this.data = data;
    }

    @GetMapping("/login")
    String login(Model model) {
        model.addAttribute("people", data.people());

        return "login";
    }
}
