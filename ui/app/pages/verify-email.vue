<script setup lang="ts">
definePageMeta({ layout: 'auth' })
useHead({ title: 'Verify your email' })

const store = useAuthStore()
const { resendVerification, reloadUser, logout } = useAuth()

const notice = ref('')
const error = ref('')
const checking = ref(false)
const resending = ref(false)

// Not signed in → nothing to verify. Already through the gate → on with the app.
if (!store.isAuthenticated) {
  await navigateTo('/login')
}
else if (!store.needsVerification) {
  await navigateTo('/prospects')
}

async function checkNow(announce = true) {
  checking.value = true
  error.value = ''
  try {
    if (await reloadUser()) {
      await navigateTo('/prospects')
    }
    else if (announce) {
      notice.value = 'Not verified yet — click the link in the email, then try again.'
    }
  }
  finally {
    checking.value = false
  }
}

async function resend() {
  resending.value = true
  notice.value = ''
  error.value = ''
  try {
    await resendVerification()
    notice.value = 'Verification email sent. Check your inbox (and spam).'
  }
  catch {
    error.value = 'Could not send the email — wait a moment and try again.'
  }
  finally {
    resending.value = false
  }
}

async function signOut() {
  await logout()
  await navigateTo('/login')
}

// Poll quietly so a user who verifies in another tab is let through without clicking anything.
let timer: ReturnType<typeof setInterval> | undefined
onMounted(() => {
  timer = setInterval(() => {
    if (!checking.value) {
      checkNow(false)
    }
  }, 5000)
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <div class="card w-full max-w-sm px-6 py-8">
    <div class="mb-6 flex items-center gap-2">
      <span class="grid h-8 w-8 place-items-center rounded-lg bg-accent text-sm font-bold text-white">L</span>
      <span class="text-xl font-semibold tracking-tight">Lolae</span>
    </div>
    <h1 class="mb-1 text-lg font-semibold">
      Verify your email
    </h1>
    <p class="mb-6 text-sm text-muted">
      We sent a verification link to
      <span class="font-medium text-ink">{{ store.email }}</span>.
      Open it to activate your account, then continue.
    </p>

    <div class="space-y-3">
      <button class="btn-primary w-full" :disabled="checking" @click="checkNow()">
        {{ checking ? 'Checking…' : "I've verified — continue" }}
      </button>
      <button
        class="w-full rounded-lg border border-line px-4 py-2 text-sm font-medium text-ink hover:bg-canvas disabled:opacity-60"
        :disabled="resending"
        @click="resend"
      >
        {{ resending ? 'Sending…' : 'Resend verification email' }}
      </button>
    </div>

    <p v-if="notice" class="mt-4 text-sm text-muted">
      {{ notice }}
    </p>
    <p v-if="error" class="mt-4 text-sm text-rose-600">
      {{ error }}
    </p>

    <p class="mt-6 text-center text-sm text-muted">
      Wrong account?
      <button class="font-medium text-accent hover:underline" @click="signOut">
        Sign out
      </button>
    </p>
  </div>
</template>
