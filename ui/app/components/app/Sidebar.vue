<script setup lang="ts">
import type { CrmProposal, PendingMapping } from '~/type/lolae'

const store = useAuthStore()
const { logout } = useAuth()
const { $mappingService, $crmService } = useNuxtApp()

const nav = [
  { to: '/prospects', label: 'Prospects', icon: 'prospects' },
  { to: '/runs', label: 'Runs', icon: 'runs' },
  { to: '/upload', label: 'Upload transcript', icon: 'upload' },
  { to: '/pending-mapping', label: 'Pending mappings', icon: 'pending' },
  { to: '/crm-review', label: 'CRM review', icon: 'crm' },
  { to: '/settings', label: 'Settings', icon: 'settings' },
] as const

// Shares the pending-mapping page's data key, so resolving a mapping there refreshes this badge too.
const { data: mappings } = useAsyncData<PendingMapping[]>(
  'pending-mappings',
  async () => {
    const res = await $mappingService.list()
    return res.isSuccessResponse() ? (res.data ?? []) : []
  },
  { default: () => [] },
)
const pendingCount = computed(() => mappings.value?.length ?? 0)

// Shares the crm-review page's data key, so approving a proposal there refreshes this badge too.
const { data: crmProposals } = useAsyncData<CrmProposal[]>(
  'crm-proposals',
  async () => {
    const res = await $crmService.proposals()
    return res.isSuccessResponse() ? (res.data ?? []) : []
  },
  { default: () => [] },
)
const crmCount = computed(() => crmProposals.value?.length ?? 0)

function badgeCount(icon: string) {
  return icon === 'pending' ? pendingCount.value : icon === 'crm' ? crmCount.value : 0
}

const initials = computed(() => {
  const local = store.email?.split('@')[0] ?? ''
  const parts = local.split(/[.\-_]/).filter(Boolean)
  const letters = parts.length >= 2 ? parts[0]![0]! + parts[1]![0]! : local.slice(0, 2)
  return letters.toUpperCase() || '—'
})

async function signOut() {
  await logout()
  await navigateTo('/login')
}
</script>

<template>
  <aside class="flex w-64 flex-shrink-0 flex-col border-r border-line bg-surface">
    <div class="px-6 pb-5 pt-6">
      <AppLogo to="/prospects" size="md" />
    </div>

    <nav class="flex flex-col gap-1 px-3">
      <NuxtLink
        v-for="item in nav"
        :key="item.to"
        :to="item.to"
        class="flex items-center justify-between gap-3 rounded-xl px-3 py-2.5 text-sm font-semibold text-[#55463f] transition-colors hover:bg-canvas"
        active-class="!bg-accent-soft !text-accent-deep"
      >
        <span class="flex items-center gap-3">
          <svg class="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">
            <template v-if="item.icon === 'prospects'">
              <circle cx="9" cy="8" r="3.2" />
              <path d="M3.5 19c.6-3 2.8-4.6 5.5-4.6s4.9 1.6 5.5 4.6" />
              <circle cx="16.5" cy="9.5" r="2.4" />
              <path d="M16 14.6c2.3.2 4 1.6 4.5 4" />
            </template>
            <template v-else-if="item.icon === 'runs'">
              <path d="M3 12h4l2.5-6.5L14 18l2.5-6H21" />
            </template>
            <template v-else-if="item.icon === 'upload'">
              <path d="M12 16V5" />
              <path d="M6.5 10L12 4.5 17.5 10" />
              <path d="M4 19.5h16" />
            </template>
            <template v-else-if="item.icon === 'pending'">
              <path d="M3 13h4.5l2 3h5l2-3H21" />
              <path d="M5 6h14l2 7v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5z" />
            </template>
            <template v-else-if="item.icon === 'crm'">
              <path d="M4 7.5C4 6 6.7 5 12 5s8 1 8 2.5-2.7 2.5-8 2.5-8-1-8-2.5z" />
              <path d="M4 7.5v9C4 18 6.7 19 12 19s8-1 8-2.5v-9" />
              <path d="M4 12c0 1.5 2.7 2.5 8 2.5s8-1 8-2.5" />
            </template>
            <template v-else-if="item.icon === 'settings'">
              <path d="M4 7h16M4 12h16M4 17h16" />
              <circle cx="9" cy="7" r="2" fill="currentColor" />
              <circle cx="15" cy="12" r="2" fill="currentColor" />
              <circle cx="8" cy="17" r="2" fill="currentColor" />
            </template>
          </svg>
          {{ item.label }}
        </span>
        <span
          v-if="badgeCount(item.icon) > 0"
          class="inline-flex h-5 min-w-[20px] items-center justify-center rounded-full bg-accent px-1.5 text-[11px] font-bold text-white"
        >
          {{ badgeCount(item.icon) }}
        </span>
      </NuxtLink>
    </nav>

    <div class="flex-1" />

    <div class="m-3 flex items-center gap-3 rounded-xl border border-line bg-canvas p-3">
      <span class="grid h-9 w-9 flex-shrink-0 place-items-center rounded-full bg-ink text-xs font-bold text-white">
        {{ initials }}
      </span>
      <div class="min-w-0 flex-1">
        <p class="truncate text-xs text-muted">
          {{ store.email }}
        </p>
        <button class="text-xs font-semibold text-accent-deep hover:underline" @click="signOut">
          Sign out
        </button>
      </div>
    </div>
  </aside>
</template>
