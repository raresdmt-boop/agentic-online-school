import type { PageResponse } from '@/features/catalog/types'
import type { Enrollment } from '@/features/coursePage/types'
import { getTeachingCourses } from '@/features/myCourses/api'
import { request } from '@/lib/api'
import type { TeachingEnrollmentSearch } from './types'

const COURSE_OPTIONS_PAGE_SIZE = 50

export function getTeachingEnrollments({ courseId, status, page }: TeachingEnrollmentSearch, signal?: AbortSignal) {
  const params = new URLSearchParams()
  if (courseId !== null) {
    params.set('courseId', String(courseId))
  }
  if (status !== null) {
    params.set('status', status)
  }
  params.set('page', String(page))
  return request<PageResponse<Enrollment>>(`/api/teaching/enrollments?${params}`, { signal })
}

export async function getAllTeachingCourses(signal?: AbortSignal) {
  const first = await getTeachingCourses(0, signal, COURSE_OPTIONS_PAGE_SIZE)
  const rest = await Promise.all(
    Array.from({ length: Math.max(first.totalPages - 1, 0) }, (_, index) =>
      getTeachingCourses(index + 1, signal, COURSE_OPTIONS_PAGE_SIZE),
    ),
  )
  return [first, ...rest].flatMap((page) => page.content)
}

export function completeTeachingEnrollment(id: number) {
  return request<Enrollment>(`/api/teaching/enrollments/${id}/complete`, { method: 'PATCH' })
}
