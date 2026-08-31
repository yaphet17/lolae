<script setup lang="ts">
import type { ActionView, ActionType } from '~/type/lolae'

const props = defineProps<{ actions: ActionView[] }>()

const labels: Record<ActionType, string> = {
  AGENT_STEP: 'Agent step',
  JIRA_CREATE: 'Jira ticket created',
  JIRA_UPDATE: 'Jira ticket updated',
  SLACK_POST: 'Briefing posted',
  PROFILE_WRITE: 'Prospect memory updated',
  CRM_SYNC: 'CRM update proposed',
}

// Only external side effects carry a deep-link the user should follow (US-7). Log-adapter refs
// (log://...) are placeholders from a dry run, not real destinations.
function externalLink(action: ActionView): string | null {
  if (!action.url || action.url.startsWith('log://')) return null
  return action.url
}
</script>

<template>
  <ol class="card divide-y divide-line">
    <li
      v-for="(action, i) in props.actions"
      :key="i"
      class="flex items-start justify-between gap-4 px-4 py-3"
    >
      <div class="min-w-0">
        <div class="flex items-center gap-2">
          <span class="text-sm font-medium text-ink">{{ labels[action.type] ?? action.type }}</span>
          <CommonBadge :label="titleCase(action.agent)" tone="neutral" />
          <CommonBadge v-if="action.simulated" label="Simulated" tone="warning" />
        </div>
        <p class="mt-0.5 text-xs text-muted">
          {{ formatDate(action.at) }}
          <span v-if="action.ref"> · {{ action.ref }}</span>
        </p>
      </div>
      <div class="flex shrink-0 items-center gap-2">
        <CommonBadge :label="titleCase(action.status)" :tone="actionStatusTone(action.status)" />
        <a
          v-if="externalLink(action)"
          :href="externalLink(action)!"
          target="_blank"
          rel="noopener noreferrer"
          class="link text-xs"
        >Open ↗</a>
      </div>
    </li>
    <li v-if="props.actions.length === 0" class="px-4 py-6 text-center text-sm text-muted">
      No actions recorded for this run.
    </li>
  </ol>
</template>
