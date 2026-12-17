
package FoodMilkTea;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.core.Authentication;

import java.util.Locale;

@Controller
public class CustomerController {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;

    public CustomerController(
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder) {

        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Hiển thị trang đăng nhập
    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    // Hiển thị trang đăng ký
    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    // Xử lý đăng ký
    @PostMapping("/register")
    public String register(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String phone,
            @RequestParam(required = false, defaultValue = "") String address,
            @RequestParam String password,
            @RequestParam String confirmPassword,
            RedirectAttributes redirectAttributes) {

        fullName = fullName.trim();
        email = email.trim().toLowerCase(Locale.ROOT);
        phone = phone.trim();
        address = address.trim();

        if (fullName.isBlank() || email.isBlank()
                || phone.isBlank() || password.isBlank()) {

            redirectAttributes.addFlashAttribute(
                    "error", "Vui lòng nhập đầy đủ thông tin!");

            return "redirect:/register";
        }

        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) {
            redirectAttributes.addFlashAttribute(
                    "error", "Email không hợp lệ!");

            return "redirect:/register";
        }

        if (password.length() < 8) {
            redirectAttributes.addFlashAttribute(
                    "error", "Mật khẩu phải có ít nhất 8 ký tự!");

            return "redirect:/register";
        }

        if (!password.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute(
                    "error", "Mật khẩu xác nhận không khớp!");

            return "redirect:/register";
        }

        if (customerRepository.existsByEmailIgnoreCase(email)) {
            redirectAttributes.addFlashAttribute(
                    "error", "Email này đã được đăng ký!");

            return "redirect:/register";
        }

        Customer customer = new Customer();

        customer.setFullName(fullName);
        customer.setEmail(email);
        customer.setPhone(phone);
        customer.setAddress(address);

        // Mã hóa mật khẩu bằng BCrypt
        customer.setPasswordHash(
                passwordEncoder.encode(password)
        );

        customerRepository.save(customer);

        redirectAttributes.addFlashAttribute(
                "success", "Đăng ký thành công! Hãy đăng nhập."
        );

        return "redirect:/login?registered";
    }

    // Hiển thị hồ sơ khách hàng
    @GetMapping("/my-account")
    public String myAccount(
            Authentication authentication,
            Model model) {

        if (authentication == null) {
            return "redirect:/login";
        }

        Customer customer = customerRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy tài khoản khách hàng!"
                        ));

        model.addAttribute("customer", customer);

        return "my-account";
    }

    // Cập nhật hồ sơ khách hàng
    @PostMapping("/my-account/update")
    public String updateProfile(
            @RequestParam String fullName,
            @RequestParam String phone,
            @RequestParam(required = false, defaultValue = "") String address,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        if (authentication == null) {
            return "redirect:/login";
        }

        String email = authentication.getName();

        Customer customer = customerRepository
                .findByEmailIgnoreCase(email)
                .orElse(null);

        if (customer == null) {
            redirectAttributes.addFlashAttribute(
                    "error", "Không tìm thấy tài khoản khách hàng!"
            );

            return "redirect:/my-account";
        }

        fullName = fullName.trim();
        phone = phone.trim();
        address = address.trim();

        if (fullName.isBlank() || phone.isBlank()) {
            redirectAttributes.addFlashAttribute(
                    "error", "Họ tên và số điện thoại không được để trống!"
            );

            return "redirect:/my-account";
        }

        if (!phone.matches("^[0-9]{9,11}$")) {
            redirectAttributes.addFlashAttribute(
                    "error", "Số điện thoại phải có từ 9 đến 11 chữ số!"
            );

            return "redirect:/my-account";
        }

        if (fullName.length() > 100 || address.length() > 255) {
            redirectAttributes.addFlashAttribute(
                    "error", "Họ tên hoặc địa chỉ vượt quá độ dài cho phép!"
            );

            return "redirect:/my-account";
        }

        customer.setFullName(fullName);
        customer.setPhone(phone);
        customer.setAddress(address);

        customerRepository.save(customer);

        redirectAttributes.addFlashAttribute(
                "success", "Cập nhật hồ sơ thành công!"
        );

        return "redirect:/my-account";
    }
}
