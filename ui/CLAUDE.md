# Project

Lolae UI — the read-mostly web app for the Lolae agent fleet: transcript upload,
prospect list/detail with engagement timelines, run logs (proof of what the agents did),
pending-mapping resolution, and integrations setup. Requirements live in
`../docs/SRS.md` (FR-7), the north star in `../docs/USER_STORY.md`, and build order in
`../docs/IMPLEMENTATION_PLAN.md`. The UI is deliberately minimal: Slack and Jira are the
product's primary surfaces; no CRM editing features.

# Tech Stack

- Nuxt 4 with TypeScript and ESM (`nuxt.config.ts`, `tsconfig.json`)
- Vue 3 and Vue Router
- Pinia for client-side state management (`@pinia/nuxt`)
- Tailwind CSS for styling (`@nuxtjs/tailwindcss`)
- Axios for API communication, wired up in `app/plugins/axios.ts`
- Firebase JS SDK for Google Identity Platform auth (sign-in, ID tokens)
- ESLint via `@nuxt/eslint`; VueUse via `@vueuse/nuxt`

# Build and Test commands

- `npm run dev` to start the local development server (runs on port 3000)
- `npm run build` for a production build
- `npm run preview` to preview the production build locally
- `npm run lint` / `npm run typecheck` before opening a PR

# Project layout

- `app`: main application code
  - `app/pages`: file-based routes (upload, prospects, runs, pending-mapping, settings)
  - `app/components`: reusable UI components, grouped by domain
  - `app/stores`: Pinia stores (`auth`, plus feature stores as they appear)
  - `app/services`: frontend API services (`*-service.ts`), one per backend feature area
  - `app/plugins`: Nuxt plugins (`axios` for the HTTP client, `services` to provide services, Firebase auth init)
  - `app/type`: TypeScript request/response and domain types mirroring the API's OpenAPI models
  - `app/utils`: shared helpers such as `api-wrapper`
  - `app/composables`: reusable composition functions
  - `app/layouts` and `app/middleware`: layouts and route guards (`authenticated`)
- `public`: static assets served directly by Nuxt
- `local`: validation screenshots and other local reference artifacts (gitignored)

# High-level architecture

