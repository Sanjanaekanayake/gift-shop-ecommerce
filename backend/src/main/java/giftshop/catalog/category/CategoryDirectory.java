package giftshop.catalog.category;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/** Read-only category lookups for the rest of the catalogue (products show and filter by category). */
@Service
@Transactional(readOnly = true)
public class CategoryDirectory {

    private final CategoryRepository categories;

    CategoryDirectory(CategoryRepository categories) {
        this.categories = categories;
    }

    /** Every category, hidden ones included, in shop order. */
    public List<Category> all() {
        return categories.findAllByOrderByDisplayOrderAscNameAsc();
    }

    public Optional<Category> findVisible(String slug) {
        return categories.findBySlugAndActiveTrue(slug);
    }

    public Optional<Category> findBySlug(String slug) {
        return categories.findBySlug(slug);
    }
}
