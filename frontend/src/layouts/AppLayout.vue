<script setup lang="ts">
import { RouterLink, RouterView } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { LayoutDashboard, ListTodo, LogOut, Settings } from '@lucide/vue'
import AppLanguageSwitcher from '@/components/AppLanguageSwitcher.vue'
import { Button } from '@/components/ui/button'
import { useSessionStore } from '@/stores/session'
import { useLogoutMutation } from '@/features/auth/queries'

const { t } = useI18n()
const session = useSessionStore()
const { mutate: logout, isPending: loggingOut } = useLogoutMutation()

const navItems = [
  { name: 'dashboard', labelKey: 'nav.dashboard', icon: LayoutDashboard },
  { name: 'tasks', labelKey: 'nav.tasks', icon: ListTodo },
  { name: 'settings', labelKey: 'nav.settings', icon: Settings },
] as const
</script>

<template>
  <div class="flex min-h-screen flex-col md:flex-row">
    <!-- Sidebar (desktop) -->
    <aside
      class="hidden w-60 shrink-0 flex-col border-r bg-sidebar p-4 text-sidebar-foreground md:flex"
    >
      <p class="mb-6 px-2 text-lg font-semibold">{{ t('app.name') }}</p>
      <nav class="flex flex-col gap-1" :aria-label="t('app.name')">
        <RouterLink
          v-for="item in navItems"
          :key="item.name"
          :to="{ name: item.name }"
          class="flex items-center gap-2 rounded-md px-3 py-2 text-sm font-medium hover:bg-sidebar-accent hover:text-sidebar-accent-foreground"
          active-class="bg-sidebar-accent text-sidebar-accent-foreground"
        >
          <component :is="item.icon" class="size-4" aria-hidden="true" />
          {{ t(item.labelKey) }}
        </RouterLink>
      </nav>
      <div class="mt-auto space-y-3 px-2">
        <p v-if="session.user" class="truncate text-sm font-medium" data-testid="current-user">
          {{ session.user.fullName }}
        </p>
        <div class="flex items-center justify-between gap-2">
          <AppLanguageSwitcher />
          <Button
            variant="ghost"
            size="sm"
            :disabled="loggingOut"
            data-testid="logout"
            @click="logout()"
          >
            <LogOut aria-hidden="true" />
            {{ t('auth.logout') }}
          </Button>
        </div>
      </div>
    </aside>

    <!-- Header (mobile) -->
    <header class="flex items-center justify-between border-b bg-background px-4 py-3 md:hidden">
      <p class="font-semibold">{{ t('app.name') }}</p>
      <div class="flex items-center gap-1">
        <AppLanguageSwitcher />
        <Button
          variant="ghost"
          size="icon-sm"
          :aria-label="t('auth.logout')"
          :disabled="loggingOut"
          @click="logout()"
        >
          <LogOut aria-hidden="true" />
        </Button>
      </div>
    </header>

    <main class="flex-1 px-4 pt-6 pb-24 md:px-8 md:pb-8">
      <RouterView />
    </main>

    <!-- Bottom navigation (mobile) -->
    <nav
      class="fixed inset-x-0 bottom-0 flex border-t bg-background md:hidden"
      :aria-label="t('app.name')"
    >
      <RouterLink
        v-for="item in navItems"
        :key="item.name"
        :to="{ name: item.name }"
        class="flex flex-1 flex-col items-center gap-1 py-2 text-xs font-medium text-muted-foreground"
        active-class="text-foreground"
      >
        <component :is="item.icon" class="size-5" aria-hidden="true" />
        {{ t(item.labelKey) }}
      </RouterLink>
    </nav>
  </div>
</template>
