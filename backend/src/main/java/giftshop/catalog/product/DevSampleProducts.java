package giftshop.catalog.product;

import giftshop.catalog.category.Category;
import giftshop.catalog.category.CategoryDirectory;
import giftshop.catalog.occasion.Occasion;
import giftshop.catalog.occasion.OccasionDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Local development only (profile "dev"): when there are no products yet, adds the eight products from
 * the shop prototype as drafts, so the admin has something to publish. Never runs in production.
 */
@Component
@Profile("dev")
class DevSampleProducts implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevSampleProducts.class);

    private record Sample(String name, String shortDescription, String tagLabel, String price, String wasPrice,
            boolean featured, boolean perishable, int stock, List<String> categorySlugs, List<String> occasionSlugs) {
    }

    private static final List<Sample> SAMPLES = List.of(
            new Sample("Assorted Praline Box", "Hand-finished pralines in a keepsake box", "Bestseller", "2450.00", null,
                    true, true, 12, List.of("chocolates", "gift-boxes"), List.of("birthday", "thank-you")),
            new Sample("Blush Ribbon Gift Box", "A soft pink box of little treats, tied with ribbon", "Lovely gift", "3250.00", null,
                    true, false, 8, List.of("gift-boxes"), List.of("birthday", "anniversary", "just-because")),
            new Sample("Classic Honey Teddy", "A huggable honey-coloured bear", null, "2990.00", null,
                    true, false, 10, List.of("teddy-bears"), List.of("valentines", "just-because")),
            new Sample("Chocolate Lovers Hamper", "Chocolates, cookies and treats in a woven basket", "Special pick", "5900.00", "6500.00",
                    true, true, 4, List.of("gift-hampers", "chocolates"), List.of("anniversary", "congratulations")),
            new Sample("Chocolate Truffle Selection", "Twelve smooth truffles in three flavours", null, "1850.00", null,
                    false, true, 20, List.of("chocolates"), List.of("thank-you")),
            new Sample("Birthday Surprise Box", "Treats, a card and confetti for the big day", null, "4250.00", null,
                    false, false, 6, List.of("gift-boxes"), List.of("birthday")),
            new Sample("Little Cream Teddy", "A small cream bear that fits in any gift box", null, "1950.00", null,
                    false, false, 15, List.of("teddy-bears"), List.of("just-because")),
            new Sample("Sweet Treats Bundle", "Lollipops, gummies and fudge for sharing", "Everyday treat", "1250.00", null,
                    false, false, 25, List.of("sweet-treats"), List.of("thank-you", "congratulations")));

    private final ProductRepository products;
    private final ProductAdministration administration;
    private final CategoryDirectory categories;
    private final OccasionDirectory occasions;

    DevSampleProducts(ProductRepository products, ProductAdministration administration, CategoryDirectory categories,
            OccasionDirectory occasions) {
        this.products = products;
        this.administration = administration;
        this.categories = categories;
        this.occasions = occasions;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (products.count() > 0) {
            return;
        }
        for (Sample sample : SAMPLES) {
            administration.create(new ProductRequest(sample.name(), "", sample.shortDescription(), null, null,
                    sample.tagLabel(), ProductStatus.DRAFT, sample.featured(), true, sample.perishable(),
                    new BigDecimal(sample.price()), sample.wasPrice() == null ? null : new BigDecimal(sample.wasPrice()),
                    "", null, 3, sample.stock(), categoryIds(sample.categorySlugs()), occasionIds(sample.occasionSlugs())));
        }
        log.info("Added {} sample products as drafts (dev profile). Publish them in the admin to see them in the shop.",
                SAMPLES.size());
    }

    private List<UUID> categoryIds(List<String> slugs) {
        return slugs.stream().map(categories::findBySlug).flatMap(Optional::stream).map(Category::getId).toList();
    }

    private List<UUID> occasionIds(List<String> slugs) {
        return slugs.stream().map(occasions::findBySlug).flatMap(Optional::stream).map(Occasion::getId).toList();
    }
}
