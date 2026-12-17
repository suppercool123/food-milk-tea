
package FoodMilkTea;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
public class SecurityConfig {

    // 1. MÃ HÓA MẬT KHẨU BẰNG BCRYPT
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // 2. XÁC THỰC ADMIN VÀ KHÁCH HÀNG
    @Bean
    public DaoAuthenticationProvider authenticationProvider(
            CustomerUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    // 3. CẤU HÌNH BẢO MẬT VÀ PHÂN QUYỀN
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            DaoAuthenticationProvider authenticationProvider)
            throws Exception {

        CookieCsrfTokenRepository csrfRepository =
                CookieCsrfTokenRepository.withHttpOnlyFalse();

        CsrfTokenRequestAttributeHandler csrfHandler =
                new CsrfTokenRequestAttributeHandler();

        http
            .authenticationProvider(authenticationProvider)

            // BẢO VỆ CSRF
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfRepository)
                .csrfTokenRequestHandler(csrfHandler)
            )

            // PHÂN QUYỀN
            .authorizeHttpRequests(auth -> auth

                // TRANG THÔNG BÁO KHÔNG CÓ QUYỀN
                .requestMatchers("/access-denied").permitAll()

                // 1. QUẢN LÝ ĐƠN HÀNG
                .requestMatchers(
                    "/admin/orders",
                    "/admin/orders/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN",
                    "STAFF"
                )

                // 2. QUẢN LÝ SẢN PHẨM
                .requestMatchers(
                    "/admin/products",
                    "/admin/products/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN",
                    "STAFF"
                )

                // 3. DASHBOARD
                .requestMatchers(
                    "/admin/dashboard",
                    "/admin/dashboard/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN",
                    "STAFF"
                )

                // 4. DOANH THU
                .requestMatchers(
                    "/admin/revenue",
                    "/admin/revenue/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN"
                )

                // 5. QUẢN LÝ TÀI KHOẢN
                .requestMatchers(
                    "/admin/accounts",
                    "/admin/accounts/**"
                ).hasAnyRole(
                    "SUPER_ADMIN",
                    "ADMIN"
                )

                // 6. CÁC TRANG ADMIN KHÁC
                .requestMatchers("/admin/**").denyAll()

                // 7. TRANG KHÁCH HÀNG
                .requestMatchers(
                    "/my-orders",
                    "/my-orders/**",
                    "/my-account",
                    "/my-account/**"
                ).hasRole("CUSTOMER")

                // 8. TRANG CÔNG KHAI
                .requestMatchers(
                    "/login",
                    "/register",
                    "/forgot-password",
                    "/reset-password",
                    "/css/**",
                    "/js/**",
                    "/images/**"
                ).permitAll()

                .anyRequest().permitAll()
            )

            // 4. XỬ LÝ KHI KHÔNG CÓ QUYỀN (403)
            .exceptionHandling(exception -> exception
                .accessDeniedPage("/access-denied")
            )

            // 5. ĐĂNG NHẬP
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .usernameParameter("username")
                .passwordParameter("password")

                // CHUYỂN TRANG SAU KHI ĐĂNG NHẬP
                .successHandler((request, response, authentication) -> {

                    boolean isSuperAdmin =
                        authentication.getAuthorities().stream()
                            .anyMatch(a -> a.getAuthority()
                                .equals("ROLE_SUPER_ADMIN"));

                    boolean isAdmin =
                        authentication.getAuthorities().stream()
                            .anyMatch(a -> a.getAuthority()
                                .equals("ROLE_ADMIN"));

                    boolean isStaff =
                        authentication.getAuthorities().stream()
                            .anyMatch(a -> a.getAuthority()
                                .equals("ROLE_STAFF"));

                    boolean isCustomer =
                        authentication.getAuthorities().stream()
                            .anyMatch(a -> a.getAuthority()
                                .equals("ROLE_CUSTOMER"));

                    if (isSuperAdmin || isAdmin || isStaff) {

                        response.sendRedirect("/admin/dashboard");

                    } else if (isCustomer) {

                        response.sendRedirect("/my-orders");

                    } else {

                        response.sendRedirect("/login?error");
                    }
                })

                .failureUrl("/login?error")
                .permitAll()
            )

            // 6. ĐĂNG XUẤT
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            );

        return http.build();
    }
}
