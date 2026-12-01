export default {
  app: {
    name: 'AI Work Assistant',
    tagline: 'Trợ lý công việc cá nhân',
  },
  nav: {
    dashboard: 'Tổng quan',
    tasks: 'Công việc',
    settings: 'Cài đặt',
    language: 'Ngôn ngữ',
  },
  languages: {
    vi: 'Tiếng Việt',
    en: 'English',
  },
  auth: {
    login: {
      title: 'Đăng nhập',
      submit: 'Đăng nhập',
      noAccount: 'Chưa có tài khoản?',
      registerLink: 'Đăng ký',
    },
    register: {
      title: 'Tạo tài khoản',
      submit: 'Tạo tài khoản',
      hasAccount: 'Đã có tài khoản?',
      loginLink: 'Đăng nhập',
    },
    fields: {
      fullName: 'Họ tên',
      email: 'Email',
      password: 'Mật khẩu',
      passwordHint: '8–64 ký tự, có cả chữ và số',
      timezone: 'Múi giờ',
      timezoneHint: 'Dùng để tính "hôm nay" và giờ nhắc việc. Có thể đổi trong Cài đặt.',
    },
    logout: 'Đăng xuất',
  },
  dashboard: {
    title: 'Tổng quan',
  },
  tasks: {
    title: 'Công việc',
  },
  settings: {
    title: 'Cài đặt',
    profile: {
      title: 'Hồ sơ',
      description: 'Họ tên, múi giờ và ngôn ngữ giao diện.',
      locale: 'Ngôn ngữ',
      saved: 'Đã lưu thay đổi.',
    },
    password: {
      title: 'Đổi mật khẩu',
      description: 'Sau khi đổi, các thiết bị khác sẽ bị đăng xuất.',
      current: 'Mật khẩu hiện tại',
      new: 'Mật khẩu mới',
      confirm: 'Nhập lại mật khẩu mới',
      submit: 'Đổi mật khẩu',
      changed: 'Đã đổi mật khẩu.',
    },
  },
  validation: {
    required: 'Không được để trống',
    email: 'Email không hợp lệ',
    password: 'Mật khẩu phải dài 8–64 ký tự, có cả chữ và số',
    passwordMismatch: 'Mật khẩu nhập lại không khớp',
    tooLong: 'Quá dài',
  },
  errors: {
    unexpected: 'Đã có lỗi xảy ra, vui lòng thử lại.',
  },
  notFound: {
    title: 'Không tìm thấy trang',
    back: 'Về trang chủ',
  },
  common: {
    comingSoon: 'Tính năng đang được phát triển.',
    loading: 'Đang xử lý…',
    save: 'Lưu',
  },
}
