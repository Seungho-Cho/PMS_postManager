package com.mason.web.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        DiscordOAuth2UserService discordOAuth2UserService
    ) throws Exception {
        http
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler())
            )
            .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)
            .authorizeHttpRequests(authorize -> authorize
                // /error: 공개 화면·API에서 난 오류(404·400 등)가 로그인 페이지로 튕기지 않고 실제 상태 코드로 응답되도록 공개
                // /favicon.ico: 브라우저 자동 요청. 인증 대상이면 로그인 후 이 주소로 이동하는(저장된 요청) 문제가 있어 공개
                .requestMatchers("/", "/about", "/login-required", "/error", "/css/**", "/js/**", "/images/**", "/favicon.ico").permitAll()
                .requestMatchers("/image/**").permitAll()
                .requestMatchers("/menu/**").permitAll()
                // 포트폴리오 공개 화면 (작성/수정 화면인 /portfolio/me/** 는 아래 authenticated)
                .requestMatchers("/portfolio", "/portfolio/modelers/**", "/portfolio/works/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/portfolio/modelers/**", "/api/portfolio/works/**").permitAll()
                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/configs/**").hasRole("ADMIN")
                .requestMatchers("/api/discord-bot/**").hasRole("ADMIN")
                .requestMatchers("/api/instagram/**").hasRole("ADMIN")
                .requestMatchers("/api/x/**").hasRole("ADMIN")
                .requestMatchers("/api/posts/schedule/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/custom-menu-items/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/custom-menu-items/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .oauth2Login(oauth2 -> oauth2
                .loginPage("/login-required")
                .userInfoEndpoint(userInfo -> userInfo.userService(discordOAuth2UserService))
                .defaultSuccessUrl("/", false)
                .failureUrl("/?loginError=true")
            )
            .logout(logout -> logout
                .logoutSuccessUrl("/")
            );

        return http.build();
    }
}
