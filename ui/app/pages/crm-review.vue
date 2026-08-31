<script setup lang="ts">
import type { CrmProposal } from '~/type/lolae'

definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'CRM review' })

const { $crmService } = useNuxtApp()
const notice = ref('')

const { data: proposals, pending, error, refresh } = await useAsyncData<CrmProposal[]>(
  'crm-proposals',
  async () => {
    const res = await $crmService.proposals()
    if (!res.isSuccessResponse()) throw new Error(res.error?.message ?? 'Failed to load CRM proposals')
    return res.data ?? []
  },
)

async function onResolved() {
  notice.value = 'HubSpot updated.'
  await refresh()
}
</script>

<template>
  <div class="space-y-6">
    <div>
      <h1 class="font-display text-3xl font-extrabold tracking-tight">
        CRM review
      </h1>
      <p class="text-sm text-muted">
        After each meeting Lolae proposes updates to your HubSpot records — a summary, plus any fields it can
        fill from the transcript. Review each one; nothing is written to HubSpot until you approve it.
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
      v-else-if="!proposals || proposals.length === 0"
      title="Nothing to review"
      hint="Proposed CRM updates from recent meetings will appear here for your approval."
    />
    <div v-else class="space-y-3">
      <CrmReviewCard
        v-for="proposal in proposals"
        :key="proposal.id"
        :proposal="proposal"
        @resolved="onResolved"
      />
    </div>
  </div>
</template>
