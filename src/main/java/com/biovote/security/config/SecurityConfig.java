package com.biovote.security.config;

import com.biovote.common.response.ApiErrorResponse;
import com.biovote.identity.entity.Role;
import com.biovote.security.filter.RateLimitFilter;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import java.io.IOException;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final RateLimitFilter rateLimitFilter;
    private final ObjectMapper objectMapper;

    public SecurityConfig(RateLimitFilter rateLimitFilter, ObjectMapper objectMapper) {
        this.rateLimitFilter = rateLimitFilter;
        this.objectMapper = objectMapper;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();

        http
                .securityContext(ctx -> ctx.securityContextRepository(securityContextRepository()))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(csrfHandler)
                )
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/about", "/login", "/register", "/register-organization", "/access-denied", "/error/**").permitAll()
                        .requestMatchers("/css/**", "/js/**", "/images/**", "/favicon.ico").permitAll()
                        .requestMatchers("/results/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/organization-applications").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/organizations").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/elections/*/results").permitAll()
                        .requestMatchers("/org-applications/**").authenticated()
                        .requestMatchers("/super-admin/**", "/api/v1/super-admin/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/admin/**", "/api/v1/admin/**").hasAnyRole("SUPER_ADMIN", "ELECTION_ADMIN")
                        .requestMatchers("/booth/**", "/api/v1/voting/booth-check", "/api/v1/voting/biometric/**", "/api/v1/voting/authorize", "/api/v1/voting/ballots", "/api/v1/voting/stations/**", "/api/v1/voting/authorizations/**").hasRole("POLLING_OFFICER")
                        .requestMatchers("/api/v1/voting/receipt/**").hasAnyRole("POLLING_OFFICER", "ELECTION_ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/webauthn/**").hasRole("VOTER")
                        .requestMatchers("/voter/**", "/api/v1/voters/me", "/api/v1/biometrics/**").hasAnyRole("VOTER", "POLLING_OFFICER", "ELECTION_ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler(roleBasedSuccessHandler())
                        .failureUrl("/login?error=true")
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout=true")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(apiAwareAuthenticationEntryPoint())
                        .accessDeniedHandler(apiAwareAccessDeniedHandler())
                );

        return http.build();
    }

    @Bean
    public AuthenticationSuccessHandler roleBasedSuccessHandler() {
        return (request, response, authentication) -> {
            String target = "/voter";
            if (authentication.getPrincipal() instanceof BioVoteUserPrincipal principal) {
                Role role = principal.getRole();
                target = switch (role) {
                    case SUPER_ADMIN -> "/super-admin";
                    case ELECTION_ADMIN -> "/admin";
                    case POLLING_OFFICER -> "/booth";
                    case VOTER -> "/voter";
                    case APPLICANT -> "/org-applications/my";
                };
            }
            response.sendRedirect(request.getContextPath() + target);
        };
    }

    private AuthenticationEntryPoint apiAwareAuthenticationEntryPoint() {
        return (request, response, authException) -> {
            if (isApiRequest(request)) {
                writeJsonError(response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                        "Authentication is required to access this resource", request.getRequestURI());
            } else {
                response.sendRedirect(request.getContextPath() + "/login");
            }
        };
    }

    private AccessDeniedHandler apiAwareAccessDeniedHandler() {
        return (request, response, accessDeniedException) -> {
            if (isApiRequest(request)) {
                writeJsonError(response, HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                        "You do not have permission to perform this action", request.getRequestURI());
            } else {
                response.setStatus(HttpStatus.FORBIDDEN.value());
                request.getRequestDispatcher("/access-denied").forward(request, response);
            }
        };
    }

    private boolean isApiRequest(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/api/");
    }

    private void writeJsonError(HttpServletResponse response, HttpStatus status, String code, String message, String path)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiErrorResponse error = ApiErrorResponse.of(status.value(), code, message, path);
        objectMapper.writeValue(response.getWriter(), error);
    }
}
