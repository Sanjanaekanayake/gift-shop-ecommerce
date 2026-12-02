package giftshop.catalog.product;

import giftshop.catalog.Slugs;
import giftshop.catalog.category.Category;
import giftshop.catalog.category.CategoryDirectory;
import giftshop.catalog.occasion.Occasion;
import giftshop.catalog.occasion.OccasionDirectory;
import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidFieldException;
import giftshop.common.web.InvalidRequestException;
import giftshop.common.web.NotFoundException;
import giftshop.identity.AccountDirectory;
import giftshop.media.ImageUploads;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Admin changes to products: details, price, pictures, stock and deletion. */
@Service
@Transactional
class ProductAdministration {

    private static final Logger log = LoggerFactory.getLogger(ProductAdministration.class);
    private static final String IMAGE_FOLDER = "products";
    private static final int MAX_GENERATED_SKU_LENGTH = 50;
    private static final int STOCK_HISTORY_LINES = 50;

    private final ProductRepository products;
    private final StockLedger stockLedger;
    private final StockMovementRepository stockMovements;
    private final ImageUploads imageUploads;
    private final CategoryDirectory categories;
    private final OccasionDirectory occasions;
    private final AccountDirectory accounts;

    ProductAdministration(ProductRepository products, StockLedger stockLedger, StockMovementRepository stockMovements,
            ImageUploads imageUploads, CategoryDirectory categories, OccasionDirectory occasions,
            AccountDirectory accounts) {
        this.products = products;
        this.stockLedger = stockLedger;
        this.stockMovements = stockMovements;
        this.imageUploads = imageUploads;
        this.categories = categories;
        this.occasions = occasions;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    List<ProductAdminSummary> listAll() {
        List<Category> categoriesInShopOrder = categories.all();
        return products.findAllByOrderByUpdatedAtDesc().stream()
                .map(product -> ProductAdminSummary.from(product, categoriesInShopOrder.stream()
                        .filter(category -> product.getCategoryIds().contains(category.getId()))
                        .map(Category::getName)
                        .toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    ProductAdminResponse get(UUID id) {
        return ProductAdminResponse.from(find(id));
    }

    ProductAdminResponse create(ProductRequest request) {
        String slug = usableSlug(request);
        if (products.existsBySlug(slug)) {
            throw slugTaken(slug);
        }
        checkPrices(request);
        checkCategoriesAndOccasions(request);
        String sku = isBlank(request.sku()) ? generateSku(slug) : requestedSku(request.sku(), null);

        Product product = products.saveAndFlush(Product.create(request, slug, sku));
        int openingStock = request.openingStock() == null ? 0 : request.openingStock();
        stockLedger.recordOpeningStock(product.standardOption().getId(), openingStock, signedInAdmin());
        log.info("Created product {} ({}) with opening stock {}", product.getId(), slug, openingStock);
        return ProductAdminResponse.from(product);
    }

    ProductAdminResponse update(UUID id, ProductRequest request) {
        Product product = find(id);
        String slug = usableSlug(request);
        if (products.existsBySlugAndIdNot(slug, id)) {
            throw slugTaken(slug);
        }
        checkPrices(request);
        checkCategoriesAndOccasions(request);
        String sku = isBlank(request.sku()) ? product.standardOption().getSku() : requestedSku(request.sku(), id);

        product.applyDetails(request, slug);
        product.applyOptionDetails(request, sku);
        products.flush();
        log.info("Updated product {}", id);
        return ProductAdminResponse.from(product);
    }

    /**
     * Removes a product that has never been ordered, with its pictures and stock history.
     * Ordered products stay for the order history and should be archived instead.
     */
    void delete(UUID id) {
        Product product = find(id);
        if (products.hasBeenOrdered(id)) {
            throw new ConflictException("This product has been ordered, so it is kept for the order history. Archive it instead.");
        }
        List<String> imageKeys = product.getImages().stream().map(ProductImage::getObjectKey).toList();
        products.removeFromCarts(id);
        stockMovements.deleteByOptionId(product.standardOption().getId());
        products.delete(product);
        imageKeys.forEach(imageUploads::deleteAfterCommit);
        log.info("Deleted product {} ({})", id, product.getSlug());
    }

    ProductAdminResponse addImage(UUID id, MultipartFile upload) {
        Product product = find(id);
        if (product.getImages().size() >= Product.MAX_IMAGES) {
            throw new InvalidRequestException("A product can have up to " + Product.MAX_IMAGES + " pictures. Remove one first.");
        }
        product.addImage(imageUploads.store(upload, IMAGE_FOLDER));
        products.flush();
        log.info("Added an image to product {}", id);
        return ProductAdminResponse.from(product);
    }

    ProductAdminResponse removeImage(UUID id, UUID imageId) {
        Product product = find(id);
        ProductImage image = product.findImage(imageId)
                .orElseThrow(() -> new NotFoundException("This picture no longer exists. Reload the page."));
        product.removeImage(image);
        imageUploads.deleteAfterCommit(image.getObjectKey());
        return ProductAdminResponse.from(product);
    }

    /** Applies the admin's picture order; the list must contain every picture of the product once. */
    ProductAdminResponse arrangeImages(UUID id, List<UUID> orderedIds) {
        Product product = find(id);
        Set<UUID> current = product.getImages().stream().map(ProductImage::getId).collect(Collectors.toSet());
        if (orderedIds.size() != current.size() || !new HashSet<>(orderedIds).equals(current)) {
            throw new ConflictException("The pictures have changed since the page was loaded. Reload the page and try again.");
        }
        product.arrangeImages(orderedIds);
        return ProductAdminResponse.from(product);
    }

    StockMovementResponse recordStockMovement(UUID id, StockMovementRequest request) {
        Product product = find(id);
        if (!request.type().isRecordedByAdmin()) {
            throw new InvalidFieldException("type", "Sales and returns are recorded by orders. Choose another reason.");
        }
        if (request.type() != StockMovementType.ADJUSTMENT && request.quantity() < 1) {
            throw new InvalidFieldException("quantity", "Enter at least 1.");
        }
        UUID actorId = signedInAdmin();
        StockMovement movement = stockLedger.recordByAdmin(product.standardOption().getId(), request.type(),
                request.quantity(), isBlank(request.reason()) ? null : request.reason().trim(), actorId);
        log.info("Stock of product {} changed by {} ({}), now {}", id, movement.getQuantity(), movement.getType(),
                movement.getStockAfter());
        return StockMovementResponse.from(movement, actorId == null ? null : accounts.displayNames(Set.of(actorId)).get(actorId));
    }

    @Transactional(readOnly = true)
    List<StockMovementResponse> stockHistory(UUID id) {
        Product product = find(id);
        List<StockMovement> lines = stockMovements.findByOptionIdOrderByCreatedAtDesc(
                product.standardOption().getId(), Limit.of(STOCK_HISTORY_LINES));
        Map<UUID, String> names = accounts.displayNames(lines.stream()
                .map(StockMovement::getActorId).filter(Objects::nonNull).collect(Collectors.toSet()));
        return lines.stream()
                .map(line -> StockMovementResponse.from(line, line.getActorId() == null ? null : names.get(line.getActorId())))
                .toList();
    }

    private Product find(UUID id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException("This product no longer exists."));
    }

    private UUID signedInAdmin() {
        return accounts.signedInAccountId().orElse(null);
    }

    private static void checkPrices(ProductRequest request) {
        if (request.compareAtPrice() != null && request.compareAtPrice().compareTo(request.price()) <= 0) {
            throw new InvalidFieldException("compareAtPrice",
                    "The \"was\" price must be higher than the price. Leave it empty when there is no offer.");
        }
    }

    private void checkCategoriesAndOccasions(ProductRequest request) {
        Set<UUID> knownCategories = categories.all().stream().map(Category::getId).collect(Collectors.toSet());
        if (!knownCategories.containsAll(request.categoryIds())) {
            throw new InvalidFieldException("categoryIds", "A chosen category no longer exists. Reload the page and choose again.");
        }
        Set<UUID> knownOccasions = occasions.all().stream().map(Occasion::getId).collect(Collectors.toSet());
        if (!knownOccasions.containsAll(request.occasionIds())) {
            throw new InvalidFieldException("occasionIds", "A chosen occasion no longer exists. Reload the page and choose again.");
        }
    }

    private String requestedSku(String sku, UUID productId) {
        String trimmed = sku.trim();
        boolean taken = productId == null ? products.existsBySku(trimmed) : products.existsBySkuOnOtherProduct(trimmed, productId);
        if (taken) {
            throw new InvalidFieldException("sku", "Another product already uses this SKU.");
        }
        return trimmed;
    }

    /** "assorted-praline-box" becomes "ASSORTED-PRALINE-BOX", or "ASSORTED-PRALINE-BOX-2" when that is taken. */
    private String generateSku(String slug) {
        String base = slug.toUpperCase(Locale.ROOT);
        if (base.length() > MAX_GENERATED_SKU_LENGTH) {
            base = base.substring(0, MAX_GENERATED_SKU_LENGTH);
        }
        while (base.endsWith("-")) {
            base = base.substring(0, base.length() - 1);
        }
        String candidate = base;
        for (int suffix = 2; products.existsBySku(candidate); suffix++) {
            candidate = base + "-" + suffix;
        }
        return candidate;
    }

    private static String usableSlug(ProductRequest request) {
        String slug = Slugs.chooseSlug(request.slug(), request.name());
        if (slug.isEmpty()) {
            throw new InvalidFieldException("slug", "Enter a web address using letters or numbers.");
        }
        return slug;
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private static ConflictException slugTaken(String slug) {
        return new ConflictException("Another product already uses the web address \"" + slug + "\".");
    }
}
