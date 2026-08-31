<script setup lang="ts">
import type { RunDetail } from '~/type/lolae'

definePageMeta({ middleware: 'authenticated' })

const route = useRoute()
const id = route.params.id as string
const { $runService } = useNuxtApp()

const { data: run, pending, error } = await useAsyncData<RunDetail>(`run-${id}`, async () => {
  const res = await $runService.get(id)
  if (!res.isSuccessResponse()) throw new Error(res.error?.message ?? 'Failed to load run')
  return res.data as RunDetail
})

useHead({ title: 'Run' })
</script>

<template>
  <div>
    <NuxtLink to="/runs" class="link text-sm">
      ← Runs
    </NuxtLink>

    <p v-if="pending" class="mt-6 text-sm text-muted">
      Loading…
    </p>
    <p v-else-if="error" class="mt-6 text-sm text-danger">
      {{ error.message }}
    </p>

    <div v-else-if="run" class="mt-4 space-y-6">
      <div class="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 class="font-display text-3xl font-extrabold tracking-tight">
            Run
          </h1>
          <p class="text-sm text-muted">
            {{ formatDate(run.occurredAt ?? run.createdAt) }} · {{ titleCase(run.source) }}
          </p>
        </div>
        <div class="flex items-center gap-2">
          <NuxtLink
            v-if="run.prospectId"
            :to="`/prospects/${run.prospectId}`"
            class="btn-ghost"
          >
            View prospect
          </NuxtLink>
          <RunStatusBadge :status="run.status" />
        </div>
      </div>

      <RunTimeline :actions="run.actions" />
    </div>
  </div>
</template>
