<script setup lang="ts">
definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'Settings' })

const { $prepService } = useNuxtApp()

const notice = ref('')
const running = ref(false)

async function runPrep() {
  running.value = true
  notice.value = ''
  const res = await $prepService.runNow()
  notice.value = res.isSuccessResponse() && res.data
    ? `Prep tick posted ${res.data.briefs} brief(s) and ${res.data.signals} signal(s).`
    : (res.error?.message ?? 'Could not run prep.')
  running.value = false
}

// Integration wiring is server-side configuration; the UI reflects it, it does not manage it.
const integrations = [
  { name: 'Jira', detail: 'Backlog agent files and grooms tickets.' },
  { name: 'Slack', detail: 'Briefings and prep posts land in your channel.' },
  { name: 'Google Meet', detail: 'Zero-touch transcript ingestion (Phase 6).' },
]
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

    <section class="card divide-y divide-line">
      <div v-for="item in integrations" :key="item.name" class="flex items-center justify-between gap-4 px-4 py-3">
        <div>
          <p class="text-sm font-medium">
            {{ item.name }}
          </p>
          <p class="text-xs text-muted">
            {{ item.detail }}
          </p>
        </div>
        <CommonBadge label="Configured via workspace" tone="neutral" />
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
