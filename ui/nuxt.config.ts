export default defineNuxtConfig({
  compatibilityDate: '2025-07-15',

  // Single-page app: auth and ID-token issuance live entirely in the browser (Firebase JS SDK), so the
  // read-mostly UI renders client-side rather than server-rendering protected content.
  ssr: false,

  app: {
    head: {
      title: 'Lolae',
      titleTemplate: '%s · Lolae',
      meta: [{ name: 'viewport', content: 'width=device-width, initial-scale=1' }],
      link: [
        { rel: 'preconnect', href: 'https://fonts.googleapis.com' },
        { rel: 'preconnect', href: 'https://fonts.gstatic.com', crossorigin: '' },
        {
          rel: 'stylesheet',
          href: 'https://fonts.googleapis.com/css2?family=Bricolage+Grotesque:opsz,wght@12..96,400..800&family=Instrument+Sans:wght@400;500;600;700&display=swap',
        },
      ],
    },
  },

  css: ['~/main.css'],

  modules: [
    '@nuxt/eslint',
    '@pinia/nuxt',
    '@nuxtjs/tailwindcss',
    '@vueuse/nuxt',
  ],

  tailwindcss: {
    cssPath: false,
  },

  devtools: { enabled: true },

  // Public runtime config. Defaults target the local `api` backend and are overridden at runtime by
  // NUXT_PUBLIC_* environment variables per environment. The Firebase/Identity Platform web config is
  // public (not secret) but kept out of source so environments stay swappable.
  runtimeConfig: {
    public: {
      API_BASE_URL: 'http://localhost:8080',
      FIREBASE_API_KEY: '',
      FIREBASE_AUTH_DOMAIN: '',
      FIREBASE_PROJECT_ID: 'lolae-506710',
      FIREBASE_TENANT_ID: '',
    },
  },
})
