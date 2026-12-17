
package FoodMilkTea;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminInitializer implements CommandLineRunner {

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminInitializer(
            AdminRepository adminRepository,
            PasswordEncoder passwordEncoder) {

        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {

        // Chỉ tạo tài khoản nếu chưa tồn tại
        if (!adminRepository.existsByUsernameIgnoreCase("admin")) {

            Admin admin = new Admin();

            admin.setUsername("admin");
            admin.setPasswordHash(
                    passwordEncoder.encode("Admin@123")
            );
            admin.setFullName("Quản trị viên");
            admin.setEmail("admin@foodmilktea.com");
            admin.setRole("ADMIN");
            admin.setEnabled(true);

            adminRepository.save(admin);

            System.out.println(
                    "DA TAO TAI KHOAN ADMIN TRONG MYSQL!"
            );
        }
    }
}
