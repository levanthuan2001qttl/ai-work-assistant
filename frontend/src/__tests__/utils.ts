import { mount, type VueWrapper } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createRouter, createMemoryHistory } from 'vue-router'
import { QueryClient, VueQueryPlugin } from '@tanstack/vue-query'
import type { Component } from 'vue'
import { i18n } from '@/i18n'
import { routes } from '@/router'

const mounted = new Set<VueWrapper>()

/** Tạo router dùng memory history với cấu hình route thật của app. */
export function createTestRouter() {
  return createRouter({ history: createMemoryHistory(), routes })
}

/** Mount component kèm Pinia, i18n, TanStack Query và router. Tự gỡ sau mỗi test (xem setup.ts). */
export async function mountWithApp(component: Component, initialPath = '/') {
  const pinia = createPinia()
  setActivePinia(pinia)
  const router = createTestRouter()
  await router.push(initialPath)
  await router.isReady()
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  const wrapper = mount(component, {
    global: { plugins: [pinia, i18n, router, [VueQueryPlugin, { queryClient }]] },
    attachTo: document.body,
  })
  mounted.add(wrapper)
  return { wrapper, router, queryClient }
}

/** Gỡ mọi component đã mount (phải chạy trước khi xóa DOM). */
export function unmountAll() {
  for (const wrapper of mounted) {
    wrapper.unmount()
  }
  mounted.clear()
}

/** Chờ điều hướng: trang được tải lười (lazy-load) nên cần lâu hơn mặc định 1 giây khi chạy cả bộ test. */
export const NAV_WAIT = { timeout: 5000 }
