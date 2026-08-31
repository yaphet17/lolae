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
  <div class="flex w-full">
    <!-- Form side -->
    <div class="flex w-full flex-col px-6 py-8 lg:w-[52%] lg:px-24">
      <AppLogo to="/" size="sm" />
      <div class="flex flex-1 flex-col justify-center py-10">
        <div class="mx-auto w-full max-w-sm space-y-6">
          <div class="space-y-2">
            <h1 class="font-display text-3xl font-extrabold tracking-tight">
              Welcome back
            </h1>
            <p class="text-sm text-muted">
              Log in to see what your agents did while you were on calls.
            </p>
          </div>

          <AuthGoogleButton label="Continue with Google" @signed-in="navigateTo(redirectTarget())" @error="error = $event" />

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
              <input id="password" v-model="password" type="password" autocomplete="current-password" required class="input" placeholder="••••••••••">
            </div>
            <p v-if="error" class="text-sm text-danger">
              {{ error }}
            </p>
            <button type="submit" class="btn-primary w-full" :disabled="submitting">
              {{ submitting ? 'Logging in…' : 'Log in' }}
            </button>
          </form>

          <p class="text-center text-sm text-muted">
            New to Lolae?
            <NuxtLink to="/signup" class="link">
              Create an account
            </NuxtLink>
          </p>
        </div>
      </div>
    </div>

    <!-- Brand side -->
    <div class="relative m-5 hidden flex-1 overflow-hidden rounded-3xl bg-accent p-14 lg:flex lg:flex-col lg:justify-end">
      <div class="pointer-events-none absolute -right-28 -top-28 h-96 w-96 rounded-full bg-white/15" />
      <div class="relative space-y-3">
        <h2 class="font-display text-4xl font-extrabold leading-tight tracking-tight text-white">
          Every promise kept.<br>Every call on the record.
        </h2>
        <p class="text-white/85">
          Your agent fleet works through follow-ups while you move to the next call.
        </p>
      </div>
    </div>
  </div>
</template>
