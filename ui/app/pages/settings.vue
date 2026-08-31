<script setup lang="ts">
import type { MeetConnectionStatus } from '~/type/lolae'

definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'Settings' })

const { $prepService, $meetService } = useNuxtApp()

const notice = ref('')
const running = ref(false)
const meetBusy = ref(false)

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
      <h1 class="font-display text-3xl font-extrabold tracking-tight">
        Settings
      </h1>
      <p class="text-sm text-muted">
        Integration status and manual controls.
      </p>
    </div>

    <section class="card flex items-center justify-between gap-4 p-4">
      <div class="flex items-center gap-3">
        <img src="/logos/meet.svg" alt="" class="h-10 w-10 shrink-0 object-contain">
        <div>
          <p class="text-sm font-medium">
            Google Meet
          </p>
          <p class="text-xs text-muted">
            <template v-if="meet?.connected">
              Connected as {{ meet.email }}. New calls are ingested automatically.
            </template>
            <template v-else>
              Connect your Google account so meeting transcripts flow in with no manual upload.
            </template>
          </p>
        </div>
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

    <SettingsJiraCard />

    <SettingsSlackCard />

    <SettingsHubspotCard />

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
