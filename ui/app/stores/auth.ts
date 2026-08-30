import { defineStore } from 'pinia'

export interface AuthUser {
  uid: string
  email: string | null
  emailVerified: boolean
  // The Identity Platform sign-in method ('password', 'google.com', …); null when not resolvable.
  providerId: string | null
}

/** Owns the signed-in user's identity. Firebase is the source of truth; the client plugin pushes state here. */
export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: null as AuthUser | null,
    // False until Firebase has reported the initial auth state, so guards don't bounce a signed-in user.
    ready: false,
  }),
  getters: {
    isAuthenticated: state => state.user !== null,
    email: state => state.user?.email ?? null,
    // A native email+password account must verify its email; federated providers already vouch for it.
    needsVerification: state =>
      state.user !== null && state.user.providerId === 'password' && !state.user.emailVerified,
  },
  actions: {
    setUser(user: AuthUser | null) {
      this.user = user
      this.ready = true
    },
  },
})
