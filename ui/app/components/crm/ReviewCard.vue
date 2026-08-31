<script setup lang="ts">
import type { CrmProposal } from '~/type/lolae'

const props = defineProps<{ proposal: CrmProposal }>()
const emit = defineEmits<{ resolved: [] }>()

const { $crmService } = useNuxtApp()

const submitting = ref(false)
const errorMessage = ref('')

// Every proposed change starts selected; the user unticks anything they don't want written.
const selected = reactive<Record<string, boolean>>(
  Object.fromEntries(props.proposal.changes.map(c => [c.key, true])),
)
const selectedKeys = computed(() => props.proposal.changes.map(c => c.key).filter(k => selected[k]))
const canApply = computed(() => selectedKeys.value.length > 0)

const matchLabel = computed(() => ({
  EMAIL: 'matched by email',
  COMPANY_DOMAIN: 'matched by company domain',
  COMPANY_NAME: 'matched by company name',
}[props.proposal.matchedBy]))

function kindLabel(kind: string) {
  return kind === 'SUMMARY_ADD' ? 'Add summary' : kind === 'SUMMARY_UPDATE' ? 'Update summary' : 'Fill field'
}

async function apply() {
  if (!canApply.value) return
  submitting.value = true
  errorMessage.value = ''
  const res = await $crmService.apply(props.proposal.id, selectedKeys.value)
  submitting.value = false
  if (res.isSuccessResponse()) emit('resolved')
  else errorMessage.value = res.error?.message ?? 'Could not update HubSpot.'
}

async function reject() {
  submitting.value = true
  errorMessage.value = ''
  const res = await $crmService.reject(props.proposal.id)
  submitting.value = false
  if (res.isSuccessResponse()) emit('resolved')
  else errorMessage.value = res.error?.message ?? 'Could not dismiss this proposal.'
}
</script>

<template>
  <div class="card space-y-4 p-4">
    <div class="flex flex-wrap items-start justify-between gap-3">
      <div class="min-w-0">
        <p class="text-sm font-medium text-ink">
          {{ proposal.resolvedObjectLabel ?? 'HubSpot record' }}
        </p>
        <p class="mt-1 text-xs text-muted">
          {{ proposal.objectType === 'CONTACT' ? 'Contact' : 'Company' }} · {{ matchLabel }}
          <template v-if="proposal.contactEmail"> · {{ proposal.contactEmail }}</template>
        </p>
      </div>
      <CommonBadge :label="`${proposal.changes.length} change${proposal.changes.length === 1 ? '' : 's'}`" tone="accent" />
    </div>

    <div class="space-y-2 border-t border-line pt-3">
      <label
        v-for="change in proposal.changes"
        :key="change.key"
        class="flex cursor-pointer gap-3 rounded-md border border-line p-3 transition-colors hover:border-accent"
      >
        <input v-model="selected[change.key]" type="checkbox" class="mt-1 h-4 w-4 shrink-0 accent-accent">
        <div class="min-w-0 flex-1 space-y-1">
          <div class="flex items-center gap-2">
            <span class="text-sm font-medium text-ink">{{ change.label }}</span>
            <CommonBadge :label="kindLabel(change.kind)" tone="neutral" />
          </div>
          <p v-if="change.currentValue" class="whitespace-pre-line text-xs text-muted line-through">
            {{ change.currentValue }}
          </p>
          <p class="whitespace-pre-line text-xs text-ink">
            {{ change.proposedValue }}
          </p>
        </div>
      </label>
    </div>

    <div class="flex items-center justify-between gap-3">
      <p v-if="errorMessage" class="text-xs text-danger">
        {{ errorMessage }}
      </p>
      <div class="ml-auto flex items-center gap-3">
        <button class="text-sm font-medium text-muted hover:text-ink" :disabled="submitting" @click="reject">
          Dismiss
        </button>
        <button class="btn-primary" :disabled="!canApply || submitting" @click="apply">
          {{ submitting ? 'Updating…' : 'Approve & update' }}
        </button>
      </div>
    </div>
  </div>
</template>
