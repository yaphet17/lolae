<script setup lang="ts">
import type { PendingMapping } from '~/type/lolae'

definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'Pending mapping' })

const { $mappingService } = useNuxtApp()
const notice = ref('')

const { data: mappings, pending, error, refresh } = await useAsyncData<PendingMapping[]>(
  'pending-mappings',
  async () => {
    const res = await $mappingService.list()
    if (!res.isSuccessResponse()) throw new Error(res.error?.message ?? 'Failed to load pending mappings')
    return res.data ?? []
  },
)

async function onResolved() {
  notice.value = 'Prospect matched — the call is running.'
  await refresh()
}
</script>

<template>
  <div class="space-y-6">
    <div>
      <h1 class="font-display text-3xl font-extrabold tracking-tight">
        Pending mapping
      </h1>
      <p class="text-sm text-muted">
        Meet calls whose prospect could not be resolved from the attendee domain wait here for a one-click match.
        Uploads resolve the prospect from the transcript, so they never land here.
      </p>
    </div>

    <p v-if="notice" class="text-sm text-success">
      {{ notice }}
    </p>

    <p v-if="pending" class="text-sm text-muted">
      Loading…
    </p>
    <p v-else-if="error" class="text-sm text-danger">
      {{ error.message }}
    </p>
    <CommonEmptyState
      v-else-if="!mappings || mappings.length === 0"
      title="Nothing waiting"
      hint="Every recent call resolved to a prospect automatically."
    />
    <div v-else class="space-y-3">
      <MappingResolveCard
        v-for="mapping in mappings"
        :key="mapping.runId"
        :mapping="mapping"
        @resolved="onResolved"
      />
    </div>
  </div>
</template>
