import { expect, test, type Page } from '@playwright/test'
import {
  admin,
  KEYCLOAK_AUTH_URL,
  makeCourse,
  mockApi,
  mockCatalog,
  mockConfig,
  mockTeachingCourses,
  mockTeachingEnrollments,
  pageOf,
  student,
  teacher,
} from './mock-api.ts'
import type { CourseResult, TeachingEnrollmentCall } from './mock-api.ts'
import { mockKeycloak } from './mock-keycloak.ts'

type User = typeof student

const HOME = 'http://localhost:5176/'
const SCREEN = `${HOME}teaching/enrollments`
const AUTH_URL = new RegExp(`^${KEYCLOAK_AUTH_URL}\\?`)
const LIST_PATH = '/api/teaching/enrollments'

const enrollment = (id: number, studentName: string, courseId: number, courseTitle: string, status: string) => ({
  id,
  status,
  pricePaid: 100,
  createdAt: '2026-02-01T10:00:00Z',
  studentEmail: `cursant${id}@example.com`,
  studentName,
  courseId,
  courseTitle,
})

type Enrollment = ReturnType<typeof enrollment>

const dan = enrollment(31, 'Dan Ionescu', 3, 'Zoologie', 'ACTIVE')
const elena = enrollment(12, 'Elena Radu', 7, 'Algebră', 'ACTIVE')
const florin = enrollment(45, 'Florin Stan', 9, 'Muzică', 'COMPLETED')
const gina = enrollment(8, 'Gina Dobre', 3, 'Zoologie', 'CANCELLED')
const horia = enrollment(77, 'Horia Nistor', 7, 'Algebră', 'ACTIVE')
const all = [dan, elena, florin, gina]

const courses = [makeCourse(3, { title: 'Zoologie' }), makeCourse(7, { title: 'Algebră' })]

const ok = (body: unknown): CourseResult => ({ status: 200, body })
const listOf = (content: Enrollment[], page = 0, totalPages = content.length ? 1 : 0, total = content.length) =>
  ok(pageOf(content, page, totalPages, total))
const problem = (status: number, title: string, detail: string): CourseResult => ({
  status,
  body: { status, title, detail },
})

function gate() {
  let open: () => void = () => {}
  const wait = new Promise<void>((resolve) => {
    open = resolve
  })
  return { wait, open }
}

interface Setup {
  list?: (params: URLSearchParams) => Promise<CourseResult> | CourseResult
  complete?: (id: number) => Promise<CourseResult> | CourseResult
  courses?: (params: URLSearchParams) => Promise<CourseResult> | CourseResult
}

async function start(page: Page, user: User | null, setup: Setup = {}) {
  await mockConfig(page)
  await mockApi(page, user ?? student)
  const keycloak = await mockKeycloak(page)
  await mockCatalog(page, { courses: () => ok(pageOf([makeCourse(1)])) })
  const courseReads = await mockTeachingCourses(page, setup.courses ?? (() => ok(pageOf(courses))))
  const calls = await mockTeachingEnrollments(page, (call) => {
    if (call.method === 'GET' && call.path === LIST_PATH) {
      return setup.list ? setup.list(call.search) : listOf(all)
    }
    const match = /^\/api\/teaching\/enrollments\/(\d+)\/complete$/.exec(call.path)
    if (call.method === 'PATCH' && match) {
      const id = Number(match[1])
      return setup.complete ? setup.complete(id) : ok({ ...elena, id, status: 'COMPLETED' })
    }
    return problem(404, 'Not Found', 'Unexpected request')
  })
  await page.goto('/')
  if (user) {
    await page.getByRole('button', { name: 'Autentificare' }).click()
    await page.getByRole('button', { name: 'Sign In' }).click()
    await expect(page.getByTestId('user-name')).toHaveText(user.fullName)
  } else {
    await expect(page.getByRole('button', { name: 'Autentificare' })).toBeVisible()
  }
  const reads = () => calls.filter((call) => call.method === 'GET')
  const patches = () => calls.filter((call) => call.method === 'PATCH')
  return { calls, reads, patches, courseReads, keycloak }
}

const query = (call: TeachingEnrollmentCall) => {
  const params = Object.fromEntries(call.search)
  delete params.size
  return { page: '0', ...params }
}
const lastQuery = (calls: TeachingEnrollmentCall[]) => query(calls[calls.length - 1])

