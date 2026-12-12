import { expect, test, type Page } from '@playwright/test'
import {
  admin,
  KEYCLOAK_AUTH_URL,
  makeCourse,
  makeEnrollment,
  mockApi,
  mockCatalog,
  mockConfig,
  mockCourses,
  mockEnrollments,
  pageOf,
  student,
  teacher,
} from './mock-api.ts'
import type { CourseResult, EnrollmentHandler } from './mock-api.ts'
import { mockKeycloak } from './mock-keycloak.ts'

type User = typeof student

const HOME = 'http://localhost:5176/'
const SCREEN = `${HOME}courses/7`
const AUTH_URL = new RegExp(`^${KEYCLOAK_AUTH_URL}\\?`)
const TITLE = 'Algebră'

const algebra = (availableSeats: number) =>
  makeCourse(7, { title: TITLE, description: 'Bazele algebrei', price: 250, capacity: 15, availableSeats })

const ok = (body: unknown): CourseResult => ({ status: 200, body })
const created = (): CourseResult => ({ status: 201, body: makeEnrollment(7, TITLE, 250) })
const problem = (status: number, title: string, detail: string, errors?: Record<string, string>): CourseResult => ({
  status,
  body: { status, title, detail, ...(errors ? { errors } : {}) },
})

function gate() {
  let open: () => void = () => {}
  const wait = new Promise<void>((resolve) => {
    open = resolve
  })
  return { wait, open }
}

interface Setup {
  get?: () => Promise<CourseResult> | CourseResult
  post?: EnrollmentHandler
}

async function start(page: Page, user: User | null, setup: Setup = {}) {
  await mockConfig(page)
  await mockApi(page, user ?? student)
  const keycloak = await mockKeycloak(page)
  await mockCatalog(page, { courses: () => ok(pageOf([algebra(5)])) })
  const courses = await mockCourses(page, { get: setup.get ?? (() => ok(algebra(5))) })
  const enrollments = await mockEnrollments(page, setup.post ?? created)
  await page.goto('/')
  if (user) {
    await page.getByRole('button', { name: 'Autentificare' }).click()
    await page.getByRole('button', { name: 'Sign In' }).click()
    await expect(page.getByTestId('user-name')).toHaveText(user.fullName)
  } else {
    await expect(page.getByRole('button', { name: 'Autentificare' })).toBeVisible()
  }
  return { courses, enrollments, keycloak }
}

const openCourse = (page: Page) => page.getByTestId('course-link').click()
const details = (page: Page) => page.getByTestId('course-details')
const seats = (page: Page) => page.getByTestId('available-seats')
const enrollButton = (page: Page) => page.getByTestId('enroll')
const enrollError = (page: Page) => page.getByTestId('enroll-error')
const enrollSuccess = (page: Page) => page.getByTestId('enroll-success')

async function expectCourse(page: Page) {
  await expect(page.getByRole('heading', { level: 1, name: TITLE })).toBeVisible()
  await expect(details(page)).toContainText('Ioana Marin')
  await expect(details(page)).toContainText('Bazele algebrei')
  await expect(details(page)).toContainText('250')
}

test('navigare: din catalog la pagina cursului și înapoi', async ({ page }) => {
  // Arrange
  const { courses } = await start(page, null)
  await expect(page.getByTestId('course-link')).toHaveAttribute('href', '/courses/7')

  // Act
  await openCourse(page)

  // Assert
  await expect(page).toHaveURL(SCREEN)
  await expectCourse(page)
  await expect(seats(page)).toHaveText('Locuri libere: 5 din 15')
  expect(courses.of('GET').map((call) => call.path)).toContain('/api/courses/7')

  // Act
  await page.getByTestId('back-to-catalog').click()

  // Assert
  await expect(page).toHaveURL(HOME)
  await expect(page.getByTestId('course-card')).toHaveCount(1)
  await expect(details(page)).toHaveCount(0)
})

test('vizitator: intră direct pe adresă, vede cursul fără token și fără buton', async ({ page }) => {
  // Arrange
  const { courses, enrollments } = await start(page, null)

  // Act
  await page.goto('/courses/7')

  // Assert
  await expect(page).toHaveURL(SCREEN)
  await expectCourse(page)
  await expect(enrollButton(page)).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'Înscrie-te' })).toHaveCount(0)
  expect(courses.of('GET').length).toBeGreaterThan(0)
  for (const call of courses.of('GET')) {
    expect(call.authorization).toBeUndefined()
  }
  expect(enrollments).toHaveLength(0)
})

