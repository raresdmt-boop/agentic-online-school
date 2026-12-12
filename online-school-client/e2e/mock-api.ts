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
  authorities: ['ENROLLMENT_CREATE', 'ENROLLMENT_READ_OWN'],
}

export const teacher = {
  id: 'b1c2d3e4-0000-4000-8000-000000000002',
  email: 'ioana@example.com',
  fullName: 'Ioana Marin',
  roles: ['TEACHER'],
  authorities: ['COURSE_WRITE_OWN', 'ENROLLMENT_READ_TEACHING', 'ENROLLMENT_COMPLETE_TEACHING'],
}

export const admin = {
  id: 'b1c2d3e4-0000-4000-8000-000000000003',
  email: 'admin@example.com',
  fullName: 'Mihai Administrator',
  roles: ['ADMIN'],
  authorities: ['COURSE_WRITE', 'TEACHER_WRITE', 'ENROLLMENT_READ_ALL'],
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

export async function mockApi(page: Page, user: typeof student = student): Promise<MockApi> {
  const seen: MockApi = { meAuthorization: [] }
  await page.route(`${API_URL}/api/**`, async (route) => {
    const request = route.request()
    const path = new URL(request.url()).pathname
    if (request.method() === 'OPTIONS') {
      return route.fulfill({ status: 204, headers: cors })
    }
    if (path === '/api/users/me' && request.method() === 'GET') {
      seen.meAuthorization.push(request.headers()['authorization'])
      return jsonResponse(route, 200, user)
    }
    return jsonResponse(route, 404, { status: 404, title: 'Not Found', detail: 'Nu există' })
  })
  return seen
}

export const teachers = [
  { id: 1, fullName: 'Ioana Marin', email: 'ioana@example.com' },
  { id: 2, fullName: 'Vlad Pop', email: 'vlad@example.com' },
]

export function makeCourse(id: number, overrides: Record<string, unknown> = {}) {
  return {
    id,
    title: `Curs ${id}`,
    description: `Descrierea cursului ${id}`,
    price: 100 + id,
    capacity: 20,
    availableSeats: 20 - id,
    createdAt: '2026-01-01T10:00:00Z',
    teacher: teachers[0],
    ...overrides,
  }
}

export function pageOf(content: unknown[], page = 0, totalPages = 1, totalElements = content.length) {
  return { content, page, size: 12, totalElements, totalPages }
}

export interface CatalogRequest {
  search: URLSearchParams
  authorization: string | undefined
}

export interface MockCatalog {
  courses: CatalogRequest[]
  teachers: CatalogRequest[]
}

export interface CatalogHandlers {
  courses?: (params: URLSearchParams, call: number) => Promise<{ status: number; body: unknown }> | { status: number; body: unknown }
  teachers?: () => Promise<{ status: number; body: unknown }> | { status: number; body: unknown }
}

export async function mockCatalog(page: Page, handlers: CatalogHandlers = {}): Promise<MockCatalog> {
  const seen: MockCatalog = { courses: [], teachers: [] }
  await page.route(`${API_URL}/api/courses?*`, async (route) => {
    const request = route.request()
    if (request.method() === 'OPTIONS') {
      return route.fulfill({ status: 204, headers: cors })
    }
    const params = new URL(request.url()).searchParams
    seen.courses.push({ search: params, authorization: request.headers()['authorization'] })
    const result = handlers.courses
      ? await handlers.courses(params, seen.courses.length)
      : { status: 200, body: pageOf([makeCourse(1)]) }
    return jsonResponse(route, result.status, result.body)
  })
  await page.route(`${API_URL}/api/teachers`, async (route) => {
    const request = route.request()
    if (request.method() === 'OPTIONS') {
      return route.fulfill({ status: 204, headers: cors })
    }
    seen.teachers.push({ search: new URLSearchParams(), authorization: request.headers()['authorization'] })
    const result = handlers.teachers ? await handlers.teachers() : { status: 200, body: teachers }
    return jsonResponse(route, result.status, result.body)
  })
  return seen
}

export interface CourseCall {
  method: string
  path: string
  body: unknown
  authorization: string | undefined
}

export interface CourseResult {
  status: number
  body: unknown
}

export interface CourseHandlers {
  get?: (id: number, call: number) => Promise<CourseResult> | CourseResult
  post?: (body: Record<string, unknown>, call: number) => Promise<CourseResult> | CourseResult
  put?: (id: number, body: Record<string, unknown>, call: number) => Promise<CourseResult> | CourseResult
}

export interface MockCourses {
  calls: CourseCall[]
  of: (method: string) => CourseCall[]
}

export async function mockCourses(page: Page, handlers: CourseHandlers = {}): Promise<MockCourses> {
  const calls: CourseCall[] = []
  const of = (method: string) => calls.filter((call) => call.method === method)
  const handle = async (route: Route) => {
    const request = route.request()
    if (request.method() === 'OPTIONS') {
      return route.fulfill({ status: 204, headers: cors })
    }
    const method = request.method()
    const path = new URL(request.url()).pathname
    const id = Number(path.split('/')[3])
    const body = request.postData() ? JSON.parse(request.postData() as string) : undefined
    calls.push({ method, path, body, authorization: request.headers()['authorization'] })
    const call = of(method).length
    let result: CourseResult
    if (method === 'POST') {
      result = handlers.post ? await handlers.post(body, call) : { status: 201, body: makeCourse(100, body) }
    } else if (method === 'PUT') {
      result = handlers.put ? await handlers.put(id, body, call) : { status: 200, body: makeCourse(id, body) }
    } else {
      result = handlers.get ? await handlers.get(id, call) : { status: 200, body: makeCourse(id) }
    }
    return jsonResponse(route, result.status, result.body)
  }
  await page.route(`${API_URL}/api/courses`, handle)
  await page.route(`${API_URL}/api/courses/*`, handle)
  return { calls, of }
}

export interface TeachingRequest {
  path: string
  search: URLSearchParams
  authorization: string | undefined
}

export type TeachingHandler = (params: URLSearchParams) => Promise<CourseResult> | CourseResult

export async function mockTeachingCourses(page: Page, handler?: TeachingHandler): Promise<TeachingRequest[]> {
  const seen: TeachingRequest[] = []
  await page.route(
    (url) => url.origin === API_URL && url.pathname === '/api/teaching/courses',
    async (route) => {
      const request = route.request()
      if (request.method() === 'OPTIONS') {
        return route.fulfill({ status: 204, headers: cors })
      }
      const url = new URL(request.url())
      seen.push({ path: url.pathname, search: url.searchParams, authorization: request.headers()['authorization'] })
      const result = handler ? await handler(url.searchParams) : { status: 200, body: pageOf([makeCourse(1)]) }
      return jsonResponse(route, result.status, result.body)
    },
  )
  return seen
}

export interface EnrollmentCall {
  method: string
  path: string
  body: unknown
  authorization: string | undefined
}

export type EnrollmentHandler = (
  body: unknown,
  call: number,
  request: { method: string; path: string },
) => Promise<CourseResult> | CourseResult

export function makeEnrollment(courseId: number, courseTitle: string, pricePaid: number) {
  return {
    id: 500,
    status: 'ACTIVE',
    pricePaid,
    createdAt: '2026-02-01T10:00:00Z',
    studentEmail: student.email,
    studentName: student.fullName,
    courseId,
    courseTitle,
  }
}

export async function mockEnrollments(page: Page, handler: EnrollmentHandler): Promise<EnrollmentCall[]> {
  const calls: EnrollmentCall[] = []
  await page.route(
    (url) => url.origin === API_URL && url.pathname.startsWith('/api/enrollments'),
    async (route) => {
      const request = route.request()
      if (request.method() === 'OPTIONS') {
        return route.fulfill({ status: 204, headers: cors })
      }
      const call: EnrollmentCall = {
        method: request.method(),
        path: new URL(request.url()).pathname,
        body: request.postData() ? JSON.parse(request.postData() as string) : undefined,
        authorization: request.headers()['authorization'],
      }
      calls.push(call)
      const result = await handler(call.body, calls.length, call)
      return jsonResponse(route, result.status, result.body)
    },
  )
  return calls
}

export interface TeachingEnrollmentCall {
  method: string
  path: string
  search: URLSearchParams
  body: unknown
  authorization: string | undefined
}

export type TeachingEnrollmentHandler = (call: TeachingEnrollmentCall) => Promise<CourseResult> | CourseResult

export async function mockTeachingEnrollments(
  page: Page,
  handler: TeachingEnrollmentHandler,
): Promise<TeachingEnrollmentCall[]> {
  const calls: TeachingEnrollmentCall[] = []
  await page.route(
    (url) => url.origin === API_URL && url.pathname.startsWith('/api/teaching/enrollments'),
    async (route) => {
      const request = route.request()
      if (request.method() === 'OPTIONS') {
        return route.fulfill({ status: 204, headers: cors })
      }
      const url = new URL(request.url())
      const call: TeachingEnrollmentCall = {
        method: request.method(),
        path: url.pathname,
        search: url.searchParams,
        body: request.postData() ? JSON.parse(request.postData() as string) : undefined,
        authorization: request.headers()['authorization'],
      }
      calls.push(call)
      const result = await handler(call)
      return jsonResponse(route, result.status, result.body)
    },
  )
  return calls
}
