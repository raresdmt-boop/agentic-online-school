import { expect, test, type Page } from '@playwright/test'
import { admin, makeCourse, mockApi, mockCatalog, mockConfig, mockCourses, pageOf, student, teacher, teachers } from './mock-api.ts'
import type { CourseHandlers } from './mock-api.ts'
import { KEYCLOAK_AUTH_URL } from './mock-api.ts'
import { mockKeycloak } from './mock-keycloak.ts'

type User = typeof student

const HOME = 'http://localhost:5176/'
const problem = (status: number, title: string, detail: string, errors?: Record<string, string>) => ({
  status,
  body: { status, title, detail, ...(errors ? { errors } : {}) },
})
const course7 = makeCourse(7, { title: 'Algebră', description: 'Bazele algebrei', price: 250, capacity: 10, teacher: teachers[1] })

async function start(page: Page, user: User | null, handlers: CourseHandlers = {}) {
  await mockConfig(page)
  await mockApi(page, user ?? student)
  await mockKeycloak(page)
  await mockCatalog(page, { courses: () => ({ status: 200, body: pageOf([course7]) }) })
  const courses = await mockCourses(page, handlers)
  await page.goto('/')
  if (user) {
    await page.getByRole('button', { name: 'Autentificare' }).click()
    await page.getByRole('button', { name: 'Sign In' }).click()
    await expect(page.getByTestId('user-name')).toHaveText(user.fullName)
  } else {
    await expect(page.getByRole('button', { name: 'Autentificare' })).toBeVisible()
  }
  return courses
}

async function fillValid(page: Page, title = 'Geometrie') {
  await page.getByTestId('course-title').fill(title)
  await page.getByTestId('course-description').fill('Figuri și corpuri')
  await page.getByTestId('course-price').fill('149.5')
  await page.getByTestId('course-capacity').fill('12')
  await page.getByTestId('course-teacher').selectOption({ label: 'Vlad Pop' })
}

const expectedBody = { title: 'Geometrie', description: 'Figuri și corpuri', price: 149.5, capacity: 12, teacherId: 2 }

for (const [label, user, visible] of [
  ['vizitatorul', null, false],
  ['STUDENT', student, false],
  ['TEACHER', teacher, false],
  ['ADMIN', admin, true],
] as const) {
  test(`meniul: ${label} ${visible ? 'vede' : 'nu vede'} „Curs nou”`, async ({ page }) => {
    await start(page, user)

    await expect(page.getByTestId('nav-new-course')).toHaveCount(visible ? 1 : 0)
    await expect(page.getByRole('link', { name: 'Curs nou' })).toHaveCount(visible ? 1 : 0)
    await expect(page.getByTestId('edit-course')).toHaveCount(visible ? 1 : 0)
  })
}

for (const [label, user] of [
  ['vizitatorul', null],
  ['STUDENT', student],
  ['TEACHER', teacher],
] as const) {
  test(`ruta /courses/new: ${label} este redirecționat la /`, async ({ page }) => {
    const courses = await start(page, user)

    await page.goto('/courses/new')

    await expect(page).toHaveURL(HOME)
    await expect(page.getByTestId('course-form')).toHaveCount(0)
    expect(courses.calls).toHaveLength(0)
  })
}

for (const [label, user] of [
  ['vizitatorul', null],
  ['STUDENT', student],
] as const) {
  test(`ruta /courses/7/edit: ${label} este redirecționat la /`, async ({ page }) => {
    const courses = await start(page, user)

    await page.goto('/courses/7/edit')

    await expect(page).toHaveURL(HOME)
    await expect(page.getByTestId('course-form')).toHaveCount(0)
    expect(courses.calls).toHaveLength(0)
  })
}

test('ruta /courses/7/edit: TEACHER intră', async ({ page }) => {
  await start(page, teacher)
  await page.goto('/courses/7/edit')
  await expect(page.getByTestId('course-form')).toBeVisible()
  await expect(page).toHaveURL(`${HOME}courses/7/edit`)
})

test('ADMIN intră pe /courses/new', async ({ page }) => {
  await start(page, admin)
  await page.goto('/courses/new')
  await expect(page.getByTestId('course-form')).toBeVisible()
  await expect(page).toHaveURL(`${HOME}courses/new`)
})

