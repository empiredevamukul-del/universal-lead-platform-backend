package com.universalleads.modules.visitingcards.api;

import com.universalleads.modules.visitingcards.api.dto.VisitingCardDtos.ToggleActiveRequest;
import com.universalleads.modules.visitingcards.api.dto.VisitingCardDtos.UpsertVisitingCardRequest;
import com.universalleads.modules.visitingcards.api.dto.VisitingCardDtos.VisitingCardResponse;
import com.universalleads.modules.visitingcards.application.VisitingCardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Visiting Cards", description = "Digital visiting cards with public share links.")
@RestController
@RequestMapping("/api/v1")
public class VisitingCardController {

    private final VisitingCardService visitingCardService;

    public VisitingCardController(VisitingCardService visitingCardService) {
        this.visitingCardService = visitingCardService;
    }

    @Operation(summary = "List visiting cards in the active workspace.")
    @SecurityRequirement(name = "sessionCookie")
    @GetMapping("/visiting-cards")
    public List<VisitingCardResponse> list() {
        return visitingCardService.list();
    }

    @Operation(summary = "Create a visiting card.")
    @SecurityRequirement(name = "sessionCookie")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/visiting-cards")
    @ResponseStatus(HttpStatus.CREATED)
    public VisitingCardResponse create(@Valid @RequestBody UpsertVisitingCardRequest request) {
        return visitingCardService.create(request);
    }

    @Operation(summary = "Edit a visiting card.")
    @SecurityRequirement(name = "sessionCookie")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/visiting-cards/{cardId}")
    public VisitingCardResponse update(@PathVariable UUID cardId,
                                       @Valid @RequestBody UpsertVisitingCardRequest request) {
        return visitingCardService.update(cardId, request);
    }

    @Operation(summary = "Activate/deactivate a card (public link follows this).")
    @SecurityRequirement(name = "sessionCookie")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/visiting-cards/{cardId}/active")
    public VisitingCardResponse setActive(@PathVariable UUID cardId,
                                          @Valid @RequestBody ToggleActiveRequest request) {
        return visitingCardService.setActive(cardId, request.active());
    }

    @Operation(summary = "Delete a visiting card.")
    @SecurityRequirement(name = "sessionCookie")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/visiting-cards/{cardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID cardId) {
        visitingCardService.delete(cardId);
    }

    @Operation(summary = "Public card by slug (no login; active cards only).")
    @GetMapping("/public-cards/{slug}")
    public VisitingCardResponse getPublic(@PathVariable String slug) {
        return visitingCardService.getPublicBySlug(slug);
    }
}