const heading = (page: Page) => page.getByRole('heading', { level: 1, name: 'Cursanții mei' })
const openFromMenu = (page: Page) => page.getByTestId('nav-my-learners').click()
const list = (page: Page) => page.getByTestId('teaching-enrollment-list')
const cards = (page: Page) => page.getByTestId('teaching-enrollment-card')
const card = (page: Page, name: string) => cards(page).filter({ hasText: name })
const statusOf = (page: Page, name: string) => card(page, name).getByTestId('enrollment-status')
const completeButton = (page: Page, name: string) => card(page, name).getByTestId('complete-enrollment')
const completeSuccess = (page: Page) => page.getByTestId('complete-success')
const completeError = (page: Page) => page.getByTestId('complete-error')
const courseFilter = (page: Page) => page.getByTestId('course-filter')
const statusFilter = (page: Page) => page.getByTestId('status-filter')
const courseError = (page: Page) => page.getByTestId('course-filter-error')
const pageInfo = (page: Page) => page.getByTestId('page-info')
const previous = (page: Page) => page.getByRole('button', { name: 'Înapoi' })
const next = (page: Page) => page.getByRole('button', { name: 'Înainte' })
const readError = (page: Page) => page.getByTestId('catalog-error')
const emptyState = (page: Page) => page.getByTestId('catalog-empty')
const loading = (page: Page) => page.getByTestId('catalog-loading')

test('roluri: TEACHER vede „Cursanții mei” în meniu și intră pe ecran', async ({ page }) => {
  // Arrange
  const { calls } = await start(page, teacher)
  await expect(page.getByRole('link', { name: 'Cursanții mei' })).toBeVisible()
  expect(calls).toHaveLength(0)

  // Act
  await openFromMenu(page)

  // Assert
  await expect(page).toHaveURL(SCREEN)
  await expect(heading(page)).toBeVisible()
  await expect(cards(page)).toHaveCount(4)
})

test('roluri: TEACHER intră și direct pe /teaching/enrollments', async ({ page }) => {
  // Arrange
  const { reads, keycloak } = await start(page, teacher)

  // Act
  await page.goto('/teaching/enrollments')

  // Assert
  await expect(heading(page)).toBeVisible()
  await expect(cards(page)).toHaveCount(4)
  await expect(page).toHaveURL(SCREEN)
  expect(reads().length).toBeGreaterThan(0)
  for (const call of reads()) {
    expect(call.authorization).toBe(`Bearer ${keycloak.accessToken}`)
  }
})

for (const [label, user] of [
  ['vizitatorul', null],
  ['STUDENT', student],
  ['ADMIN', admin],
] as const) {
  test(`meniu: ${label} nu vede „Cursanții mei” și nu cheamă /api/teaching/enrollments`, async ({ page }) => {
    // Arrange
    const { calls, courseReads } = await start(page, user)

    // Act
    await expect(page.getByTestId('course-card')).toHaveCount(1)

    // Assert
    await expect(page.getByTestId('nav-my-learners')).toHaveCount(0)
    await expect(page.getByRole('link', { name: 'Cursanții mei' })).toHaveCount(0)
    expect(calls).toHaveLength(0)
    expect(courseReads).toHaveLength(0)
  })

  test(`ruta /teaching/enrollments: ${label} nu vede ecranul și nu cheamă API-ul lui`, async ({ page }) => {
    // Arrange
    const { calls, courseReads } = await start(page, user)

    // Act
    await page.goto('/teaching/enrollments')

    // Assert
    await expect(page).toHaveURL(HOME)
    await expect(page.getByTestId('course-card')).toHaveCount(1)
    await expect(heading(page)).toHaveCount(0)
    await expect(list(page)).toHaveCount(0)
    await expect(courseFilter(page)).toHaveCount(0)
    await expect(page.getByTestId('complete-enrollment')).toHaveCount(0)
    expect(calls).toHaveLength(0)
    expect(courseReads).toHaveLength(0)
  })
}

test('lista: cursantul, emailul, cursul și starea, cerute cu token și fără filtre', async ({ page }) => {
  // Arrange
  const { calls, courseReads, keycloak } = await start(page, teacher)

  // Act
  await openFromMenu(page)

  // Assert
  await expect(cards(page)).toHaveCount(4)
  await expect(cards(page)).toContainText(all.map((item) => item.studentName))
  await expect(cards(page)).toContainText(all.map((item) => item.studentEmail))
  await expect(cards(page)).toContainText(all.map((item) => item.courseTitle))
  await expect(page.getByTestId('enrollment-status')).toContainText(all.map((item) => item.status))
  await expect(emptyState(page)).toHaveCount(0)
  await expect(readError(page)).toHaveCount(0)
  await expect(courseError(page)).toHaveCount(0)
  expect(calls.length).toBeGreaterThan(0)
  for (const call of calls) {
    expect(call.method).toBe('GET')
    expect(query(call)).toEqual({ page: '0' })
    expect(call.authorization).toBe(`Bearer ${keycloak.accessToken}`)
  }
  expect(courseReads.length).toBeGreaterThan(0)
  for (const call of courseReads) {
    expect(call.authorization).toBe(`Bearer ${keycloak.accessToken}`)
  }
})

