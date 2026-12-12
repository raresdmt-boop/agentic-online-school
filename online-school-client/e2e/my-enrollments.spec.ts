import { expect, test, type Page } from '@playwright/test'
import {
  admin,
  KEYCLOAK_AUTH_URL,
  makeCourse,
  makeEnrollment,
  mockApi,
  mockCatalog,
  mockConfig,
  mockEnrollments,
  pageOf,
  student,
  teacher,
} from './mock-api.ts'
import type { CourseResult } from './mock-api.ts'
import { mockKeycloak } from './mock-keycloak.ts'

type User = typeof student
type Enrollment = ReturnType<typeof makeEnrollment>

const HOME = 'http://localhost:5176/'
const SCREEN = `${HOME}enrollments`
const AUTH_URL = new RegExp(`^${KEYCLOAK_AUTH_URL}\\?`)
const LIST_PATH = '/api/enrollments'

const enrollment = (
  id: number,
  courseId: number,
  courseTitle: string,
  status: string,
  pricePaid: number,
  createdAt: string,
): Enrollment => ({ ...makeEnrollment(courseId, courseTitle, pricePaid), id, status, createdAt })

const zoology = enrollment(31, 3, 'Zoologie', 'ACTIVE', 310, '2026-04-04T10:00:00Z')
const algebra = enrollment(12, 7, 'Algebră', 'ACTIVE', 199.5, '2026-03-03T10:00:00Z')
const music = enrollment(45, 9, 'Muzică', 'COMPLETED', 120, '2026-02-02T10:00:00Z')
const drawing = enrollment(8, 2, 'Desen', 'CANCELLED', 75, '2026-01-01T10:00:00Z')
const all = [zoology, algebra, music, drawing]

const ok = (body: unknown): CourseResult => ({ status: 200, body })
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
  list?: () => Promise<CourseResult> | CourseResult
  cancel?: (id: number, call: number) => Promise<CourseResult> | CourseResult
}

