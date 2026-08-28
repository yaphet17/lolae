<script setup lang="ts">
type Tone = 'neutral' | 'positive' | 'warning' | 'danger' | 'accent'

const props = withDefaults(defineProps<{ label: string, tone?: Tone }>(), {
  tone: 'neutral',
})

const tones: Record<Tone, string> = {
  neutral: 'bg-slate-100 text-slate-700',
  positive: 'bg-emerald-100 text-emerald-800',
  warning: 'bg-amber-100 text-amber-800',
  danger: 'bg-rose-100 text-rose-800',
  accent: 'bg-accent-soft text-accent',
}
</script>

<template>
  <span
    class="inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium"
    :class="tones[props.tone]"
  >
    {{ props.label }}
  </span>
</template>
