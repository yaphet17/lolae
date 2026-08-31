<script setup lang="ts">
import type { HubSpotStatus } from '~/type/lolae'

// Connect the account's HubSpot (account-shared): after each meeting Lolae proposes CRM updates for review.
const { $hubspotService } = useNuxtApp()

const status = ref<HubSpotStatus>({ connected: false, summaryProperty: 'lolae_summary' })
const form = reactive({ accessToken: '' })
const busy = ref(false)
const error = ref('')
// Gate the status-dependent UI until the first status load resolves, so the connect
// form doesn't flash before we know the account is already connected.
const loaded = ref(false)

async function load() {
  const res = await $hubspotService.status()
  if (res.isSuccessResponse() && res.data) {
    status.value = res.data
  }
  loaded.value = true
}
onMounted(load)

async function connect() {
  busy.value = true
  error.value = ''
  const res = await $hubspotService.connect({ ...form })
  if (res.isSuccessResponse() && res.data) {
    status.value = res.data
    form.accessToken = ''
  }
  else {
    error.value = res.error?.message ?? 'Could not save the HubSpot connection.'
  }
  busy.value = false
}

async function disconnect() {
  busy.value = true
  await $hubspotService.disconnect()
  status.value = { connected: false, summaryProperty: status.value.summaryProperty }
  busy.value = false
}
</script>

<template>
  <section class="card p-4">
    <div class="flex items-start justify-between gap-4">
      <div class="flex items-start gap-3">
        <img src="/logos/hubspot-logo.svg" alt="" class="h-9 w-9 shrink-0 object-contain">
        <div>
          <p class="flex items-center gap-1.5 text-sm font-medium">
            HubSpot
            <CommonInfoTip label="How the HubSpot connection works">
              <span class="mb-1 block font-semibold text-ink">How it works</span>
              On connect, Lolae adds a “Lolae Summary” property ({{ status.summaryProperty }}) to your
              HubSpot contacts and companies, then keeps it updated after each meeting. Every change
              waits for your approval.
            </CommonInfoTip>
          </p>
          <p class="text-xs text-muted">
            <template v-if="!loaded">
              Checking connection…
            </template>
            <template v-else-if="status.connected">
              Connected. After each meeting Lolae proposes CRM updates for your review. Nothing is written
              to HubSpot until you approve it.
            </template>
            <template v-else>
              Connect HubSpot so Lolae can keep a “Lolae Summary” on your contacts and fill in missing
              fields from meetings. Every change waits for your approval.
            </template>
          </p>
        </div>
      </div>
      <div v-if="loaded" class="flex shrink-0 items-center gap-3">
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

    <form v-if="loaded && !status.connected" class="mt-4 space-y-3" @submit.prevent="connect">
      <div>
        <label class="label" for="hubspot-token">Private App access token</label>
        <input
          id="hubspot-token" v-model="form.accessToken" type="password" required autocomplete="off"
          placeholder="pat-na1-…" class="input"
        >
        <p class="mt-1 text-xs text-muted">
          Create a Private App in HubSpot with CRM read/write scopes and paste its access token. Stored
          encrypted; never shown again.
        </p>
      </div>
      <div class="flex items-center gap-3">
        <button type="submit" class="btn-primary" :disabled="busy">
          {{ busy ? 'Connecting…' : 'Connect HubSpot' }}
        </button>
        <p v-if="error" class="text-sm text-danger">
          {{ error }}
        </p>
      </div>
    </form>
  </section>
</template>