test('ADMIN creează un curs: corpul CourseRequest, profesor din select, înapoi la catalog', async ({ page }) => {
  const courses = await start(page, admin)

  await page.getByTestId('nav-new-course').click()
  await expect(page.getByTestId('course-teacher').locator('option')).toHaveCount(3)
  await fillValid(page)
  await page.getByTestId('course-save').click()

  await expect(page).toHaveURL(HOME)
  await expect(page.getByTestId('course-card')).toHaveCount(1)
  expect(courses.of('POST')).toHaveLength(1)
  expect(courses.of('POST')[0].path).toBe('/api/courses')
  expect(courses.of('POST')[0].body).toEqual(expectedBody)
  expect(courses.of('POST')[0].authorization).toMatch(/^Bearer .+/)
})

test('ADMIN editează orice curs: precompletare, PUT cu corpul corect, înapoi la catalog', async ({ page }) => {
  const courses = await start(page, admin, { get: (id) => ({ status: 200, body: { ...course7, id } }) })

  await page.getByTestId('edit-course').click()

  await expect(page).toHaveURL(`${HOME}courses/7/edit`)
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  await expect(page.getByTestId('course-description')).toHaveValue('Bazele algebrei')
  await expect(page.getByTestId('course-price')).toHaveValue('250')
  await expect(page.getByTestId('course-capacity')).toHaveValue('10')
  await expect(page.getByTestId('course-teacher')).toHaveValue('2')

  await page.getByTestId('course-title').fill('Algebră avansată')
  await page.getByTestId('course-teacher').selectOption({ label: 'Ioana Marin' })
  await page.getByTestId('course-save').click()

  await expect(page).toHaveURL(HOME)
  expect(courses.of('GET').map((call) => call.path)).toContain('/api/courses/7')
  expect(courses.of('PUT')).toHaveLength(1)
  expect(courses.of('PUT')[0].path).toBe('/api/courses/7')
  expect(courses.of('PUT')[0].body).toEqual({
    title: 'Algebră avansată',
    description: 'Bazele algebrei',
    price: 250,
    capacity: 10,
    teacherId: 1,
  })
})

test('TEACHER editează propriul curs: fără câmpul de profesor, PUT trimite teacherId-ul cursului', async ({ page }) => {
  const courses = await start(page, teacher, {
    get: (id) => ({ status: 200, body: { ...course7, id, teacher: teachers[0] } }),
  })

  await page.goto('/courses/7/edit')
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  await expect(page.getByTestId('course-teacher')).toHaveCount(0)
  await page.getByTestId('course-capacity').fill('15')
  await page.getByTestId('course-save').click()

  await expect(page).toHaveURL(HOME)
  expect(courses.of('PUT')).toHaveLength(1)
  expect(courses.of('PUT')[0].body).toEqual({
    title: 'Algebră',
    description: 'Bazele algebrei',
    price: 250,
    capacity: 15,
    teacherId: 1,
  })
})

test('409 la titlu duplicat: detail-ul serverului în formular, datele rămân, salvarea se reactivează', async ({ page }) => {
  const detail = "Course with title 'Geometrie' already exists"
  const courses = await start(page, admin, { post: () => problem(409, 'Conflict', detail) })

  await page.getByTestId('nav-new-course').click()
  await fillValid(page)
  await page.getByTestId('course-save').click()

  await expect(page.getByTestId('course-save-error')).toContainText(detail)
  await expect(page.getByTestId('course-form')).toBeVisible()
  await expect(page).toHaveURL(`${HOME}courses/new`)
  await expect(page.getByTestId('course-title')).toHaveValue('Geometrie')
  await expect(page.getByTestId('course-description')).toHaveValue('Figuri și corpuri')
  await expect(page.getByTestId('course-price')).toHaveValue('149.5')
  await expect(page.getByTestId('course-capacity')).toHaveValue('12')
  await expect(page.getByTestId('course-teacher')).toHaveValue('2')
  await expect(page.getByTestId('course-save')).toBeEnabled()
  expect(courses.of('POST')).toHaveLength(1)
})

