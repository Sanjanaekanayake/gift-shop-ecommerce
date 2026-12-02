package giftshop.catalog.product;

import giftshop.catalog.CatalogIcon;
import giftshop.catalog.category.Category;
import giftshop.catalog.category.CategoryDirectory;
import giftshop.catalog.occasion.Occasion;
import giftshop.catalog.occasion.OccasionDirectory;
import giftshop.common.web.NotFoundException;
import giftshop.media.ImageUploads;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import static giftshop.catalog.product.ProductRepository.ShopFilters.featured;
import static giftshop.catalog.product.ProductRepository.ShopFilters.forOccasion;
import static giftshop.catalog.product.ProductRepository.ShopFilters.inCategory;
import static giftshop.catalog.product.ProductRepository.ShopFilters.inTheShop;

/** What shoppers see of products: lists for category, occasion and home pages, and the product page. */
@Service
@Transactional(readOnly = true)
class ProductCatalogue {

    static final int MAX_PAGE_SIZE = 48;
    private static final Sort SHOP_ORDER = Sort.by(Sort.Order.desc("featured"), Sort.Order.desc("createdAt"), Sort.Order.asc("name"));

    private final ProductRepository products;
    private final CategoryDirectory categories;
    private final OccasionDirectory occasions;

    ProductCatalogue(ProductRepository products, CategoryDirectory categories, OccasionDirectory occasions) {
        this.products = products;
        this.categories = categories;
        this.occasions = occasions;
    }

    /** Products in the shop, optionally only those of a visible category or occasion, or only featured ones. */
    ProductListResponse list(String categorySlug, String occasionSlug, boolean featuredOnly, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), SHOP_ORDER);
        List<Specification<Product>> filters = new ArrayList<>(List.of(inTheShop()));
        if (categorySlug != null && !categorySlug.isBlank()) {
            Optional<Category> category = categories.findVisible(categorySlug);
            if (category.isEmpty()) {
                return ProductListResponse.empty(pageRequest);
            }
            filters.add(inCategory(category.get().getId()));
        }
        if (occasionSlug != null && !occasionSlug.isBlank()) {
            Optional<Occasion> occasion = occasions.findVisible(occasionSlug);
            if (occasion.isEmpty()) {
                return ProductListResponse.empty(pageRequest);
            }
            filters.add(forOccasion(occasion.get().getId()));
        }
        if (featuredOnly) {
            filters.add(featured());
        }
        Page<Product> found = products.findAll(Specification.allOf(filters), pageRequest);
        List<Category> visibleCategories = visibleCategoriesInShopOrder();
        return ProductListResponse.of(found, product -> ProductCardResponse.from(product, mainCategory(product, visibleCategories)));
    }

    ProductDetailResponse get(String slug) {
        Product product = products.findBySlugAndStatus(slug, ProductStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Product not found."));
        List<ProductDetailResponse.Link> productCategories = visibleCategoriesInShopOrder().stream()
                .filter(category -> product.getCategoryIds().contains(category.getId()))
                .map(category -> new ProductDetailResponse.Link(category.getSlug(), category.getName()))
                .toList();
        List<ProductDetailResponse.Link> productOccasions = occasions.all().stream()
                .filter(Occasion::isActive)
                .filter(occasion -> product.getOccasionIds().contains(occasion.getId()))
                .map(occasion -> new ProductDetailResponse.Link(occasion.getSlug(), occasion.getName()))
                .toList();
        return ProductDetailResponse.from(product, productCategories, productOccasions,
                mainCategory(product, visibleCategoriesInShopOrder()));
    }

    private List<Category> visibleCategoriesInShopOrder() {
        return categories.all().stream().filter(Category::isActive).toList();
    }

    /** The product's first visible category in shop order: its name labels the card, its icon stands in for a missing picture. */
    private static Category mainCategory(Product product, List<Category> visibleCategories) {
        return visibleCategories.stream()
                .filter(category -> product.getCategoryIds().contains(category.getId()))
                .findFirst()
                .orElse(null);
    }

    /** "Only N left" for shoppers when stock is at or below the product's alert level; otherwise null. */
    static Integer fewLeft(ProductOption option) {
        int stock = option.getStockOnHand();
        return stock > 0 && stock <= option.getLowStockAlert() ? stock : null;
    }

    /** One product in a grid. */
    record ProductCardResponse(
            String slug,
            String name,
            String shortDescription,
            String tagLabel,
            BigDecimal price,
            BigDecimal compareAtPrice,
            String imageUrl,
            CatalogIcon icon,
            String categoryName,
            boolean inStock) {

        static ProductCardResponse from(Product product, Category mainCategory) {
            ProductOption option = product.standardOption();
            return new ProductCardResponse(product.getSlug(), product.getName(), product.getShortDescription(),
                    product.getTagLabel(), option.getPrice(), option.getCompareAtPrice(),
                    ImageUploads.publicUrl(product.mainImageKey()),
                    mainCategory == null ? null : mainCategory.getIcon(),
                    mainCategory == null ? null : mainCategory.getName(),
                    option.getStockOnHand() > 0);
        }
    }

    /** One page of products, numbered from 0. */
    record ProductListResponse(List<ProductCardResponse> items, int page, int size, long totalItems, int totalPages) {

        static ProductListResponse empty(PageRequest pageRequest) {
            return new ProductListResponse(List.of(), pageRequest.getPageNumber(), pageRequest.getPageSize(), 0, 0);
        }

        static ProductListResponse of(Page<Product> page, Function<Product, ProductCardResponse> toCard) {
            return new ProductListResponse(page.getContent().stream().map(toCard).toList(), page.getNumber(),
                    page.getSize(), page.getTotalElements(), page.getTotalPages());
        }
    }

    /** Everything the product page shows. */
    record ProductDetailResponse(
            String slug,
            String name,
            String shortDescription,
            String description,
            String brand,
            String tagLabel,
            BigDecimal price,
            BigDecimal compareAtPrice,
            List<String> imageUrls,
            CatalogIcon icon,
            List<Link> categories,
            List<Link> occasions,
            boolean inStock,
            Integer fewLeft,
            boolean giftWrappable,
            boolean perishable,
            Integer weightGrams) {

        record Link(String slug, String name) {
        }

        static ProductDetailResponse from(Product product, List<Link> categories, List<Link> occasions, Category mainCategory) {
            ProductOption option = product.standardOption();
            return new ProductDetailResponse(product.getSlug(), product.getName(), product.getShortDescription(),
                    product.getDescription(), product.getBrand(), product.getTagLabel(), option.getPrice(),
                    option.getCompareAtPrice(),
                    product.getImages().stream().map(image -> ImageUploads.publicUrl(image.getObjectKey())).toList(),
                    mainCategory == null ? null : mainCategory.getIcon(), categories, occasions,
                    option.getStockOnHand() > 0, ProductCatalogue.fewLeft(option), product.isGiftWrappable(), product.isPerishable(),
                    option.getWeightGrams());
        }
    }
}
