<script setup lang="ts">
const store = useAuthStore()
const { logout } = useAuth()

const nav = [
  { to: '/prospects', label: 'Prospects' },
  { to: '/runs', label: 'Runs' },
  { to: '/upload', label: 'Upload' },
  { to: '/pending-mapping', label: 'Pending' },
  { to: '/settings', label: 'Settings' },
]

async function signOut() {
  await logout()
  await navigateTo('/login')
}
</script>

<template>
  <header class="border-b border-line bg-surface">
    <div class="mx-auto flex max-w-5xl items-center justify-between gap-4 px-4 py-3">
      <NuxtLink to="/prospects" class="flex items-center gap-2">
        <span class="grid h-7 w-7 place-items-center rounded-lg bg-accent text-sm font-bold text-white">L</span>
        <span class="text-lg font-semibold tracking-tight">Lolae</span>
      </NuxtLink>

      <nav class="hidden items-center gap-1 sm:flex">
        <NuxtLink
          v-for="item in nav"
          :key="item.to"
          :to="item.to"
          class="rounded-lg px-3 py-1.5 text-sm text-muted transition-colors hover:bg-canvas hover:text-ink"
          active-class="bg-accent-soft text-accent"
        >
          {{ item.label }}
        </NuxtLink>
      </nav>

      <div class="flex items-center gap-3">
        <span class="hidden text-xs text-muted md:inline">{{ store.email }}</span>
        <button class="btn-ghost px-3 py-1.5 text-xs" @click="signOut">
          Sign out
        </button>
      </div>
    </div>
  </header>
</template>