test('după un 409, corectarea titlului și o nouă salvare reușesc', async ({ page }) => {
  const courses = await start(page, admin, {
    post: (_body, call) =>
      call === 1
        ? problem(409, 'Conflict', "Course with title 'Geometrie' already exists")
        : { status: 201, body: makeCourse(101) },
  })

  await page.getByTestId('nav-new-course').click()
  await fillValid(page)
  await page.getByTestId('course-save').click()
  await expect(page.getByTestId('course-save-error')).toBeVisible()
  await page.getByTestId('course-title').fill('Geometrie 2')
  await page.getByTestId('course-save').click()

  await expect(page).toHaveURL(HOME)
  expect(courses.of('POST')).toHaveLength(2)
  expect((courses.of('POST')[1].body as { title: string }).title).toBe('Geometrie 2')
})

test('409 și la editare: mesajul serverului apare în formular', async ({ page }) => {
  const detail = "Course with title 'Algebră' already exists"
  await start(page, admin, { get: (id) => ({ status: 200, body: { ...course7, id } }), put: () => problem(409, 'Conflict', detail) })

  await page.getByTestId('edit-course').click()
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  await page.getByTestId('course-save').click()

  await expect(page.getByTestId('course-save-error')).toContainText(detail)
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  await expect(page.getByTestId('course-save')).toBeEnabled()
})

test('403 la PUT (TEACHER pe curs străin): mesajul serverului în formular', async ({ page }) => {
  const detail = 'Access denied'
  const courses = await start(page, teacher, { get: (id) => ({ status: 200, body: { ...course7, id } }), put: () => problem(403, 'Forbidden', detail) })

  await page.goto('/courses/7/edit')
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  await page.getByTestId('course-save').click()

  await expect(page.getByTestId('course-save-error')).toContainText(detail)
  await expect(page.getByTestId('course-form')).toBeVisible()
  await expect(page.getByTestId('course-save')).toBeEnabled()
  expect(courses.of('PUT')).toHaveLength(1)
})

test('400 cu errors: erorile pe câmpuri apar în formular', async ({ page }) => {
  await start(page, admin, {
    post: () => problem(400, 'Bad Request', 'Validation failed', { title: 'must not be blank', capacity: 'must be at least 1' }),
  })

  await page.getByTestId('nav-new-course').click()
  await fillValid(page)
  await page.getByTestId('course-save').click()

  const alert = page.getByTestId('course-save-error')
  await expect(alert).toContainText('Validation failed')
  await expect(alert).toContainText('title: must not be blank')
  await expect(alert).toContainText('capacity: must be at least 1')
  await expect(page.getByTestId('course-save')).toBeEnabled()
})

test('404 la GET curs: mesajul serverului, fără formular', async ({ page }) => {
  await start(page, admin, { get: () => problem(404, 'Not Found', 'Course 99 not found') })

  await page.goto('/courses/99/edit')

  await expect(page.getByTestId('catalog-error')).toContainText('Course 99 not found')
  await expect(page.getByTestId('course-form')).toHaveCount(0)
})

test('starea de încărcare la editare: schelet, apoi formularul precompletat', async ({ page }) => {
  let release: () => void = () => {}
  const gate = new Promise<void>((resolve) => {
    release = resolve
  })
  await start(page, admin, {
    get: async (id) => {
      await gate
      return { status: 200, body: { ...course7, id } }
    },
  })

  await page.goto('/courses/7/edit')

  await expect(page.getByTestId('course-form-loading')).toBeVisible()
  await expect(page.getByTestId('course-form')).toHaveCount(0)
  release()
  await expect(page.getByTestId('course-form')).toBeVisible()
  await expect(page.getByTestId('course-form-loading')).toHaveCount(0)
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
})

test('eroare de citire la editare: „Reîncearcă” reia cererea și afișează formularul', async ({ page }) => {
  const courses = await start(page, admin, {
    get: (id, call) =>
      call === 1 ? problem(500, 'Internal Server Error', 'Unexpected server error') : { status: 200, body: { ...course7, id } },
  })

  await page.goto('/courses/7/edit')
  await expect(page.getByTestId('catalog-error')).toContainText('Unexpected server error')
  await page.getByRole('button', { name: 'Reîncearcă' }).click()

  await expect(page.getByTestId('course-form')).toBeVisible()
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  expect(courses.of('GET').length).toBeGreaterThanOrEqual(2)
})

