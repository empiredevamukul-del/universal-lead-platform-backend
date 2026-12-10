package com.universalleads.modules.identity.api;

import com.universalleads.modules.identity.api.dto.AcceptInvitationRequest;
import com.universalleads.modules.identity.api.dto.InvitationPreviewResponse;
import com.universalleads.modules.identity.api.dto.InvitationResponse;
import com.universalleads.modules.identity.api.dto.InviteMemberRequest;
import com.universalleads.modules.identity.api.dto.MemberResponse;
import com.universalleads.modules.identity.api.dto.UpdateAvailabilityRequest;
import com.universalleads.modules.identity.api.dto.UpdateMemberRequest;

import java.util.List;
import java.util.UUID;

public interface MemberService {

    List<MemberResponse> listMembers();

    InvitationResponse invite(InviteMemberRequest request);

    MemberResponse update(UUID membershipId, UpdateMemberRequest request);

    InvitationPreviewResponse previewInvitation(String token);

    MemberResponse acceptInvitation(AcceptInvitationRequest request);

    MemberResponse acceptInvitation(String token);

    MemberResponse updateOwnAvailability(UpdateAvailabilityRequest request);
}
