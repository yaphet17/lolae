<script setup lang="ts">
import type { SlackStatus } from '~/type/lolae'

// Connect the current user's own Slack (multi-tenant): briefings and prep posts land in their channel.
const { $slackService } = useNuxtApp()

const status = ref<SlackStatus>({ connected: false, defaultChannel: null })
const form = reactive({ botToken: '', defaultChannel: '' })
const busy = ref(false)
const error = ref('')

async function load() {
  const res = await $slackService.status()
  if (res.isSuccessResponse() && res.data) {
    status.value = res.data
  }
}
onMounted(load)

async function connect() {
  busy.value = true
  error.value = ''
  const res = await $slackService.connect({ ...form })
  if (res.isSuccessResponse() && res.data) {
    status.value = res.data
    form.botToken = ''
  }
  else {
    error.value = res.error?.message ?? 'Could not save the Slack connection.'
  }
  busy.value = false
}

async function disconnect() {
  busy.value = true
  await $slackService.disconnect()
  status.value = { connected: false, defaultChannel: null }
  busy.value = false
}
</script>

<template>
  <section class="card p-4">
    <div class="flex items-start justify-between gap-4">
      <div class="flex items-start gap-3">
        <img src="/logos/slack.svg" alt="" class="h-9 w-9 shrink-0 object-contain">
        <div>
          <p class="text-sm font-medium">
            Slack
          </p>
          <p class="text-xs text-muted">
            <template v-if="status.connected">
              Posting briefings and prep to {{ status.defaultChannel }}.
            </template>
            <template v-else>
              Connect your Slack workspace so briefings and prep posts land in your channel.
            </template>
          </p>
        </div>
      </div>
      <div class="flex shrink-0 items-center gap-3">
        <CommonBadge
          :label="status.connected ? 'Connected' : 'Not configured'"
          :tone="status.connected ? 'positive' : 'neutral'"
        />
        <button
          v-if="status.connected"
          class="text-sm font-medium text-muted hover:text-ink"
          :disabled="busy"
          @click="disconnect"
        >
          Disconnect
        </button>
      </div>
    </div>

    <form v-if="!status.connected" class="mt-4 grid gap-3 sm:grid-cols-2" @submit.prevent="connect">
      <div>
        <label class="label" for="slack-token">Bot token</label>
        <input
          id="slack-token" v-model="form.botToken" type="password" required autocomplete="off"
          placeholder="xoxb-…" class="input"
        >
      </div>
      <div>
        <label class="label" for="slack-channel">Channel</label>
        <input id="slack-channel" v-model="form.defaultChannel" type="text" required placeholder="#briefings" class="input">
      </div>
      <div class="sm:col-span-2 flex items-center gap-3">
        <button type="submit" class="btn-primary" :disabled="busy">
          {{ busy ? 'Connecting…' : 'Connect Slack' }}
        </button>
        <p v-if="error" class="text-sm text-danger">
          {{ error }}
        </p>
      </div>
    </form>
  </section>
</template>
