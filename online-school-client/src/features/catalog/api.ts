import { request } from '@/lib/api'
import { buildCoursesQuery, type CourseSearch } from './query'
import type { Course, PageResponse, Teacher } from './types'

export function getCourses(search: CourseSearch, signal?: AbortSignal) {
  return request<PageResponse<Course>>(`/api/courses?${buildCoursesQuery(search)}`, { signal })
}

export function getTeachers(signal?: AbortSignal) {
  return request<Teacher[]>('/api/teachers', { signal })
}
