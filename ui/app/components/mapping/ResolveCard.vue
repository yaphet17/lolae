<script setup lang="ts">
import type { PendingMapping, ProspectSummary } from '~/type/lolae'

const props = defineProps<{ mapping: PendingMapping }>()
const emit = defineEmits<{ resolved: [] }>()

const { $mappingService, $prospectService } = useNuxtApp()

type Mode = 'existing' | 'new'
const mode = ref<Mode>('existing')
const search = ref('')
const matches = ref<ProspectSummary[]>([])
const selected = ref<ProspectSummary | null>(null)
const newName = ref('')
const submitting = ref(false)
const errorMessage = ref('')

// Default a new prospect's name to the first attendee domain — a sensible starting point to edit.
newName.value = props.mapping.attendeeDomains[0] ?? ''

watchDebounced(search, async () => {
  selected.value = null
  if (!search.value.trim()) {
    matches.value = []
    return
  }
  const res = await $prospectService.list(search.value)
  matches.value = res.isSuccessResponse() ? (res.data ?? []) : []
}, { debounce: 250 })

const canResolve = computed(() =>
  mode.value === 'existing' ? !!selected.value : newName.value.trim().length > 0)

async function resolve() {
  if (!canResolve.value) return
  submitting.value = true
  errorMessage.value = ''
  const request = mode.value === 'existing'
    ? { prospectId: selected.value!.id }
    : { newProspectName: newName.value.trim() }
  const res = await $mappingService.resolve(props.mapping.runId, request)
  submitting.value = false
  if (res.isSuccessResponse()) {
    emit('resolved')
  } else {
    errorMessage.value = res.error?.message ?? 'Could not resolve this call.'
  }
}
</script>

<template>
  <div class="card space-y-4 p-4">
    <div class="flex flex-wrap items-start justify-between gap-3">
      <div class="min-w-0">
        <p class="text-sm font-medium text-ink">
          Meet call · {{ mapping.occurredAt ? formatDate(mapping.occurredAt) : formatDate(mapping.createdAt) }}
        </p>
        <p class="mt-1 text-xs text-muted">
          Attendees: {{ mapping.attendeeEmails.length ? mapping.attendeeEmails.join(', ') : 'unknown' }}
        </p>
      </div>
      <div class="flex shrink-0 flex-wrap gap-1.5">
        <CommonBadge v-for="domain in mapping.attendeeDomains" :key="domain" :label="domain" tone="warning" />
      </div>
    </div>

    <div class="flex gap-2 border-t border-line pt-3 text-sm">
      <button
        class="rounded-md px-3 py-1.5 font-medium transition-colors"
        :class="mode === 'existing' ? 'bg-accent-soft text-accent' : 'text-muted hover:text-ink'"
        @click="mode = 'existing'"
      >
        Match existing
      </button>
      <button
        class="rounded-md px-3 py-1.5 font-medium transition-colors"
        :class="mode === 'new' ? 'bg-accent-soft text-accent' : 'text-muted hover:text-ink'"
        @click="mode = 'new'"
      >
        Create new
      </button>
    </div>

    <div v-if="mode === 'existing'" class="space-y-2">
      <input v-model="search" type="search" placeholder="Search prospects…" class="input">
      <div v-if="matches.length" class="space-y-1">
        <button
          v-for="match in matches"
          :key="match.id"
          class="flex w-full items-center justify-between rounded-md border px-3 py-2 text-left text-sm transition-colors"
          :class="selected?.id === match.id ? 'border-accent bg-accent-soft' : 'border-line hover:border-accent'"
          @click="selected = match"
        >
          <span class="font-medium text-ink">{{ match.name }}</span>
          <CommonBadge v-if="match.stage" :label="titleCase(match.stage)" tone="neutral" />
        </button>
      </div>
      <p v-else-if="search.trim()" class="text-xs text-muted">
        No match — switch to “Create new”.
      </p>
    </div>

    <div v-else class="space-y-1">
      <label class="text-xs font-medium text-muted">New prospect name</label>
      <input v-model="newName" type="text" placeholder="Company name" class="input">
    </div>

    <div class="flex items-center justify-between gap-3">
      <p v-if="errorMessage" class="text-xs text-rose-600">
        {{ errorMessage }}
      </p>
      <button class="btn-primary ml-auto" :disabled="!canResolve || submitting" @click="resolve">
        {{ submitting ? 'Resolving…' : 'Resolve & run' }}
      </button>
    </div>
  </div>
</template>
