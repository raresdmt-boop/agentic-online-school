import { expect, test, type Page } from '@playwright/test'
import {
  admin,
  KEYCLOAK_AUTH_URL,
  makeCourse,
  mockApi,
  mockCatalog,
  mockConfig,
  mockCourses,
  mockTeachingCourses,
  pageOf,
  student,
  teacher,
  teachers,
} from './mock-api.ts'
import type { TeachingHandler } from './mock-api.ts'
import { mockKeycloak } from './mock-keycloak.ts'

type User = typeof student

const HOME = 'http://localhost:5176/'
const SCREEN = `${HOME}teaching/courses`
const AUTH_URL = new RegExp(`^${KEYCLOAK_AUTH_URL}\\?`)

const algebra = makeCourse(7, { title: 'Algebră', description: 'Bazele algebrei', price: 250, capacity: 15, availableSeats: 13 })
const geometry = makeCourse(9, { title: 'Geometrie', description: 'Figuri și corpuri', price: 149.5, capacity: 12 })

const ok = (body: unknown) => ({ status: 200, body })
const problem = (status: number, title: string, detail: string, errors?: Record<string, string>) => ({
  status,
  body: { status, title, detail, ...(errors ? { errors } : {}) },
})

async function start(page: Page, user: User | null, handler?: TeachingHandler) {
  await mockConfig(page)
  await mockApi(page, user ?? student)
  const keycloak = await mockKeycloak(page)
  await mockCatalog(page, { courses: () => ok(pageOf([makeCourse(1, { teacher: teachers[1] })])) })
  const courses = await mockCourses(page, {
    get: (id) => ok(id === geometry.id ? geometry : algebra),
    put: (id, body) => ok(makeCourse(id, body)),
  })
  const teaching = await mockTeachingCourses(page, handler)
  await page.goto('/')
  if (user) {
    await page.getByRole('button', { name: 'Autentificare' }).click()
    await page.getByRole('button', { name: 'Sign In' }).click()
    await expect(page.getByTestId('user-name')).toHaveText(user.fullName)
  } else {
    await expect(page.getByRole('button', { name: 'Autentificare' })).toBeVisible()
  }
  return { teaching, courses, keycloak }
}

const heading = (page: Page) => page.getByRole('heading', { level: 1, name: 'Cursurile mele' })
const openFromMenu = (page: Page) => page.getByTestId('nav-my-courses').click()

test('meniul și ruta: TEACHER vede „Cursurile mele” și intră pe ecran din meniu', async ({ page }) => {
  // Arrange
  await start(page, teacher, () => ok(pageOf([algebra, geometry])))
  await expect(page.getByRole('link', { name: 'Cursurile mele' })).toBeVisible()

  // Act
  await openFromMenu(page)

  // Assert
  await expect(page).toHaveURL(SCREEN)
  await expect(heading(page)).toBeVisible()
  await expect(page.getByTestId('course-card')).toHaveCount(2)
})

test('ruta /teaching/courses: TEACHER intră și direct pe adresă', async ({ page }) => {
  // Arrange
  const { teaching } = await start(page, teacher, () => ok(pageOf([algebra])))

  // Act
  await page.goto('/teaching/courses')

  // Assert
  await expect(heading(page)).toBeVisible()
  await expect(page.getByTestId('course-card')).toContainText('Algebră')
  await expect(page).toHaveURL(SCREEN)
  expect(teaching.length).toBeGreaterThan(0)
})

for (const [label, user] of [
  ['vizitatorul', null],
  ['STUDENT', student],
  ['ADMIN', admin],
] as const) {
  test(`meniul: ${label} nu vede „Cursurile mele”`, async ({ page }) => {
    // Arrange
    const { teaching } = await start(page, user)

    // Act
    await expect(page.getByTestId('course-card')).toHaveCount(1)

    // Assert
    await expect(page.getByTestId('nav-my-courses')).toHaveCount(0)
    await expect(page.getByRole('link', { name: 'Cursurile mele' })).toHaveCount(0)
    expect(teaching).toHaveLength(0)
  })

  test(`ruta /teaching/courses: ${label} nu vede ecranul și nu cheamă API-ul`, async ({ page }) => {
    // Arrange
    const { teaching } = await start(page, user)

    // Act
    await page.goto('/teaching/courses')

    // Assert
    await expect(page).toHaveURL(HOME)
    await expect(page.getByTestId('course-card')).toHaveCount(1)
    await expect(heading(page)).toHaveCount(0)
    expect(teaching).toHaveLength(0)
  })
}