test('butonul de salvare este dezactivat cât timp cererea este în curs', async ({ page }) => {
  let release: () => void = () => {}
  const gate = new Promise<void>((resolve) => {
    release = resolve
  })
  const courses = await start(page, admin, {
    post: async () => {
      await gate
      return { status: 201, body: makeCourse(100) }
    },
  })

  await page.getByTestId('nav-new-course').click()
  await fillValid(page)
  await page.getByTestId('course-save').click()

  await expect(page.getByTestId('course-save')).toBeDisabled()
  await expect.poll(() => courses.of('POST').length).toBe(1)
  release()
  await expect(page).toHaveURL(HOME)
  expect(courses.of('POST')).toHaveLength(1)
})

test('validarea de client: formularul gol nu trimite cererea și marchează câmpurile', async ({ page }) => {
  const courses = await start(page, admin)

  await page.getByTestId('nav-new-course').click()
  await page.getByTestId('course-save').click()

  await expect(page.getByTestId('course-title')).toHaveAttribute('aria-invalid', 'true')
  await expect(page.getByTestId('course-price')).toHaveAttribute('aria-invalid', 'true')
  await expect(page.getByTestId('course-capacity')).toHaveAttribute('aria-invalid', 'true')
  await expect(page.getByTestId('course-teacher')).toHaveAttribute('aria-invalid', 'true')
  await expect(page).toHaveURL(`${HOME}courses/new`)
  expect(courses.of('POST')).toHaveLength(0)
})

test('validarea de client: titlu gol, titlu de peste 120 de caractere, capacitate 0 și preț negativ nu trimit cererea', async ({ page }) => {
  const courses = await start(page, admin)

  await page.getByTestId('nav-new-course').click()
  await fillValid(page, '   ')
  await page.getByTestId('course-save').click()
  await expect(page.getByTestId('course-title')).toHaveAttribute('aria-invalid', 'true')

  await page.getByTestId('course-title').fill('x'.repeat(121))
  await page.getByTestId('course-save').click()
  await expect(page.getByTestId('course-title')).toHaveAttribute('aria-invalid', 'true')

  await page.getByTestId('course-title').fill('Valid')
  await page.getByTestId('course-capacity').fill('0')
  await page.getByTestId('course-price').fill('-1')
  await page.getByTestId('course-save').click()
  await expect(page.getByTestId('course-capacity')).toHaveAttribute('aria-invalid', 'true')
  await expect(page.getByTestId('course-price')).toHaveAttribute('aria-invalid', 'true')
  await expect(page.getByTestId('course-title')).toHaveAttribute('aria-invalid', 'false')
  expect(courses.of('POST')).toHaveLength(0)
})

async function startWatching(page: Page, user: User, handlers: CourseHandlers, teachersHandler?: () => Promise<{ status: number; body: unknown }> | { status: number; body: unknown }) {
  await mockConfig(page)
  await mockApi(page, user)
  const keycloak = await mockKeycloak(page)
  await mockCatalog(page, { courses: () => ({ status: 200, body: pageOf([course7]) }), teachers: teachersHandler })
  const courses = await mockCourses(page, handlers)
  await page.goto('/')
  await page.getByRole('button', { name: 'Autentificare' }).click()
  await page.getByRole('button', { name: 'Sign In' }).click()
  await expect(page.getByTestId('user-name')).toHaveText(user.fullName)
  const navigationsBefore = keycloak.authNavigations.length
  return { courses, keycloak, navigationsBefore }
}

const AUTH_URL = new RegExp(`^${KEYCLOAK_AUTH_URL}\\?`)

test('401 la salvare (creare): pornește redirectul spre login, nu pagină albă', async ({ page }) => {
  const { courses, keycloak, navigationsBefore } = await startWatching(page, admin, {
    post: () => problem(401, 'Unauthorized', 'Token expired'),
  })

  await page.getByTestId('nav-new-course').click()
  await fillValid(page)
  await page.getByTestId('course-save').click()

  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(keycloak.authNavigations.length).toBeGreaterThan(navigationsBefore)
  expect(courses.of('POST')).toHaveLength(1)
})

