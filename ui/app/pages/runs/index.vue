<script setup lang="ts">
import type { RunSummary } from '~/type/lolae'

definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'Runs' })

const { $runService } = useNuxtApp()

const { data: runs, pending, error } = await useAsyncData<RunSummary[]>('runs', async () => {
  const res = await $runService.list()
  if (!res.isSuccessResponse()) throw new Error(res.error?.message ?? 'Failed to load runs')
  return res.data ?? []
})
</script>

<template>
  <div class="space-y-6">
    <div>
      <h1 class="font-display text-3xl font-extrabold tracking-tight">
        Runs
      </h1>
      <p class="text-sm text-muted">
        Every pipeline execution — proof of what the agents did.
      </p>
    </div>

    <p v-if="pending" class="text-sm text-muted">
      Loading…
    </p>
    <p v-else-if="error" class="text-sm text-danger">
      {{ error.message }}
    </p>
    <CommonEmptyState
      v-else-if="!runs || runs.length === 0"
      title="No runs yet"
      hint="Upload a transcript to kick off the pipeline."
    />
    <ul v-else class="card divide-y divide-line">
      <li v-for="run in runs" :key="run.id">
        <NuxtLink :to="`/runs/${run.id}`" class="flex items-center justify-between gap-4 px-4 py-3 hover:bg-canvas">
          <div>
            <p class="text-sm font-medium">
              {{ formatDate(run.occurredAt ?? run.createdAt) }}
            </p>
            <p class="text-xs text-muted">
              {{ titleCase(run.source) }}
            </p>
          </div>
          <RunStatusBadge :status="run.status" />
        </NuxtLink>
      </li>
    </ul>
  </div>
</template>
