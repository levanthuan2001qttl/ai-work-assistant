import type { MessageSchema } from '..'

export default {
  app: {
    name: 'AI Work Assistant',
    tagline: 'Your personal work assistant',
  },
  nav: {
    dashboard: 'Dashboard',
    tasks: 'Tasks',
    settings: 'Settings',
    language: 'Language',
  },
  languages: {
    vi: 'Tiếng Việt',
    en: 'English',
  },
  auth: {
    login: {
      title: 'Sign in',
      submit: 'Sign in',
      noAccount: "Don't have an account?",
      registerLink: 'Sign up',
    },
    register: {
      title: 'Create account',
      submit: 'Create account',
      hasAccount: 'Already have an account?',
      loginLink: 'Sign in',
    },
    fields: {
      fullName: 'Full name',
      email: 'Email',
      password: 'Password',
      passwordHint: '8–64 characters with letters and numbers',
      timezone: 'Time zone',
      timezoneHint: 'Used for "today" and reminder times. You can change it in Settings.',
    },
    logout: 'Sign out',
  },
  dashboard: {
    title: 'Dashboard',
  },
  tasks: {
    title: 'Tasks',
  },
  settings: {
    title: 'Settings',
    profile: {
      title: 'Profile',
      description: 'Name, time zone and interface language.',
      locale: 'Language',
      saved: 'Changes saved.',
    },
    password: {
      title: 'Change password',
      description: 'Other devices will be signed out.',
      current: 'Current password',
      new: 'New password',
      confirm: 'Confirm new password',
      submit: 'Change password',
      changed: 'Password changed.',
    },
  },
  validation: {
    required: 'Required',
    email: 'Invalid email',
    password: 'Password must be 8–64 characters with letters and numbers',
    passwordMismatch: 'Passwords do not match',
    tooLong: 'Too long',
  },
  errors: {
    unexpected: 'Something went wrong, please try again.',
  },
  notFound: {
    title: 'Page not found',
    back: 'Back to home',
  },
  common: {
    comingSoon: 'This feature is under development.',
    loading: 'Working…',
    save: 'Save',
  },
} satisfies MessageSchema
