import { fileURLToPath } from 'node:url'
import { mergeConfig, defineConfig, configDefaults } from 'vitest/config'
import viteConfig from './vite.config.ts'

export default mergeConfig(
  viteConfig,
  defineConfig({
    test: {
      environment: 'jsdom',
      exclude: [...configDefaults.exclude, 'e2e/**'],
      root: fileURLToPath(new URL('./', import.meta.url)),
      restoreMocks: true,
      setupFiles: ['./src/__tests__/setup.ts'],
      // Coverage tối thiểu 80% (docs/CodingStandards.md §7)
      coverage: {
        provider: 'v8',
        include: ['src/**/*.{ts,vue}'],
        exclude: ['src/main.ts', 'src/**/__tests__/**', 'src/**/*.d.ts'],
        reporter: ['text-summary', 'html'],
        thresholds: { lines: 80, statements: 80 },
      },
    },
  }),
)
