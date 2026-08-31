// Domain types mirroring the api's response models (io.lolae.api.*). Kept in sync with the backend
// DTOs by hand — the UI is read-mostly, so these track the read/upload endpoints only.

export type RunStatus = 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED' | 'PENDING_MAPPING'
export type RunSource = 'WEBHOOK' | 'UPLOAD' | 'MEET'
export type ActionStatus = 'SUCCEEDED' | 'SKIPPED' | 'FAILED'
export type PipelineAgent = 'ORCHESTRATOR' | 'ANALYST' | 'RESEARCHER' | 'MEMORY' | 'BACKLOG' | 'BRIEFING' | 'PREP' | 'CRM'
export type ActionType = 'AGENT_STEP' | 'JIRA_CREATE' | 'JIRA_UPDATE' | 'SLACK_POST' | 'PROFILE_WRITE' | 'CRM_SYNC'
export type ObjectionStatus = 'OPEN' | 'RESOLVED'
export type CommitmentStatus = 'OPEN' | 'KEPT' | 'BROKEN'

export interface ProspectSummary {
  id: string
  name: string
  slug: string
  stage: string | null
  dealHealth: string | null
  updatedAt: string
}

export interface ContactView {
  name: string | null
  role: string | null
}

export interface FeatureInterestView {
  label: string
  quote: string | null
}

export interface ObjectionView {
  type: string
  quote: string
  status: ObjectionStatus
}

export interface CommitmentView {
  madeBy: string
  text: string
  dueHint: string | null
  status: CommitmentStatus
}

export interface RunSummary {
  id: string
  status: RunStatus
  source: RunSource
  prospectId: string | null
  occurredAt: string | null
  createdAt: string
}

export interface ProspectDetail {
  id: string
  name: string
  slug: string
  stage: string | null
  dealHealth: string | null
  researchHighlights: string | null
  researchSources: string[]
  topics: string[]
  contacts: ContactView[]
  featureInterests: FeatureInterestView[]
  objections: ObjectionView[]
  commitments: CommitmentView[]
  runs: RunSummary[]
  createdAt: string
  updatedAt: string
}

export interface ActionView {
  agent: PipelineAgent
  type: ActionType
  status: ActionStatus
  ref: string | null
  url: string | null
  simulated: boolean
  at: string
}

export interface RunDetail {
  id: string
  status: RunStatus
  source: RunSource
  prospectId: string | null
  occurredAt: string | null
  createdAt: string
  updatedAt: string
  actions: ActionView[]
}

export interface UploadAttendee {
  name?: string
  email?: string
}

export interface UploadRequest {
  content: string
  occurredAt?: string
  attendees?: UploadAttendee[]
}

export interface AcceptedResponse {
  runId: string
}

export interface PrepSummary {
  briefs: number
  signals: number
}

export interface PendingMapping {
  runId: string
  conferenceId: string | null
  occurredAt: string | null
  createdAt: string
  attendeeDomains: string[]
  attendeeEmails: string[]
}

export interface ResolveMappingRequest {
  prospectId?: string
  newProspectName?: string
}

export interface ResolveMappingResponse {
  runId: string
  prospectId: string
  status: RunStatus
}

export interface MeetConnectionStatus {
  connected: boolean
  email: string | null
  status: 'ACTIVE' | 'DEGRADED' | 'REVOKED' | null
}

export interface MeetConnectResponse {
  authorizeUrl: string
}

export interface JiraStatus {
  connected: boolean
  baseUrl: string | null
  email: string | null
  projectKey: string | null
}

export interface JiraConnectionRequest {
  baseUrl: string
  email: string
  apiToken: string
  projectKey: string
  defaultIssueType?: string
}

export interface SlackStatus {
  connected: boolean
  defaultChannel: string | null
}

export interface SlackConnectionRequest {
  botToken: string
  defaultChannel: string
}

export interface HubSpotStatus {
  connected: boolean
  summaryProperty: string
}

export interface HubSpotConnectionRequest {
  accessToken: string
}

export type CrmChangeKind = 'SUMMARY_ADD' | 'SUMMARY_UPDATE' | 'FIELD_FILL'
export type CrmObjectType = 'CONTACT' | 'COMPANY'
export type MatchedBy = 'EMAIL' | 'COMPANY_DOMAIN' | 'COMPANY_NAME'

export interface CrmChangeView {
  key: string
  label: string
  kind: CrmChangeKind
  currentValue: string | null
  proposedValue: string | null
}

export interface CrmProposal {
  id: string
  runId: string
  prospectId: string | null
  objectType: CrmObjectType
  resolvedObjectLabel: string | null
  contactEmail: string | null
  matchedBy: MatchedBy
  status: 'PROPOSED' | 'APPLIED' | 'REJECTED'
  changes: CrmChangeView[]
  createdAt: string
}

export interface ApplyProposalRequest {
  keys: string[]
}
