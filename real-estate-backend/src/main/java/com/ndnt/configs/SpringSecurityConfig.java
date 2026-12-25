package com.ndnt.configs;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.withDefaults;

@Configuration
@EnableWebSecurity
@EnableTransactionManagement
@ComponentScan(
        basePackages = {
                "com.ndnt"
        }
)
@Order(2)
public class SpringSecurityConfig {
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        var matcher = withDefaults();

        http.securityMatcher(new OrRequestMatcher(
                        matcher.matcher("/admin/**"),
                        matcher.matcher("/"),
                        matcher.matcher("/login")
                ))
                .authorizeHttpRequests((requests) -> requests
                        .requestMatchers(matcher.matcher("/admin/login")).permitAll()
                        .requestMatchers(matcher.matcher("/admin/logout")).permitAll()
                        .requestMatchers(matcher.matcher("/admin/error")).permitAll()
                        .requestMatchers(HttpMethod.GET, "/admin", "/admin/",
                                "/admin/properties-list", "/admin/properties-edit-{id}",
                                "/admin/interactions-list", "/admin/interactions-edit-{id}",
                                "/admin/staff-schedule")
                        .hasAnyRole("STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/admin/api/properties", "/admin/api/interactions")
                        .hasAnyRole("STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/admin/api/properties/{id}", "/admin/api/interactions/{id}")
                        .hasAnyRole("STAFF", "ADMIN")
                        .requestMatchers(matcher.matcher("/admin/**")).hasRole("ADMIN")
                        .anyRequest().authenticated()
                ).formLogin(form -> form.loginPage("/admin/login")
                        .loginProcessingUrl("/admin/login")
                        .defaultSuccessUrl("/admin/", true)
                        .failureUrl("/admin/login?error=true")
                        .permitAll()
                )
                .logout((logout) -> logout.logoutSuccessUrl("/admin/login")
                        .permitAll().deleteCookies("JSESSIONID"))
                .exceptionHandling(exception -> exception.accessDeniedPage("/admin/error"));


        return http.build();
    }

}
