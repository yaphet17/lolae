<script setup lang="ts">
definePageMeta({ middleware: 'authenticated' })
useHead({ title: 'Pending mapping' })
</script>

<template>
  <div class="space-y-6">
    <div>
      <h1 class="text-2xl font-semibold tracking-tight">
        Pending mapping
      </h1>
      <p class="text-sm text-muted">
        Calls whose prospect could not be resolved automatically wait here for a one-click match.
      </p>
    </div>

    <CommonEmptyState
      title="Nothing waiting"
      hint="Meet ingestion and the resolve-to-prospect queue arrive with Google Meet (Phase 6). Uploads resolve the prospect from the transcript, so they never land here."
    />
  </div>
</template>
