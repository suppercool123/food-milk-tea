
package FoodMilkTea;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ProductAdminController {

    private final ProductRepository productRepository;

    public ProductAdminController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    // Danh sách danh mục mặc định
    private List<String> getCategories() {

        List<String> categories = new ArrayList<>();

        categories.add("Đồ ăn");
        categories.add("Đồ uống");
        categories.add("Bánh mì");
        categories.add("Đồ ăn vặt");

        // Lấy thêm danh mục đang có trong database
        productRepository.findAll().stream()
                .map(Product::getCategory)
                .filter(c -> c != null && !c.trim().isEmpty())
                .forEach(c -> {
                    if (!categories.contains(c)) {
                        categories.add(c);
                    }
                });

        return categories;
    }

    // Danh sách sản phẩm
    @GetMapping("/admin/products")
    public String products(Model model) {

        model.addAttribute("products", productRepository.findAll());

        return "admin/admin-products";
    }

    // Mở form thêm sản phẩm
    @GetMapping("/admin/products/add")
    public String addProduct(Model model) {

        model.addAttribute("product", new Product());
        model.addAttribute("categories", getCategories());
        model.addAttribute("pageTitle", "Thêm sản phẩm");
        model.addAttribute("formAction", "/admin/products/save");

        return "admin/product-form";
    }

    // Lưu sản phẩm mới
    @PostMapping("/admin/products/save")
    public String saveProduct(
            @RequestParam String name,
            @RequestParam(required = false) String description,
            @RequestParam BigDecimal price,
            @RequestParam(required = false) String imageUrl,
            @RequestParam(required = false) String category,
            @RequestParam Integer stock,
            RedirectAttributes redirectAttributes) {

        if (!isValid(name, price, stock)) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Vui lòng nhập tên, giá hợp lệ và tồn kho không âm!");

            return "redirect:/admin/products/add";
        }

        Product product = new Product();

        product.setName(name.trim());
        product.setDescription(description);
        product.setPrice(roundPrice(price));
        product.setImageUrl(imageUrl);
        product.setCategory(category);
        product.setStock(stock);

        productRepository.save(product);

        redirectAttributes.addFlashAttribute(
                "success",
                "Thêm sản phẩm thành công!");

        return "redirect:/admin/products";
    }

    // Mở form sửa sản phẩm
    @GetMapping("/admin/products/edit/{id}")
    public String editProduct(
            @PathVariable Long id,
            Model model,
            RedirectAttributes redirectAttributes) {

        Product product = productRepository.findById(id).orElse(null);

        if (product == null) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Không tìm thấy sản phẩm!");

            return "redirect:/admin/products";
        }

        model.addAttribute("product", product);
        model.addAttribute("categories", getCategories());
        model.addAttribute("pageTitle", "Chỉnh sửa sản phẩm");
        model.addAttribute(
                "formAction",
                "/admin/products/update/" + id);

        return "admin/product-form";
    }

    // Cập nhật sản phẩm
    @PostMapping("/admin/products/update/{id}")
    public String updateProduct(
            @PathVariable Long id,
            @RequestParam String name,
            @RequestParam(required = false) String description,
            @RequestParam BigDecimal price,
            @RequestParam(required = false) String imageUrl,
            @RequestParam(required = false) String category,
            @RequestParam Integer stock,
            RedirectAttributes redirectAttributes) {

        Product product = productRepository.findById(id).orElse(null);

        if (product == null) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Không tìm thấy sản phẩm!");

            return "redirect:/admin/products";
        }

        if (!isValid(name, price, stock)) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Vui lòng nhập tên, giá hợp lệ và tồn kho không âm!");

            return "redirect:/admin/products/edit/" + id;
        }

        product.setName(name.trim());
        product.setDescription(description);
        product.setPrice(roundPrice(price));
        product.setImageUrl(imageUrl);
        product.setCategory(category);
        product.setStock(stock);

        productRepository.save(product);

        redirectAttributes.addFlashAttribute(
                "success",
                "Cập nhật sản phẩm thành công!");

        return "redirect:/admin/products";
    }

    // Xóa sản phẩm
    @PostMapping("/admin/products/delete/{id}")
    public String deleteProduct(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        try {
            if (!productRepository.existsById(id)) {
                redirectAttributes.addFlashAttribute(
                        "error",
                        "Không tìm thấy sản phẩm!");

                return "redirect:/admin/products";
            }

            productRepository.deleteById(id);

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Xóa sản phẩm thành công!");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Không thể xóa sản phẩm đã có trong đơn hàng!");
        }

        return "redirect:/admin/products";
    }

    // Kiểm tra dữ liệu
    private boolean isValid(
            String name,
            BigDecimal price,
            Integer stock) {

        return name != null
                && !name.trim().isEmpty()
                && price != null
                && price.compareTo(BigDecimal.ZERO) > 0
                && stock != null
                && stock >= 0;
    }

    // Làm tròn giá đến hàng nghìn gần nhất
    private BigDecimal roundPrice(BigDecimal price) {

        return price.divide(
                new BigDecimal("1000"),
                0,
                RoundingMode.HALF_UP
        ).multiply(new BigDecimal("1000"));
    }
}
