<script setup lang="ts">
defineProps<{ title: string, hint?: string }>()
</script>

<template>
  <div class="card flex flex-col items-center justify-center gap-1 px-6 py-12 text-center">
    <p class="font-medium text-ink">
      {{ title }}
    </p>
    <p v-if="hint" class="text-sm text-muted">
      {{ hint }}
    </p>
    <slot />
  </div>
</template>
