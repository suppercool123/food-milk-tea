
package FoodMilkTea;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomerUserDetailsService
        implements UserDetailsService {

    private final CustomerRepository customerRepository;
    private final AdminRepository adminRepository;

    public CustomerUserDetailsService(
            CustomerRepository customerRepository,
            AdminRepository adminRepository) {

        this.customerRepository = customerRepository;
        this.adminRepository = adminRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        if (username == null || username.isBlank()) {
            throw new UsernameNotFoundException(
                    "Vui lòng nhập tài khoản!"
            );
        }

        username = username.trim();

        // Đăng nhập Admin từ bảng admins
        var admin = adminRepository
                .findByUsernameIgnoreCase(username);

        if (admin.isPresent()) {

            Admin account = admin.get();

            if (!account.isEnabled()) {
                throw new UsernameNotFoundException(
                        "Tài khoản Admin đã bị khóa!"
                );
            }

            return User.withUsername(account.getUsername())
                    .password(account.getPasswordHash())
                    .roles(account.getRole())
                    .disabled(!account.isEnabled())
                    .build();
        }

        // Đăng nhập khách hàng bằng email
        Customer customer = customerRepository
                .findByEmailIgnoreCase(username)
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "Không tìm thấy tài khoản!"
                        )
                );

        return User.withUsername(customer.getEmail())
                .password(customer.getPasswordHash())
                .roles("CUSTOMER")
                .build();
    }
}