for (const [label, user] of [
  ['TEACHER', teacher],
  ['ADMIN', admin],
] as const) {
  test(`roluri: ${label} vede cursul, dar nu „Înscrie-te”, și nu se trimite POST`, async ({ page }) => {
    // Arrange
    const { enrollments } = await start(page, user)

    // Act
    await openCourse(page)

    // Assert
    await expectCourse(page)
    await expect(seats(page)).toHaveText('Locuri libere: 5 din 15')
    await expect(enrollButton(page)).toHaveCount(0)
    await expect(page.getByRole('button', { name: 'Înscrie-te' })).toHaveCount(0)
    expect(enrollments).toHaveLength(0)
  })
}

test('roluri: STUDENT vede „Înscrie-te” activ, iar deschiderea paginii nu trimite POST', async ({ page }) => {
  // Arrange
  const { enrollments } = await start(page, student)

  // Act
  await openCourse(page)

  // Assert
  await expectCourse(page)
  await expect(page.getByRole('button', { name: 'Înscrie-te' })).toBeEnabled()
  await expect(enrollSuccess(page)).toHaveCount(0)
  await expect(enrollError(page)).toHaveCount(0)
  expect(enrollments).toHaveLength(0)
})

test('înscriere reușită: POST {courseId} cu token, confirmare și locurile recitite de la API', async ({ page }) => {
  // Arrange
  let enrolled = false
  const { courses, enrollments, keycloak } = await start(page, student, {
    get: () => ok(algebra(enrolled ? 2 : 5)),
    post: () => {
      enrolled = true
      return created()
    },
  })
  await openCourse(page)
  await expect(seats(page)).toHaveText('Locuri libere: 5 din 15')
  const readsBefore = courses.of('GET').length

  // Act
  await enrollButton(page).click()

  // Assert
  await expect(enrollSuccess(page)).toContainText(TITLE)
  await expect(seats(page)).toHaveText('Locuri libere: 2 din 15')
  await expect(enrollError(page)).toHaveCount(0)
  await expect(page).toHaveURL(SCREEN)
  expect(enrollments).toEqual([
    {
      method: 'POST',
      path: '/api/enrollments',
      body: { courseId: 7 },
      authorization: `Bearer ${keycloak.accessToken}`,
    },
  ])
  expect(courses.of('GET').length).toBeGreaterThan(readsBefore)
})

test('ultimul loc: după înscriere locurile recitite sunt 0 și butonul devine dezactivat', async ({ page }) => {
  // Arrange
  let enrolled = false
  const { enrollments } = await start(page, student, {
    get: () => ok(algebra(enrolled ? 0 : 1)),
    post: () => {
      enrolled = true
      return created()
    },
  })
  await openCourse(page)

  // Act
  await enrollButton(page).click()

  // Assert
  await expect(enrollSuccess(page)).toContainText(TITLE)
  await expect(seats(page)).toHaveText('Locuri libere: 0 din 15')
  await expect(enrollButton(page)).toBeDisabled()
  expect(enrollments).toHaveLength(1)
})

test('curs plin: butonul este dezactivat și nu se trimite POST', async ({ page }) => {
  // Arrange
  const { enrollments } = await start(page, student, { get: () => ok(algebra(0)) })
  await openCourse(page)
  await expect(seats(page)).toHaveText('Locuri libere: 0 din 15')
  await expect(enrollButton(page)).toBeDisabled()

  // Act
  await enrollButton(page).click({ force: true })
  await enrollButton(page).dispatchEvent('click')

  // Assert
  await expect(enrollButton(page)).toBeDisabled()
  await expect(enrollSuccess(page)).toHaveCount(0)
  await expect(enrollError(page)).toHaveCount(0)
  expect(enrollments).toHaveLength(0)
})

