# Demo transcripts

First-class demo assets (SRS §12). Three scripted sales-call transcripts that exercise the
memory-is-the-product story (US-2, US-5) and set up the Phase 4 cross-prospect signal (US-6):

| File | Prospect | Call | What it demonstrates |
|---|---|---|---|
| `prospect-a-call-1-discovery.txt` | Acme Corp | Discovery | SSO/security objection, pricing objection, SOC 2 commitment |
| `prospect-a-call-2-followup.txt` | Acme Corp | Follow-up | Security objection **resolved**, pricing continues, stage progresses, rollout topic is new |
| `prospect-b-call-1-discovery.txt` | Globex Inc | Discovery | SSO + **audit-log** signal that overlaps Acme (feeds the Phase 4 cross-prospect signal) |

Feed one to the running API (`POST /v1/transcripts`, FR-1.4) with the webhook bearer token:

```bash
curl -sS -XPOST "$LOLAE_URL/v1/transcripts" \
  -H "Authorization: Bearer $LOLAE_WEBHOOK_TOKEN" \
  -H "Content-Type: application/json" \
  --data "$(jq -Rs '{content: .}' docs/demo/prospect-a-call-1-discovery.txt)"
```

Then read the run back with `GET /v1/runs/{id}` to see the analysis-derived profile and the deltas.
Against the real pipeline set `LOLAE_AI_PROVIDER=vertex`; the automated tests drive the same flow on
canned fixtures (`AnalystMemoryPipelineTest`), so no network is needed to prove the behavior.
