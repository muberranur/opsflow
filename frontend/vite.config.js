import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')

  return {
    devtools: {
      // Remove this `apply` property to enable devtools for build as well
      apply: 'serve',
    },
    plugins: [react()],
    build: {
      rolldownOptions: {
        output: {
          // Kütüphaneler ayrı paketlerde: uygulama kodu değişince tarayıcı önbellekten kullanır
          codeSplitting: {
            groups: [
              { name: 'charts', test: /node_modules[\\/](@mui[\\/]x-charts|d3-|@mui[\\/]x-internals)/, priority: 3 },
              { name: 'mui', test: /node_modules[\\/](@mui|@emotion)/, priority: 2 },
              { name: 'react', test: /node_modules[\\/](react|react-dom|react-router|scheduler|@tanstack)[\\/]/, priority: 2 },
            ],
          },
        },
      },
    },
    server: {
      // Geliştirmede /api istekleri backend'e yönlendirilir; tarayıcı açısından istek
      // aynı kaynağa gider, CORS gerekmez. Origin başlığı kaldırılır: aksi halde backend
      // isteği "başka kaynaktan" sayar ve izinli listede olmayan portu 403 ile reddeder.
      // Farklı adres için: VITE_API_PROXY=http://localhost:18080 npm run dev
      proxy: {
        '/api': {
          target: env.VITE_API_PROXY || 'http://localhost:8080',
          configure: (proxy) => {
            proxy.on('proxyReq', (proxyReq) => proxyReq.removeHeader('origin'))
          },
        },
      },
    },
    test: {
      environment: 'jsdom',
      setupFiles: ['./src/test/setup.js'],
      css: false,
    },
  }
})
