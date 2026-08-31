<script setup lang="ts">
type Tone = 'neutral' | 'positive' | 'warning' | 'danger' | 'accent'

const props = withDefaults(defineProps<{ label: string, tone?: Tone }>(), {
  tone: 'neutral',
})

const tones: Record<Tone, string> = {
  neutral: 'bg-wash text-[#55463f]',
  positive: 'bg-success-soft text-success',
  warning: 'bg-warning-soft text-warning',
  danger: 'bg-danger-soft text-danger',
  accent: 'bg-accent-soft text-accent-deep',
}
</script>

<template>
  <span
    class="inline-flex items-center rounded-full px-2.5 py-1 text-xs font-semibold"
    :class="tones[props.tone]"
  >
    {{ props.label }}
  </span>
</template>