test('cererea: GET /api/teaching/courses fără teacherId, cu tokenul', async ({ page }) => {
  // Arrange
  const { teaching, keycloak } = await start(page, teacher, () => ok(pageOf([algebra])))

  // Act
  await openFromMenu(page)
  await expect(page.getByTestId('course-card')).toContainText('Algebră')

  // Assert
  expect(teaching.length).toBeGreaterThan(0)
  for (const request of teaching) {
    expect(request.path).toBe('/api/teaching/courses')
    expect(request.search.has('teacherId')).toBe(false)
    expect(['search', 'page', 'size', 'sort', 'direction']).toEqual(expect.arrayContaining([...request.search.keys()]))
    expect(request.search.get('page') ?? '0').toBe('0')
    expect(request.authorization).toBe(`Bearer ${keycloak.accessToken}`)
  }
})

test('succes: fiecare curs din răspuns apare cu datele lui și cu link spre formular', async ({ page }) => {
  // Arrange
  await start(page, teacher, () => ok(pageOf([algebra, geometry])))

  // Act
  await openFromMenu(page)

  // Assert
  const cards = page.getByTestId('course-card')
  await expect(cards).toHaveCount(2)
  await expect(cards.nth(0)).toContainText('Algebră')
  await expect(cards.nth(0)).toContainText('Bazele algebrei')
  await expect(cards.nth(0).getByTestId('available-seats')).toContainText('13')
  await expect(cards.nth(0).getByTestId('edit-course')).toHaveAttribute('href', '/courses/7/edit')
  await expect(cards.nth(1)).toContainText('Geometrie')
  await expect(cards.nth(1).getByTestId('edit-course')).toHaveAttribute('href', '/courses/9/edit')
  await expect(page.getByTestId('catalog-empty')).toHaveCount(0)
  await expect(page.getByTestId('catalog-error')).toHaveCount(0)
})

test('navigarea spre editare: formularul cursului ales, fără câmpul de profesor', async ({ page }) => {
  // Arrange
  const { courses } = await start(page, teacher, () => ok(pageOf([algebra, geometry])))
  await openFromMenu(page)

  // Act
  await page.getByTestId('course-card').filter({ hasText: 'Geometrie' }).getByTestId('edit-course').click()

  // Assert
  await expect(page).toHaveURL(`${HOME}courses/9/edit`)
  await expect(page.getByTestId('course-title')).toHaveValue('Geometrie')
  await expect(page.getByTestId('course-description')).toHaveValue('Figuri și corpuri')
  await expect(page.getByTestId('course-price')).toHaveValue('149.5')
  await expect(page.getByTestId('course-capacity')).toHaveValue('12')
  await expect(page.getByTestId('course-teacher')).toHaveCount(0)
  expect(courses.of('GET').map((call) => call.path)).toContain('/api/courses/9')
  expect(courses.of('GET').map((call) => call.path)).not.toContain('/api/courses/7')
})

test('încărcare: schelet cât GET-ul nu a răspuns, apoi lista', async ({ page }) => {
  // Arrange
  let release: () => void = () => {}
  const gate = new Promise<void>((resolve) => {
    release = resolve
  })
  await start(page, teacher, async () => {
    await gate
    return ok(pageOf([algebra]))
  })

  // Act
  await openFromMenu(page)

  // Assert
  await expect(page.getByTestId('catalog-loading')).toBeVisible()
  await expect(page.getByTestId('course-card')).toHaveCount(0)
  await expect(page.getByTestId('catalog-empty')).toHaveCount(0)
  release()
  await expect(page.getByTestId('course-card')).toContainText('Algebră')
  await expect(page.getByTestId('catalog-loading')).toHaveCount(0)
})

