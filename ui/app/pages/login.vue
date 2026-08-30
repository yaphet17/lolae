<script setup lang="ts">
import { FirebaseError } from 'firebase/app'
import type { UserCredential } from 'firebase/auth'

definePageMeta({ layout: 'auth' })

const route = useRoute()
const store = useAuthStore()
const { login } = useAuth()

const email = ref('')
const password = ref('')
const error = ref('')
const submitting = ref(false)

// Already signed in and verified? Skip straight through.
if (store.isAuthenticated && !store.needsVerification) {
  await navigateTo(redirectTarget())
}

function redirectTarget(): string {
  const redirect = route.query.redirect
  return typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/prospects'
}

// A native email+password account that has not verified its email is sent to finish verification.
function routeAfter(credential: UserCredential) {
  const user = credential.user
  const isPassword = user.providerData[0]?.providerId === 'password'
  return navigateTo(isPassword && !user.emailVerified ? '/verify-email' : redirectTarget())
}

async function submit() {
  error.value = ''
  submitting.value = true
  try {
    await routeAfter(await login(email.value, password.value))
  }
  catch (e) {
    error.value = e instanceof FirebaseError
      ? 'Sign-in failed. Check your email and password.'
      : 'Something went wrong. Please try again.'
  }
  finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="card w-full max-w-sm px-6 py-8">
    <div class="mb-6 flex items-center gap-2">
      <span class="grid h-8 w-8 place-items-center rounded-lg bg-accent text-sm font-bold text-white">L</span>
      <span class="text-xl font-semibold tracking-tight">Lolae</span>
    </div>
    <h1 class="mb-1 text-lg font-semibold">
      Sign in
    </h1>
    <p class="mb-6 text-sm text-muted">
      Use your workspace account.
    </p>

    <AuthGoogleButton label="Sign in with Google" @signed-in="navigateTo(redirectTarget())" @error="error = $event" />

    <div class="my-5 flex items-center gap-3 text-xs text-muted">
      <span class="h-px flex-1 bg-line" />
      or
      <span class="h-px flex-1 bg-line" />
    </div>

    <form class="space-y-4" @submit.prevent="submit">
      <div>
        <label class="label" for="email">Email</label>
        <input id="email" v-model="email" type="email" autocomplete="email" required class="input">
      </div>
      <div>
        <label class="label" for="password">Password</label>
        <input id="password" v-model="password" type="password" autocomplete="current-password" required class="input">
      </div>
      <p v-if="error" class="text-sm text-rose-600">
        {{ error }}
      </p>
      <button type="submit" class="btn-primary w-full" :disabled="submitting">
        {{ submitting ? 'Signing in…' : 'Sign in' }}
      </button>
    </form>

    <p class="mt-6 text-center text-sm text-muted">
      New to Lolae?
      <NuxtLink to="/signup" class="font-medium text-accent hover:underline">
        Create an account
      </NuxtLink>
    </p>
  </div>
</template>
