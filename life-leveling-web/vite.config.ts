import { defineConfig } from 'vite'
import preact from '@preact/preset-vite'
import { writeFileSync } from 'node:fs'

// Número da versão: vem do GitHub Actions (web-v1.0.N); local = "dev".
const version = process.env.WEB_VERSION ?? 'dev'

export default defineConfig({
  base: './',
  define: { __APP_VERSION__: JSON.stringify(version) },
  plugins: [
    preact(),
    {
      name: 'version-json',
      closeBundle() { writeFileSync('dist/version.json', JSON.stringify({ version })) }
    }
  ],
  build: { target: 'safari15', outDir: 'dist', assetsInlineLimit: 0, chunkSizeWarningLimit: 900 },
  test: { environment: 'node', include: ['tests/**/*.test.ts'] }
})
