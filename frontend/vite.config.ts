import {defineConfig, loadEnv} from 'vite'
import react from '@vitejs/plugin-react'
import tailwind from '@tailwindcss/vite'

export default defineConfig(({mode}) => {
  const port = loadEnv(mode, '..', 'PORT').PORT || '8080'
  return {
    plugins: [react(), tailwind()],
    server: {proxy: {'^/(api/|csrf$|login$|logout$)': 'http://127.0.0.1:' + port}}
  }
})
