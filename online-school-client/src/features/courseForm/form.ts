import type { Course } from '@/features/catalog/types'
import type { CourseFormField, CourseFormValues, CourseRequest, SaveFailure } from './types'

export const TITLE_MAX = 120
export const DESCRIPTION_MAX = 2000

export const EMPTY_VALUES: CourseFormValues = {
  title: '',
  description: '',
  price: '',
  capacity: '',
  teacherId: '',
}

export type ParseResult =
  | { ok: true; request: CourseRequest }
  | { ok: false; errors: Partial<Record<CourseFormField, string>> }

export function valuesFromCourse(course: Course): CourseFormValues {
  return {
    title: course.title,
    description: course.description ?? '',
    price: String(course.price),
    capacity: String(course.capacity),
    teacherId: String(course.teacher.id),
  }
}

function parseNumber(text: string) {
  return text.trim() === '' ? Number.NaN : Number(text)
}

export function parseCourseForm(values: CourseFormValues): ParseResult {
  const errors: Partial<Record<CourseFormField, string>> = {}
  const price = parseNumber(values.price)
  const capacity = parseNumber(values.capacity)
  const teacherId = parseNumber(values.teacherId)

  if (values.title.trim() === '') {
    errors.title = 'Titlul este obligatoriu.'
  } else if (values.title.length > TITLE_MAX) {
    errors.title = `Titlul poate avea cel mult ${TITLE_MAX} de caractere.`
  }
  if (values.description.length > DESCRIPTION_MAX) {
    errors.description = `Descrierea poate avea cel mult ${DESCRIPTION_MAX} de caractere.`
  }
  if (!Number.isFinite(price) || price < 0) {
    errors.price = 'Prețul trebuie să fie un număr cel puțin 0.'
  }
  if (!Number.isInteger(capacity) || capacity < 1) {
    errors.capacity = 'Capacitatea trebuie să fie un număr întreg cel puțin 1.'
  }
  if (!Number.isInteger(teacherId)) {
    errors.teacherId = 'Alege profesorul.'
  }

  if (Object.keys(errors).length > 0) {
    return { ok: false, errors }
  }
  return {
    ok: true,
    request: { title: values.title, description: values.description, price, capacity, teacherId },
  }
}

const FAILURE_TITLES: Record<number, string> = {
  400: 'Date invalide',
  403: 'Acces interzis',
  404: 'Nu a fost găsit',
  409: 'Conflict',
}

export function describeFailure(status: number, detail: string, errors: Record<string, string>): SaveFailure {
  return {
    title: FAILURE_TITLES[status] ?? 'Eroare',
    message: detail,
    details: Object.entries(errors).map(([field, message]) => `${field}: ${message}`),
  }
}
