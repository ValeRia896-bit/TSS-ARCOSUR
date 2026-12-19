package bo.umss.encuestas.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Rutas públicas (formulario de encuesta) y protegidas (administración, análisis, reportes).
 * Lo que no esté en la lista pública requiere login de administrador.
 */
@Configuration
public class SecurityConfig {
    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    /** CSP estricta para el formulario público: nada de terceros. */
    private static final String CSP_PUBLICA = "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; "
            + "form-action 'self'; frame-ancestors 'none'; base-uri 'self'";
    /** CSP de administración: además permite Bootstrap/Chart.js desde jsDelivr. */
    private static final String CSP_ADMIN = "default-src 'self'; img-src 'self' data:; "
            + "style-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net; script-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net; "
            + "font-src 'self' https://cdn.jsdelivr.net data:; connect-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'self'";

    private static RequestMatcher ant(String... patterns) {
        return new OrRequestMatcher(java.util.Arrays.stream(patterns).map(AntPathRequestMatcher::new).toArray(RequestMatcher[]::new));
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        RequestMatcher publicas = ant("/", "/inicio", "/encuesta", "/encuesta/**", "/filtro", "/gracias", "/sin-perfil",
                "/admin/login", "/css/**", "/js/**", "/img/**", "/favicon.ico", "/error");
        http
            .authorizeHttpRequests(a -> a
                .requestMatchers(publicas).permitAll()
                // Protegidas: administración, carga, CRUD, análisis, simulación, reportes y toda la API
                .requestMatchers("/admin/**", "/carga", "/carga/**", "/datos", "/datos/**", "/analisis-univariado",
                        "/analisis-cruces", "/simulacion", "/simulacion/**", "/reportes", "/reportes/**", "/api/**").hasRole("ADMIN")
                .anyRequest().hasRole("ADMIN"))
            .formLogin(f -> f.loginPage("/admin/login").loginProcessingUrl("/admin/login")
                .defaultSuccessUrl("/admin", true).failureUrl("/admin/login?error"))
            .logout(l -> l.logoutUrl("/admin/logout").logoutSuccessUrl("/"))
            .headers(h -> h
                .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(publicas, new StaticHeadersWriter("Content-Security-Policy", CSP_PUBLICA)))
                .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(new NegatedRequestMatcher(publicas),
                        new StaticHeadersWriter("Content-Security-Policy", CSP_ADMIN)))
                .referrerPolicy(r -> r.policy(ReferrerPolicy.NO_REFERRER)));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Usuario/clave desde variables de entorno ADMIN_USER / ADMIN_PASSWORD. Sin clave configurada se genera una al azar y se muestra en el log. */
    @Bean
    UserDetailsService users(PasswordEncoder enc,
                             @Value("${app.admin.user:admin}") String user,
                             @Value("${app.admin.password:}") String password) {
        if (password == null || password.isBlank()) {
            byte[] b = new byte[12];
            new SecureRandom().nextBytes(b);
            password = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            log.warn("ADMIN_PASSWORD no está definida. Clave temporal del administrador '{}': {}  (defina ADMIN_PASSWORD en .env)", user, password);
        }
        return new InMemoryUserDetailsManager(User.withUsername(user).password(enc.encode(password)).roles("ADMIN").build());
    }
}
