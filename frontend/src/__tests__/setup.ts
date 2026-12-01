import { afterEach } from 'vitest'
import { unmountAll } from './utils'

// Gỡ component trước rồi mới xóa DOM, để không còn listener (phím tắt, toast...) sót lại sang test sau.
// Các file test không tự xóa document.body (hook afterEach chạy theo thứ tự ngược nên sẽ xóa trước khi gỡ).
afterEach(() => {
  unmountAll()
  document.body.innerHTML = ''
})
