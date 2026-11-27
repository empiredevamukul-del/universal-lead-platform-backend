package com.universalleads.modules.identity.api;

import com.universalleads.modules.identity.api.dto.AcceptInvitationRequest;
import com.universalleads.modules.identity.api.dto.MemberResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Invitations", description = "Accept workspace invitations while authenticated.")
@RestController
@RequestMapping("/api/v1/invitations")
@SecurityRequirement(name = "sessionCookie")
public class InvitationController {

    private final MemberService memberService;

    public InvitationController(MemberService memberService) {
        this.memberService = memberService;
    }

    @Operation(summary = "Accept an invitation token; the token must have been sent to the authenticated user's email.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/accept")
    public MemberResponse accept(@Valid @RequestBody AcceptInvitationRequest request) {
        return memberService.acceptInvitation(request);
    }
}