API requests go through the Axios instance in `app/plugins/axios.ts`, which:
- reads the base URL from `runtimeConfig.public.API_BASE_URL` (defaults to the local `api` backend in development)
- attaches the current Google Identity Platform ID token as a Bearer header on each request (from the Firebase JS SDK's current user — refresh via `getIdToken()`, do not cache tokens in `localStorage`)
- redirects to the login page on a `401` response

Auth uses Google Identity Platform via the Firebase JS SDK — see the POC at
`~/IdeaProjects/Personal/gip/nuxt-gip` for the sign-in/MFA component pattern. The `auth`
Pinia store owns the Firebase user/session state; route protection is enforced by the
`authenticated` middleware.

Auth pages: `login` and `signup` (email+password + a shared `AuthGoogleButton`), and
`verify-email`. The store tracks `emailVerified` + `providerId` and exposes `needsVerification`
(a `password` account whose email is unverified); the `authenticated` middleware redirects such
users to `/verify-email`, and `login`/`signup` route them there too. `useAuth` wraps the SDK
(`signup`, `loginWithGoogle`, `resendVerification`, `reloadUser`). Note `user.reload()` does **not**
fire `onAuthStateChanged`, so `reloadUser` pushes the refreshed user into the store itself — otherwise
the guard keeps bouncing a just-verified user. Google accounts arrive already verified.

Integrations are per-tenant: Settings has connect cards for Meet, Slack (`SettingsSlackCard`),
Jira (`SettingsJiraCard`), and HubSpot (`SettingsHubspotCard`) backed by `slack-service`/`jira-service`/
`hubspot-service`; the connect forms POST write-only secrets (bot/API/CRM tokens) that the API never returns.
The **CRM review** page (`/crm-review`, `crm-service`) is the confirm-before-update surface: after a meeting
Lolae proposes HubSpot changes (a summary + field fills), and the user approves/rejects each change here —
nothing is written to the CRM until approved. Its sidebar badge shares the `crm-proposals` data key so
approving refreshes the count (same pattern as pending mappings). This review/approve flow is the one place
the read-mostly UI acts on the CRM; it does not add free-form CRM editing.

Services return responses wrapped by `app/utils/api-wrapper.ts`; check success with
`response.isSuccessResponse()` and read errors via `response.error?.message`. The API
reports failures as RFC 7807 problem details, so the wrapper reads the explanation from
`detail`; `response.error?.status` carries the HTTP status for code that branches on one.

The UI is read-mostly: it feeds transcripts in and proves what the agents did. Run and
prospect views deep-link to the real Jira issues and Slack messages recorded in the run's
action ledger — render those links from the API's ledger data, never construct vendor
URLs client-side.

# Coding conventions to follow

- Keep structure, naming, and component patterns consistent with surrounding code.
- Create reusable components when a new UI pattern is likely to be used in more than one place; place them under the appropriate `app/components/<domain>` folder.
- Auto-import names prefix the folder but **collapse a repeated segment**: `components/prospect/ProspectCard.vue` is `<ProspectCard>` (not `<ProspectProspectCard>`), while `components/run/Timeline.vue` is `<RunTimeline>`. A wrong name fails silently at runtime — the component just doesn't render, with only a `Failed to resolve component` console warning.
- Add new API calls through a service in `app/services` and consume them via the injected `$...Service` helpers, rather than calling Axios directly from components.
- Use Tailwind utility classes with the project's design tokens once defined; avoid hardcoding one-off hex values in components.
- Use non-aggressive animations and transitions so the UI remains smooth and readable.
- Write clear comments only where the logic or tradeoff is not obvious from the code itself.
- Never add comments describing internal/backend architecture (auth models, infrastructure, deployment, other services) in frontend code. The UI should only document its own behavior.
- Avoid introducing unnecessary dependencies when the existing stack already supports the implementation.

# Protected Page Workflow

- Navigate to `http://localhost:3000/login` when the page under test requires authentication.
- Sign in through the Google Identity Platform login form, then wait until authentication completes by confirming navigation to the authenticated route or a known authenticated UI element.
- After login, navigate to the protected route or page under development before validating the result.
- Route protection is enforced by the `authenticated` middleware in `app/middleware`.
- When adding test credentials for automation, store them in the environment rather than hardcoding them, and read them from `process.env` at runtime.

# Testing

- Validate UI changes through an iterative browser workflow, especially for protected pages: make the change, log in, navigate to the target page, capture a full-page screenshot, and refine until the page behaves correctly.
- Review screenshots to confirm the page loaded correctly, expected elements are present, and no visible UI breakage or error state exists.
- Save validation screenshots in `./local` at the project root for reference.
- Ensure new behavior is covered by appropriate tests when the change introduces logic that should not rely only on visual validation.

# App-shape notes (as built)

- The app is a **SPA** (`ssr: false`): Google Identity Platform auth and ID-token issuance are entirely client-side (Firebase JS SDK), so protected content is not server-rendered. The `authenticated` middleware runs client-side and can rely on the auth store being `ready` because `app/plugins/01.firebase.client.ts` awaits the first `onAuthStateChanged` before the app mounts.
- Tailwind is configured with `tailwindcss: { cssPath: false }`; the `@tailwind` directives and the shared component classes (`.card`, `.btn-primary`, `.input`, …) live in `app/main.css`. The build logs "No Tailwind CSS file found. Skipping…" — that refers to the module's own injected file and is expected, not an error.
- Component auto-import uses the default path prefix. Shared shell components live under `app/components/app/` so they resolve cleanly (`app/components/app/Header.vue` → `<AppHeader>`); domain components collapse the repeated segment (`prospect/ProspectCard.vue` → `<ProspectCard>`, `run/Timeline.vue` → `<RunTimeline>`).
- Firebase/GIP config comes from `NUXT_PUBLIC_FIREBASE_*` public runtime config; with no valid `FIREBASE_API_KEY` the client SDK cannot initialize, so a running app needs those set even though `npm run build`/`typecheck`/`lint` do not.

# Configuration and Environment notes

- Exactly two environments: **local** (dev server against the local `api` backend) and **production** (Cloud Run, GCP project `lolae-506710`). Environment variables live in the root `.env` file; `API_BASE_URL` can be overridden there to point at a different backend.
- Firebase/Identity Platform web config (API key, auth domain) comes from public runtime config env vars — it is not secret, but keep it out of source so environments stay swappable.
- Keep infrastructure detail (bucket names, deployment topology) out of frontend code and comments — the UI only knows a configurable base URL.
- The development backend (`api`) is expected to be reachable on its local port; keep the default in `nuxt.config.ts` in sync with the backend's local config.
- Editing `tailwind.config.ts` (new theme keys) or `nuxt.config.ts` needs a dev-server restart — a running server keeps serving the old generated CSS, so new utility classes silently do nothing.

# Change Discipline

- Do not reformat unrelated files.
- Do not rename or move existing pages, components, stores, or services unless explicitly requested.
- Keep changes small, targeted, and easy to review.
- Preserve existing content in local guidance files and project-specific workflows when reorganizing documentation.

# Commit and PR conventions

- Branch off `main` with a short descriptive name; open PRs against `main`. `main` represents the production server and must stay deployable.
- Do not add Claude (or any AI assistant) as a co-author on commits or pull requests. Never include a `Co-Authored-By: Claude ...` trailer or a "Generated with Claude Code" footer.

# New Feature Workflow

- Understand the scope of the requested change before writing code; scope lives in `../docs/IMPLEMENTATION_PLAN.md` (one phase = one PR). If the request is ambiguous, resolve the ambiguity before implementing behavior that could drift from the intended scope.
- Keep commits focused and aligned to the feature being implemented.
- Validate the change (see "Testing") before opening the pull request.

# Maintaining this file

When you learn something new about this project — a frontend convention, a workflow detail, a testing gotcha, or a correction to existing guidance — update this file with that knowledge. Keep sections organized and concise so future sessions can reuse what was learned.
