<script setup lang="ts">
import { FirebaseError } from 'firebase/app'

definePageMeta({ layout: 'auth' })
useHead({ title: 'Create account' })

const route = useRoute()
const store = useAuthStore()
const { signup } = useAuth()

const email = ref('')
const password = ref('')
const error = ref('')
const submitting = ref(false)

// Already signed in and verified? Nothing to sign up for.
if (store.isAuthenticated && !store.needsVerification) {
  await navigateTo(redirectTarget())
}

function redirectTarget(): string {
  const redirect = route.query.redirect
  return typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/prospects'
}

function messageFor(e: unknown): string {
  if (e instanceof FirebaseError) {
    if (e.code === 'auth/email-already-in-use') {
      return 'That email already has an account. Try signing in instead.'
    }
    if (e.code === 'auth/weak-password') {
      return 'Password is too weak — use at least 6 characters.'
    }
    if (e.code === 'auth/invalid-email') {
      return 'That email address looks invalid.'
    }
  }
  return 'Could not create your account. Please try again.'
}

async function submit() {
  error.value = ''
  submitting.value = true
  try {
    await signup(email.value, password.value)
    // Firebase signs the new (unverified) user in; the verification page takes it from here.
    await navigateTo('/verify-email')
  }
  catch (e) {
    error.value = messageFor(e)
  }
  finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="flex w-full">
    <!-- Brand side -->
    <div class="relative m-5 hidden w-[46%] flex-shrink-0 flex-col justify-between overflow-hidden rounded-3xl bg-ink p-14 lg:flex">
      <div class="pointer-events-none absolute -bottom-32 -left-32 h-[26rem] w-[26rem] rounded-full bg-accent/25" />
      <AppLogo size="sm" invert />
      <div class="relative space-y-6">
        <h2 class="font-display text-4xl font-extrabold leading-tight tracking-tight text-white">
          Set up your agent fleet in minutes.
        </h2>
        <ul class="space-y-3">
          <li class="flex items-center gap-3">
            <span class="grid h-6 w-6 flex-shrink-0 place-items-center rounded-full bg-accent text-xs font-bold text-white">1</span>
            <span class="text-sm text-white/90">Create your account</span>
          </li>
          <li class="flex items-center gap-3">
            <span class="grid h-6 w-6 flex-shrink-0 place-items-center rounded-full border border-white/25 text-xs font-bold text-white/60">2</span>
            <span class="text-sm text-white/60">Connect Meet, Slack, and Jira</span>
          </li>
          <li class="flex items-center gap-3">
            <span class="grid h-6 w-6 flex-shrink-0 place-items-center rounded-full border border-white/25 text-xs font-bold text-white/60">3</span>
            <span class="text-sm text-white/60">Take your next call — follow-up is handled</span>
          </li>
        </ul>
      </div>
      <p class="relative text-xs text-white/45">
        Per-workspace connections. Your tokens are encrypted, write-only, and never shown again.
      </p>
    </div>

    <!-- Form side -->
    <div class="flex flex-1 flex-col items-center justify-center px-6 py-8">
      <div class="w-full max-w-sm space-y-6">
        <div class="space-y-2">
          <h1 class="font-display text-3xl font-extrabold tracking-tight">
            Create your account
          </h1>
          <p class="text-sm text-muted">
            Free while Lolae is in early access.
          </p>
        </div>

        <AuthGoogleButton label="Sign up with Google" @signed-in="navigateTo(redirectTarget())" @error="error = $event" />

        <div class="flex items-center gap-3 text-xs text-muted">
          <span class="h-px flex-1 bg-line" />
          or with email
          <span class="h-px flex-1 bg-line" />
        </div>

        <form class="space-y-4" @submit.prevent="submit">
          <div>
            <label class="label" for="email">Work email</label>
            <input id="email" v-model="email" type="email" autocomplete="email" required class="input" placeholder="you@company.com">
          </div>
          <div>
            <label class="label" for="password">Password</label>
            <input
              id="password" v-model="password" type="password" autocomplete="new-password"
              required minlength="6" class="input" placeholder="At least 6 characters"
            >
          </div>
          <p v-if="error" class="text-sm text-danger">
            {{ error }}
          </p>
          <button type="submit" class="btn-primary w-full" :disabled="submitting">
            {{ submitting ? 'Creating account…' : 'Create account' }}
          </button>
        </form>

        <div class="flex items-start gap-3 rounded-xl bg-warning-soft px-4 py-3">
          <svg class="mt-0.5 h-4 w-4 flex-shrink-0 text-warning" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="5" width="18" height="14" rx="2" />
            <path d="M3 7l9 6 9-6" />
          </svg>
          <p class="text-xs leading-relaxed text-warning">
            We'll send a verification link — confirm your email before your workspace opens.
          </p>
        </div>

        <p class="text-center text-sm text-muted">
          Already have an account?
          <NuxtLink to="/login" class="link">
            Log in
          </NuxtLink>
        </p>
      </div>
    </div>
  </div>
</template>
