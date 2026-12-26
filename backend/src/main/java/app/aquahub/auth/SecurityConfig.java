package app.aquahub.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

@Configuration
class SecurityConfig {

    /**
     * Every change needs a coach, and so does everything not listed here. The swimmer pages under
     * /api/swimmers/{id} also check that a swimmer is asking about themselves, and the practice pages
     * that the practice is for their group.
     */
    @Bean
    SecurityFilterChain security(HttpSecurity http, UserRepository users) throws Exception {
        return http.authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/auth/me", "/api/auth/login", "/api/auth/logout", "/api/demo").permitAll()
                        .requestMatchers("/api/auth/password").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/events", "/api/practices", "/api/practices/*",
                                "/api/swimmers/*/**")
                        .hasAnyRole("COACH", "SWIMMER")
                        .requestMatchers("/api/**").hasRole("COACH")
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/**").denyAll()
                        .anyRequest().permitAll())
                .csrf(csrf -> csrf.spa())
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                // Keeps every page of the app out of search engines.
                .headers(headers -> headers.addHeaderWriter(new StaticHeadersWriter("X-Robots-Tag", "noindex"))
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; "
                                + "frame-ancestors 'none'; base-uri 'self'; form-action 'self'")))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())
                .addFilterBefore(new CurrentUserFilter(users), AnonymousAuthenticationFilter.class)
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Sign-in is handled by AuthController. This keeps Spring from creating a default account. */
    @Bean
    UserDetailsService noDefaultUser() {
        return username -> {
            throw new UsernameNotFoundException(username);
        };
    }
}
