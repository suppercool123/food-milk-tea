
package FoodMilkTea;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class ProductController {

    private final ProductRepository productRepository;

    public ProductController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @GetMapping("/")
    public String home(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            Model model) {

        List<Product> allProducts = productRepository.findAll();

        List<Product> products = allProducts.stream()
                .filter(product ->
                    keyword == null || keyword.trim().isEmpty()
                    || (product.getName() != null
                    && product.getName().toLowerCase()
                    .contains(keyword.trim().toLowerCase()))
                )
                .filter(product ->
                    category == null || category.trim().isEmpty()
                    || (product.getCategory() != null
                    && product.getCategory().equalsIgnoreCase(category.trim()))
                )
                .toList();

        List<String> categories = allProducts.stream()
                .map(Product::getCategory)
                .filter(c -> c != null && !c.trim().isEmpty())
                .distinct()
                .toList();

        model.addAttribute("products", products);
        model.addAttribute("categories", categories);
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedCategory", category);

        return "index";
    }
}
