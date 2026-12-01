import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createRouter, createMemoryHistory } from 'vue-router'
import type { Component } from 'vue'
import { i18n } from '@/i18n'
import { routes } from '@/router'

/** Tạo router dùng memory history với cấu hình route thật của app. */
export function createTestRouter() {
  return createRouter({ history: createMemoryHistory(), routes })
}

/** Mount component kèm Pinia, i18n và router. */
export async function mountWithApp(component: Component, initialPath = '/') {
  const pinia = createPinia()
  setActivePinia(pinia)
  const router = createTestRouter()
  await router.push(initialPath)
  await router.isReady()
  const wrapper = mount(component, {
    global: { plugins: [pinia, i18n, router] },
  })
  return { wrapper, router }
}
