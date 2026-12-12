import { expect, test } from '@playwright/test'
import { admin, makeCourse, mockApi, mockCatalog, mockConfig, pageOf, student, teacher, teachers } from './mock-api.ts'
import { mockKeycloak } from './mock-keycloak.ts'

const problem = (status: number, title: string, detail: string) => ({ status, body: { status, title, detail } })

let keycloak: Awaited<ReturnType<typeof mockKeycloak>>

test.beforeEach(async ({ page }) => {
  await mockConfig(page)
  await mockApi(page)
  keycloak = await mockKeycloak(page)
})

test('vizitatorul fără cont vede cursurile, fără antet Authorization', async ({ page }) => {
  const catalog = await mockCatalog(page, {
    courses: () => ({
      status: 200,
      body: pageOf([
        makeCourse(1, { title: 'Algebră', price: 250, capacity: 10, availableSeats: 3, teacher: teachers[1] }),
        makeCourse(2, { title: 'Geometrie', availableSeats: 0, capacity: 5 }),
      ]),
    }),
  })

  await page.goto('/')

  const cards = page.getByTestId('course-card')
  await expect(cards).toHaveCount(2)
  await expect(cards.nth(0)).toContainText('Algebră')
  await expect(cards.nth(0)).toContainText('Vlad Pop')
  await expect(cards.nth(0)).toContainText('250')
  await expect(cards.nth(0).getByTestId('available-seats')).toContainText('3')
  await expect(cards.nth(1).getByTestId('available-seats')).toContainText('0')
  await expect(page.getByRole('button', { name: 'Autentificare' })).toBeVisible()
  expect(catalog.courses.length).toBeGreaterThan(0)
  expect(catalog.teachers.length).toBeGreaterThan(0)
  for (const call of [...catalog.courses, ...catalog.teachers]) {
    expect(call.authorization).toBeUndefined()
  }
})

test('cererea inițială folosește pagina 0 și fără filtre', async ({ page }) => {
  const catalog = await mockCatalog(page)
  await page.goto('/')
  await expect(page.getByTestId('course-card')).toHaveCount(1)
  const params = catalog.courses[0].search
  expect(params.get('page')).toBe('0')
  expect(params.has('search')).toBe(false)
  expect(params.has('teacherId')).toBe(false)
})

test('căutarea trimite parametrul search', async ({ page }) => {
  const catalog = await mockCatalog(page)
  await page.goto('/')
  await expect(page.getByTestId('course-card')).toHaveCount(1)

  await page.getByTestId('search-input').fill('alg')
  await page.getByTestId('search-submit').click()

  await expect.poll(() => catalog.courses.at(-1)?.search.get('search')).toBe('alg')
  expect(catalog.courses.at(-1)?.search.get('page')).toBe('0')
})

test('filtrul pe profesor trimite teacherId și opțiunile vin din /api/teachers', async ({ page }) => {
  const catalog = await mockCatalog(page)
  await page.goto('/')
  await expect(page.getByTestId('teacher-filter').locator('option')).toHaveCount(3)

  await page.getByTestId('teacher-filter').selectOption({ label: 'Vlad Pop' })

  await expect.poll(() => catalog.courses.at(-1)?.search.get('teacherId')).toBe('2')

  await page.getByTestId('teacher-filter').selectOption({ label: 'Toți profesorii' })
  await expect.poll(() => catalog.courses.at(-1)?.search.has('teacherId')).toBe(false)
})

test('paginarea cere pagina următoare, iar un filtru nou revine la pagina 0', async ({ page }) => {
  const catalog = await mockCatalog(page, {
    courses: (params) => {
      const index = Number(params.get('page') ?? '0')
      return { status: 200, body: pageOf([makeCourse(index + 1)], index, 3, 3) }
    },
  })
  await page.goto('/')
  await expect(page.getByTestId('page-info')).toContainText('Pagina 1 din 3')
  await expect(page.getByRole('button', { name: 'Înapoi' })).toBeDisabled()

  await page.getByRole('button', { name: 'Înainte' }).click()
  await expect(page.getByTestId('page-info')).toContainText('Pagina 2 din 3')
  expect(catalog.courses.at(-1)?.search.get('page')).toBe('1')

  await page.getByRole('button', { name: 'Înainte' }).click()
  await expect(page.getByTestId('page-info')).toContainText('Pagina 3 din 3')
  await expect(page.getByRole('button', { name: 'Înainte' })).toBeDisabled()
  expect(catalog.courses.at(-1)?.search.get('page')).toBe('2')

  await page.getByTestId('teacher-filter').selectOption({ label: 'Ioana Marin' })
  await expect(page.getByTestId('page-info')).toContainText('Pagina 1 din 3')
  expect(catalog.courses.at(-1)?.search.get('page')).toBe('0')
  expect(catalog.courses.at(-1)?.search.get('teacherId')).toBe('1')

  await page.getByRole('button', { name: 'Înainte' }).click()
  await expect(page.getByTestId('page-info')).toContainText('Pagina 2 din 3')
  await page.getByTestId('search-input').fill('x')
  await page.getByTestId('search-submit').click()
  await expect(page.getByTestId('page-info')).toContainText('Pagina 1 din 3')
  expect(catalog.courses.at(-1)?.search.get('page')).toBe('0')
  expect(catalog.courses.at(-1)?.search.get('search')).toBe('x')
})

