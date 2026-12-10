package com.universalleads.modules.identity.api;

import com.universalleads.modules.identity.api.dto.AcceptInvitationRequest;
import com.universalleads.modules.identity.api.dto.InvitationPreviewResponse;
import com.universalleads.modules.identity.api.dto.MemberResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Invitations", description = "Preview and accept workspace invitations.")
@RestController
@RequestMapping("/api/v1/invitations")
public class InvitationController {

    private final MemberService memberService;

    public InvitationController(MemberService memberService) {
        this.memberService = memberService;
    }

    @Operation(
            summary = "Preview a pending invitation.",
            description = "Public endpoint for the invite page. The token must be unexpired and unaccepted. "
                    + "Returns the workspace, role and invited email so the page can prompt sign-in or registration."
    )
    @GetMapping("/{token}")
    public InvitationPreviewResponse preview(@PathVariable String token) {
        return memberService.previewInvitation(token);
    }

    @Operation(
            summary = "Accept an invitation using the token from the invite link.",
            description = "Requires an authenticated session whose email matches the invited email."
    )
    @SecurityRequirement(name = "sessionCookie")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{token}/accept")
    public MemberResponse accept(@PathVariable String token) {
        return memberService.acceptInvitation(token);
    }

    @Operation(
            summary = "Accept an invitation token in the request body.",
            description = "Requires an authenticated session whose email matches the invited email."
    )
    @SecurityRequirement(name = "sessionCookie")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/accept")
    public MemberResponse accept(@Valid @RequestBody AcceptInvitationRequest request) {
        return memberService.acceptInvitation(request);
    }
}
