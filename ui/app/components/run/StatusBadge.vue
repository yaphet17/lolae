<script setup lang="ts">
import type { RunStatus } from '~/type/lolae'

const props = defineProps<{ status: RunStatus }>()
</script>

<template>
  <CommonBadge :label="titleCase(props.status)" :tone="runStatusTone(props.status)" />
</template>
