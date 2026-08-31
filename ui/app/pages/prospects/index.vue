<script setup lang="ts">
import type { ProspectSummary } from '~/type/lolae'

definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'Prospects' })

const { $prospectService } = useNuxtApp()
const search = ref('')

const { data: prospects, pending, error, refresh } = await useAsyncData<ProspectSummary[]>(
  'prospects',
  async () => {
    const res = await $prospectService.list(search.value)
    if (!res.isSuccessResponse()) throw new Error(res.error?.message ?? 'Failed to load prospects')
    return res.data ?? []
  },
)

watchDebounced(search, () => refresh(), { debounce: 250 })
</script>

<template>
  <div class="space-y-6">
    <div class="flex items-center justify-between gap-4">
      <div>
        <h1 class="font-display text-3xl font-extrabold tracking-tight">
          Prospects
        </h1>
        <p class="text-sm text-muted">
          Everyone the fleet has met, with their current stage and deal health.
        </p>
      </div>
      <NuxtLink to="/upload" class="btn-primary">
        Upload transcript
      </NuxtLink>
    </div>

    <input v-model="search" type="search" placeholder="Search prospects…" class="input max-w-sm">

    <p v-if="pending" class="text-sm text-muted">
      Loading…
    </p>
    <p v-else-if="error" class="text-sm text-danger">
      {{ error.message }}
    </p>
    <CommonEmptyState
      v-else-if="!prospects || prospects.length === 0"
      title="No prospects yet"
      hint="Upload a call transcript to create the first prospect."
    />
    <div v-else class="space-y-2">
      <ProspectCard v-for="prospect in prospects" :key="prospect.id" :prospect="prospect" />
    </div>
  </div>
</template>
