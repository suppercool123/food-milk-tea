
package FoodMilkTea;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class CustomerOrderController {

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public CustomerOrderController(
            CustomerRepository customerRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository) {

        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    // Lấy tài khoản khách hàng đang đăng nhập
    private Customer getCurrentCustomer(Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {
            throw new IllegalStateException(
                    "Vui lòng đăng nhập tài khoản khách hàng!");
        }

        return customerRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy tài khoản khách hàng!"));
    }

    // Danh sách đơn hàng của khách hàng
    @GetMapping("/my-orders")
    public String myOrders(
            Authentication authentication,
            Model model) {

        Customer customer = getCurrentCustomer(authentication);

        List<Order> orders =
                orderRepository.findByCustomerIdOrderByCreatedAtDesc(
                        customer.getId());

        model.addAttribute("customer", customer);
        model.addAttribute("orders", orders);

        return "my-orders";
    }

    // Chi tiết đơn hàng
    @GetMapping("/my-orders/{id}")
    public String orderDetail(
            @PathVariable Long id,
            Authentication authentication,
            Model model) {

        Customer customer = getCurrentCustomer(authentication);

        Order order = orderRepository.findById(id)
                .orElse(null);

        // Chỉ cho phép khách xem đơn hàng thuộc tài khoản của mình
        if (order == null
                || order.getCustomerId() == null
                || !order.getCustomerId().equals(customer.getId())) {

            return "redirect:/my-orders";
        }

        model.addAttribute("customer", customer);
        model.addAttribute("order", order);

        model.addAttribute(
                "items",
                orderItemRepository.findByOrderId(order.getId()));

        return "order-tracking";
    }

    // Khách hàng xác nhận đã nhận hàng
    @PostMapping("/my-orders/{id}/confirm-received")
    @Transactional
    public String confirmReceived(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        Customer customer = getCurrentCustomer(authentication);

        Order order = orderRepository.findById(id)
                .orElse(null);

        // Kiểm tra đơn hàng có tồn tại và thuộc khách hàng hiện tại không
        if (order == null
                || order.getCustomerId() == null
                || !order.getCustomerId().equals(customer.getId())) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Không tìm thấy đơn hàng hoặc bạn không có quyền xác nhận!");

            return "redirect:/my-orders";
        }

        // Chỉ được xác nhận khi đơn đang giao hàng
        if (!"SHIPPING".equalsIgnoreCase(order.getStatus())) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Chỉ có thể xác nhận khi đơn hàng đang giao!");

            return "redirect:/my-orders/" + id;
        }

        // Cập nhật đơn hàng hoàn thành
        order.setStatus("COMPLETED");

        // Đồng bộ trạng thái thanh toán theo quy tắc hiện tại
        order.setPaymentStatus("PAID");

        orderRepository.save(order);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Bạn đã xác nhận nhận hàng thành công!");

        return "redirect:/my-orders/" + id;
    }
}
