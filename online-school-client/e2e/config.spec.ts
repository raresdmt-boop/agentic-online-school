import { expect, test } from '@playwright/test'
import { mockApi } from './mock-api.ts'

test('config.json lipsă afișează un mesaj clar', async ({ page }) => {
  // Arrange
  await mockApi(page)
  await page.route('**/config.json', (route) => route.fulfill({ status: 404, body: '' }))

  // Act
  await page.goto('/')

  // Assert
  await expect(page.getByTestId('config-error')).toContainText('Aplicația nu a putut porni')
  await expect(page.getByTestId('config-error')).toContainText('Nu am putut încărca config.json (404).')
})

test('config.json invalid afișează cheile cerute', async ({ page }) => {
  // Arrange
  await mockApi(page)
  await page.route('**/config.json', (route) =>
    route.fulfill({ contentType: 'application/json', body: JSON.stringify({ apiUrl: 'x' }) }),
  )

  // Act
  await page.goto('/')

  // Assert
  await expect(page.getByTestId('config-error')).toContainText('config.json este invalid')
  await expect(page.getByTestId('config-error')).toContainText('keycloakUrl')
})
