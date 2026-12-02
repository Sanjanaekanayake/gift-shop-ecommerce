package giftshop.catalog.product;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Products in the shop. Only ACTIVE products are visible; prices and stock come from their option. */
@RestController
@RequestMapping("/api/v1/products")
class ProductController {

    private final ProductCatalogue catalogue;

    ProductController(ProductCatalogue catalogue) {
        this.catalogue = catalogue;
    }

    /** e.g. /api/v1/products?category=chocolates&page=0&size=24, ?occasion=birthday or ?featured=true */
    @GetMapping
    ProductCatalogue.ProductListResponse list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String occasion,
            @RequestParam(defaultValue = "false") boolean featured,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        return catalogue.list(category, occasion, featured, page, size);
    }

    @GetMapping("/{slug}")
    ProductCatalogue.ProductDetailResponse get(@PathVariable String slug) {
        return catalogue.get(slug);
    }
}
