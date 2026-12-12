import type { Course, PageResponse } from '@/features/catalog/types'
import { request } from '@/lib/api'

export function getTeachingCourses(page: number, signal?: AbortSignal) {
  return request<PageResponse<Course>>(`/api/teaching/courses?page=${page}`, { signal })
}
