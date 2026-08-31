<script setup lang="ts">
definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'Upload transcript' })

const { $uploadService } = useNuxtApp()

const content = ref('')
const occurredAt = ref('')
const submitting = ref(false)
const error = ref('')

function onFile(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  const reader = new FileReader()
  reader.onload = () => { content.value = String(reader.result ?? '') }
  reader.readAsText(file)
}

async function submit() {
  error.value = ''
  if (!content.value.trim()) {
    error.value = 'Paste a transcript or choose a .txt/.vtt file first.'
    return
  }
  submitting.value = true
  const res = await $uploadService.upload({
    content: content.value,
    occurredAt: occurredAt.value ? new Date(occurredAt.value).toISOString() : undefined,
  })
  submitting.value = false
  if (res.isSuccessResponse() && res.data) {
    await navigateTo(`/runs/${res.data.runId}`)
  } else {
    error.value = res.error?.message ?? 'Upload failed. Please try again.'
  }
}
</script>

<template>
  <div class="mx-auto max-w-2xl space-y-6">
    <div>
      <h1 class="font-display text-3xl font-extrabold tracking-tight">
        Upload transcript
      </h1>
      <p class="text-sm text-muted">
        Paste a call transcript or choose a .txt/.vtt file. The fleet takes it from there.
      </p>
    </div>

    <form class="card space-y-4 p-4" @submit.prevent="submit">
      <div>
        <label class="label" for="file">Transcript file (optional)</label>
        <input id="file" type="file" accept=".txt,.vtt,text/plain" class="text-sm" @change="onFile">
      </div>
      <div>
        <label class="label" for="content">Transcript</label>
        <textarea id="content" v-model="content" rows="12" class="input font-mono text-xs" placeholder="Rep: Thanks for the call…" />
      </div>
      <div>
        <label class="label" for="occurred">Call date (optional)</label>
        <input id="occurred" v-model="occurredAt" type="datetime-local" class="input max-w-xs">
      </div>
      <p v-if="error" class="text-sm text-danger">
        {{ error }}
      </p>
      <div class="flex justify-end">
        <button type="submit" class="btn-primary" :disabled="submitting">
          {{ submitting ? 'Uploading…' : 'Upload & run' }}
        </button>
      </div>
    </form>
  </div>
</template>