const pagedList = (params: URLSearchParams) => {
  const index = Number(params.get('page') ?? '0')
  return listOf([[dan], [elena], [florin]][index], index, 3, 25)
}

test('paginare: înainte și înapoi cer pagina de la API, cu limitele dezactivate', async ({ page }) => {
  // Arrange
  const { reads, keycloak } = await start(page, teacher, { list: pagedList })
  await openFromMenu(page)
  await expect(pageInfo(page)).toContainText('Pagina 1 din 3')
  await expect(previous(page)).toBeDisabled()

  // Act
  await next(page).click()
  await expect(card(page, 'Elena Radu')).toBeVisible()
  await next(page).click()

  // Assert
  await expect(card(page, 'Florin Stan')).toBeVisible()
  await expect(cards(page)).toHaveCount(1)
  await expect(pageInfo(page)).toContainText('Pagina 3 din 3')
  await expect(pageInfo(page)).toContainText('25')
  await expect(next(page)).toBeDisabled()
  expect(lastQuery(reads())).toEqual({ page: '2' })
  expect(reads().at(-1)?.authorization).toBe(`Bearer ${keycloak.accessToken}`)
  await previous(page).click()
  await expect(card(page, 'Elena Radu')).toBeVisible()
  expect(lastQuery(reads())).toEqual({ page: '1' })
})

test('filtre: opțiunile de curs vin din toate paginile cursurilor mele', async ({ page }) => {
  // Arrange
  const titles = ['Zoologie', 'Algebră', 'Muzică']
  const { courseReads, keycloak } = await start(page, teacher, {
    courses: (params) => {
      const index = Number(params.get('page') ?? '0')
      return ok(pageOf([makeCourse(index + 1, { title: titles[index] })], index, 3, 101))
    },
  })

  // Act
  await openFromMenu(page)

  // Assert
  await expect(courseFilter(page).locator('option')).toHaveCount(4)
  await expect(courseFilter(page).locator('option')).toContainText([/.+/, ...titles])
  expect([...new Set(courseReads.map((call) => call.search.get('page') ?? '0'))].sort()).toEqual(['0', '1', '2'])
  for (const call of courseReads) {
    expect(Number(call.search.get('size') ?? '12')).toBeLessThanOrEqual(50)
    expect(call.authorization).toBe(`Bearer ${keycloak.accessToken}`)
  }
})

const filtered = (params: URLSearchParams) => {
  if (params.has('courseId') && params.has('status')) {
    return listOf([horia])
  }
  if (params.has('courseId')) {
    return listOf([elena, horia])
  }
  if (params.has('status')) {
    return listOf([florin])
  }
  return listOf(all)
}

test('filtru pe curs: courseId ajunge la API și se afișează răspunsul; „toate” îl scoate', async ({ page }) => {
  // Arrange
  const { reads, keycloak } = await start(page, teacher, { list: filtered })
  await openFromMenu(page)
  await expect(cards(page)).toHaveCount(4)

  // Act
  await courseFilter(page).selectOption('7')

  // Assert
  await expect(cards(page)).toContainText(['Elena Radu', 'Horia Nistor'])
  await expect(cards(page)).toHaveCount(2)
  expect(lastQuery(reads())).toEqual({ courseId: '7', page: '0' })
  expect(reads().at(-1)?.authorization).toBe(`Bearer ${keycloak.accessToken}`)
  await courseFilter(page).selectOption({ index: 0 })
  await expect(cards(page)).toHaveCount(4)
  expect(lastQuery(reads())).toEqual({ page: '0' })
})

for (const status of ['ACTIVE', 'COMPLETED', 'CANCELLED']) {
  test(`filtru pe stare: status=${status} ajunge la API; „toate” îl scoate`, async ({ page }) => {
    // Arrange
    const match = { ...horia, status }
    const { reads } = await start(page, teacher, {
      list: (params) => (params.has('status') ? listOf([match]) : listOf(all)),
    })
    await openFromMenu(page)
    await expect(cards(page)).toHaveCount(4)

    // Act
    await statusFilter(page).selectOption(status)

    // Assert
    await expect(cards(page)).toContainText(['Horia Nistor'])
    await expect(cards(page)).toHaveCount(1)
    expect(lastQuery(reads())).toEqual({ status, page: '0' })
    await statusFilter(page).selectOption({ index: 0 })
    await expect(cards(page)).toHaveCount(4)
    expect(lastQuery(reads())).toEqual({ page: '0' })
  })
}

