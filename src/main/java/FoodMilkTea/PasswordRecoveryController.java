package FoodMilkTea;

import java.util.Optional;

import jakarta.servlet.http.HttpSession;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class PasswordRecoveryController {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;

    public PasswordRecoveryController(
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder) {

        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Trang nhập thông tin xác minh
    @GetMapping("/forgot-password")
    public String forgotPassword() {
        return "forgot-password";
    }

    // Kiểm tra thông tin khách hàng
    @PostMapping("/forgot-password")
    public String verifyCustomer(
            @RequestParam String phone,
            @RequestParam String fullName,
            @RequestParam String email,
            HttpSession session,
            Model model) {

        Integer attempts = (Integer) session.getAttribute("recoveryAttempts");

        if (attempts == null) {
            attempts = 0;
        }

        if (attempts >= 5) {
            model.addAttribute("error",
                    "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau khi bắt đầu phiên mới.");
            return "forgot-password";
        }

        phone = phone.trim();
        fullName = fullName.trim();
        email = email.trim();

        Optional<Customer> customer =
                customerRepository.findByPhoneAndEmailIgnoreCaseAndFullNameIgnoreCase(
                        phone, email, fullName
                );

        if (customer.isEmpty()) {
            attempts++;
            session.setAttribute("recoveryAttempts", attempts);

            model.addAttribute("error",
                    "Thông tin xác minh không chính xác. Vui lòng kiểm tra lại.");

            return "forgot-password";
        }

        // Chỉ lưu email sau khi xác minh thành công
        session.setAttribute("passwordRecoveryVerified", true);
        session.setAttribute("passwordRecoveryEmail",
                customer.get().getEmail());

        session.removeAttribute("recoveryAttempts");

        return "redirect:/reset-password";
    }

    // Trang nhập mật khẩu mới
    @GetMapping("/reset-password")
    public String resetPasswordPage(HttpSession session) {

        Boolean verified =
                (Boolean) session.getAttribute("passwordRecoveryVerified");

        if (!Boolean.TRUE.equals(verified)) {
            return "redirect:/forgot-password";
        }

        return "reset-password";
    }

    // Lưu mật khẩu mới
    @PostMapping("/reset-password")
    public String resetPassword(
            @RequestParam String password,
            @RequestParam String confirmPassword,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        Boolean verified =
                (Boolean) session.getAttribute("passwordRecoveryVerified");

        if (!Boolean.TRUE.equals(verified)) {
            return "redirect:/forgot-password";
        }

        if (password.length() < 8) {
            model.addAttribute("error",
                    "Mật khẩu phải có ít nhất 8 ký tự.");
            return "reset-password";
        }

        if (!password.equals(confirmPassword)) {
            model.addAttribute("error",
                    "Mật khẩu xác nhận không khớp.");
            return "reset-password";
        }

        String email =
                (String) session.getAttribute("passwordRecoveryEmail");

        if (email == null || email.isBlank()) {
            return "redirect:/forgot-password";
        }

        Optional<Customer> customer =
                customerRepository.findByEmailIgnoreCase(email);

        if (customer.isEmpty()) {
            session.removeAttribute("passwordRecoveryVerified");
            session.removeAttribute("passwordRecoveryEmail");

            redirectAttributes.addFlashAttribute("error",
                    "Không tìm thấy tài khoản. Vui lòng xác minh lại.");

            return "redirect:/forgot-password";
        }

        Customer account = customer.get();

        account.setPasswordHash(passwordEncoder.encode(password));
        customerRepository.save(account);

        // Xóa quyền khôi phục sau khi đổi mật khẩu thành công
        session.removeAttribute("passwordRecoveryVerified");
        session.removeAttribute("passwordRecoveryEmail");
        session.removeAttribute("recoveryAttempts");

        redirectAttributes.addFlashAttribute("success",
                "Đổi mật khẩu thành công. Vui lòng đăng nhập lại.");

        return "redirect:/login";
    }
}