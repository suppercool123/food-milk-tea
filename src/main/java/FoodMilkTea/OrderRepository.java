
package FoodMilkTea;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {

    // Lấy đơn hàng của một khách hàng
    List<Order> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
}
