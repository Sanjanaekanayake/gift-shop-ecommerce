package giftshop.catalog.occasion;

import giftshop.common.web.NotFoundException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Visible occasions for the shop ("Shop by occasion" and the occasion pages). */
@RestController
@RequestMapping("/api/v1/occasions")
@Transactional(readOnly = true)
class OccasionController {

    private final OccasionRepository occasions;

    OccasionController(OccasionRepository occasions) {
        this.occasions = occasions;
    }

    @GetMapping
    List<OccasionResponse> list() {
        return occasions.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream().map(OccasionResponse::from).toList();
    }

    @GetMapping("/{slug}")
    OccasionResponse get(@PathVariable String slug) {
        return occasions.findBySlugAndActiveTrue(slug)
                .map(OccasionResponse::from)
                .orElseThrow(() -> new NotFoundException("Occasion not found."));
    }
}
