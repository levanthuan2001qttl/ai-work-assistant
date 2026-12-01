import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { AlertTriangle } from '@lucide/vue'
import StatTile from '../components/StatTile.vue'

describe('StatTile', () => {
  it('cập nhật con số khi giá trị thay đổi (lỗi đã gặp: số không đổi sau khi tick hoàn thành)', async () => {
    const wrapper = mount(StatTile, {
      props: { label: 'Quá hạn', value: 1, icon: AlertTriangle, tone: 'critical' },
    })
    expect(wrapper.get('[data-testid="stat-value"]').text()).toBe('1')
    expect(wrapper.classes()).toContain('border-destructive/40')

    await wrapper.setProps({ value: 0 })

    expect(wrapper.get('[data-testid="stat-value"]').text()).toBe('0')
    // Không còn quá hạn thì không còn nhấn mạnh màu đỏ
    expect(wrapper.classes()).not.toContain('border-destructive/40')
  })

  it('định dạng số lớn có dấu phân cách', () => {
    const wrapper = mount(StatTile, {
      props: { label: 'Cần làm', value: 1284, icon: AlertTriangle },
    })

    expect(wrapper.get('[data-testid="stat-value"]').text()).toBe(
      new Intl.NumberFormat().format(1284),
    )
  })
})
