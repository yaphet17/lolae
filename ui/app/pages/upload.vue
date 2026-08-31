<script setup lang="ts">
definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'Upload transcript' })

const { $uploadService } = useNuxtApp()

const content = ref('')
const occurredAt = ref('')
const submitting = ref(false)
const error = ref('')

const fileInput = ref<HTMLInputElement | null>(null)
const dragging = ref(false)
const fileName = ref('')

function readFile(file: File) {
  fileName.value = file.name
  const reader = new FileReader()
  reader.onload = () => { content.value = String(reader.result ?? '') }
  reader.readAsText(file)
}

function onFile(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (file) readFile(file)
}

function onDrop(event: DragEvent) {
  dragging.value = false
  const file = event.dataTransfer?.files?.[0]
  if (file) readFile(file)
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
        <label class="label">Transcript file (optional)</label>
        <div
          class="flex cursor-pointer flex-col items-center justify-center gap-2 rounded-xl border-[1.5px] border-dashed px-6 py-8 text-center transition-colors"
          :class="dragging ? 'border-accent bg-accent-soft/40' : 'border-line hover:border-accent hover:bg-canvas'"
          role="button"
          tabindex="0"
          @click="fileInput?.click()"
          @keydown.enter.prevent="fileInput?.click()"
          @keydown.space.prevent="fileInput?.click()"
          @dragover.prevent="dragging = true"
          @dragenter.prevent="dragging = true"
          @dragleave.prevent="dragging = false"
          @drop.prevent="onDrop"
        >
          <svg class="h-8 w-8 text-muted" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round">
            <path d="M12 16V4m0 0L8 8m4-4 4 4" />
            <path d="M4 16v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2" />
          </svg>
          <p v-if="fileName" class="text-sm font-medium text-ink">
            {{ fileName }}
          </p>
          <template v-else>
            <p class="text-sm font-medium text-ink">
              Drop a transcript here, or click to browse
            </p>
            <p class="text-xs text-muted">
              .txt or .vtt files
            </p>
          </template>
          <input
            id="file"
            ref="fileInput"
            type="file"
            accept=".txt,.vtt,text/plain"
            class="sr-only"
            @change="onFile"
          >
        </div>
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
