package app.aquahub.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tells the sign-in page whether to offer the demo logins. */
@RestController
class DemoController {
    record Demo(boolean demo) {}

    private final boolean demo;

    DemoController(@Value("${club.demo}") boolean demo) {
        this.demo = demo;
    }

    @GetMapping("/api/demo")
    Demo demo() {
        return new Demo(demo);
    }
}
