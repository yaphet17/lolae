<script setup lang="ts">
// Small "i" trigger that reveals a styled popover on hover or keyboard focus.
// Used on settings cards to explain how to create a token and which scopes it needs.
withDefaults(defineProps<{ label?: string }>(), { label: 'More info' })
</script>

<template>
  <span class="group relative inline-flex align-middle">
    <button
      type="button"
      :aria-label="label"
      class="grid h-4 w-4 cursor-help place-items-center rounded-full bg-wash text-[10px] font-bold text-muted transition-colors hover:bg-accent-soft hover:text-accent-deep focus:outline-none focus-visible:ring-2 focus-visible:ring-accent"
    >
      i
    </button>
    <span
      role="tooltip"
      class="pointer-events-none invisible absolute left-0 top-full z-20 mt-2 w-72 max-w-[calc(100vw-3rem)] rounded-xl border border-line bg-surface p-3 text-left text-xs font-normal leading-relaxed text-ink opacity-0 shadow-[0_16px_40px_rgba(32,21,21,0.16)] transition-opacity duration-150 group-hover:visible group-hover:opacity-100 group-focus-within:visible group-focus-within:opacity-100"
    >
      <slot />
    </span>
  </span>
</template>
