import { initializeApp, type FirebaseApp } from 'firebase/app'
import { getAuth, onAuthStateChanged, type Auth } from 'firebase/auth'

// Google Identity Platform is the Firebase Auth SDK pointed at the GCP project. Client-only: the SDK
// keeps the session and issues ID tokens in the browser. Config values are public runtime config.
export default defineNuxtPlugin(async () => {
  const config = useRuntimeConfig()
  const store = useAuthStore()

  const app: FirebaseApp = initializeApp({
    apiKey: config.public.FIREBASE_API_KEY as string,
    authDomain: config.public.FIREBASE_AUTH_DOMAIN as string,
    projectId: config.public.FIREBASE_PROJECT_ID as string,
  })
  const auth: Auth = getAuth(app)
  // Single-workspace scope (SRS §3.2.5): scope auth to a tenant when one is configured.
  const tenantId = config.public.FIREBASE_TENANT_ID as string
  if (tenantId) {
    auth.tenantId = tenantId
  }

  // Resolve once the initial auth state is known so route guards never bounce a signed-in user on
  // first load; the listener stays active to track later sign-in/out.
  await new Promise<void>((resolve) => {
    onAuthStateChanged(auth, (user) => {
      store.setUser(user ? { uid: user.uid, email: user.email } : null)
      resolve()
    })
  })

  return {
    provide: {
      firebaseAuth: auth,
    },
  }
})
