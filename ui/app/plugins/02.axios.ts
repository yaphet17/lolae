import axios from 'axios'
import type { Auth } from 'firebase/auth'

// Axios instance shared by every service. The request interceptor attaches the current Google Identity
// Platform ID token (from the Firebase SDK's current user, refreshed via getIdToken — never cached in
// localStorage); a 401 sends the user to the login page.
export default defineNuxtPlugin({
  name: 'axios',
  setup() {
    const config = useRuntimeConfig()
    const nuxtApp = useNuxtApp()

    const instance = axios.create({
      baseURL: config.public.API_BASE_URL as string,
    })

    instance.interceptors.request.use(async (reqConfig) => {
      const auth = nuxtApp.$firebaseAuth as Auth | undefined
      const user = auth?.currentUser
      if (user) {
        reqConfig.headers.Authorization = `Bearer ${await user.getIdToken()}`
      }
      return reqConfig
    })

    instance.interceptors.response.use(
      response => response,
      (error) => {
        if (error.response?.status === 401 && import.meta.client) {
          navigateTo('/login')
        }
        return Promise.reject(error)
      },
    )

    return {
      provide: {
        axios: instance,
      },
    }
  },
})
