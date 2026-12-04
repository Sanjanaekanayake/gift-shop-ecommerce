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
import static giftshop.catalog.product.ProductRepository.ShopFilters.pricedBetween;
import static giftshop.catalog.product.ProductRepository.ShopFilters.withIdIn;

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

    /** How a list is ordered; "featured" first is the default. */
    enum SortOrder {
        FEATURED(SHOP_ORDER),
        NEWEST(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("name"))),
        PRICE_LOW(Sort.by(Sort.Order.asc("options.price"), Sort.Order.asc("name"))),
        PRICE_HIGH(Sort.by(Sort.Order.desc("options.price"), Sort.Order.asc("name")));

        private final Sort sort;

        SortOrder(Sort sort) {
            this.sort = sort;
        }

        /** "price-low" → PRICE_LOW; anything unknown is the default order. */
        static SortOrder fromParameter(String parameter) {
            if (parameter == null) {
                return FEATURED;
            }
            for (SortOrder order : values()) {
                if (order.name().replace('_', '-').equalsIgnoreCase(parameter.trim())) {
                    return order;
                }
            }
            return FEATURED;
        }
    }

    /** What a shopper filters on. Every part is optional. */
    record ShopQuery(String category, String occasion, boolean featuredOnly, String search, BigDecimal minPrice,
            BigDecimal maxPrice, SortOrder order, int page, int size) {
    }

    /** At most this many search words are used. */
    static final int MAX_SEARCH_WORDS = 6;

    /** Products in the shop, optionally narrowed by category, occasion, featured, search words and price. */
    ProductListResponse list(ShopQuery query) {
        PageRequest pageRequest = PageRequest.of(Math.max(query.page(), 0), Math.clamp(query.size(), 1, MAX_PAGE_SIZE),
                query.order() == null ? SHOP_ORDER : query.order().sort);
        List<Specification<Product>> filters = new ArrayList<>(List.of(inTheShop()));
        if (query.category() != null && !query.category().isBlank()) {
            Optional<Category> category = categories.findVisible(query.category());
            if (category.isEmpty()) {
                return ProductListResponse.empty(pageRequest);
            }
            filters.add(inCategory(category.get().getId()));
        }
        if (query.occasion() != null && !query.occasion().isBlank()) {
            Optional<Occasion> occasion = occasions.findVisible(query.occasion());
            if (occasion.isEmpty()) {
                return ProductListResponse.empty(pageRequest);
            }
            filters.add(forOccasion(occasion.get().getId()));
        }
        if (query.featuredOnly()) {
            filters.add(featured());
        }
        String searchQuery = toSearchQuery(query.search());
        if (searchQuery != null) {
            filters.add(withIdIn(products.findIdsMatching(searchQuery)));
        }
        if (query.minPrice() != null || query.maxPrice() != null) {
            filters.add(pricedBetween(query.minPrice(), query.maxPrice()));
        }
        Page<Product> found = products.findAll(Specification.allOf(filters), pageRequest);
        List<Category> visibleCategories = visibleCategoriesInShopOrder();
        return ProductListResponse.of(found, product -> ProductCardResponse.from(product, mainCategory(product, visibleCategories)));
    }

    /** Up to 4 other products in the shop from the product's main category, featured ones first. */
    List<ProductCardResponse> related(String slug) {
        Product product = products.findBySlugAndStatus(slug, ProductStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Product not found."));
        List<Category> visibleCategories = visibleCategoriesInShopOrder();
        Category category = mainCategory(product, visibleCategories);
        if (category == null) {
            return List.of();
        }
        Specification<Product> others = Specification.allOf(inTheShop(), inCategory(category.getId()),
                (root, query, builder) -> builder.notEqual(root.get("id"), product.getId()));
        return products.findAll(others, PageRequest.of(0, 4, SHOP_ORDER)).stream()
                .map(other -> ProductCardResponse.from(other, mainCategory(other, visibleCategories)))
                .toList();
    }

    /**
     * Turns what a shopper typed into a PostgreSQL prefix search, e.g. "dark choc" → "dark:* & choc:*",
     * keeping only letters and digits so nothing they type can break the query. Null when nothing is left.
     */
    static String toSearchQuery(String typed) {
        if (typed == null) {
            return null;
        }
        List<String> words = java.util.Arrays.stream(typed.toLowerCase(java.util.Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> !word.isBlank())
                .limit(MAX_SEARCH_WORDS)
                .map(word -> word + ":*")
                .toList();
        return words.isEmpty() ? null : String.join(" & ", words);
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
