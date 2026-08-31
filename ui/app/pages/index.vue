<script setup lang="ts">
// Public marketing landing page. No auth: it stands alone, outside the sidebar app shell.
definePageMeta({ layout: false })
useHead({ title: 'Follow-up, handled' })

const steps = [
  { n: '1', title: 'The meeting ends', body: 'Lolae pulls the transcript from Google Meet automatically — or take any transcript by upload.' },
  { n: '2', title: 'Agents analyze and remember', body: 'Commitments, objections, and feature asks land in a durable prospect memory — with verbatim quotes, never overwritten.' },
  { n: '3', title: 'Actions actually happen', body: 'Product asks become deduped Jira tickets; a briefing lands in Slack with links to everything that was done.' },
  { n: '4', title: 'The next call is prepped', body: 'Before you dial in, a prep brief recalls open commitments, unresolved objections, and fresh account research.' },
]
</script>

<template>
  <div class="min-h-screen bg-canvas">
    <!-- Nav -->
    <header class="border-b border-line">
      <div class="mx-auto flex max-w-6xl items-center justify-between px-6 py-4">
        <AppLogo size="md" />
        <nav class="flex items-center gap-6">
          <a href="#how" class="hidden text-sm font-medium sm:inline">How it works</a>
          <a href="#integrations" class="hidden text-sm font-medium sm:inline">Integrations</a>
          <NuxtLink to="/login" class="text-sm font-medium">
            Log in
          </NuxtLink>
          <NuxtLink to="/signup" class="btn-primary px-5 py-2.5 text-sm">
            Start free
          </NuxtLink>
        </nav>
      </div>
    </header>

    <!-- Hero -->
    <section class="mx-auto grid max-w-6xl items-center gap-12 px-6 py-16 lg:grid-cols-2 lg:py-24">
      <div class="space-y-6">
        <p class="eyebrow">
          Agentic follow-up for sales teams
        </p>
        <h1 class="font-display text-5xl font-extrabold leading-[1.04] tracking-[-0.03em] lg:text-6xl">
          Your meeting ends. Your agents get to work.
        </h1>
        <p class="max-w-md text-lg leading-relaxed text-muted">
          Lolae listens to every sales call, remembers what was promised, files the tickets, and briefs your team in Slack — before you're back at your desk.
        </p>
        <div class="flex flex-wrap items-center gap-3.5">
          <NuxtLink to="/signup" class="btn-primary px-7 py-3.5 text-base">
            Start free
          </NuxtLink>
          <a href="#how" class="btn-ghost px-7 py-3.5 text-base">See how it works</a>
        </div>
        <p class="text-sm text-muted/80">
          Works with Google Meet, Slack, and Jira. No CRM migration.
        </p>
      </div>

      <!-- Hero illustration: floating product cards -->
      <div class="relative h-[420px] sm:h-[480px]">
        <div class="absolute inset-x-6 bottom-2 top-8 rounded-[2rem] bg-wash" />
        <!-- Slack brief card -->
        <div class="absolute left-4 top-0 w-[88%] max-w-sm -rotate-2 space-y-3 rounded-2xl border border-line bg-surface p-5 shadow-[0_20px_44px_rgba(32,21,21,0.10)] sm:left-10">
          <div class="flex items-center gap-2.5">
            <span class="grid h-7 w-7 place-items-center rounded-lg bg-accent font-display text-sm font-extrabold text-white">l.</span>
            <p class="text-[13px] font-bold">
              Lolae <span class="font-normal text-muted">· #sales-briefs · just now</span>
            </p>
          </div>
          <p class="text-sm font-bold">
            Acme Corp — post-call brief
          </p>
          <ul class="space-y-2 text-[13px] leading-snug text-[#55463f]">
            <li class="flex gap-2">
              <span class="font-bold text-success">✓</span><span>3 commitments tracked — demo env due Friday</span>
            </li>
            <li class="flex gap-2">
              <span class="font-bold text-success">✓</span><span>Objection logged: security review timeline</span>
            </li>
            <li class="flex gap-2">
              <span class="font-bold text-success">✓</span><span>Filed <span class="font-semibold text-accent-deep">PROJ-142 · SSO support</span> in Jira</span>
            </li>
          </ul>
        </div>
        <!-- Jira ticket card -->
        <div class="absolute bottom-6 left-0 w-64 rotate-2 space-y-2.5 rounded-xl border border-line bg-surface p-4 shadow-[0_16px_36px_rgba(32,21,21,0.10)]">
          <div class="flex items-center justify-between">
            <span class="text-xs font-bold text-muted">PROJ-142</span>
            <span class="rounded-full bg-accent-soft px-2.5 py-1 text-[11px] font-bold text-accent-deep">Filed by Lolae</span>
          </div>
          <p class="text-sm font-semibold leading-snug">
            Customer ask: SAML SSO for enterprise plan
          </p>
          <p class="text-xs text-muted">
            Deduped against 2 similar asks · 3 prospects waiting
          </p>
        </div>
        <!-- Prospect memory card -->
        <div class="absolute bottom-14 right-0 w-60 -rotate-1 space-y-2.5 rounded-xl bg-ink p-4 shadow-[0_18px_40px_rgba(32,21,21,0.22)]">
          <p class="text-sm font-bold text-white">
            Acme Corp
          </p>
          <div class="flex gap-1.5">
            <span class="rounded-full border border-white/15 px-2.5 py-1 text-[11px] font-semibold text-[#ffd9cc]">Evaluation</span>
            <span class="rounded-full border border-white/15 px-2.5 py-1 text-[11px] font-semibold text-[#8fe0b4]">Warm</span>
          </div>
          <p class="text-xs leading-relaxed text-[#c9b8af]">
            Next call prepped — 2 open commitments, 1 unresolved objection
          </p>
        </div>
      </div>
    </section>

    <!-- Integration strip -->
    <section id="integrations" class="border-y border-line bg-surface">
      <div class="mx-auto flex max-w-6xl flex-wrap items-center justify-center gap-x-14 gap-y-4 px-6 py-6">
        <span class="text-xs font-bold uppercase tracking-[0.14em] text-muted/70">Plugs into your stack</span>
        <div class="flex items-center gap-2.5 font-semibold text-[#55463f]">
          <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="5" width="14" height="14" rx="3" /><path d="M17 10l4-2.5v9L17 14" /></svg>
          Google Meet
        </div>
        <div class="flex items-center gap-2.5 font-semibold text-[#55463f]">
          <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><path d="M9 3v8M15 13v8M3 9h8M13 15h8" /><circle cx="9" cy="13" r="2" /><circle cx="15" cy="11" r="2" /></svg>
          Slack
        </div>
        <div class="flex items-center gap-2.5 font-semibold text-[#55463f]">
          <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3l9 9-9 9-9-9z" /><path d="M12 8l4 4-4 4-4-4z" /></svg>
          Jira
        </div>
      </div>
    </section>

    <!-- How it works -->
    <section id="how" class="mx-auto max-w-6xl space-y-11 px-6 py-20">
      <div class="max-w-xl space-y-3">
        <p class="eyebrow">
          How it works
        </p>
        <h2 class="font-display text-4xl font-extrabold tracking-[-0.02em]">
          Follow-up runs itself, on the record.
        </h2>
      </div>
      <div class="grid gap-6 sm:grid-cols-2 lg:grid-cols-4">
        <div v-for="step in steps" :key="step.n" class="card space-y-3 p-6">
          <span class="grid h-9 w-9 place-items-center rounded-[10px] bg-accent-soft font-display text-lg font-extrabold text-accent-deep">
            {{ step.n }}
          </span>
          <h3 class="text-lg font-bold">
            {{ step.title }}
          </h3>
          <p class="text-sm leading-relaxed text-muted">
            {{ step.body }}
          </p>
        </div>
      </div>
    </section>

    <!-- CTA band -->
    <section class="mx-auto max-w-6xl px-6 pb-20">
      <div class="flex flex-col items-start justify-between gap-8 rounded-[1.75rem] bg-accent p-12 sm:flex-row sm:items-center lg:p-16">
        <div class="space-y-2.5">
          <h2 class="font-display text-4xl font-extrabold leading-tight tracking-[-0.02em] text-white">
            Stop writing follow-ups.<br>Start closing.
          </h2>
          <p class="text-white/85">
            Connect Meet, Slack, and Jira in minutes.
          </p>
        </div>
        <NuxtLink to="/signup" class="btn flex-shrink-0 bg-ink px-8 py-4 text-base text-white hover:bg-ink/90">
          Start free
        </NuxtLink>
      </div>
    </section>

    <!-- Footer -->
    <footer class="border-t border-line">
      <div class="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-6 py-10">
        <AppLogo size="sm" />
        <div class="flex flex-wrap items-center gap-7 text-sm text-muted">
          <a href="#" class="text-muted hover:text-ink">Privacy</a>
          <a href="#" class="text-muted hover:text-ink">Terms</a>
          <a href="#" class="text-muted hover:text-ink">Security</a>
          <span>© 2026 Lolae</span>
        </div>
      </div>
    </footer>
  </div>
</template>