test('401 la salvare (editare): pornește redirectul spre login', async ({ page }) => {
  const { courses } = await startWatching(page, admin, {
    get: (id) => ({ status: 200, body: { ...course7, id } }),
    put: () => problem(401, 'Unauthorized', 'Token expired'),
  })

  await page.getByTestId('edit-course').click()
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  await page.getByTestId('course-save').click()

  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(courses.of('PUT')).toHaveLength(1)
})

test('401 la citirea cursului: pornește redirectul spre login', async ({ page }) => {
  const { keycloak, navigationsBefore } = await startWatching(page, admin, {
    get: () => problem(401, 'Unauthorized', 'Token expired'),
  })

  await page.goto('/courses/7/edit')

  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(keycloak.authNavigations.length).toBeGreaterThan(navigationsBefore)
})

test('401 la citirea profesorilor: pornește redirectul spre login', async ({ page }) => {
  const { keycloak, navigationsBefore } = await startWatching(
    page,
    admin,
    {},
    () => problem(401, 'Unauthorized', 'Token expired'),
  )

  await page.getByTestId('nav-new-course').click()

  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(keycloak.authNavigations.length).toBeGreaterThan(navigationsBefore)
})

test('404 la creare (profesor inexistent): mesajul serverului în formular, datele rămân', async ({ page }) => {
  const detail = 'Teacher 2 not found'
  const courses = await start(page, admin, { post: () => problem(404, 'Not Found', detail) })

  await page.getByTestId('nav-new-course').click()
  await fillValid(page)
  await page.getByTestId('course-save').click()

  await expect(page.getByTestId('course-save-error')).toContainText(detail)
  await expect(page).toHaveURL(`${HOME}courses/new`)
  await expect(page.getByTestId('course-title')).toHaveValue('Geometrie')
  await expect(page.getByTestId('course-save')).toBeEnabled()
  expect(courses.of('POST')).toHaveLength(1)
})

test('404 la editare (curs sau profesor inexistent): mesajul serverului în formular', async ({ page }) => {
  const detail = 'Course 7 not found'
  const courses = await start(page, admin, {
    get: (id) => ({ status: 200, body: { ...course7, id } }),
    put: () => problem(404, 'Not Found', detail),
  })

  await page.getByTestId('edit-course').click()
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  await page.getByTestId('course-save').click()

  await expect(page.getByTestId('course-save-error')).toContainText(detail)
  await expect(page).toHaveURL(`${HOME}courses/7/edit`)
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  await expect(page.getByTestId('course-save')).toBeEnabled()
  expect(courses.of('PUT')).toHaveLength(1)
})

test('403 la teacherId schimbat de TEACHER: mesajul serverului în formular', async ({ page }) => {
  const detail = 'Teachers cannot change the teacher of a course'
  const courses = await start(page, teacher, {
    get: (id) => ({ status: 200, body: { ...course7, id, teacher: teachers[0] } }),
    put: () => problem(403, 'Forbidden', detail),
  })

  await page.goto('/courses/7/edit')
  await expect(page.getByTestId('course-title')).toHaveValue('Algebră')
  await page.getByTestId('course-save').click()

  await expect(page.getByTestId('course-save-error')).toContainText(detail)
  await expect(page.getByTestId('course-form')).toBeVisible()
  await expect(page.getByTestId('course-save')).toBeEnabled()
  expect(courses.of('PUT')).toHaveLength(1)
})

test('ADMIN: indicatorul de încărcare a profesorilor apare cât GET /api/teachers nu a răspuns și dispare după', async ({ page }) => {
  let release: () => void = () => {}
  const gate = new Promise<void>((resolve) => {
    release = resolve
  })
  await startWatching(page, admin, {}, async () => {
    await gate
    return { status: 200, body: teachers }
  })

  await page.getByTestId('nav-new-course').click()

  await expect(page.getByTestId('course-teachers-loading')).toBeVisible()
  release()
  await expect(page.getByTestId('course-teachers-loading')).toHaveCount(0)
  await expect(page.getByTestId('course-teacher').locator('option')).toHaveCount(3)
})
