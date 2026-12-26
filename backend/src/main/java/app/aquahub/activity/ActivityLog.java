package app.aquahub.activity;

import app.aquahub.auth.ClubUser;
import app.aquahub.auth.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Keeps a year's record of which coach viewed or changed what, and shows it to coaches. */
@RestController
class ActivityLog implements WebMvcConfigurer {
    /** {@code swimmerName} is null when the entry isn't about one swimmer, or they have been deleted. */
    record Entry(long id, Instant at, String coach, String action, Long swimmerId, String swimmerName) {}

    private final JdbcClient db;

    ActivityLog(JdbcClient db) {
        this.db = db;
    }

    @GetMapping("/api/activity")
    List<Entry> latest() {
        return db.sql("""
                select a.id, a.at, a.coach, a.action, a.swimmer_id,
                       s.first_name || ' ' || s.last_name as swimmer_name
                from activity a
                left join swimmer s on s.id = a.swimmer_id
                order by a.at desc, a.id desc
                limit 300
                """).query(Entry.class).list();
    }

    @Scheduled(cron = "0 30 3 * * *")
    void forgetOldEntries() {
        db.sql("delete from activity where at < now() - interval '1 year'").update();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            /** Runs only after the request has succeeded. */
            @Override
            public void postHandle(
                    HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView view) {
                record(request, handler);
            }
        });
    }

    private void record(HttpServletRequest request, Object handler) {
        Logged logged = handler instanceof HandlerMethod method ? method.getMethodAnnotation(Logged.class) : null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (logged == null
                || auth == null
                || !(auth.getPrincipal() instanceof ClubUser user)
                || user.role() != Role.COACH) {
            return;
        }
        db.sql("insert into activity (coach, action, swimmer_id) values (:coach, :action, :swimmerId)")
                .param("coach", user.displayName())
                .param("action", logged.value())
                .param("swimmerId", swimmerId(request), Types.BIGINT)
                .update();
    }

    private static Long swimmerId(HttpServletRequest request) {
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        boolean aboutASwimmer = request.getRequestURI().startsWith("/api/swimmers/");
        return aboutASwimmer && variables instanceof Map<?, ?> v && v.get("id") instanceof String id
                ? Long.valueOf(id)
                : null;
    }
}
