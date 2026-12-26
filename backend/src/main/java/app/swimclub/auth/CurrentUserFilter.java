package app.swimclub.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Checks each request's session against the database, so a deleted login or a reset password takes
 * effect at once instead of when the session runs out.
 */
class CurrentUserFilter extends OncePerRequestFilter {
    private final UserRepository users;

    CurrentUserFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof ClubUser remembered) {
            Optional<ClubUser> current = users.findById(remembered.id())
                    .filter(u -> u.credentialsVersion() == remembered.credentialsVersion());
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            current.map(Sessions::authentication).ifPresent(context::setAuthentication);
            SecurityContextHolder.setContext(context);
        }
        chain.doFilter(request, response);
    }
}