test('starea de încărcare apare cât timp cererea nu a răspuns', async ({ page }) => {
  let release: () => void = () => {}
  const gate = new Promise<void>((resolve) => (release = resolve))
  await mockCatalog(page, {
    courses: async () => {
      await gate
      return { status: 200, body: pageOf([makeCourse(1)]) }
    },
  })
  await page.goto('/')

  await expect(page.getByTestId('catalog-loading')).toBeVisible()
  await expect(page.getByTestId('course-card')).toHaveCount(0)
  release()
  await expect(page.getByTestId('course-card')).toHaveCount(1)
  await expect(page.getByTestId('catalog-loading')).toHaveCount(0)
})

test('lista goală arată mesajul de listă goală', async ({ page }) => {
  await mockCatalog(page, { courses: () => ({ status: 200, body: pageOf([], 0, 0, 0) }) })
  await page.goto('/')
  await expect(page.getByTestId('catalog-empty')).toBeVisible()
  await expect(page.getByTestId('course-card')).toHaveCount(0)
  await expect(page.getByTestId('catalog-error')).toHaveCount(0)
})

for (const [status, title, detail] of [
  [500, 'Internal Server Error', 'Unexpected server error'],
  [400, 'Bad Request', 'page must be greater than or equal to 0'],
] as const) {
  test(`eroarea ${status} afișează detail-ul serverului, iar Reîncearcă repornește cererea`, async ({ page }) => {
    const catalog = await mockCatalog(page, {
      courses: (_params, call) =>
        call === 1 ? problem(status, title, detail) : { status: 200, body: pageOf([makeCourse(7, { title: 'Revenit' })]) },
    })
    await page.goto('/')

    await expect(page.getByTestId('catalog-error')).toContainText(detail)
    await expect(page.getByTestId('course-card')).toHaveCount(0)
    await expect(page.getByRole('heading', { name: 'Cursuri' })).toBeVisible()

    await page.getByRole('button', { name: 'Reîncearcă' }).click()

    await expect(page.getByTestId('course-card')).toHaveCount(1)
    await expect(page.getByText('Revenit')).toBeVisible()
    await expect(page.getByTestId('catalog-error')).toHaveCount(0)
    expect(catalog.courses).toHaveLength(2)
  })
}

test('dacă GET /api/teachers eșuează, catalogul rămâne funcțional', async ({ page }) => {
  await mockCatalog(page, { teachers: () => problem(500, 'Internal Server Error', 'Unexpected server error') })
  await page.goto('/')

  await expect(page.getByTestId('course-card')).toHaveCount(1)
  await expect(page.getByText('Profesorii nu au putut fi încărcați: Unexpected server error')).toBeVisible()
  await expect(page.getByTestId('search-submit')).toBeEnabled()
})

for (const user of [student, teacher, admin]) {
  test(`utilizatorul autentificat (${user.roles[0]}) vede același catalog, cu Bearer către rutele publice`, async ({ page }) => {
    await mockApi(page, user)
    const catalog = await mockCatalog(page, {
      courses: () => ({ status: 200, body: pageOf([makeCourse(1, { title: 'Algebră' })]) }),
    })
    await page.goto('/')
    await page.getByRole('button', { name: 'Autentificare' }).click()
    await page.getByRole('button', { name: 'Sign In' }).click()
    await expect(page.getByTestId('user-name')).toHaveText(user.fullName)

    await expect(page.getByTestId('course-card')).toHaveCount(1)
    await expect(page.getByTestId('course-card')).toContainText('Algebră')
    await expect(page.getByTestId('available-seats')).toBeVisible()
    await expect(page.getByTestId('teacher-filter')).toBeVisible()
    await expect(page.getByRole('button', { name: /înscrie/i })).toHaveCount(0)
    expect(catalog.courses.at(-1)?.authorization).toBe(`Bearer ${keycloak.accessToken}`)
  })
}

test('401 pe rutele publice (token invalid sau expirat) afișează detail-ul serverului, nu pagină albă', async ({ page }) => {
  const detail = 'Invalid or expired token'
  const catalog = await mockCatalog(page, {
    courses: () => problem(401, 'Unauthorized', detail),
    teachers: () => problem(401, 'Unauthorized', detail),
  })
  await page.goto('/')

  await expect(page.getByTestId('catalog-error')).toContainText(detail)
  await expect(page.getByText(`Profesorii nu au putut fi încărcați: ${detail}`)).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Cursuri' })).toBeVisible()
  await expect(page.getByTestId('course-card')).toHaveCount(0)
  expect(catalog.courses.length).toBeGreaterThan(0)
  expect(catalog.teachers.length).toBeGreaterThan(0)
})

test('pagina > 0 cu content gol păstrează Înapoi activ și permite întoarcerea', async ({ page }) => {
  const catalog = await mockCatalog(page, {
    courses: (params) =>
      params.get('page') === '0'
        ? { status: 200, body: pageOf([makeCourse(1)], 0, 2, 13) }
        : { status: 200, body: pageOf([], 1, 2, 13) },
  })
  await page.goto('/')
  await expect(page.getByTestId('course-card')).toHaveCount(1)

  await page.getByRole('button', { name: 'Înainte' }).click()

  await expect(page.getByTestId('catalog-empty')).toBeVisible()
  await expect(page.getByTestId('page-info')).toContainText('Pagina 2 din 2')
  await expect(page.getByRole('button', { name: 'Înapoi' })).toBeEnabled()

  await page.getByRole('button', { name: 'Înapoi' }).click()

  await expect(page.getByTestId('course-card')).toHaveCount(1)
  await expect(page.getByTestId('page-info')).toContainText('Pagina 1 din 2')
  expect(catalog.courses.at(-1)?.search.get('page')).toBe('0')
})
