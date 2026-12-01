package giftshop.catalog.category;

import giftshop.catalog.Slugs;
import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidRequestException;
import giftshop.common.web.NotFoundException;
import giftshop.media.ImageUploads;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Admin changes to categories: create, edit, arrange, picture and delete. */
@Service
@Transactional
class CategoryAdministration {

    private static final Logger log = LoggerFactory.getLogger(CategoryAdministration.class);
    private static final String IMAGE_FOLDER = "categories";

    private final CategoryRepository categories;
    private final ImageUploads imageUploads;

    CategoryAdministration(CategoryRepository categories, ImageUploads imageUploads) {
        this.categories = categories;
        this.imageUploads = imageUploads;
    }

    @Transactional(readOnly = true)
    List<Category> listAll() {
        return categories.findAllByOrderByDisplayOrderAscNameAsc();
    }

    @Transactional(readOnly = true)
    Category get(UUID id) {
        return categories.findById(id).orElseThrow(() -> new NotFoundException("This category no longer exists."));
    }

    Category create(CategoryRequest request) {
        String slug = usableSlug(request);
        if (categories.existsBySlug(slug)) {
            throw slugTaken(slug);
        }
        Category category = categories.save(Category.create(request, slug, categories.findHighestDisplayOrder() + 1));
        log.info("Created category {} ({})", category.getId(), slug);
        return category;
    }

    Category update(UUID id, CategoryRequest request) {
        Category category = get(id);
        String slug = usableSlug(request);
        if (categories.existsBySlugAndIdNot(slug, id)) {
            throw slugTaken(slug);
        }
        category.applyDetails(request, slug);
        log.info("Updated category {}", id);
        return category;
    }

    void delete(UUID id) {
        Category category = get(id);
        if (categories.isInUse(id)) {
            throw new ConflictException("This category still has products. Hide it instead, or move its products first.");
        }
        categories.delete(category);
        imageUploads.deleteAfterCommit(category.getImageKey());
        log.info("Deleted category {} ({})", id, category.getSlug());
    }

    /** Applies the admin's drag-and-drop order. The list must contain every category exactly once. */
    void arrange(List<UUID> orderedIds) {
        Map<UUID, Category> byId = categories.findAll().stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
        if (orderedIds.size() != byId.size() || !new HashSet<>(orderedIds).equals(byId.keySet())) {
            throw new ConflictException("The category list has changed since it was loaded. Reload the page and try again.");
        }
        for (int position = 0; position < orderedIds.size(); position++) {
            byId.get(orderedIds.get(position)).moveTo(position);
        }
    }

    Category replaceImage(UUID id, MultipartFile upload) {
        Category category = get(id);
        String newKey = imageUploads.store(upload, IMAGE_FOLDER);
        imageUploads.deleteAfterCommit(category.replaceImage(newKey));
        log.info("Changed image of category {}", id);
        return category;
    }

    Category removeImage(UUID id) {
        Category category = get(id);
        imageUploads.deleteAfterCommit(category.replaceImage(null));
        return category;
    }

    private static String usableSlug(CategoryRequest request) {
        String slug = Slugs.chooseSlug(request.slug(), request.name());
        if (slug.isEmpty()) {
            throw new InvalidRequestException("Enter a web address using letters or numbers.");
        }
        return slug;
    }

    private static ConflictException slugTaken(String slug) {
        return new ConflictException("Another category already uses the web address \"" + slug + "\".");
    }
}
