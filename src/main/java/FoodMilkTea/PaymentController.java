
package FoodMilkTea;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.transaction.annotation.Transactional;

@Controller
public class PaymentController {

    private final OrderRepository orderRepository;
    private final QrCodeService qrCodeService;

    public PaymentController(
            OrderRepository orderRepository,
            QrCodeService qrCodeService) {

        this.orderRepository = orderRepository;
        this.qrCodeService = qrCodeService;
    }

    // Hiển thị trang thanh toán
    @GetMapping("/payment/{id}")
    public String paymentPage(
            @PathVariable Long id,
            Model model) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Không tìm thấy đơn hàng"));

        model.addAttribute("order", order);

        return "payment";
    }

    // Tạo ảnh QR cho đơn hàng
    @GetMapping(
            value = "/payment/{id}/qr",
            produces = MediaType.IMAGE_PNG_VALUE
    )
    public ResponseEntity<byte[]> getQrCode(
            @PathVariable Long id) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Không tìm thấy đơn hàng"));

        byte[] qrImage = qrCodeService.generateQrCode(
                order.getId(),
                order.getTotal().toPlainString()
        );

        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(qrImage);
    }

    // Xác nhận thanh toán và tự động hoàn thành đơn hàng
    @PostMapping("/payment/{id}/confirm")
    @Transactional
    public String confirmPayment(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Không tìm thấy đơn hàng"));

        // Không cho thanh toán đơn hàng đã hủy
        if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {

            redirectAttributes.addFlashAttribute(
                    "message",
                    "Đơn hàng đã bị hủy, không thể thanh toán!"
            );

        } else if ("PAID".equalsIgnoreCase(order.getPaymentStatus())) {

            redirectAttributes.addFlashAttribute(
                    "message",
                    "Đơn hàng này đã được thanh toán!"
            );

        } else {

            // Cập nhật trạng thái thanh toán
            order.setPaymentStatus("PAID");

            // Tự động chuyển trạng thái đơn hàng thành hoàn thành
            order.setStatus("COMPLETED");

            orderRepository.save(order);

            redirectAttributes.addFlashAttribute(
                    "message",
                    "Thanh toán thành công! Đơn hàng đã hoàn thành."
            );
        }

        return "redirect:/payment/" + id;
    }
}
