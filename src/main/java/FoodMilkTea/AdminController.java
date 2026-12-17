
package FoodMilkTea;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.core.Authentication;

@Controller
public class AdminController {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final OrderStatusHistoryRepository historyRepository;

    public AdminController(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            ProductRepository productRepository,
            OrderStatusHistoryRepository historyRepository) {

        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
        this.historyRepository = historyRepository;
    }

    // 1. DANH SÁCH VÀ TÌM KIẾM ĐƠN HÀNG
    @GetMapping("/admin/orders")
    public String orders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            Model model) {

        List<Order> allOrders = orderRepository.findAll();
        List<Order> filteredOrders = new ArrayList<>();

        for (Order order : allOrders) {

            boolean matchKeyword =
                    keyword == null || keyword.trim().isEmpty()
                    || (order.getCustomerName() != null
                    && order.getCustomerName().toLowerCase()
                    .contains(keyword.trim().toLowerCase()))
                    || (order.getPhone() != null
                    && order.getPhone().contains(keyword.trim()));

            boolean matchStatus =
                    status == null || status.isEmpty()
                    || status.equals(order.getStatus());

            if (matchKeyword && matchStatus) {
                filteredOrders.add(order);
            }
        }

        model.addAttribute("orders", filteredOrders);
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedStatus", status);

        return "admin/admin-orders";
    }

    // 2. CẬP NHẬT TRẠNG THÁI, HOÀN KHO VÀ LƯU LỊCH SỬ
    @PostMapping("/admin/orders/{id}/status")
    @Transactional
    public String updateStatus(
            @PathVariable Long id,
            @RequestParam String status,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        Set<String> validStatuses = Set.of(
                "PENDING",
                "CONFIRMED",
                "SHIPPING",
                "COMPLETED",
                "CANCELLED"
        );

        if (!validStatuses.contains(status)) {
            redirectAttributes.addFlashAttribute(
                    "error", "Trạng thái không hợp lệ!"
            );
            return "redirect:/admin/orders";
        }

        Order order = orderRepository.findById(id).orElse(null);

        if (order == null) {
            redirectAttributes.addFlashAttribute(
                    "error", "Không tìm thấy đơn hàng!"
            );
            return "redirect:/admin/orders";
        }

        String oldStatus = order.getStatus();

        // Không cho hủy đơn đã hoàn thành
        if ("COMPLETED".equals(oldStatus)
                && "CANCELLED".equals(status)) {

            redirectAttributes.addFlashAttribute(
                    "error", "Không thể hủy đơn hàng đã hoàn thành!"
            );
            return "redirect:/admin/orders";
        }

        // Không cho thay đổi đơn đã hủy
        if ("CANCELLED".equals(oldStatus)
                && !"CANCELLED".equals(status)) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "Đơn hàng đã hủy, không thể thay đổi trạng thái!"
            );
            return "redirect:/admin/orders";
        }

        // Hoàn kho khi chuyển đơn sang CANCELLED
        if (!"CANCELLED".equals(oldStatus)
                && "CANCELLED".equals(status)) {

            List<OrderItem> items =
                    orderItemRepository.findByOrderId(id);

            for (OrderItem item : items) {

                if (item.getProductId() == null
                        || item.getQuantity() == null
                        || item.getQuantity() <= 0) {

                    throw new IllegalStateException(
                            "Thông tin sản phẩm trong đơn hàng không hợp lệ!"
                    );
                }

                Product product = productRepository
                        .findById(item.getProductId())
                        .orElse(null);

                if (product == null) {
                    throw new IllegalStateException(
                            "Không tìm thấy sản phẩm ID: "
                            + item.getProductId()
                    );
                }

                int currentStock = product.getStock() == null
                        ? 0 : product.getStock();

                product.setStock(
                        currentStock + item.getQuantity()
                );

                productRepository.save(product);
            }
        }

        // Cập nhật trạng thái đơn hàng
        order.setStatus(status);

        // Khi đơn hàng hoàn thành, tự động đánh dấu đã thanh toán
        if ("COMPLETED".equals(status)) {
            order.setPaymentStatus("PAID");
        }

        // Khi đơn hàng bị hủy, giữ trạng thái chưa thanh toán
        if ("CANCELLED".equals(status)) {
            order.setPaymentStatus("UNPAID");
        }

        orderRepository.save(order);

        // Chỉ ghi lịch sử khi trạng thái thực sự thay đổi
        if (!Objects.equals(oldStatus, status)) {

            OrderStatusHistory history = new OrderStatusHistory();

            history.setOrderId(id);
            history.setOldStatus(oldStatus);
            history.setNewStatus(status);

            String note = "Quản trị viên cập nhật trạng thái đơn hàng.";

            if ("CANCELLED".equals(status)) {
                note = "Đơn hàng đã bị hủy. Sản phẩm đã được hoàn kho.";
            } else if ("COMPLETED".equals(status)) {
                note = "Đơn hàng đã hoàn thành và được đánh dấu đã thanh toán.";
            } else if ("CONFIRMED".equals(status)) {
                note = "Đơn hàng đã được xác nhận.";
            } else if ("SHIPPING".equals(status)) {
                note = "Đơn hàng đang được giao.";
            }

            history.setNote(note);

            String changedBy = authentication != null
                    ? authentication.getName()
                    : "ADMIN";

            history.setChangedBy(changedBy);

            historyRepository.save(history);
        }

        redirectAttributes.addFlashAttribute(
                "success",
                "Cập nhật trạng thái đơn hàng và lưu lịch sử thành công!"
        );

        return "redirect:/admin/orders";
    }

    // 3. XEM CHI TIẾT ĐƠN HÀNG
    @GetMapping("/admin/orders/{id}")
    public String orderDetail(
            @PathVariable Long id,
            Model model) {

        Order order = orderRepository.findById(id).orElse(null);

        if (order == null) {
            return "redirect:/admin/orders";
        }

        model.addAttribute("order", order);

        model.addAttribute(
                "items",
                orderItemRepository.findByOrderId(id)
        );

        model.addAttribute(
                "history",
                historyRepository.findByOrderIdOrderByChangedAtAsc(id)
        );

        return "admin/order-detail";
    }

    // 4. DASHBOARD QUẢN TRỊ
    @GetMapping("/admin/dashboard")
    public String dashboard(Model model) {

        List<Order> orders = orderRepository.findAll();

        long totalOrders = orders.size();

        long pendingOrders = orders.stream()
                .filter(o -> "PENDING".equals(o.getStatus()))
                .count();

        long completedOrders = orders.stream()
                .filter(o -> "COMPLETED".equals(o.getStatus()))
                .count();

        BigDecimal revenue = orders.stream()
                .filter(o -> "COMPLETED".equals(o.getStatus())
                        && "PAID".equals(o.getPaymentStatus()))
                .map(Order::getTotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        model.addAttribute("totalOrders", totalOrders);
        model.addAttribute("pendingOrders", pendingOrders);
        model.addAttribute("completedOrders", completedOrders);
        model.addAttribute("revenue", revenue);

        return "admin/dashboard";
    }

    // 5. THỐNG KÊ DOANH THU
    @GetMapping("/admin/revenue")
    public String revenue(Model model) {

        List<Order> orders = orderRepository.findAll();

        LocalDate today = LocalDate.now();
        YearMonth currentMonth = YearMonth.now();

        BigDecimal todayRevenue = BigDecimal.ZERO;
        BigDecimal monthRevenue = BigDecimal.ZERO;

        Map<LocalDate, BigDecimal> dailyRevenue =
                new LinkedHashMap<>();

        for (int i = 6; i >= 0; i--) {
            dailyRevenue.put(
                    today.minusDays(i),
                    BigDecimal.ZERO
            );
        }

        for (Order order : orders) {

            if (order.getCreatedAt() == null
                    || !"COMPLETED".equals(order.getStatus())
                    || !"PAID".equals(order.getPaymentStatus())
                    || order.getTotal() == null) {

                continue;
            }

            LocalDate orderDate =
                    order.getCreatedAt().toLocalDate();

            BigDecimal total = order.getTotal();

            if (orderDate.equals(today)) {
                todayRevenue = todayRevenue.add(total);
            }

            if (YearMonth.from(orderDate).equals(currentMonth)) {
                monthRevenue = monthRevenue.add(total);
            }

            if (dailyRevenue.containsKey(orderDate)) {
                dailyRevenue.put(
                        orderDate,
                        dailyRevenue.get(orderDate).add(total)
                );
            }
        }

        model.addAttribute("todayRevenue", todayRevenue);
        model.addAttribute("monthRevenue", monthRevenue);
        model.addAttribute("dailyRevenue", dailyRevenue);

        return "admin/revenue";
    }
}