test('filtre împreună: courseId și status în aceeași cerere, apoi fiecare se poate scoate', async ({ page }) => {
  // Arrange
  const { reads } = await start(page, teacher, { list: filtered })
  await openFromMenu(page)
  await expect(cards(page)).toHaveCount(4)

  // Act
  await courseFilter(page).selectOption('7')
  await expect(cards(page)).toHaveCount(2)
  await statusFilter(page).selectOption('ACTIVE')

  // Assert
  await expect(cards(page)).toContainText(['Horia Nistor'])
  await expect(cards(page)).toHaveCount(1)
  expect(lastQuery(reads())).toEqual({ courseId: '7', status: 'ACTIVE', page: '0' })
  await courseFilter(page).selectOption({ index: 0 })
  await expect(cards(page)).toContainText(['Florin Stan'])
  expect(lastQuery(reads())).toEqual({ status: 'ACTIVE', page: '0' })
  await statusFilter(page).selectOption({ index: 0 })
  await expect(cards(page)).toHaveCount(4)
  expect(lastQuery(reads())).toEqual({ page: '0' })
})

for (const { name, select, expected } of [
  {
    name: 'curs',
    select: (page: Page) => courseFilter(page).selectOption('7'),
    expected: { courseId: '7', page: '0' },
  },
  {
    name: 'stare',
    select: (page: Page) => statusFilter(page).selectOption('ACTIVE'),
    expected: { status: 'ACTIVE', page: '0' },
  },
]) {
  test(`filtru pe ${name} de pe pagina 2: revine la prima pagină`, async ({ page }) => {
    // Arrange
    const { reads } = await start(page, teacher, { list: pagedList })
    await openFromMenu(page)
    await next(page).click()
    await expect(pageInfo(page)).toContainText('Pagina 2 din 3')
    const readsBefore = reads().length

    // Act
    await select(page)

    // Assert
    await expect(pageInfo(page)).toContainText('Pagina 1 din 3')
    expect(reads().slice(readsBefore).map(query)).toEqual([expected])
  })
}

for (const failingPage of [0, 1]) {
  test(`cursuri: eroare la pagina ${failingPage + 1}, apoi „Încearcă din nou” umple filtrul`, async ({ page }) => {
    // Arrange
    let failing = true
    const { courseReads } = await start(page, teacher, {
      courses: (params) => {
        const index = Number(params.get('page') ?? '0')
        return failing && index === failingPage
          ? problem(500, 'Internal Server Error', 'Unexpected server error')
          : ok(pageOf([courses[index]], index, 2, 51))
      },
    })
    await openFromMenu(page)
    await expect(courseError(page)).toContainText('Unexpected server error')
    await expect(cards(page)).toHaveCount(4)
    const readsBefore = courseReads.length
    failing = false

    // Act
    await courseError(page).getByRole('button', { name: 'Încearcă din nou' }).click()

    // Assert
    await expect(courseFilter(page).locator('option')).toContainText([/.+/, 'Zoologie', 'Algebră'])
    await expect(courseFilter(page).locator('option')).toHaveCount(3)
    await expect(courseError(page)).toHaveCount(0)
    expect(courseReads.length).toBeGreaterThan(readsBefore)
  })
}

test('finalizare: butonul apare doar la înscrierile ACTIVE', async ({ page }) => {
  // Arrange
  const { patches } = await start(page, teacher)

  // Act
  await openFromMenu(page)

  // Assert
  await expect(cards(page)).toHaveCount(4)
  await expect(completeButton(page, 'Dan Ionescu')).toBeEnabled()
  await expect(completeButton(page, 'Elena Radu')).toBeEnabled()
  await expect(completeButton(page, 'Florin Stan')).toHaveCount(0)
  await expect(completeButton(page, 'Gina Dobre')).toHaveCount(0)
  await expect(page.getByTestId('complete-enrollment')).toHaveCount(2)
  expect(patches()).toHaveLength(0)
})

test('finalizare reușită: un PATCH cu token, COMPLETED fără reîncărcarea paginii, lista recerută', async ({
  page,
}) => {
  // Arrange
  let completed = false
  const done = { ...elena, status: 'COMPLETED' }
  const { calls, patches, keycloak } = await start(page, teacher, {
    list: () => listOf(completed ? [dan, done, florin, gina] : all),
    complete: () => {
      completed = true
      return ok(done)
    },
  })
  await openFromMenu(page)
  await expect(statusOf(page, 'Elena Radu')).toContainText('ACTIVE')
  await page.locator('body').evaluate((body) => body.setAttribute('data-same-document', 'yes'))
  const navigations: string[] = []
  page.on('request', (request) => {
    if (request.isNavigationRequest() && request.frame() === page.mainFrame()) {
      navigations.push(request.url())
    }
  })
  const callsBefore = calls.length

  // Act
  await completeButton(page, 'Elena Radu').click()

  // Assert
  await expect(statusOf(page, 'Elena Radu')).toContainText('COMPLETED')
  await expect(completeButton(page, 'Elena Radu')).toHaveCount(0)
  await expect(completeSuccess(page)).toBeVisible()
  await expect(completeError(page)).toHaveCount(0)
  await expect(page).toHaveURL(SCREEN)
  await expect(page.locator('body')).toHaveAttribute('data-same-document', 'yes')
  expect(navigations).toEqual([])
  expect(patches()).toHaveLength(1)
  expect(patches()[0].path).toBe('/api/teaching/enrollments/12/complete')
  expect(patches()[0].body).toBeUndefined()
  expect(patches()[0].authorization).toBe(`Bearer ${keycloak.accessToken}`)
  const after = calls.slice(callsBefore)
  expect(after.map((call) => call.method)).toEqual(['PATCH', 'GET'])
  expect(after[1].authorization).toBe(`Bearer ${keycloak.accessToken}`)
})

