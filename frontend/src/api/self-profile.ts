import request from '@/utils/http'

/** 本人认领 · 专题 v0.1 · OpenAPI §3.1 */

export function fetchSelfProfile(genealogyId: number) {
  return request.get<Api.SelfProfile.Profile>({
    url: `/api/genealogy/${genealogyId}/self-profile`
  })
}

export function fetchSelfProfileCandidates(genealogyId: number, keyword: string) {
  return request.get<Api.SelfProfile.Candidate[]>({
    url: `/api/genealogy/${genealogyId}/self-profile/candidates`,
    params: { keyword }
  })
}

export function submitSelfClaim(genealogyId: number, personId: number, note?: string) {
  return request.post<Api.SelfProfile.ClaimItem>({
    url: `/api/genealogy/${genealogyId}/self-profile/claims`,
    params: { personId, note }
  })
}

export function unbindSelfProfile(genealogyId: number) {
  return request.post<void>({
    url: `/api/genealogy/${genealogyId}/self-profile/unbind`
  })
}

export function saveSelfProfile(genealogyId: number, params: Api.SelfProfile.UpdateParams) {
  return request.put<Api.SelfProfile.SaveResult>({
    url: `/api/genealogy/${genealogyId}/self-profile`,
    params
  })
}

export function fetchPendingClaims(genealogyId: number) {
  return request.get<Api.SelfProfile.ClaimItem[]>({
    url: `/api/genealogy/${genealogyId}/self-profile/claims`
  })
}

export function approveSelfClaim(genealogyId: number, claimId: number) {
  return request.post<void>({
    url: `/api/genealogy/${genealogyId}/self-profile/claims/${claimId}/approve`
  })
}

export function rejectSelfClaim(genealogyId: number, claimId: number) {
  return request.post<void>({
    url: `/api/genealogy/${genealogyId}/self-profile/claims/${claimId}/reject`
  })
}

export function fetchPendingChanges(genealogyId: number) {
  return request.get<Api.SelfProfile.ChangeItem[]>({
    url: `/api/genealogy/${genealogyId}/self-profile/changes`
  })
}

export function approveSelfChange(genealogyId: number, changeId: number) {
  return request.post<void>({
    url: `/api/genealogy/${genealogyId}/self-profile/changes/${changeId}/approve`
  })
}

export function rejectSelfChange(genealogyId: number, changeId: number) {
  return request.post<void>({
    url: `/api/genealogy/${genealogyId}/self-profile/changes/${changeId}/reject`
  })
}
