
package FoodMilkTea;

import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Controller
public class OrderController {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CustomerRepository customerRepository;

    public OrderController(
            ProductRepository productRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            CustomerRepository customerRepository) {

        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.customerRepository = customerRepository;
    }

    @PostMapping("/place-order")
    @Transactional
    public String placeOrder(
            @RequestParam List<Long> productIds,
            @RequestParam List<Integer> quantities,
            @RequestParam(defaultValue = "COD") String paymentMethod,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        // 1. Bắt buộc khách hàng đăng nhập
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream()
                    .noneMatch(a ->
                        a.getAuthority().equals("ROLE_CUSTOMER"))) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "Vui lòng đăng nhập tài khoản khách hàng trước khi đặt hàng!");

            return "redirect:/login";
        }

        // 2. Lấy thông tin khách hàng từ tài khoản đăng nhập
        Customer customer = customerRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElse(null);

        if (customer == null) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Không tìm thấy tài khoản khách hàng!");

            return "redirect:/login";
        }

        // 3. Kiểm tra hồ sơ khách hàng
        if (customer.getFullName() == null
                || customer.getFullName().isBlank()
                || customer.getPhone() == null
                || customer.getPhone().isBlank()
                || customer.getAddress() == null
                || customer.getAddress().isBlank()) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "Vui lòng cập nhật họ tên, số điện thoại và địa chỉ trong hồ sơ!");

            return "redirect:/my-account";
        }

        // 4. Kiểm tra phương thức thanh toán
        if (paymentMethod == null || paymentMethod.isBlank()) {
            paymentMethod = "COD";
        }

        paymentMethod = paymentMethod.trim().toUpperCase(Locale.ROOT);

        if (!paymentMethod.equals("COD")
                && !paymentMethod.equals("QR")) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "Phương thức thanh toán không hợp lệ!");

            return "redirect:/";
        }

        // 5. Kiểm tra giỏ hàng
        if (productIds == null || quantities == null
                || productIds.isEmpty()
                || productIds.size() != quantities.size()) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "Giỏ hàng không hợp lệ!");

            return "redirect:/";
        }

        // 6. Gộp sản phẩm trùng ID
        Map<Long, Integer> cart = new LinkedHashMap<>();

        for (int i = 0; i < productIds.size(); i++) {

            Long productId = productIds.get(i);
            Integer quantity = quantities.get(i);

            if (productId == null || quantity == null
                    || quantity < 1 || quantity > 100) {

                redirectAttributes.addFlashAttribute(
                        "error",
                        "Số lượng sản phẩm không hợp lệ!");

                return "redirect:/";
            }

            int newQuantity =
                    cart.getOrDefault(productId, 0) + quantity;

            if (newQuantity > 100) {
                redirectAttributes.addFlashAttribute(
                        "error",
                        "Tổng số lượng một món không được vượt quá 100!");

                return "redirect:/";
            }

            cart.put(productId, newQuantity);
        }

        // 7. Kiểm tra sản phẩm và tồn kho
        Map<Long, Product> products = new LinkedHashMap<>();

        BigDecimal total = BigDecimal.ZERO;

        for (Map.Entry<Long, Integer> entry : cart.entrySet()) {

            Long productId = entry.getKey();
            Integer quantity = entry.getValue();

            Product product = productRepository
                    .findById(productId)
                    .orElse(null);

            if (product == null) {
                redirectAttributes.addFlashAttribute(
                        "error",
                        "Có sản phẩm không còn tồn tại!");

                return "redirect:/";
            }

            if (product.getStock() < quantity) {
                redirectAttributes.addFlashAttribute(
                        "error",
                        "Sản phẩm " + product.getName()
                        + " chỉ còn " + product.getStock()
                        + " sản phẩm trong kho!");

                return "redirect:/";
            }

            BigDecimal subtotal = product.getPrice()
                    .multiply(BigDecimal.valueOf(quantity));

            total = total.add(subtotal);

            products.put(productId, product);
        }

        // 8. Trừ tồn kho
        for (Map.Entry<Long, Integer> entry : cart.entrySet()) {

            int updated = productRepository.decreaseStock(
                    entry.getKey(),
                    entry.getValue()
            );

            if (updated == 0) {

                TransactionAspectSupport.currentTransactionStatus()
                        .setRollbackOnly();

                redirectAttributes.addFlashAttribute(
                        "error",
                        "Tồn kho vừa thay đổi. Vui lòng kiểm tra lại!");

                return "redirect:/";
            }
        }

        // 9. Tạo đơn hàng từ thông tin hồ sơ khách hàng
        Order order = new Order();

        order.setCustomerId(customer.getId());
        order.setCustomerName(customer.getFullName().trim());
        order.setPhone(customer.getPhone().trim());
        order.setAddress(customer.getAddress().trim());

        order.setTotal(total);
        order.setStatus("PENDING");
        order.setPaymentStatus("UNPAID");
        order.setPaymentMethod(paymentMethod);

        Order savedOrder = orderRepository.save(order);

        // 10. Lưu chi tiết đơn hàng
        for (Map.Entry<Long, Integer> entry : cart.entrySet()) {

            Product product = products.get(entry.getKey());

            OrderItem item = new OrderItem();

            item.setOrderId(savedOrder.getId());
            item.setProductId(product.getId());
            item.setProductName(product.getName());
            item.setPrice(product.getPrice());
            item.setQuantity(entry.getValue());

            orderItemRepository.save(item);
        }

        // 11. Chuyển đến thanh toán QR
        if ("QR".equals(paymentMethod)) {

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Đặt hàng thành công! Vui lòng thanh toán bằng QR."
            );

            return "redirect:/payment/" + savedOrder.getId();
        }

        // 12. Thanh toán COD
        redirectAttributes.addFlashAttribute(
                "success",
                "Đặt hàng thành công! Bạn sẽ thanh toán tiền mặt khi nhận món."
        );

        return "redirect:/my-orders";
    }
}
