import type { Config } from 'tailwindcss'

export default <Partial<Config>>{
  content: [
    './app/components/**/*.{vue,js,ts}',
    './app/layouts/**/*.vue',
    './app/pages/**/*.vue',
    './app/composables/**/*.{js,ts}',
    './app/plugins/**/*.{js,ts}',
    './app/app.vue',
  ],
  theme: {
    extend: {
      colors: {
        // Lolae design tokens. Warm, calm, read-mostly. One accent (orange) for actions.
        ink: '#201515',
        muted: '#6f5f58',
        line: '#ede3da',
        surface: '#ffffff',
        canvas: '#fffbf7',
        wash: '#f6ede5',
        accent: '#ff4a1e',
        'accent-deep': '#e23d14',
        'accent-soft': '#fff0ea',
        // Semantic state colors, each with a soft wash for chips and badges.
        success: '#1e7a4c',
        'success-soft': '#e8f5ee',
        warning: '#b45309',
        'warning-soft': '#fbf0e1',
        danger: '#c0330e',
        'danger-soft': '#fceae3',
      },
      fontFamily: {
        // Instrument Sans is the body face; Bricolage Grotesque carries display type and the logo.
        sans: ['Instrument Sans', 'ui-sans-serif', 'system-ui', '-apple-system', 'Segoe UI', 'Roboto', 'Helvetica', 'Arial', 'sans-serif'],
        display: ['Bricolage Grotesque', 'Avenir Next', 'ui-sans-serif', 'system-ui', 'Segoe UI', 'sans-serif'],
      },
    },
  },
}