async function openFilteredSecondPage(page: Page) {
  await openFromMenu(page)
  await courseFilter(page).selectOption('7')
  await statusFilter(page).selectOption('ACTIVE')
  await next(page).click()
  await expect(pageInfo(page)).toContainText('Pagina 2 din 2')
}

const SECOND_PAGE_QUERY = { courseId: '7', status: 'ACTIVE', page: '1' }

test('finalizare: lista se recere cu aceleași filtre și pagină', async ({ page }) => {
  // Arrange
  let completed = false
  const { calls, reads } = await start(page, teacher, {
    list: (params) => {
      if (params.get('page') === '1') {
        return listOf(completed ? [horia] : [elena], 1, 2, completed ? 13 : 14)
      }
      return listOf([dan], 0, 2, 14)
    },
    complete: () => {
      completed = true
      return ok({ ...elena, status: 'COMPLETED' })
    },
  })
  await openFilteredSecondPage(page)
  expect(lastQuery(reads())).toEqual(SECOND_PAGE_QUERY)
  const callsBefore = calls.length

  // Act
  await completeButton(page, 'Elena Radu').click()

  // Assert
  await expect(cards(page)).toContainText(['Horia Nistor'])
  await expect(pageInfo(page)).toContainText('Pagina 2 din 2')
  await expect(courseFilter(page)).toHaveValue('7')
  await expect(statusFilter(page)).toHaveValue('ACTIVE')
  expect(calls.slice(callsBefore).map((call) => call.method)).toEqual(['PATCH', 'GET'])
  expect(lastQuery(reads())).toEqual(SECOND_PAGE_QUERY)
})

const trace = (calls: TeachingEnrollmentCall[]) =>
  calls.map((call) => (call.method === 'GET' ? query(call) : call.method))

test('finalizarea singurei înscrieri de pe ultima pagină: trece singur la pagina anterioară', async ({ page }) => {
  // Arrange
  let completed = false
  const { calls } = await start(page, teacher, {
    list: (params) => {
      if (params.get('page') === '1') {
        return completed ? listOf([], 1, 1, 12) : listOf([elena], 1, 2, 13)
      }
      return listOf([dan], 0, completed ? 1 : 2, completed ? 12 : 13)
    },
    complete: () => {
      completed = true
      return ok({ ...elena, status: 'COMPLETED' })
    },
  })
  await openFilteredSecondPage(page)
  const callsBefore = calls.length

  // Act
  await completeButton(page, 'Elena Radu').click()

  // Assert
  await expect(cards(page)).toContainText(['Dan Ionescu'])
  await expect(cards(page)).toHaveCount(1)
  await expect(pageInfo(page)).toHaveText('Pagina 1 din 1 (12 înscrieri)')
  await expect(previous(page)).toBeDisabled()
  await expect(next(page)).toBeDisabled()
  await expect(emptyState(page)).toHaveCount(0)
  await expect(completeSuccess(page)).toContainText('Elena Radu')
  await expect(courseFilter(page)).toHaveValue('7')
  await expect(statusFilter(page)).toHaveValue('ACTIVE')
  expect(trace(calls.slice(callsBefore))).toEqual([
    'PATCH',
    SECOND_PAGE_QUERY,
    { courseId: '7', status: 'ACTIVE', page: '0' },
  ])
})

