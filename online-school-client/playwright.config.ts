import { defineConfig } from '@playwright/test'

// Clientul de producție stă pe 5175; testele rulează pe 5176 cu API și Keycloak interceptate.
export default defineConfig({
  testDir: './e2e',
  use: { baseURL: 'http://localhost:5176' },
  webServer: {
    command: 'npm run dev -- --port 5176 --strictPort',
    url: 'http://localhost:5176',
    reuseExistingServer: false,
  },
})
