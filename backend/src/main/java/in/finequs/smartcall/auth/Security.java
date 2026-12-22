package in.finequs.smartcall.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;

@Configuration
@RestController
public class Security {
    @Bean UserDetailsService users(@Value("${app.pin}") String pin) {
        if (pin.isBlank()) throw new IllegalStateException("APP_PIN is required");
        return new InMemoryUserDetailsManager(User.withUsername("caller")
            .password("{bcrypt}" + new BCryptPasswordEncoder().encode(pin)).roles("CALLER").build());
    }

    @GetMapping("/api/csrf")
    Map<String,String> csrf(CsrfToken token) {
        return Map.of("token",token.getToken(),"headerName",token.getHeaderName());
    }

    @GetMapping("/api/session")
    Map<String,Boolean> session() { return Map.of("authenticated",true); }

    @GetMapping(value={"/signin","/app"}, produces="text/html")
    org.springframework.core.io.Resource signin() {
        return new org.springframework.core.io.ClassPathResource("static/index.html");
    }

    @Bean SecurityFilterChain chain(HttpSecurity http, Clock clock) throws Exception {
        LoginLimit limiter = new LoginLimit(clock);
        return http.authorizeHttpRequests(a -> a.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/api/csrf","/signin","/assets/**").permitAll()
                .anyRequest().authenticated())
            .requestCache(c -> c.disable())
            .exceptionHandling(e -> e.authenticationEntryPoint((req,res,ex) -> {
                if (req.getRequestURI().startsWith("/api/")) reject(res,401);
                else res.sendRedirect("/signin");
            }))
            .sessionManagement(s -> s.sessionFixation(f -> f.changeSessionId()))
            .formLogin(f -> f.loginPage("/signin").loginProcessingUrl("/api/login").passwordParameter("pin")
                .successHandler((req,res,auth) -> {
                    limiter.clear(req.getRemoteAddr());
                    res.setStatus(204);
                })
                .failureHandler((req,res,ex) -> {
                    limiter.failed(req.getRemoteAddr());
                    reject(res,401);
                }).permitAll())
            .logout(l -> l.logoutUrl("/api/logout").logoutSuccessHandler((req,res,auth) -> res.setStatus(204)))
            .addFilterBefore(limiter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    private static void reject(HttpServletResponse res,int status) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.getWriter().write("{\"error\":\"Authentication required\"}");
    }

    static class LoginLimit extends OncePerRequestFilter {
        private final Clock clock;
        private final LinkedHashMap<String,ArrayDeque<Instant>> failures = new LinkedHashMap<>();
        LoginLimit(Clock clock) { this.clock = clock; }

        synchronized void clear(String client) { failures.remove(client); }

        synchronized void failed(String client) {
            if (failures.size() >= 1024 && !failures.containsKey(client)) failures.pollFirstEntry();
            var attempts = failures.computeIfAbsent(client,k -> new ArrayDeque<>());
            if (attempts.size()<5) attempts.add(clock.instant());
        }

        synchronized boolean limited(String client) {
            var attempts = failures.get(client);
            if (attempts == null) return false;
            Instant cutoff = clock.instant().minusSeconds(60);
            while (!attempts.isEmpty() && !attempts.peek().isAfter(cutoff)) attempts.remove();
            return attempts.size() >= 5;
        }

        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws IOException, ServletException {
            if (!req.getMethod().equals("POST") || !req.getRequestURI().equals(req.getContextPath()+"/api/login")) {
                chain.doFilter(req,res);
                return;
            }
            if (limited(req.getRemoteAddr())) {
                reject(res,429);
                return;
            }
            chain.doFilter(new HttpServletRequestWrapper(req) {
                @Override public String getParameter(String key) {
                    return "username".equals(key) ? "caller" : super.getParameter(key);
                }
            },res);
        }
    }
}
