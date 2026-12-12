import { request } from '@/lib/api'
import type { Course } from '@/features/catalog/types'
import type { CourseRequest } from './types'

export function getCourse(id: number, signal?: AbortSignal) {
  return request<Course>(`/api/courses/${id}`, { signal })
}

export function createCourse(body: CourseRequest, signal?: AbortSignal) {
  return request<Course>('/api/courses', { method: 'POST', body, signal })
}

export function updateCourse(id: number, body: CourseRequest, signal?: AbortSignal) {
  return request<Course>(`/api/courses/${id}`, { method: 'PUT', body, signal })
}