for (const [label, detail, seatsAfter] of [
  ['curs plin', "Course 'Algebră' is full", 0],
  ['deja înscris', "Already enrolled in course 'Algebră'", 4],
] as const) {
  test(`409 ${label}: mesajul serverului în pagină și locurile recitite`, async ({ page }) => {
    // Arrange
    let refused = false
    const { enrollments } = await start(page, student, {
      get: () => ok(algebra(refused ? seatsAfter : 1)),
      post: () => {
        refused = true
        return problem(409, 'Conflict', detail)
      },
    })
    await openCourse(page)
    await expect(seats(page)).toHaveText('Locuri libere: 1 din 15')

    // Act
    await enrollButton(page).click()

    // Assert
    await expect(enrollError(page)).toContainText(detail)
    await expect(seats(page)).toHaveText(`Locuri libere: ${seatsAfter} din 15`)
    await expectCourse(page)
    await expect(enrollButton(page)).toBeEnabled({ enabled: seatsAfter > 0 })
    await expect(enrollSuccess(page)).toHaveCount(0)
    await expect(page).toHaveURL(SCREEN)
    expect(enrollments).toHaveLength(1)
  })
}

for (const failure of [
  problem(400, 'Bad Request', 'Validation failed', { courseId: 'must not be null' }),
  problem(403, 'Forbidden', 'Access denied'),
  problem(500, 'Internal Server Error', 'Unexpected server error'),
]) {
  const { detail } = failure.body as { detail: string }

  test(`POST ${failure.status}: detail în pagină, cursul rămâne și butonul redevine activ`, async ({ page }) => {
    // Arrange
    const { enrollments } = await start(page, student, { post: () => failure })
    await openCourse(page)

    // Act
    await enrollButton(page).click()

    // Assert
    await expect(enrollError(page)).toContainText(detail)
    await expectCourse(page)
    await expect(seats(page)).toHaveText('Locuri libere: 5 din 15')
    await expect(enrollButton(page)).toBeEnabled()
    await expect(enrollSuccess(page)).toHaveCount(0)
    await expect(page).toHaveURL(SCREEN)
    expect(enrollments).toHaveLength(1)
  })
}

test('POST 404: detail în pagină, fără pagină albă și fără buton', async ({ page }) => {
  // Arrange
  let deleted = false
  const notFound = problem(404, 'Not Found', 'Course 7 not found')
  const { enrollments } = await start(page, student, {
    get: () => (deleted ? notFound : ok(algebra(5))),
    post: () => {
      deleted = true
      return notFound
    },
  })
  await openCourse(page)

  // Act
  await enrollButton(page).click()

  // Assert
  await expect(enrollError(page)).toContainText('Course 7 not found')
  await expect(enrollButton(page)).toHaveCount(0)
  await expect(page.getByTestId('back-to-catalog')).toBeVisible()
  await expect(enrollSuccess(page)).toHaveCount(0)
  expect(enrollments).toHaveLength(1)
})

test('o eroare urmată de o reușită: mesajul de eroare dispare', async ({ page }) => {
  // Arrange
  const { enrollments } = await start(page, student, {
    post: (_body, call) => (call === 1 ? problem(500, 'Internal Server Error', 'Unexpected server error') : created()),
  })
  await openCourse(page)
  await enrollButton(page).click()
  await expect(enrollError(page)).toContainText('Unexpected server error')

  // Act
  await enrollButton(page).click()

  // Assert
  await expect(enrollSuccess(page)).toContainText(TITLE)
  await expect(enrollError(page)).toHaveCount(0)
  expect(enrollments).toHaveLength(2)
})

test('POST 401: redirect spre login cu întoarcere pe pagina cursului', async ({ page }) => {
  // Arrange
  const { enrollments, keycloak } = await start(page, student, {
    post: () => problem(401, 'Unauthorized', 'Token expired'),
  })
  await openCourse(page)
  await expect(enrollButton(page)).toBeEnabled()
  const navigationsBefore = keycloak.authNavigations.length

  // Act
  await enrollButton(page).click()

  // Assert
  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(keycloak.authNavigations.length).toBeGreaterThan(navigationsBefore)
  expect(new URL(keycloak.authNavigations.at(-1) as string).searchParams.get('redirect_uri')).toBe(SCREEN)
  expect(enrollments).toHaveLength(1)
})

