
package FoodMilkTea;

import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminManagementController {

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;

    private static final Set<String> VALID_ROLES =
            Set.of("SUPER_ADMIN", "ADMIN", "STAFF");

    public AdminManagementController(
            AdminRepository adminRepository,
            PasswordEncoder passwordEncoder) {

        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // =========================================
    // KIỂM TRA VAI TRÒ
    // =========================================

    private boolean isSuperAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority()
                        .equals("ROLE_SUPER_ADMIN"));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority()
                        .equals("ROLE_ADMIN"));
    }

    private boolean canManageAccounts(Authentication authentication) {
        return isSuperAdmin(authentication) || isAdmin(authentication);
    }

    private String backWithError(
            RedirectAttributes redirectAttributes,
            String message) {

        redirectAttributes.addFlashAttribute("error", message);
        return "redirect:/admin/accounts";
    }

    // =========================================
    // 1. DANH SÁCH TÀI KHOẢN
    // =========================================

    @GetMapping("/admin/accounts")
    public String accounts(
            Model model,
            Authentication authentication) {

        if (!canManageAccounts(authentication)) {
            return "redirect:/access-denied";
        }

        model.addAttribute("admins", adminRepository.findAll());

        model.addAttribute(
                "isSuperAdmin",
                isSuperAdmin(authentication)
        );

        return "admin/accounts";
    }

    // =========================================
    // 2. TẠO TÀI KHOẢN
    // =========================================

    @PostMapping("/admin/accounts/create")
    public String createAccount(
            @RequestParam String username,
            @RequestParam String password,
            @RequestParam String fullName,
            @RequestParam(required = false) String email,
            @RequestParam String role,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        if (!canManageAccounts(authentication)) {
            return "redirect:/access-denied";
        }

        username = username == null ? "" : username.trim();
        fullName = fullName == null ? "" : fullName.trim();
        email = email == null ? "" : email.trim();
        role = role == null ? "" : role.trim().toUpperCase();

        if (username.isEmpty() || fullName.isEmpty()
                || password == null || password.length() < 8) {

            return backWithError(
                    redirectAttributes,
                    "Vui lòng nhập đầy đủ thông tin. Mật khẩu phải có ít nhất 8 ký tự!"
            );
        }

        if (!VALID_ROLES.contains(role)) {
            return backWithError(
                    redirectAttributes,
                    "Vai trò không hợp lệ!"
            );
        }

        // ADMIN không được tạo SUPER_ADMIN
        if (!isSuperAdmin(authentication)
                && "SUPER_ADMIN".equals(role)) {

            return backWithError(
                    redirectAttributes,
                    "Chỉ SUPER_ADMIN mới được tạo tài khoản SUPER_ADMIN!"
            );
        }

        if (adminRepository.existsByUsernameIgnoreCase(username)) {
            return backWithError(
                    redirectAttributes,
                    "Tên đăng nhập đã tồn tại!"
            );
        }

        if (!email.isEmpty()
                && adminRepository.existsByEmailIgnoreCase(email)) {

            return backWithError(
                    redirectAttributes,
                    "Email đã được sử dụng!"
            );
        }

        Admin admin = new Admin();

        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setFullName(fullName);
        admin.setEmail(email.isEmpty() ? null : email);
        admin.setRole(role);
        admin.setEnabled(true);

        adminRepository.save(admin);

        redirectAttributes.addFlashAttribute(
                "success",
                "Tạo tài khoản thành công!"
        );

        return "redirect:/admin/accounts";
    }

    // =========================================
    // 3. THAY ĐỔI QUYỀN
    // =========================================

    @PostMapping("/admin/accounts/{id}/role")
    public String updateRole(
            @PathVariable Long id,
            @RequestParam String role,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        if (!canManageAccounts(authentication)) {
            return "redirect:/access-denied";
        }

        role = role == null ? "" : role.trim().toUpperCase();

        if (!VALID_ROLES.contains(role)) {
            return backWithError(
                    redirectAttributes,
                    "Vai trò không hợp lệ!"
            );
        }

        Admin admin = adminRepository.findById(id).orElse(null);

        if (admin == null) {
            return backWithError(
                    redirectAttributes,
                    "Không tìm thấy tài khoản!"
            );
        }

        // Không cho tự thay đổi quyền
        if (admin.getUsername().equalsIgnoreCase(
                authentication.getName())) {

            return backWithError(
                    redirectAttributes,
                    "Không thể tự thay đổi quyền tài khoản đang đăng nhập!"
            );
        }

        // ADMIN không được thay đổi tài khoản SUPER_ADMIN
        if (!isSuperAdmin(authentication)
                && "SUPER_ADMIN".equals(admin.getRole())) {

            return backWithError(
                    redirectAttributes,
                    "Bạn không có quyền thay đổi tài khoản SUPER_ADMIN!"
            );
        }

        // ADMIN không được cấp quyền SUPER_ADMIN
        if (!isSuperAdmin(authentication)
                && "SUPER_ADMIN".equals(role)) {

            return backWithError(
                    redirectAttributes,
                    "Bạn không có quyền cấp vai trò SUPER_ADMIN!"
            );
        }

        // Không hạ quyền SUPER_ADMIN cuối cùng
        if ("SUPER_ADMIN".equals(admin.getRole())
                && admin.isEnabled()
                && !"SUPER_ADMIN".equals(role)
                && countActiveSuperAdmins() <= 1) {

            return backWithError(
                    redirectAttributes,
                    "Không thể hạ quyền SUPER_ADMIN cuối cùng đang hoạt động!"
            );
        }

        admin.setRole(role);
        adminRepository.save(admin);

        redirectAttributes.addFlashAttribute(
                "success",
                "Cập nhật quyền thành công!"
        );

        return "redirect:/admin/accounts";
    }

    // =========================================
    // 4. KHÓA / MỞ KHÓA TÀI KHOẢN
    // =========================================

    @PostMapping("/admin/accounts/{id}/status")
    public String updateEnabled(
            @PathVariable Long id,
            @RequestParam boolean enabled,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        if (!canManageAccounts(authentication)) {
            return "redirect:/access-denied";
        }

        Admin admin = adminRepository.findById(id).orElse(null);

        if (admin == null) {
            return backWithError(
                    redirectAttributes,
                    "Không tìm thấy tài khoản!"
            );
        }

        // Không cho tự khóa tài khoản
        if (!enabled && admin.getUsername().equalsIgnoreCase(
                authentication.getName())) {

            return backWithError(
                    redirectAttributes,
                    "Không thể tự khóa tài khoản đang đăng nhập!"
            );
        }

        // ADMIN không được khóa hoặc mở khóa SUPER_ADMIN
        if (!isSuperAdmin(authentication)
                && "SUPER_ADMIN".equals(admin.getRole())) {

            return backWithError(
                    redirectAttributes,
                    "Bạn không có quyền thay đổi trạng thái SUPER_ADMIN!"
            );
        }

        // Không khóa SUPER_ADMIN cuối cùng
        if (!enabled
                && "SUPER_ADMIN".equals(admin.getRole())
                && admin.isEnabled()
                && countActiveSuperAdmins() <= 1) {

            return backWithError(
                    redirectAttributes,
                    "Không thể khóa SUPER_ADMIN cuối cùng đang hoạt động!"
            );
        }

        admin.setEnabled(enabled);
        adminRepository.save(admin);

        redirectAttributes.addFlashAttribute(
                "success",
                enabled
                        ? "Đã mở khóa tài khoản!"
                        : "Đã khóa tài khoản!"
        );

        return "redirect:/admin/accounts";
    }

    // =========================================
    // 5. ĐẶT LẠI MẬT KHẨU
    // =========================================

    @PostMapping("/admin/accounts/{id}/reset-password")
    public String resetPassword(
            @PathVariable Long id,
            @RequestParam String newPassword,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        if (!canManageAccounts(authentication)) {
            return "redirect:/access-denied";
        }

        if (newPassword == null || newPassword.length() < 8) {
            return backWithError(
                    redirectAttributes,
                    "Mật khẩu mới phải có ít nhất 8 ký tự!"
            );
        }

        Admin admin = adminRepository.findById(id).orElse(null);

        if (admin == null) {
            return backWithError(
                    redirectAttributes,
                    "Không tìm thấy tài khoản!"
            );
        }

        // ADMIN không được đổi mật khẩu SUPER_ADMIN
        if (!isSuperAdmin(authentication)
                && "SUPER_ADMIN".equals(admin.getRole())) {

            return backWithError(
                    redirectAttributes,
                    "Bạn không có quyền đổi mật khẩu SUPER_ADMIN!"
            );
        }

        admin.setPasswordHash(
                passwordEncoder.encode(newPassword)
        );

        adminRepository.save(admin);

        redirectAttributes.addFlashAttribute(
                "success",
                "Đặt lại mật khẩu thành công!"
        );

        return "redirect:/admin/accounts";
    }

    // =========================================
    // 6. ĐẾM SUPER_ADMIN ĐANG HOẠT ĐỘNG
    // =========================================

    private long countActiveSuperAdmins() {

        return adminRepository.findAll()
                .stream()
                .filter(admin ->
                        "SUPER_ADMIN".equals(admin.getRole())
                                && admin.isEnabled()
                )
                .count();
    }
}