test('listă goală (profesor fără fișă): mesaj de listă goală, fără eroare și fără carduri', async ({ page }) => {
  // Arrange
  await start(page, teacher, () => ok(pageOf([], 0, 0, 0)))

  // Act
  await openFromMenu(page)

  // Assert
  await expect(page.getByTestId('catalog-empty')).toBeVisible()
  await expect(page.getByTestId('catalog-empty')).not.toBeEmpty()
  await expect(page.getByTestId('course-card')).toHaveCount(0)
  await expect(page.getByTestId('catalog-error')).toHaveCount(0)
  await expect(page.getByTestId('catalog-loading')).toHaveCount(0)
})

test('paginare: pagina următoare și cea anterioară cer indexul corect', async ({ page }) => {
  // Arrange
  const { teaching } = await start(page, teacher, (params) =>
    params.get('page') === '1' ? ok(pageOf([geometry], 1, 2, 13)) : ok(pageOf([algebra], 0, 2, 13)),
  )
  await openFromMenu(page)
  await expect(page.getByTestId('course-card')).toContainText('Algebră')
  await expect(page.getByRole('button', { name: 'Înapoi' })).toBeDisabled()

  // Act
  await page.getByRole('button', { name: 'Înainte' }).click()

  // Assert
  await expect(page.getByTestId('course-card')).toContainText('Geometrie')
  await expect(page.getByTestId('page-info')).toContainText('2 din 2')
  await expect(page.getByRole('button', { name: 'Înainte' })).toBeDisabled()
  expect(teaching.at(-1)?.search.get('page')).toBe('1')
  expect(teaching.at(-1)?.search.has('teacherId')).toBe(false)

  // Act
  await page.getByRole('button', { name: 'Înapoi' }).click()

  // Assert
  await expect(page.getByTestId('course-card')).toContainText('Algebră')
  await expect(page.getByTestId('page-info')).toContainText('1 din 2')
  expect(teaching.at(-1)?.search.get('page')).toBe('0')
})

for (const failure of [
  problem(400, 'Bad Request', 'Validation failed', { page: 'must be greater than or equal to 0' }),
  problem(403, 'Forbidden', 'Access denied'),
  problem(500, 'Internal Server Error', 'Unexpected server error'),
]) {
  test(`eroare ${failure.status}: mesajul serverului, apoi „Încearcă din nou” reușește`, async ({ page }) => {
    // Arrange
    let failing = true
    const { teaching } = await start(page, teacher, () => (failing ? failure : ok(pageOf([algebra]))))
    await openFromMenu(page)
    await expect(page.getByTestId('catalog-error').getByRole('alert')).toHaveText(failure.body.detail)
    await expect(heading(page)).toBeVisible()
    await expect(page.getByTestId('course-card')).toHaveCount(0)
    await expect(page.getByTestId('catalog-empty')).toHaveCount(0)
    await expect(page).toHaveURL(SCREEN)
    const callsBefore = teaching.length
    failing = false

    // Act
    await page.getByRole('button', { name: 'Încearcă din nou' }).click()

    // Assert
    await expect(page.getByTestId('course-card')).toContainText('Algebră')
    await expect(page.getByTestId('catalog-error')).toHaveCount(0)
    expect(teaching).toHaveLength(callsBefore + 1)
  })
}

test('401: pornește redirectul spre login, nu pagină albă', async ({ page }) => {
  // Arrange
  const { teaching, keycloak } = await start(page, teacher, () => problem(401, 'Unauthorized', 'Token expired'))
  const navigationsBefore = keycloak.authNavigations.length

  // Act
  await openFromMenu(page)

  // Assert
  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(keycloak.authNavigations.length).toBeGreaterThan(navigationsBefore)
  expect(new URL(keycloak.authNavigations.at(-1) as string).searchParams.get('redirect_uri')).toBe(SCREEN)
  expect(teaching).toHaveLength(1)
})
