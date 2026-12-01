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
  auth: {
    login: {
      title: 'Sign in',
      noAccount: "Don't have an account?",
      registerLink: 'Sign up',
    },
    register: {
      title: 'Create account',
      hasAccount: 'Already have an account?',
      loginLink: 'Sign in',
    },
  },
  dashboard: {
    title: 'Dashboard',
  },
  tasks: {
    title: 'Tasks',
  },
  settings: {
    title: 'Settings',
  },
  notFound: {
    title: 'Page not found',
    back: 'Back to home',
  },
  common: {
    comingSoon: 'This feature is under development.',
  },
} satisfies MessageSchema
