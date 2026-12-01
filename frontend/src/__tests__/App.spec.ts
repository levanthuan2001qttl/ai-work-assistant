import { describe, it, expect, afterEach, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'
import App from '../App.vue'
import { mountWithApp } from './utils'
import { setLocale } from '@/i18n'

describe('App shell', () => {
  afterEach(() => {
    setLocale('vi')
  })

  it('hiển thị trang đăng nhập trong AuthLayout', async () => {
    const { wrapper } = await mountWithApp(App, '/login')
    await flushPromises()

    expect(wrapper.get('h1').text()).toBe('Đăng nhập')
    expect(wrapper.text()).toContain('AI Work Assistant')
  })

  it('chuyển giữa đăng nhập và đăng ký', async () => {
    const { wrapper, router } = await mountWithApp(App, '/login')
    await flushPromises()

    // Trang được lazy-load nên cần chờ tới khi điều hướng xong
    await wrapper.get('a[href="/register"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('h1').text()).toBe('Tạo tài khoản'))
    expect(router.currentRoute.value.name).toBe('register')

    await wrapper.get('a[href="/login"]').trigger('click')
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('login'))
  })

  it('đổi ngôn ngữ bằng nút chuyển ngôn ngữ', async () => {
    const { wrapper } = await mountWithApp(App, '/login')
    await flushPromises()

    const enButton = wrapper.findAll('button').find((b) => b.text() === 'EN')
    await enButton?.trigger('click')

    expect(wrapper.get('h1').text()).toBe('Sign in')
    expect(enButton?.attributes('aria-pressed')).toBe('true')
  })

  it.each([
    ['/dashboard', 'Tổng quan'],
    ['/tasks', 'Công việc'],
    ['/settings', 'Cài đặt'],
  ])('hiển thị trang %s trong AppLayout', async (path, title) => {
    const { wrapper } = await mountWithApp(App, path)
    await flushPromises()

    expect(wrapper.get('h1').text()).toBe(title)
    expect(wrapper.findAll('nav a').length).toBeGreaterThanOrEqual(3)
  })

  it('trang 404 có nút về trang chủ', async () => {
    const { wrapper, router } = await mountWithApp(App, '/khong-ton-tai')
    await flushPromises()

    expect(wrapper.text()).toContain('404')
    await wrapper.get('button').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.name).toBe('dashboard')
  })
})
