<script setup lang="ts">
import type { JiraStatus } from '~/type/lolae'

// Connect the current user's own Jira (multi-tenant): the Backlog agent files tickets into it.
const { $jiraService } = useNuxtApp()

const status = ref<JiraStatus>({ connected: false, baseUrl: null, email: null, projectKey: null })
const form = reactive({ baseUrl: '', email: '', apiToken: '', projectKey: '', defaultIssueType: 'Task' })
const busy = ref(false)
const error = ref('')

async function load() {
  const res = await $jiraService.status()
  if (res.isSuccessResponse() && res.data) {
    status.value = res.data
  }
}
onMounted(load)

async function connect() {
  busy.value = true
  error.value = ''
  const res = await $jiraService.connect({ ...form })
  if (res.isSuccessResponse() && res.data) {
    status.value = res.data
    form.apiToken = ''
  }
  else {
    error.value = res.error?.message ?? 'Could not save the Jira connection.'
  }
  busy.value = false
}

async function disconnect() {
  busy.value = true
  await $jiraService.disconnect()
  status.value = { connected: false, baseUrl: null, email: null, projectKey: null }
  busy.value = false
}
</script>

<template>
  <section class="card p-4">
    <div class="flex items-start justify-between gap-4">
      <div class="flex items-start gap-3">
        <img src="/logos/jira.svg" alt="" class="h-9 w-9 shrink-0 object-contain">
        <div>
          <p class="text-sm font-medium">
            Jira
          </p>
          <p class="text-xs text-muted">
            <template v-if="status.connected">
              Connected to {{ status.projectKey }} at {{ status.baseUrl }}. The Backlog agent files tickets here.
            </template>
            <template v-else>
              Connect your Jira site so feature requests become groomed tickets in your project.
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
      <div class="sm:col-span-2">
        <label class="label" for="jira-base-url">Site URL</label>
        <input
          id="jira-base-url" v-model="form.baseUrl" type="url" required placeholder="https://your-team.atlassian.net"
          class="input"
        >
      </div>
      <div>
        <label class="label" for="jira-email">Account email</label>
        <input id="jira-email" v-model="form.email" type="email" required autocomplete="off" class="input">
      </div>
      <div>
        <label class="label" for="jira-token">API token</label>
        <input id="jira-token" v-model="form.apiToken" type="password" required autocomplete="off" class="input">
      </div>
      <div>
        <label class="label" for="jira-project">Project key</label>
        <input id="jira-project" v-model="form.projectKey" type="text" required placeholder="ENG" class="input">
      </div>
      <div>
        <label class="label" for="jira-type">Default issue type</label>
        <input id="jira-type" v-model="form.defaultIssueType" type="text" placeholder="Task" class="input">
      </div>
      <div class="sm:col-span-2 flex items-center gap-3">
        <button type="submit" class="btn-primary" :disabled="busy">
          {{ busy ? 'Connecting…' : 'Connect Jira' }}
        </button>
        <p v-if="error" class="text-sm text-danger">
          {{ error }}
        </p>
      </div>
    </form>
  </section>
</template>
