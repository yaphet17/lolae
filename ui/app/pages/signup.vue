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
  <div class="card w-full max-w-sm px-6 py-8">
    <div class="mb-6 flex items-center gap-2">
      <span class="grid h-8 w-8 place-items-center rounded-lg bg-accent text-sm font-bold text-white">L</span>
      <span class="text-xl font-semibold tracking-tight">Lolae</span>
    </div>
    <h1 class="mb-1 text-lg font-semibold">
      Create your account
    </h1>
    <p class="mb-6 text-sm text-muted">
      Start turning meetings into follow-through.
    </p>

    <AuthGoogleButton label="Sign up with Google" @signed-in="navigateTo(redirectTarget())" @error="error = $event" />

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
        <input
          id="password" v-model="password" type="password" autocomplete="new-password"
          required minlength="6" class="input"
        >
        <p class="mt-1 text-xs text-muted">
          At least 6 characters.
        </p>
      </div>
      <p v-if="error" class="text-sm text-rose-600">
        {{ error }}
      </p>
      <button type="submit" class="btn-primary w-full" :disabled="submitting">
        {{ submitting ? 'Creating account…' : 'Create account' }}
      </button>
    </form>

    <p class="mt-6 text-center text-sm text-muted">
      Already have an account?
      <NuxtLink to="/login" class="font-medium text-accent hover:underline">
        Sign in
      </NuxtLink>
    </p>
  </div>
</template>
