<script setup lang="ts">
// The Lolae text logo: a lowercase wordmark in Bricolage Grotesque with an orange period.
// Renders as a NuxtLink when `to` is given, otherwise as a plain span.
type Size = 'sm' | 'md' | 'lg'

const props = withDefaults(defineProps<{ to?: string, size?: Size, invert?: boolean }>(), {
  to: undefined,
  size: 'md',
  invert: false,
})

const sizes: Record<Size, string> = {
  sm: 'text-xl',
  md: 'text-2xl',
  lg: 'text-3xl',
}
</script>

<template>
  <component
    :is="props.to ? resolveComponent('NuxtLink') : 'span'"
    :to="props.to"
    class="inline-flex select-none font-display font-extrabold tracking-[-0.02em]"
    :class="[sizes[props.size], props.invert ? 'text-white' : 'text-ink']"
  >
    lolae<span class="text-accent">.</span>
  </component>
</template>
