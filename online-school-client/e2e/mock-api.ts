import type { Page, Route } from '@playwright/test'

export const API_URL = 'http://localhost:18090'
export const KEYCLOAK_URL = 'http://localhost:18190'
export const REALM = 'online-school'
export const CLIENT_ID = 'online-school-client'
export const OIDC = `${KEYCLOAK_URL}/realms/${REALM}/protocol/openid-connect`
export const KEYCLOAK_AUTH_URL = `${OIDC}/auth`
export const TEST_PASSWORD = 'parola-de-test-nu-ajunge-in-aplicatie'

export const student = {
  id: 'b1c2d3e4-0000-4000-8000-000000000001',
  email: 'ana@example.com',
  fullName: 'Ana Popescu',
  roles: ['STUDENT'],
  authorities: ['COURSE_READ'],
}

const cors = {
  'access-control-allow-origin': '*',
  'access-control-allow-headers': '*',
  'access-control-allow-methods': '*',
}

export function jsonResponse(route: Route, status: number, body: unknown) {
  return route.fulfill({
    status,
    headers: cors,
    contentType: 'application/json',
    body: JSON.stringify(body),
  })
}

export async function mockConfig(page: Page) {
  await page.route('**/config.json', (route) =>
    route.fulfill({
      contentType: 'application/json',
      body: JSON.stringify({
        apiUrl: API_URL,
        aiUrl: API_URL,
        keycloakUrl: KEYCLOAK_URL,
        realm: REALM,
        clientId: CLIENT_ID,
      }),
    }),
  )
}

export interface MockApi {
  /** Valorile antetului Authorization primite de GET /api/users/me. */
  meAuthorization: (string | undefined)[]
}

export async function mockApi(page: Page): Promise<MockApi> {
  const seen: MockApi = { meAuthorization: [] }
  await page.route(`${API_URL}/api/**`, async (route) => {
    const request = route.request()
    const path = new URL(request.url()).pathname
    if (request.method() === 'OPTIONS') {
      return route.fulfill({ status: 204, headers: cors })
    }
    if (path === '/api/users/me' && request.method() === 'GET') {
      seen.meAuthorization.push(request.headers()['authorization'])
      return jsonResponse(route, 200, student)
    }
    return jsonResponse(route, 404, { status: 404, title: 'Not Found', detail: 'Nu există' })
  })
  return seen
}
