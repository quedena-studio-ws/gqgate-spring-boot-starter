package studio.quedena.gqgate.starter.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import studio.quedena.gqgate.starter.config.GQGateProperties;

/**
 * Dedicated stateless chain ordered before the application's chain and matched only on {@code /api/v1/gqgate/**}.
 * The application's session cookie never grants ROLE_GQGATE and the service token never reaches other routes.
 */
@Configuration(proxyBeanMethods = false)
public class GQGateSecurityConfiguration {

    @Bean
    @Order(1)
    @ConditionalOnMissingBean(name = "gqgateSecurityFilterChain")
    public SecurityFilterChain gqgateSecurityFilterChain(HttpSecurity http, GQGateProperties properties) throws Exception {
        return http.securityMatcher(GQGateProperties.BASE_PATH + "/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, ex) -> GQGateProblemWriter.unauthorized(response))
                        .accessDeniedHandler((request, response, ex) -> GQGateProblemWriter.forbidden(response)))
                .authorizeHttpRequests(auth -> auth.anyRequest().hasAuthority("ROLE_GQGATE"))
                .addFilterBefore(new GQGateServiceTokenFilter(properties.getTokenSha256()),
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
