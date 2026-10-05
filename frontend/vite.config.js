import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'
import fs from 'fs'
import path from 'path'

// Fuera de produccion (VITE_APP_ENVIRONMENT=staging o local) la compilacion pide a los buscadores
// que no indexen nada: meta robots noindex en index.html, robots.txt que lo prohibe todo y sin
// sitemap. Es una de las capas que mantienen staging oculto (ver PLAN_ENTORNO_STAGING.md).
// Si la variable falta se asume produccion, para no desindexar nunca la web real por olvido.
function stagingVisibility(appEnvironment) {
  const hidden = appEnvironment !== 'production'
  let outDir
  return {
    name: 'epistelaris-staging-visibility',
    apply: 'build',
    configResolved(config) {
      outDir = path.resolve(config.root, config.build.outDir)
    },
    transformIndexHtml(html) {
      return hidden ? html.replace('<head>', '<head>\n    <meta name="robots" content="noindex, nofollow" />') : html
    },
    closeBundle() {
      if (!hidden) return
      fs.writeFileSync(path.join(outDir, 'robots.txt'), 'User-agent: *\nDisallow: /\n')
      fs.rmSync(path.join(outDir, 'sitemap.xml'), { force: true })
    },
  }
}

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const raw = (env.VITE_APP_ENVIRONMENT || 'production').trim().toLowerCase()
  const appEnvironment = ['production', 'staging', 'local'].includes(raw) ? raw : 'production'

  return {
    plugins: [react(), stagingVisibility(appEnvironment)],
    resolve: {
      alias: {
        '@': path.resolve(__dirname, './src'),
      },
    },
    server: {
      port: 5173,
      proxy: {
        '/api': {
          target: 'http://localhost:8080',
          changeOrigin: true,
        },
      },
    },
    test: {
      environment: 'jsdom',
      globals: true,
      setupFiles: './src/test/setup.js',
      exclude: ['**/node_modules/**', '**/dist/**', 'e2e/**'],
    },
  }
})
