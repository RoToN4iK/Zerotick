package me.roton.zerotick.lot.catalog;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import me.roton.zerotick.common.web.PageResponse;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@SecurityRequirements
public class CatalogController {
    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/api/lots")
    PageResponse<LotCard> search(@Valid @ParameterObject LotFilter filter) {
        return PageResponse.from(catalogService.search(filter).map(LotCard::from));
    }

    @GetMapping("/api/lots/{id}")
    LotDetails get(@PathVariable Long id) {
        return catalogService.get(id);
    }

    @GetMapping("/api/lots/makes")
    List<String> makes() {
        return catalogService.makes();
    }
}
