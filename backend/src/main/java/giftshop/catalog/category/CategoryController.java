package giftshop.catalog.category;

import giftshop.common.web.NotFoundException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Visible categories for the shop (home page tiles, menu and category pages). */
@RestController
@RequestMapping("/api/v1/categories")
@Transactional(readOnly = true)
class CategoryController {

    private final CategoryRepository categories;

    CategoryController(CategoryRepository categories) {
        this.categories = categories;
    }

    @GetMapping
    List<CategoryResponse> list() {
        return categories.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream().map(CategoryResponse::from).toList();
    }

    @GetMapping("/{slug}")
    CategoryResponse get(@PathVariable String slug) {
        return categories.findBySlugAndActiveTrue(slug)
                .map(CategoryResponse::from)
                .orElseThrow(() -> new NotFoundException("Category not found."));
    }
}
