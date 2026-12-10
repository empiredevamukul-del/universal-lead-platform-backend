package com.universalleads.modules.identity.api;

import com.universalleads.modules.identity.api.dto.InvitationResponse;
import com.universalleads.modules.identity.api.dto.InviteMemberRequest;
import com.universalleads.modules.identity.api.dto.MemberResponse;
import com.universalleads.modules.identity.api.dto.UpdateAvailabilityRequest;
import com.universalleads.modules.identity.api.dto.UpdateMemberRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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

@Tag(name = "Team", description = "Workspace membership and roles in the active workspace.")
@RestController
@RequestMapping("/api/v1/members")
@SecurityRequirement(name = "sessionCookie")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @Operation(summary = "List active members of the active workspace.")
    @GetMapping
    public List<MemberResponse> list() {
        return memberService.listMembers();
    }

    @Operation(summary = "Invite a registered user to the active workspace.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationResponse invite(@Valid @RequestBody InviteMemberRequest request) {
        return memberService.invite(request);
    }

    @Operation(summary = "Update your own on-leave / checked-in availability for round-robin eligibility.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/me/availability")
    public MemberResponse updateOwnAvailability(@Valid @RequestBody UpdateAvailabilityRequest request) {
        return memberService.updateOwnAvailability(request);
    }

    @Operation(summary = "Change a member's role or deactivate them. Owner transfer is not supported yet.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{membershipId}")
    public MemberResponse update(@PathVariable UUID membershipId,
                                 @Valid @RequestBody UpdateMemberRequest request) {
        return memberService.update(membershipId, request);
    }
}
