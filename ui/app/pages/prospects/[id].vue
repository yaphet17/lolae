<script setup lang="ts">
import type { ProspectDetail } from '~/type/lolae'

definePageMeta({ middleware: 'authenticated' })

const route = useRoute()
const id = route.params.id as string
const { $prospectService, $prepService } = useNuxtApp()

const { data: prospect, pending, error } = await useAsyncData<ProspectDetail>(
  `prospect-${id}`,
  async () => {
    const res = await $prospectService.get(id)
    if (!res.isSuccessResponse()) throw new Error(res.error?.message ?? 'Failed to load prospect')
    return res.data as ProspectDetail
  },
)

useHead({ title: () => prospect.value?.name ?? 'Prospect' })

const prepNotice = ref('')
const prepping = ref(false)

async function runPrep() {
  prepping.value = true
  prepNotice.value = ''
  const res = await $prepService.runForProspect(id)
  prepNotice.value = res.isSuccessResponse()
    ? 'Prep brief posted.'
    : (res.error?.message ?? 'Could not post the prep brief.')
  prepping.value = false
}
</script>

<template>
  <div>
    <NuxtLink to="/prospects" class="link text-sm">
      ← Prospects
    </NuxtLink>

    <p v-if="pending" class="mt-6 text-sm text-muted">
      Loading…
    </p>
    <p v-else-if="error" class="mt-6 text-sm text-danger">
      {{ error.message }}
    </p>

    <div v-else-if="prospect" class="mt-4 space-y-6">
      <div class="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 class="font-display text-3xl font-extrabold tracking-tight">
            {{ prospect.name }}
          </h1>
          <div class="mt-2 flex flex-wrap items-center gap-2">
            <CommonBadge v-if="prospect.stage" :label="titleCase(prospect.stage)" tone="neutral" />
            <CommonBadge
              v-if="prospect.dealHealth"
              :label="titleCase(prospect.dealHealth)"
              :tone="dealHealthTone(prospect.dealHealth)"
            />
          </div>
        </div>
        <button class="btn-ghost" :disabled="prepping" @click="runPrep">
          {{ prepping ? 'Posting…' : 'Run prep now' }}
        </button>
      </div>
      <p v-if="prepNotice" class="text-sm text-muted">
        {{ prepNotice }}
      </p>

      <div class="grid gap-6 md:grid-cols-2">
        <section v-if="prospect.researchHighlights" class="card p-4">
          <h2 class="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">
            Research
          </h2>
          <p class="whitespace-pre-line text-sm text-ink">
            {{ prospect.researchHighlights }}
          </p>
          <ul v-if="prospect.researchSources.length" class="mt-3 space-y-1">
            <li v-for="src in prospect.researchSources" :key="src" class="truncate text-xs">
              <a :href="src" target="_blank" rel="noopener noreferrer" class="link">{{ src }}</a>
            </li>
          </ul>
        </section>

        <section class="card p-4">
          <h2 class="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">
            Contacts
          </h2>
          <ul v-if="prospect.contacts.length" class="space-y-1 text-sm">
            <li v-for="(c, i) in prospect.contacts" :key="i">
              <span class="font-medium">{{ c.name ?? '—' }}</span>
              <span v-if="c.role" class="text-muted"> · {{ c.role }}</span>
            </li>
          </ul>
          <p v-else class="text-sm text-muted">
            No contacts recorded yet.
          </p>
          <div v-if="prospect.topics.length" class="mt-4 flex flex-wrap gap-1.5">
            <CommonBadge v-for="topic in prospect.topics" :key="topic" :label="topic" tone="accent" />
          </div>
        </section>

        <section class="card p-4">
          <h2 class="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">
            Objections
          </h2>
          <ul v-if="prospect.objections.length" class="space-y-2 text-sm">
            <li v-for="(o, i) in prospect.objections" :key="i" class="flex items-start justify-between gap-2">
              <span>
                <span class="font-medium">{{ o.type }}</span>
                <span class="text-muted"> — “{{ o.quote }}”</span>
              </span>
              <CommonBadge :label="titleCase(o.status)" :tone="o.status === 'RESOLVED' ? 'positive' : 'warning'" />
            </li>
          </ul>
          <p v-else class="text-sm text-muted">
            No objections raised.
          </p>
        </section>

        <section class="card p-4">
          <h2 class="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">
            Commitments
          </h2>
          <ul v-if="prospect.commitments.length" class="space-y-2 text-sm">
            <li v-for="(c, i) in prospect.commitments" :key="i" class="flex items-start justify-between gap-2">
              <span>
                <span class="font-medium">{{ c.madeBy }}</span>: {{ c.text }}
                <span v-if="c.dueHint" class="text-muted"> ({{ c.dueHint }})</span>
              </span>
              <CommonBadge :label="titleCase(c.status)" :tone="c.status === 'KEPT' ? 'positive' : c.status === 'BROKEN' ? 'danger' : 'neutral'" />
            </li>
          </ul>
          <p v-else class="text-sm text-muted">
            No commitments tracked.
          </p>
        </section>

        <section v-if="prospect.featureInterests.length" class="card p-4 md:col-span-2">
          <h2 class="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">
            Feature interests
          </h2>
          <ul class="space-y-1 text-sm">
            <li v-for="(f, i) in prospect.featureInterests" :key="i">
              <span class="font-medium">{{ f.label }}</span>
              <span v-if="f.quote" class="text-muted"> — “{{ f.quote }}”</span>
            </li>
          </ul>
        </section>
      </div>

      <section>
        <h2 class="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">
          Engagement timeline
        </h2>
        <CommonEmptyState v-if="prospect.runs.length === 0" title="No runs yet" />
        <ul v-else class="card divide-y divide-line">
          <li v-for="run in prospect.runs" :key="run.id">
            <NuxtLink :to="`/runs/${run.id}`" class="flex items-center justify-between gap-4 px-4 py-3 hover:bg-canvas">
              <span class="text-sm">{{ formatDate(run.occurredAt ?? run.createdAt) }} · {{ titleCase(run.source) }}</span>
              <RunStatusBadge :status="run.status" />
            </NuxtLink>
          </li>
        </ul>
      </section>
    </div>
  </div>
</template>