async function start(page: Page, user: User | null, setup: Setup = {}) {
  await mockConfig(page)
  await mockApi(page, user ?? student)
  const keycloak = await mockKeycloak(page)
  await mockCatalog(page, { courses: () => ok(pageOf([makeCourse(1)])) })
  let cancels = 0
  const calls = await mockEnrollments(page, (_body, _call, request) => {
    if (request.method === 'GET' && request.path === LIST_PATH) {
      return setup.list ? setup.list() : ok(all)
    }
    const match = /^\/api\/enrollments\/(\d+)\/cancel$/.exec(request.path)
    if (request.method === 'PATCH' && match) {
      cancels += 1
      const id = Number(match[1])
      return setup.cancel ? setup.cancel(id, cancels) : ok({ ...algebra, id, status: 'CANCELLED' })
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
  return { calls, reads, patches, keycloak }
}

const heading = (page: Page) => page.getByRole('heading', { level: 1, name: 'Înscrierile mele' })
const openFromMenu = (page: Page) => page.getByTestId('nav-my-enrollments').click()
const list = (page: Page) => page.getByTestId('enrollment-list')
const cards = (page: Page) => page.getByTestId('enrollment-card')
const card = (page: Page, title: string) => cards(page).filter({ hasText: title })
const statusOf = (page: Page, title: string) => card(page, title).getByTestId('enrollment-status')
const cancelButton = (page: Page, title: string) => card(page, title).getByTestId('cancel-enrollment')
const cancelSuccess = (page: Page) => page.getByTestId('cancel-success')
const cancelError = (page: Page) => page.getByTestId('cancel-error')
const readError = (page: Page) => page.getByTestId('catalog-error')
const emptyState = (page: Page) => page.getByTestId('catalog-empty')
const loading = (page: Page) => page.getByTestId('catalog-loading')

test('roluri: STUDENT vede „Înscrierile mele” în meniu și intră pe ecran', async ({ page }) => {
  // Arrange
  const { calls } = await start(page, student)
  await expect(page.getByRole('link', { name: 'Înscrierile mele' })).toBeVisible()
  expect(calls).toHaveLength(0)

  // Act
  await openFromMenu(page)

  // Assert
  await expect(page).toHaveURL(SCREEN)
  await expect(heading(page)).toBeVisible()
  await expect(cards(page)).toHaveCount(4)
})

test('roluri: STUDENT intră și direct pe /enrollments', async ({ page }) => {
  // Arrange
  const { reads, keycloak } = await start(page, student)

  // Act
  await page.goto('/enrollments')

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
  ['TEACHER', teacher],
  ['ADMIN', admin],
] as const) {
  test(`meniu: ${label} nu vede „Înscrierile mele” și nu cheamă /api/enrollments`, async ({ page }) => {
    // Arrange
    const { calls } = await start(page, user)

    // Act
    await expect(page.getByTestId('course-card')).toHaveCount(1)

    // Assert
    await expect(page.getByTestId('nav-my-enrollments')).toHaveCount(0)
    await expect(page.getByRole('link', { name: 'Înscrierile mele' })).toHaveCount(0)
    expect(calls).toHaveLength(0)
  })

  test(`ruta /enrollments: ${label} nu vede ecranul și nu cheamă /api/enrollments`, async ({ page }) => {
    // Arrange
    const { calls } = await start(page, user)

    // Act
    await page.goto('/enrollments')

    // Assert
    await expect(page).toHaveURL(HOME)
    await expect(page.getByTestId('course-card')).toHaveCount(1)
    await expect(heading(page)).toHaveCount(0)
    await expect(list(page)).toHaveCount(0)
    await expect(page.getByTestId('cancel-enrollment')).toHaveCount(0)
    expect(calls).toHaveLength(0)
  })
}

test('lista: ordinea de la API, cu cursul, starea și pricePaid, cerută cu token', async ({ page }) => {
  // Arrange
  const { calls, keycloak } = await start(page, student)

  // Act
  await openFromMenu(page)

  // Assert
  await expect(cards(page)).toHaveCount(4)
  await expect(cards(page)).toContainText(['Zoologie', 'Algebră', 'Muzică', 'Desen'])
  await expect(page.getByTestId('enrollment-status')).toContainText(['ACTIVE', 'ACTIVE', 'COMPLETED', 'CANCELLED'])
  await expect(page.getByTestId('price-paid')).toContainText([/310/, /199[.,]5/, /120/, /75/])
  await expect(emptyState(page)).toHaveCount(0)
  await expect(readError(page)).toHaveCount(0)
  expect(calls.length).toBeGreaterThan(0)
  for (const call of calls) {
    expect(call).toEqual({
      method: 'GET',
      path: LIST_PATH,
      body: undefined,
      authorization: `Bearer ${keycloak.accessToken}`,
    })
  }
})

test('anulare: butonul apare doar la înscrierile ACTIVE', async ({ page }) => {
  // Arrange
  const { patches } = await start(page, student)

  // Act
  await openFromMenu(page)

  // Assert
  await expect(cards(page)).toHaveCount(4)
  await expect(cancelButton(page, 'Zoologie')).toBeEnabled()
  await expect(cancelButton(page, 'Algebră')).toBeEnabled()
  await expect(cancelButton(page, 'Muzică')).toHaveCount(0)
  await expect(cancelButton(page, 'Desen')).toHaveCount(0)
  await expect(page.getByTestId('cancel-enrollment')).toHaveCount(2)
  expect(patches()).toHaveLength(0)
})

test('anulare reușită: un singur PATCH pe id-ul corect, lista recerută și starea nouă fără buton', async ({ page }) => {
  // Arrange
  let cancelled = false
  const { calls, patches, keycloak } = await start(page, student, {
    list: () =>
      ok(
        cancelled
          ? [{ ...zoology, status: 'COMPLETED' }, { ...algebra, status: 'CANCELLED' }, music, drawing]
          : all,
      ),
    cancel: () => {
      cancelled = true
      return ok({ ...algebra, status: 'CANCELLED' })
    },
  })
  await openFromMenu(page)
  await expect(statusOf(page, 'Algebră')).toContainText('ACTIVE')
  const callsBefore = calls.length

  // Act
  await cancelButton(page, 'Algebră').click()

  // Assert
  await expect(statusOf(page, 'Algebră')).toContainText('CANCELLED')
  await expect(statusOf(page, 'Zoologie')).toContainText('COMPLETED')
  await expect(cancelButton(page, 'Algebră')).toHaveCount(0)
  await expect(cancelSuccess(page)).toContainText('Algebră')
  await expect(cancelError(page)).toHaveCount(0)
  await expect(page).toHaveURL(SCREEN)
  expect(patches()).toEqual([
    {
      method: 'PATCH',
      path: '/api/enrollments/12/cancel',
      body: undefined,
      authorization: `Bearer ${keycloak.accessToken}`,
    },
  ])
  const after = calls.slice(callsBefore)
  expect(after.map((call) => call.method)).toEqual(['PATCH', 'GET'])
  expect(after[1].path).toBe(LIST_PATH)
  expect(after[1].authorization).toBe(`Bearer ${keycloak.accessToken}`)
})

test('fără trimitere dublă: cât cererea e în curs butonul e dezactivat și pleacă un singur PATCH', async ({ page }) => {
  // Arrange
  const pending = gate()
  let cancelled = false
  const { patches } = await start(page, student, {
    list: () => ok([cancelled ? { ...algebra, status: 'CANCELLED' } : algebra]),
    cancel: async () => {
      await pending.wait
      cancelled = true
      return ok({ ...algebra, status: 'CANCELLED' })
    },
  })
  await openFromMenu(page)
  await cancelButton(page, 'Algebră').click()
  await expect(cancelButton(page, 'Algebră')).toBeDisabled()

  // Act
  await cancelButton(page, 'Algebră').click({ force: true })
  await cancelButton(page, 'Algebră').dispatchEvent('click')

  // Assert
  await expect(cancelButton(page, 'Algebră')).toBeDisabled()
  await expect(cancelSuccess(page)).toHaveCount(0)
  pending.open()
  await expect(statusOf(page, 'Algebră')).toContainText('CANCELLED')
  expect(patches()).toHaveLength(1)
})

test('dublu clic pe „Anulează”: un singur PATCH', async ({ page }) => {
  // Arrange
  const pending = gate()
  let cancelled = false
  const { patches } = await start(page, student, {
    list: () => ok([cancelled ? { ...algebra, status: 'CANCELLED' } : algebra]),
    cancel: async () => {
      await pending.wait
      cancelled = true
      return ok({ ...algebra, status: 'CANCELLED' })
    },
  })
  await openFromMenu(page)

  // Act
  await cancelButton(page, 'Algebră').dblclick()

  // Assert
  await expect(cancelButton(page, 'Algebră')).toBeDisabled()
  pending.open()
  await expect(statusOf(page, 'Algebră')).toContainText('CANCELLED')
  expect(patches()).toHaveLength(1)
})

const zoologyDone = { ...zoology, status: 'COMPLETED' }

// Lista de după eșec diferă de cea dinainte, ca reîncărcarea să se vadă în pagină.
for (const { failure, after } of [
  { failure: problem(403, 'Forbidden', 'Access denied'), after: [zoologyDone, algebra, music, drawing] },
  { failure: problem(404, 'Not Found', 'Enrollment 12 not found'), after: [zoology, music, drawing] },
  {
    failure: problem(409, 'Conflict', 'Enrollment is not ACTIVE'),
    after: [zoology, { ...algebra, status: 'COMPLETED' }, music, drawing],
  },
  {
    failure: problem(500, 'Internal Server Error', 'Unexpected server error'),
    after: [zoologyDone, algebra, music, drawing],
  },
]) {
  const { detail } = failure.body as { detail: string }

  test(`PATCH ${failure.status}: lista se recere, iar detail rămâne și fără confirmare`, async ({ page }) => {
    // Arrange
    let failed = false
    const { calls, patches } = await start(page, student, {
      list: () => ok(failed ? after : all),
      cancel: () => {
        failed = true
        return failure
      },
    })
    await openFromMenu(page)
    await expect(cards(page)).toHaveCount(4)
    const callsBefore = calls.length

    // Act
    await cancelButton(page, 'Algebră').click()

    // Assert
    await expect(page.getByTestId('enrollment-status')).toHaveText(after.map((item) => `Stare: ${item.status}`))
    await expect(cards(page)).toContainText(after.map((item) => item.courseTitle))
    await expect(cancelError(page)).toContainText(detail)
    await expect(heading(page)).toBeVisible()
    await expect(cancelSuccess(page)).toHaveCount(0)
    await expect(readError(page)).toHaveCount(0)
    await expect(page).toHaveURL(SCREEN)
    expect(patches().map((call) => call.path)).toEqual(['/api/enrollments/12/cancel'])
    expect(calls.slice(callsBefore).map((call) => [call.method, call.path])).toEqual([
      ['PATCH', '/api/enrollments/12/cancel'],
      ['GET', LIST_PATH],
    ])
  })
}

for (const failure of [
  problem(403, 'Forbidden', 'Access denied'),
  problem(500, 'Internal Server Error', 'Unexpected server error'),
]) {
  test(`PATCH ${failure.status}: după recitire înscrierea rămâne ACTIVE și butonul redevine activ`, async ({ page }) => {
    // Arrange
    let failed = false
    await start(page, student, {
      list: () => ok(failed ? [zoologyDone, algebra] : [zoology, algebra]),
      cancel: () => {
        failed = true
        return failure
      },
    })
    await openFromMenu(page)

    // Act
    await cancelButton(page, 'Algebră').click()

    // Assert
    await expect(statusOf(page, 'Zoologie')).toContainText('COMPLETED')
    await expect(cancelError(page)).toBeVisible()
    await expect(statusOf(page, 'Algebră')).toContainText('ACTIVE')
    await expect(cancelButton(page, 'Algebră')).toBeEnabled()
  })
}

test('o eroare urmată de o anulare reușită: mesajul de eroare dispare', async ({ page }) => {
  // Arrange
  let failed = false
  let cancelled = false
  const { calls, patches } = await start(page, student, {
    list: () => {
      if (cancelled) {
        return ok([{ ...algebra, status: 'CANCELLED' }, zoology])
      }
      return ok(failed ? [algebra, zoology] : [algebra])
    },
    cancel: (_id, call) => {
      if (call === 1) {
        failed = true
        return problem(500, 'Internal Server Error', 'Unexpected server error')
      }
      cancelled = true
      return ok({ ...algebra, status: 'CANCELLED' })
    },
  })
  await openFromMenu(page)
  await expect(cards(page)).toHaveCount(1)
  const callsBefore = calls.length
  await cancelButton(page, 'Algebră').click()
  await expect(cards(page)).toHaveCount(2)
  await expect(cancelError(page)).toContainText('Unexpected server error')
  expect(calls.slice(callsBefore).map((call) => call.method)).toEqual(['PATCH', 'GET'])

  // Act
  await cancelButton(page, 'Algebră').click()

  // Assert
  await expect(cancelSuccess(page)).toContainText('Algebră')
  await expect(cancelError(page)).toHaveCount(0)
  await expect(statusOf(page, 'Algebră')).toContainText('CANCELLED')
  expect(patches()).toHaveLength(2)
})

test('PATCH 401: redirect spre login cu întoarcere pe /enrollments', async ({ page }) => {
  // Arrange
  const { patches, keycloak } = await start(page, student, {
    cancel: () => problem(401, 'Unauthorized', 'Token expired'),
  })
  await openFromMenu(page)
  await expect(cancelButton(page, 'Algebră')).toBeEnabled()
  const navigationsBefore = keycloak.authNavigations.length

  // Act
  await cancelButton(page, 'Algebră').click()

  // Assert
  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(keycloak.authNavigations.length).toBeGreaterThan(navigationsBefore)
  expect(new URL(keycloak.authNavigations.at(-1) as string).searchParams.get('redirect_uri')).toBe(SCREEN)
  expect(patches()).toHaveLength(1)
})

test('GET 401: redirect spre login cu întoarcere pe /enrollments', async ({ page }) => {
  // Arrange
  const { keycloak } = await start(page, student, {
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

test('încărcare: schelet cât GET-ul nu a răspuns, apoi lista', async ({ page }) => {
  // Arrange
  const pending = gate()
  await start(page, student, {
    list: async () => {
      await pending.wait
      return ok(all)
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

test('listă goală: starea de gol, fără listă, eroare sau buton de anulare', async ({ page }) => {
  // Arrange
  await start(page, student, { list: () => ok([]) })

  // Act
  await openFromMenu(page)

  // Assert
  await expect(emptyState(page)).toBeVisible()
  await expect(emptyState(page)).not.toBeEmpty()
  await expect(heading(page)).toBeVisible()
  await expect(list(page)).toHaveCount(0)
  await expect(cards(page)).toHaveCount(0)
  await expect(page.getByTestId('cancel-enrollment')).toHaveCount(0)
  await expect(readError(page)).toHaveCount(0)
  await expect(loading(page)).toHaveCount(0)
})

for (const failure of [
  problem(403, 'Forbidden', 'Access denied'),
  problem(500, 'Internal Server Error', 'Unexpected server error'),
]) {
  const { detail } = failure.body as { detail: string }

  test(`GET ${failure.status}: mesajul serverului, apoi „Încearcă din nou” reușește`, async ({ page }) => {
    // Arrange
    let failing = true
    const { reads } = await start(page, student, { list: () => (failing ? failure : ok(all)) })
    await openFromMenu(page)
    await expect(readError(page).getByRole('alert')).toHaveText(detail)
    await expect(heading(page)).toBeVisible()
    await expect(list(page)).toHaveCount(0)
    await expect(emptyState(page)).toHaveCount(0)
    await expect(page).toHaveURL(SCREEN)
    const readsBefore = reads().length
    failing = false

    // Act
    await page.getByRole('button', { name: 'Încearcă din nou' }).click()

    // Assert
    await expect(cards(page)).toHaveCount(4)
    await expect(readError(page)).toHaveCount(0)
    expect(reads()).toHaveLength(readsBefore + 1)
  })
}