test('GET 401: redirect spre login cu întoarcere pe pagina cursului', async ({ page }) => {
  // Arrange
  const { enrollments, keycloak } = await start(page, student, {
    get: () => problem(401, 'Unauthorized', 'Token expired'),
  })
  const navigationsBefore = keycloak.authNavigations.length

  // Act
  await openCourse(page)

  // Assert
  await expect(page).toHaveURL(AUTH_URL)
  await expect(page.getByRole('heading', { name: 'Autentificare Keycloak' })).toBeVisible()
  expect(keycloak.authNavigations.length).toBeGreaterThan(navigationsBefore)
  expect(new URL(keycloak.authNavigations.at(-1) as string).searchParams.get('redirect_uri')).toBe(SCREEN)
  expect(enrollments).toHaveLength(0)
})

test('fără trimitere dublă: cât cererea e în curs butonul e dezactivat și pleacă un singur POST', async ({ page }) => {
  // Arrange
  const pending = gate()
  const { enrollments } = await start(page, student, {
    post: async () => {
      await pending.wait
      return created()
    },
  })
  await openCourse(page)
  await enrollButton(page).click()
  await expect(enrollButton(page)).toBeDisabled()

  // Act
  await enrollButton(page).click({ force: true })
  await enrollButton(page).dispatchEvent('click')

  // Assert
  await expect(enrollButton(page)).toBeDisabled()
  await expect(enrollSuccess(page)).toHaveCount(0)
  pending.open()
  await expect(enrollSuccess(page)).toContainText(TITLE)
  expect(enrollments).toHaveLength(1)
})

test('dublu clic pe „Înscrie-te”: un singur POST', async ({ page }) => {
  // Arrange
  const pending = gate()
  const { enrollments } = await start(page, student, {
    post: async () => {
      await pending.wait
      return created()
    },
  })
  await openCourse(page)

  // Act
  await enrollButton(page).dblclick()

  // Assert
  await expect(enrollButton(page)).toBeDisabled()
  pending.open()
  await expect(enrollSuccess(page)).toContainText(TITLE)
  expect(enrollments).toHaveLength(1)
})

test('încărcare: schelet cât GET-ul nu a răspuns, apoi cursul', async ({ page }) => {
  // Arrange
  const pending = gate()
  await start(page, student, {
    get: async () => {
      await pending.wait
      return ok(algebra(5))
    },
  })

  // Act
  await openCourse(page)

  // Assert
  await expect(page.getByTestId('course-page-loading')).toBeVisible()
  await expect(details(page)).toHaveCount(0)
  await expect(enrollButton(page)).toHaveCount(0)
  await expect(page.getByTestId('catalog-error')).toHaveCount(0)
  await expect(page.getByTestId('catalog-empty')).toHaveCount(0)
  pending.open()
  await expectCourse(page)
  await expect(page.getByTestId('course-page-loading')).toHaveCount(0)
})

test('GET 500: mesajul serverului, apoi „Încearcă din nou” reușește', async ({ page }) => {
  // Arrange
  let failing = true
  const { courses } = await start(page, student, {
    get: () => (failing ? problem(500, 'Internal Server Error', 'Unexpected server error') : ok(algebra(5))),
  })
  await openCourse(page)
  await expect(page.getByTestId('catalog-error')).toContainText('Unexpected server error')
  await expect(details(page)).toHaveCount(0)
  await expect(enrollButton(page)).toHaveCount(0)
  await expect(page.getByTestId('back-to-catalog')).toBeVisible()
  const readsBefore = courses.of('GET').length
  failing = false

  // Act
  await page.getByRole('button', { name: 'Încearcă din nou' }).click()

  // Assert
  await expectCourse(page)
  await expect(page.getByTestId('catalog-error')).toHaveCount(0)
  await expect(enrollButton(page)).toBeEnabled()
  expect(courses.of('GET').length).toBeGreaterThan(readsBefore)
})

test('GET 404: mesajul serverului, fără detalii și fără buton, cu întoarcere în catalog', async ({ page }) => {
  // Arrange
  const { enrollments } = await start(page, student, {
    get: () => problem(404, 'Not Found', 'Course 7 not found'),
  })

  // Act
  await openCourse(page)

  // Assert
  await expect(page.getByTestId('catalog-empty')).toContainText('Course 7 not found')
  await expect(details(page)).toHaveCount(0)
  await expect(enrollButton(page)).toHaveCount(0)
  await expect(page.getByTestId('course-page-loading')).toHaveCount(0)
  expect(enrollments).toHaveLength(0)
  await page.getByTestId('back-to-catalog').click()
  await expect(page).toHaveURL(HOME)
  await expect(page.getByTestId('course-card')).toHaveCount(1)
})
