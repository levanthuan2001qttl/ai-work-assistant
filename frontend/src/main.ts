import './assets/main.css'
import 'vue-sonner/style.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { VueQueryPlugin, QueryClient } from '@tanstack/vue-query'

import App from './App.vue'
import router from './router'
import { createAuthGuard, pageTitle } from './router/guards'
import { i18n } from './i18n'
import { http } from './api/client'

const app = createApp(App)

app.use(createPinia())
app.use(i18n)
app.use(VueQueryPlugin, {
  queryClient: new QueryClient({
    defaultOptions: {
      queries: { staleTime: 30_000, retry: 1, refetchOnWindowFocus: true },
    },
  }),
})

router.beforeEach(createAuthGuard(() => http.refreshAccessToken()))
router.afterEach((to) => {
  document.title = pageTitle(to, (key) => i18n.global.t(key))
})
app.use(router)

document.documentElement.lang = i18n.global.locale.value
app.mount('#app')
