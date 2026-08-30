# Demo script — the 4-minute video spine (SRS §10)

This is the shot-by-shot script for the submission video, with the exact actions to perform against the
**deployed** system. The acceptance bar (SRS §9.2) is that this scenario runs cleanly **twice in a row**.

Before filming, have these tabs open: the Lolae UI (`https://lolae.yafetberhanu.com`), Slack (the
`#lolae-briefings` channel), Jira, the Cloud Run service page, and Cloud Logging.

## 0:00 — The problem (30s)

Talk over the UI login / prospects list. The line: *every sales call spawns ~45 minutes of admin nobody
does well — CRM updates, backlog grooming, a team briefing.* Lolae does it autonomously. **The meeting
summary is the least interesting output — the actions are the product.**

The demo transcripts live in [docs/demo/](demo/) — Acme Corp (two calls) and Globex Inc (one call);
set `LOLAE_URL=https://api.lolae.yafetberhanu.com` first.

## 0:30 — Call #1: ingestion → the fleet acts (75s)

Preferred: end a short staged Google Meet call and show the transcript event flowing in with **zero
touch** (the settings page shows the Meet connection `ACTIVE`).

Fallback if Meet can't be staged live — POST the Acme discovery transcript to the webhook:

```bash
curl -sS -XPOST "$LOLAE_URL/v1/transcripts" \
  -H "Authorization: Bearer $LOLAE_WEBHOOK_TOKEN" \
  -H 'Content-Type: application/json' \
  --data "$(jq -Rs '{content: .}' docs/demo/prospect-a-call-1-discovery.txt)"
# → 202 {"runId":"..."}
```

Then cut to **Slack**: the briefing appears — Acme Corp profile created, research **with sources**, and
Jira tickets created for the SSO/security and SOC 2 asks (switch to Jira and show them).

## 1:45 — Call #2: the money shot — deltas + dedup (60s)

Upload the Acme follow-up (`docs/demo/prospect-a-call-2-followup.txt`) — UI → Upload, or the same webhook
call. The Slack briefing now shows **deltas** vs. call #1:

- *"security objection was not raised — likely resolved"*, pricing still open, and the **stage
  progresses**;
- a re-raised ask **comments on the existing ticket** instead of creating a duplicate (show the Jira
  comment, not a second ticket).

This is the proof that Lolae has memory and grooms rather than spams.

## 2:45 — Proactive: prep brief + cross-prospect signal (30s)

Ingest the Globex discovery (`docs/demo/prospect-b-call-1-discovery.txt`) — it also asks for SSO. Then
trigger the prep tick (Cloud Scheduler "Run now"). Slack shows a **prep brief** and a **cross-prospect
signal**: *"prospects now asking for SSO"* — the same ask surfacing across Acme and Globex. Nobody asked
it to — it noticed.

> The signal posts once the distinct-prospect count reaches `lolae.prep.signal-threshold` (default 3).
> With only the two demo prospects, set `LOLAE_SIGNAL_THRESHOLD=2` for the demo, or ingest a third
> SSO-asking prospect first.

## 3:15 — Proof it's really on GCP (45s)

- **Cloud Run** service page (`lolae-api`, region us-central1) — it's deployed and serving.
- **Cloud Logging** — filter `jsonPayload.run="<run-id>"` to show the **agent reasoning chain** for one
  run: `agent=analyst step=succeeded` → memory → researcher → backlog → briefing, each with timing.
- **Vertex AI** usage, **Pub/Sub** topics, **Cloud SQL** row for the prospect.
- Close on the architecture diagram ([ARCHITECTURE.md](ARCHITECTURE.md)).

---

## Failure-path B-roll (optional, if time)

Great 10-second proof of resilience (NFR-3): with Jira credentials removed, the run still completes and
the Slack briefing carries a **"What could not be done — Backlog step was skipped"** note. This behavior
is covered end-to-end by `FailurePathAuditTest`.

## Submission checklist (SRS §9.2)

| Requirement | Status | Where shown |
|---|---|---|
| Gemini 2.5+ via Vertex AI | ✅ | Vertex AI usage; `provider=vertex` |
| ≥1 Google agent framework (ADK for Java) | ✅ | orchestrator + specialist agents |
| ≥1 Google Cloud infra service | ✅ | Cloud Run, Pub/Sub, Cloud SQL, GCS, Scheduler, Secret Manager |
| Beyond standard chat loops / async background | ✅ | webhook returns 202; background pipeline; scheduled A6 |
| Demo video proof of GCP deployment | ⬜ **(record this video)** | Cloud Run + Cloud Logging traces + Vertex |
| README spin-up guide | ✅ | [README.md](../README.md) |
| Architecture diagram + write-up | ✅ | [ARCHITECTURE.md](ARCHITECTURE.md) |
| Bonus: additional Google model | ⬜ optional | (Gemma pre-classification / Veo intro) |

The engineering is submission-ready; the two open boxes are the **4-minute video** and the optional bonus
model — both require a person, not the codebase.
