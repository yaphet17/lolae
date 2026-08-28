<script setup lang="ts">
import type { ProspectSummary } from '~/type/lolae'

const props = defineProps<{ prospect: ProspectSummary }>()
</script>

<template>
  <NuxtLink
    :to="`/prospects/${props.prospect.id}`"
    class="card flex items-center justify-between gap-4 px-4 py-3 transition-colors hover:border-accent"
  >
    <div class="min-w-0">
      <p class="truncate font-medium text-ink">
        {{ props.prospect.name }}
      </p>
      <p class="text-xs text-muted">
        Updated {{ formatDate(props.prospect.updatedAt) }}
      </p>
    </div>
    <div class="flex shrink-0 items-center gap-2">
      <CommonBadge v-if="props.prospect.stage" :label="titleCase(props.prospect.stage)" tone="neutral" />
      <CommonBadge
        v-if="props.prospect.dealHealth"
        :label="titleCase(props.prospect.dealHealth)"
        :tone="dealHealthTone(props.prospect.dealHealth)"
      />
    </div>
  </NuxtLink>
</template>
