import type { Course, PageResponse } from '@/features/catalog/types'
import { request } from '@/lib/api'

export function getTeachingCourses(page: number, signal?: AbortSignal, size?: number) {
  const sizeParam = size === undefined ? '' : `&size=${size}`
  return request<PageResponse<Course>>(`/api/teaching/courses?page=${page}${sizeParam}`, { signal })
}
