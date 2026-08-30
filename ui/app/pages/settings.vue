<script setup lang="ts">
import type { Integration, MeetConnectionStatus } from '~/type/lolae'

definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'Settings' })

const { $prepService, $settingsService, $meetService } = useNuxtApp()

const notice = ref('')
const running = ref(false)
const meetBusy = ref(false)

const details: Record<string, string> = {
  jira: 'Backlog agent files and grooms tickets.',
  slack: 'Briefings and prep posts land in your channel.',
}

const { data: status } = await useAsyncData<Integration[]>(
  'integration-status',
  async () => {
    const res = await $settingsService.integrations()
    // Meet has its own per-user connection card below; keep Jira/Slack here.
    return res.isSuccessResponse() ? (res.data?.integrations ?? []).filter(i => i.key !== 'meet') : []
  },
)

const { data: meet, refresh: refreshMeet } = await useAsyncData<MeetConnectionStatus>(
  'meet-connection',
  async () => {
    const res = await $meetService.status()
    return res.isSuccessResponse() && res.data ? res.data : { connected: false, email: null, status: null }
  },
)

async function connectMeet() {
  meetBusy.value = true
  const res = await $meetService.connectUrl()
  if (res.isSuccessResponse() && res.data?.authorizeUrl) {
    window.location.href = res.data.authorizeUrl
  }
  else {
    notice.value = res.error?.message ?? 'Could not start the Google Meet connection.'
    meetBusy.value = false
  }
}

async function disconnectMeet() {
  meetBusy.value = true
  await $meetService.disconnect()
  await refreshMeet()
  meetBusy.value = false
}

async function runPrep() {
  running.value = true
  notice.value = ''
  const res = await $prepService.runNow()
  notice.value = res.isSuccessResponse() && res.data
    ? `Prep tick posted ${res.data.briefs} brief(s) and ${res.data.signals} signal(s).`
    : (res.error?.message ?? 'Could not run prep.')
  running.value = false
}
</script>

<template>
  <div class="space-y-6">
    <div>
      <h1 class="text-2xl font-semibold tracking-tight">
        Settings
      </h1>
      <p class="text-sm text-muted">
        Integration status and manual controls.
      </p>
    </div>

    <section class="card flex items-center justify-between gap-4 p-4">
      <div>
        <p class="text-sm font-medium">
          Google Meet
        </p>
        <p class="text-xs text-muted">
          <template v-if="meet?.connected">
            Connected as {{ meet.email }} — new calls are ingested automatically.
          </template>
          <template v-else>
            Connect your Google account so meeting transcripts flow in with no manual upload.
          </template>
        </p>
      </div>
      <div class="flex shrink-0 items-center gap-3">
        <CommonBadge
          v-if="meet?.connected"
          :label="meet.status === 'DEGRADED' ? 'Needs attention' : 'Connected'"
          :tone="meet.status === 'DEGRADED' ? 'warning' : 'positive'"
        />
        <button
          v-if="meet?.connected"
          class="text-sm font-medium text-muted hover:text-ink"
          :disabled="meetBusy"
          @click="disconnectMeet"
        >
          Disconnect
        </button>
        <button v-else class="btn-primary" :disabled="meetBusy" @click="connectMeet">
          {{ meetBusy ? 'Connecting…' : 'Connect Google Meet' }}
        </button>
      </div>
    </section>

    <section class="card divide-y divide-line">
      <div v-for="item in status" :key="item.key" class="flex items-center justify-between gap-4 px-4 py-3">
        <div>
          <p class="text-sm font-medium">
            {{ item.name }}
          </p>
          <p class="text-xs text-muted">
            {{ details[item.key] ?? '' }}
          </p>
        </div>
        <CommonBadge
          :label="item.connected ? 'Connected' : 'Not configured'"
          :tone="item.connected ? 'positive' : 'neutral'"
        />
      </div>
    </section>

    <section class="card flex items-center justify-between gap-4 p-4">
      <div>
        <p class="text-sm font-medium">
          Run prep now
        </p>
        <p class="text-xs text-muted">
          Posts prep briefs for prospects with open items and announces any new cross-prospect signals.
        </p>
      </div>
      <button class="btn-primary" :disabled="running" @click="runPrep">
        {{ running ? 'Running…' : 'Run prep' }}
      </button>
    </section>
    <p v-if="notice" class="text-sm text-muted">
      {{ notice }}
    </p>
  </div>
</template>
