<template>
  <div class="flex min-h-screen bg-canvas">
    <AppSidebar class="sticky top-0 h-screen" />
    <main class="min-w-0 flex-1 px-6 py-8 md:px-10">
      <div class="mx-auto max-w-6xl">
        <slot />
      </div>
    </main>
  </div>
</template>
