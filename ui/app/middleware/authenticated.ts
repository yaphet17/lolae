// Route guard for protected pages. The firebase client plugin resolves the initial auth state before
// the app mounts, so by the time this runs the auth store is ready. An unauthenticated visitor is sent
// to the login page with a redirect back to where they were headed; a signed-in but unverified
// email+password account is sent to the verification page until it completes the flow.
export default defineNuxtRouteMiddleware((to) => {
  const store = useAuthStore()
  if (!store.isAuthenticated) {
    return navigateTo({ path: '/login', query: { redirect: to.fullPath } })
  }
  if (store.needsVerification) {
    return navigateTo('/verify-email')
  }
})
