package giftshop.catalog.occasion;

import giftshop.catalog.Slugs;
import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidRequestException;
import giftshop.common.web.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Admin changes to occasions: create, edit, arrange and delete. */
@Service
@Transactional
class OccasionAdministration {

    private static final Logger log = LoggerFactory.getLogger(OccasionAdministration.class);

    private final OccasionRepository occasions;

    OccasionAdministration(OccasionRepository occasions) {
        this.occasions = occasions;
    }

    @Transactional(readOnly = true)
    List<Occasion> listAll() {
        return occasions.findAllByOrderByDisplayOrderAscNameAsc();
    }

    @Transactional(readOnly = true)
    Occasion get(UUID id) {
        return occasions.findById(id).orElseThrow(() -> new NotFoundException("This occasion no longer exists."));
    }

    Occasion create(OccasionRequest request) {
        String slug = usableSlug(request);
        if (occasions.existsBySlug(slug)) {
            throw slugTaken(slug);
        }
        Occasion occasion = occasions.save(Occasion.create(request, slug, occasions.findHighestDisplayOrder() + 1));
        log.info("Created occasion {} ({})", occasion.getId(), slug);
        return occasion;
    }

    Occasion update(UUID id, OccasionRequest request) {
        Occasion occasion = get(id);
        String slug = usableSlug(request);
        if (occasions.existsBySlugAndIdNot(slug, id)) {
            throw slugTaken(slug);
        }
        occasion.applyDetails(request, slug);
        log.info("Updated occasion {}", id);
        return occasion;
    }

    void delete(UUID id) {
        Occasion occasion = get(id);
        if (occasions.isInUse(id)) {
            throw new ConflictException("Products are still tagged with this occasion. Hide it instead.");
        }
        occasions.delete(occasion);
        log.info("Deleted occasion {} ({})", id, occasion.getSlug());
    }

    /** Applies the admin's drag-and-drop order. The list must contain every occasion exactly once. */
    void arrange(List<UUID> orderedIds) {
        Map<UUID, Occasion> byId = occasions.findAll().stream()
                .collect(Collectors.toMap(Occasion::getId, Function.identity()));
        if (orderedIds.size() != byId.size() || !new HashSet<>(orderedIds).equals(byId.keySet())) {
            throw new ConflictException("The occasion list has changed since it was loaded. Reload the page and try again.");
        }
        for (int position = 0; position < orderedIds.size(); position++) {
            byId.get(orderedIds.get(position)).moveTo(position);
        }
    }

    private static String usableSlug(OccasionRequest request) {
        String slug = Slugs.chooseSlug(request.slug(), request.name());
        if (slug.isEmpty()) {
            throw new InvalidRequestException("Enter a web address using letters or numbers.");
        }
        return slug;
    }

    private static ConflictException slugTaken(String slug) {
        return new ConflictException("Another occasion already uses the web address \"" + slug + "\".");
    }
}
