<script setup lang="ts">
// The app opens on the prospect list.
definePageMeta({ middleware: 'authenticated' })
await navigateTo('/prospects', { replace: true })
</script>

<template>
  <div />
</template>