test('pagina 3 golită prin finalizare: trece la ultima pagină validă (a doua), nu la prima', async ({ page }) => {
  // Arrange
  let completed = false
  const { calls } = await start(page, teacher, {
    list: (params) => {
      const index = Number(params.get('page') ?? '0')
      if (index === 2) {
        return completed ? listOf([], 2, 2, 24) : listOf([elena], 2, 3, 25)
      }
      return listOf([[dan], [horia]][index], index, completed ? 2 : 3, completed ? 24 : 25)
    },
    complete: () => {
      completed = true
      return ok({ ...elena, status: 'COMPLETED' })
    },
  })
  await openFromMenu(page)
  await next(page).click()
  await expect(card(page, 'Horia Nistor')).toBeVisible()
  await next(page).click()
  await expect(pageInfo(page)).toContainText('Pagina 3 din 3')
  const callsBefore = calls.length

  // Act
  await completeButton(page, 'Elena Radu').click()

  // Assert
  await expect(cards(page)).toContainText(['Horia Nistor'])
  await expect(cards(page)).toHaveCount(1)
  await expect(pageInfo(page)).toHaveText('Pagina 2 din 2 (24 înscrieri)')
  await expect(emptyState(page)).toHaveCount(0)
  await expect(completeSuccess(page)).toContainText('Elena Radu')
  expect(trace(calls.slice(callsBefore))).toEqual(['PATCH', { page: '2' }, { page: '1' }])
})

test('pagina 2 golită și totalPages 0: trece la prima pagină, goală, cu mesajul păstrat', async ({ page }) => {
  // Arrange
  let completed = false
  const { calls } = await start(page, teacher, {
    list: (params) => {
      const index = Number(params.get('page') ?? '0')
      if (completed) {
        return listOf([], index, 0, 0)
      }
      return listOf(index === 1 ? [elena] : [dan], index, 2, 13)
    },
    complete: () => {
      completed = true
      return ok({ ...elena, status: 'COMPLETED' })
    },
  })
  await openFilteredSecondPage(page)
  const callsBefore = calls.length

  // Act
  await completeButton(page, 'Elena Radu').click()

  // Assert
  await expect(emptyState(page)).toBeVisible()
  await expect(cards(page)).toHaveCount(0)
  await expect(pageInfo(page)).toHaveCount(0)
  await expect(completeSuccess(page)).toContainText('Elena Radu')
  expect(trace(calls.slice(callsBefore))).toEqual([
    'PATCH',
    SECOND_PAGE_QUERY,
    { courseId: '7', status: 'ACTIVE', page: '0' },
  ])
})

test('PATCH 409 care golește ultima pagină: întoarcere automată cu eroarea păstrată', async ({ page }) => {
  // Arrange
  let failed = false
  const { calls } = await start(page, teacher, {
    list: (params) => {
      if (params.get('page') === '1') {
        return failed ? listOf([], 1, 1, 12) : listOf([elena], 1, 2, 13)
      }
      return listOf([dan], 0, failed ? 1 : 2, failed ? 12 : 13)
    },
    complete: () => {
      failed = true
      return problem(409, 'Conflict', 'Enrollment is not ACTIVE')
    },
  })
  await openFilteredSecondPage(page)
  const callsBefore = calls.length

  // Act
  await completeButton(page, 'Elena Radu').click()

  // Assert
  await expect(cards(page)).toContainText(['Dan Ionescu'])
  await expect(pageInfo(page)).toHaveText('Pagina 1 din 1 (12 înscrieri)')
  await expect(emptyState(page)).toHaveCount(0)
  await expect(completeError(page)).toContainText('Enrollment is not ACTIVE')
  await expect(completeSuccess(page)).toHaveCount(0)
  expect(trace(calls.slice(callsBefore))).toEqual([
    'PATCH',
    SECOND_PAGE_QUERY,
    { courseId: '7', status: 'ACTIVE', page: '0' },
  ])
})

const outcomes = [
  {
    kind: 'succes',
    result: () => ok({ ...elena, status: 'COMPLETED' }),
    message: completeSuccess,
    text: 'Elena Radu',
  },
  {
    kind: 'eroare',
    result: () => problem(409, 'Conflict', 'Enrollment is not ACTIVE'),
    message: completeError,
    text: 'Enrollment is not ACTIVE',
  },
]

