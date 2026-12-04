package giftshop.catalog.product;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/** Products in the shop. Only ACTIVE products are visible; prices and stock come from their option. */
@RestController
@RequestMapping("/api/v1/products")
class ProductController {

    private final ProductCatalogue catalogue;

    ProductController(ProductCatalogue catalogue) {
        this.catalogue = catalogue;
    }

    /**
     * e.g. /api/v1/products?category=chocolates&page=0&size=24, ?occasion=birthday, ?featured=true,
     * ?q=truffle&minPrice=1000&maxPrice=5000&sort=price-low
     */
    @GetMapping
    ProductCatalogue.ProductListResponse list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String occasion,
            @RequestParam(defaultValue = "false") boolean featured,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        return catalogue.list(new ProductCatalogue.ShopQuery(category, occasion, featured, q, minPrice, maxPrice,
                ProductCatalogue.SortOrder.fromParameter(sort), page, size));
    }

    @GetMapping("/{slug}")
    ProductCatalogue.ProductDetailResponse get(@PathVariable String slug) {
        return catalogue.get(slug);
    }

    /** A few other products from the same category, for "You may also like". */
    @GetMapping("/{slug}/related")
    List<ProductCatalogue.ProductCardResponse> related(@PathVariable String slug) {
        return catalogue.related(slug);
    }
}
