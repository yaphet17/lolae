# Demo walkthrough

An end-to-end walkthrough of Lolae against the **deployed** system, using the sample transcripts in
[docs/demo/](demo/) - Acme Corp (two calls) and Globex Inc (one call). It exercises the full story:
zero-touch ingestion, memory/deltas, dedup, CRM proposals, proactive prep, and cross-prospect signals.

Have these open: the Lolae UI, Slack (the briefings channel), Jira, HubSpot, the Cloud Run service page,
and Cloud Logging. Set `LOLAE_URL=https://api.lolae.yafetberhanu.com` first.

## 1 · Call #1 - ingestion → the fleet acts

Preferred: end a short Google Meet call and watch the transcript event flow in with **zero touch** (the
Settings page shows the Meet connection `ACTIVE`).

Fallback - POST the Acme discovery transcript to the webhook:

```bash
curl -sS -XPOST "$LOLAE_URL/v1/transcripts" \
  -H "Authorization: Bearer $LOLAE_WEBHOOK_TOKEN" \
  -H 'Content-Type: application/json' \
  --data "$(jq -Rs '{content: .}' docs/demo/prospect-a-call-1-discovery.txt)"
# → 202 {"runId":"..."}
```

In **Slack**, the briefing appears - Acme Corp profile created, research **with sources**, and Jira
tickets created for the SSO/security and SOC 2 asks (switch to Jira to show them). If HubSpot is
connected, a **CRM proposal** lands in the review queue (`/crm-review`) - nothing is written yet.

## 2 · Call #2 - deltas + dedup

Upload the Acme follow-up (`docs/demo/prospect-a-call-2-followup.txt`) via the UI, or the same webhook
call. The Slack briefing now shows **deltas** vs. call #1:

- *"security objection was not raised - likely resolved"*, pricing still open, and the **stage progresses**;
- a re-raised ask **comments on the existing ticket** instead of creating a duplicate (show the Jira
  comment, not a second ticket).

This is the proof that Lolae has memory and grooms rather than spams.

## 3 · CRM review - confirm before write

Open `/crm-review`: the resolved HubSpot contact/company, a per-change diff (the merged "Lolae Summary",
empty-field fills, an advance-only lifecycle stage, and any rep tasks). Approve selected changes and
show them land in HubSpot. **Nothing was written to the CRM until this approval.**

## 4 · Proactive - prep brief + cross-prospect signal

Ingest the Globex discovery (`docs/demo/prospect-b-call-1-discovery.txt`) - it also asks for SSO. Then
trigger the prep tick (Cloud Scheduler "Run now"). Slack shows a **prep brief** and a **cross-prospect
signal** - the same ask surfacing across Acme and Globex. Nobody asked it to - it noticed.

> The signal posts once the distinct-prospect count reaches `lolae.prep.signal-threshold` (default 3).
> With only the two sample prospects, set `LOLAE_SIGNAL_THRESHOLD=2`, or ingest a third SSO-asking prospect first.

## 5 · Proof it's running on Google Cloud

- **Cloud Run** service pages (`lolae-api` and `lolae-ui`, region us-central1) - deployed and serving.
- **Cloud Logging** - filter `jsonPayload.run="<run-id>"` for the **agent reasoning chain** of one run:
  `agent=analyst step=succeeded` → researcher → memory → backlog → briefing, each with timing.
- **Vertex AI** usage, **Pub/Sub** topics, **Cloud SQL** rows, **HubSpot** record updates.
- Close on the architecture diagram ([ARCHITECTURE.md](ARCHITECTURE.md)).

## Resilience B-roll (optional)

With Jira credentials removed, the run still completes and the Slack briefing carries a **"What could
not be done - Backlog step was skipped"** note (NFR-3). This is covered end-to-end by
`FailurePathAuditTest`.
