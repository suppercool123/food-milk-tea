
package FoodMilkTea;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository
        extends JpaRepository<Customer, Long> {

    // Tìm khách hàng theo email
    Optional<Customer> findByEmailIgnoreCase(String email);

    // Kiểm tra email đã tồn tại
    boolean existsByEmailIgnoreCase(String email);

    // Tìm khách hàng khi khôi phục mật khẩu
    Optional<Customer> findByPhoneAndEmailIgnoreCaseAndFullNameIgnoreCase(
            String phone,
            String email,
            String fullName
    );
}