for (const { kind, result, message, text } of outcomes) {
  test(`mesajul de ${kind} rămâne cât lista se recitește și după recitire`, async ({ page }) => {
    // Arrange
    const pending = gate()
    let attempted = false
    await start(page, teacher, {
      list: async () => {
        if (attempted) {
          await pending.wait
        }
        return listOf(all)
      },
      complete: () => {
        attempted = true
        return result()
      },
    })
    await openFromMenu(page)

    // Act
    await completeButton(page, 'Elena Radu').click()

    // Assert
    await expect(loading(page)).toBeVisible()
    await expect(message(page)).toContainText(text)
    pending.open()
    await expect(cards(page)).toHaveCount(4)
    await expect(message(page)).toContainText(text)
  })

  for (const { change, act, shown } of [
    {
      change: 'filtrului de curs',
      act: (page: Page) => courseFilter(page).selectOption('7'),
      shown: 'Dan Ionescu',
    },
    {
      change: 'filtrului de stare',
      act: (page: Page) => statusFilter(page).selectOption('ACTIVE'),
      shown: 'Dan Ionescu',
    },
    { change: 'paginii cu „Înainte”', act: (page: Page) => next(page).click(), shown: 'Florin Stan' },
    { change: 'paginii cu „Înapoi”', act: (page: Page) => previous(page).click(), shown: 'Dan Ionescu' },
  ]) {
    test(`mesajul de ${kind} se golește la schimbarea ${change}`, async ({ page }) => {
      // Arrange
      const { calls } = await start(page, teacher, {
        list: (params) => {
          const index = Number(params.get('page') ?? '0')
          return listOf([[dan], [elena], [florin]][index], index, 3, 25)
        },
        complete: result,
      })
      await openFromMenu(page)
      await next(page).click()
      await expect(pageInfo(page)).toContainText('Pagina 2 din 3')
      const callsBefore = calls.length
      await completeButton(page, 'Elena Radu').click()
      await expect.poll(() => calls.slice(callsBefore).map((call) => call.method)).toEqual(['PATCH', 'GET'])
      await expect(card(page, 'Elena Radu')).toBeVisible()
      await expect(message(page)).toContainText(text)

      // Act
      await act(page)

      // Assert
      await expect(card(page, shown)).toBeVisible()
      await expect(completeSuccess(page)).toHaveCount(0)
      await expect(completeError(page)).toHaveCount(0)
    })
  }
}

test('fără trimitere dublă: cât cererea e în curs butonul e dezactivat și pleacă un singur PATCH', async ({
  page,
}) => {
  // Arrange
  const pending = gate()
  let completed = false
  const done = { ...elena, status: 'COMPLETED' }
  const { patches } = await start(page, teacher, {
    list: () => listOf([completed ? done : elena]),
    complete: async () => {
      await pending.wait
      completed = true
      return ok(done)
    },
  })
  await openFromMenu(page)
  await completeButton(page, 'Elena Radu').click()
  await expect(completeButton(page, 'Elena Radu')).toBeDisabled()

  // Act
  await completeButton(page, 'Elena Radu').click({ force: true })
  await completeButton(page, 'Elena Radu').dispatchEvent('click')

  // Assert
  await expect(completeButton(page, 'Elena Radu')).toBeDisabled()
  await expect(completeSuccess(page)).toHaveCount(0)
  pending.open()
  await expect(statusOf(page, 'Elena Radu')).toContainText('COMPLETED')
  expect(patches()).toHaveLength(1)
})

test('dublu clic pe „Finalizat”: un singur PATCH', async ({ page }) => {
  // Arrange
  const pending = gate()
  let completed = false
  const done = { ...elena, status: 'COMPLETED' }
  const { patches } = await start(page, teacher, {
    list: () => listOf([completed ? done : elena]),
    complete: async () => {
      await pending.wait
      completed = true
      return ok(done)
    },
  })
  await openFromMenu(page)

  // Act
  await completeButton(page, 'Elena Radu').dblclick()

  // Assert
  await expect(completeButton(page, 'Elena Radu')).toBeDisabled()
  pending.open()
  await expect(statusOf(page, 'Elena Radu')).toContainText('COMPLETED')
  expect(patches()).toHaveLength(1)
})

const danDone = { ...dan, status: 'COMPLETED' }

for (const { failure, after } of [
  { failure: problem(403, 'Forbidden', 'Access denied'), after: [danDone, elena] },
  { failure: problem(404, 'Not Found', 'Enrollment 12 not found'), after: [dan] },
  { failure: problem(409, 'Conflict', 'Enrollment is not ACTIVE'), after: [dan, { ...elena, status: 'CANCELLED' }] },
  { failure: problem(500, 'Internal Server Error', 'Unexpected server error'), after: [danDone, elena] },
]) {
  const { detail } = failure.body as { detail: string }

  test(`PATCH ${failure.status}: detail în pagină și lista recerută cu aceleași filtre și pagină`, async ({
    page,
  }) => {
    // Arrange
    let failed = false
    const { calls, reads, patches } = await start(page, teacher, {
      list: (params) => {
        if (params.get('page') === '1') {
          return listOf(failed ? after : [dan, elena], 1, 2, 14)
        }
        return listOf([horia], 0, 2, 14)
      },
      complete: () => {
        failed = true
        return failure
      },
    })
    await openFilteredSecondPage(page)
    await expect(cards(page)).toHaveCount(2)
    const callsBefore = calls.length

    // Act
    await completeButton(page, 'Elena Radu').click()

    // Assert
    await expect(cards(page)).toHaveCount(after.length)
    await expect(page.getByTestId('enrollment-status')).toContainText(after.map((item) => item.status))
    await expect(cards(page)).toContainText(after.map((item) => item.studentName))
    await expect(completeError(page)).toContainText(detail)
    await expect(completeSuccess(page)).toHaveCount(0)
    await expect(readError(page)).toHaveCount(0)
    await expect(heading(page)).toBeVisible()
    await expect(page).toHaveURL(SCREEN)
    expect(patches().map((call) => call.path)).toEqual(['/api/teaching/enrollments/12/complete'])
    expect(calls.slice(callsBefore).map((call) => call.method)).toEqual(['PATCH', 'GET'])
    expect(lastQuery(reads())).toEqual(SECOND_PAGE_QUERY)
  })
}

