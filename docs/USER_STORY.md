# Lolae - User Story

> **Purpose of this file:** the north-star goal for agents implementing Lolae. Every feature built must serve a step in this story. If an implementation decision doesn't map to a numbered story below, it's out of scope. Detailed requirements live in `SRS.md`; this file defines *what the user experiences*.

## Persona

**John** - account executive at a B2B SaaS company. Runs 4–5 sales calls a day on Google Meet. Lives in Slack and Jira. Hates post-call admin (CRM updates, ticket filing, notes) and mostly doesn't do it. He should **never need to learn a new tool**: Lolae's outputs arrive in Slack and Jira; the web app is only for setup, transcript fallback, and audit.

## The story

### US-1 · One-time setup (~10 min, once)
John signs up (Google or email+password with verification), connects his integrations in the Lolae web app, then rarely returns to settings:

1. **Google Meet** - OAuth consent; Lolae subscribes to his meeting events (transcript-generated) and auto-renews the subscription.
2. **Jira** - API token + target project for feature-request tickets.
3. **Slack** - bot token + channel selection (e.g. `#sales-intel`).
4. **HubSpot** *(optional)* - Private App token so meetings keep the CRM record current.

Each customer connects their own tools; credentials are encrypted at rest and their meetings drive their own workspace.

*Done when:* the integrations show "connected" and processed meetings post to his Slack.

### US-2 · First call with a prospect - zero-touch pipeline
John holds a Meet call with a new prospect (Meskel Analytics) and simply hangs up. Within ~15 min of the transcript being ready, **without any action from John**:

- Lolae receives the Meet event, fetches meeting details + transcript, and runs the agent pipeline.
- A **prospect profile** is created: firmographics from **search-grounded research with cited source URLs**, contacts, topics, objections, commitments, deal-health.
- **Feature requests** are extracted with verbatim quotes. For each: search Jira first → if a similar ticket exists, **comment on it** ("also requested by Meskel Analytics on {date}: '{quote}'") ; only if not, **create** a ticket with problem, quote, prospect context.
- A **Slack briefing** posts to the channel: prospect header + deal health, what happened, research highlights (linked), action items with owners, Jira tickets created/updated (linked), recommended next steps. Skimmable in 30 seconds.

*Done when:* John reads the Slack post on his phone and has nothing left to file manually; every claim traces to a transcript quote.

### US-3 · Unrecognized call - the only human touchpoint
A Meet call can't be matched to a prospect (unknown attendee domain). Lolae **does not guess**: the run is held as `pending-mapping` in the web app. John picks "new prospect" or matches an existing one in one click; the pipeline resumes.

*Done when:* this is the only scenario in the entire product where Lolae waits on a human.

### US-4 · Pre-call prep - Lolae acts first
The morning of a scheduled follow-up, Lolae proactively posts a **prep brief** to Slack before John asks: relationship summary, open action items, unresolved objections, **commitments ledger** (kept ✓ / still open - "sample data never arrived, worth chasing"), suggested talking points.

*Done when:* John can skim it in the elevator and walk into the call fully briefed.

### US-5 · Follow-up call - memory is the product
After call #2 with the same prospect, the briefing leads with **deltas against the full relationship history**, not a standalone summary:

- Objections raised vs. dropped ("pricing objection from call #1 was not raised - likely resolved"), new objections flagged.
- Recurring feature asks **update the existing ticket** (second comment on PROD-214) - never a duplicate.
- Commitments kept/broken since last call; deal-health trend; next-step recommendation.

*Done when:* the call-2 briefing is visibly reasoning over both calls, and Jira contains zero duplicate tickets.

### US-6 · Cross-prospect signals - the team payoff
When a feature ask recurs across ≥3 prospects, Lolae posts a **signal** to Slack: "SSO requested by 3 of last 5 prospects (…) - see PROD-187", linking prospects and ticket. John's PM, who attends no sales calls, sees a demand-ranked backlog with receipts.

*Done when:* the signal appears automatically with correct counts and links.

### US-7 · Fallback ingestion & audit
- Transcripts can also arrive via **web upload** (paste/.txt/.vtt + prospect field) or **authenticated webhook** `POST /v1/transcripts` - same pipeline, same outputs.
- The web app shows prospects, engagement timelines, and per-run logs linking to the actual Jira issues and Slack messages (proof of what the agents did).
- Duplicate transcripts are detected and not reprocessed; `DRY_RUN` config makes actions log-only.

### US-8 · CRM stays current - with a human in the loop
When John has HubSpot connected, each processed meeting produces a **proposed** CRM update in the web app's review queue: a merged "Lolae Summary" on the contact, empty fields filled from the transcript, an advance-only lifecycle-stage change, and rep tasks. John approves per change in one place; only approved changes are written. Lolae never silently mutates the CRM.

*Done when:* the CRM reflects what the meeting revealed, and every write passed John's approval.

## Invariants (hold in every story)

1. **Actions over text** - the summary is the least important output; updated Jira, Slack, and profile state are the product.
2. **Never duplicate, never guess** - dedup before create; hold for mapping instead of guessing a prospect; research must be search-grounded and sourced.
3. **Traceable** - every extracted item carries a verbatim transcript quote; every side effect is recorded in the run's action ledger.
4. **Async & resilient** - ingestion returns immediately; one failing integration skips-and-logs, never aborts a run; redelivery never double-posts.
5. **Decoupled** - business logic touches only the `MeetingSource` / `TicketTracker` / `TeamMessenger` / `LanguageModel` ports (SRS DC-2); Jira/Slack/Meet/Vertex are swappable adapters.

## Demo mapping (what judges must see)

US-2 (call 1) → US-5 (call 2 deltas + ticket comment) → US-4 (prep brief) → US-6 (signal) → US-7 (run log + Cloud Run/Logging proof).