test('PATCH 401: redirect spre login cu întoarcere pe /teaching/enrollments', async ({ page }) => {
  // Arrange
  const { patches, keycloak } = await start(page, teacher, {
    complete: () => problem(401, 'Unauthorized', 'Token expired'),
  })
  await openFromMenu(page)
  await expect(completeButton(page, 'Elena Radu')).toBeEnabled()
  const navigationsBefore = keycloak.authNavigations.length

  // Act
  await completeButton(page, 'Elena Radu').click()

  // Assert
  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(keycloak.authNavigations.length).toBeGreaterThan(navigationsBefore)
  expect(new URL(keycloak.authNavigations.at(-1) as string).searchParams.get('redirect_uri')).toBe(SCREEN)
  expect(patches()).toHaveLength(1)
})

test('GET 401: redirect spre login cu întoarcere pe /teaching/enrollments', async ({ page }) => {
  // Arrange
  const { keycloak } = await start(page, teacher, {
    list: () => problem(401, 'Unauthorized', 'Token expired'),
  })
  const navigationsBefore = keycloak.authNavigations.length

  // Act
  await openFromMenu(page)

  // Assert
  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(keycloak.authNavigations.length).toBeGreaterThan(navigationsBefore)
  expect(new URL(keycloak.authNavigations.at(-1) as string).searchParams.get('redirect_uri')).toBe(SCREEN)
})

for (const failure of [
  problem(400, 'Bad Request', 'Invalid request parameters'),
  problem(403, 'Forbidden', 'Access denied'),
  problem(500, 'Internal Server Error', 'Unexpected server error'),
]) {
  const { detail } = failure.body as { detail: string }

  test(`GET ${failure.status}: mesajul serverului, apoi „Încearcă din nou” reușește`, async ({ page }) => {
    // Arrange
    let failing = true
    const { reads } = await start(page, teacher, { list: () => (failing ? failure : listOf(all)) })
    await openFromMenu(page)
    await expect(readError(page).getByRole('alert')).toHaveText(detail)
    await expect(heading(page)).toBeVisible()
    await expect(list(page)).toHaveCount(0)
    await expect(emptyState(page)).toHaveCount(0)
    await expect(page).toHaveURL(SCREEN)
    const readsBefore = reads().length
    failing = false

    // Act
    await readError(page).getByRole('button', { name: 'Încearcă din nou' }).click()

    // Assert
    await expect(cards(page)).toHaveCount(4)
    await expect(readError(page)).toHaveCount(0)
    expect(reads()).toHaveLength(readsBefore + 1)
  })
}

test('încărcare: schelet cât GET-ul nu a răspuns, apoi lista', async ({ page }) => {
  // Arrange
  const pending = gate()
  await start(page, teacher, {
    list: async () => {
      await pending.wait
      return listOf(all)
    },
  })

  // Act
  await openFromMenu(page)

  // Assert
  await expect(loading(page)).toBeVisible()
  await expect(heading(page)).toBeVisible()
  await expect(list(page)).toHaveCount(0)
  await expect(emptyState(page)).toHaveCount(0)
  await expect(readError(page)).toHaveCount(0)
  pending.open()
  await expect(cards(page)).toHaveCount(4)
  await expect(loading(page)).toHaveCount(0)
})

test('listă goală: starea de gol, fără listă, eroare sau buton de finalizare', async ({ page }) => {
  // Arrange
  await start(page, teacher, { list: () => listOf([]), courses: () => ok(pageOf([], 0, 0, 0)) })

  // Act
  await openFromMenu(page)

  // Assert
  await expect(emptyState(page)).toBeVisible()
  await expect(emptyState(page)).not.toBeEmpty()
  await expect(heading(page)).toBeVisible()
  await expect(courseFilter(page).locator('option')).toHaveCount(1)
  await expect(list(page)).toHaveCount(0)
  await expect(cards(page)).toHaveCount(0)
  await expect(page.getByTestId('complete-enrollment')).toHaveCount(0)
  await expect(readError(page)).toHaveCount(0)
  await expect(courseError(page)).toHaveCount(0)
  await expect(loading(page)).toHaveCount(0)
})
