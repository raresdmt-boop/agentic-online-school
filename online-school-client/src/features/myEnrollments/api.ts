import type { Enrollment } from '@/features/coursePage/types'
import { request } from '@/lib/api'

export function getMyEnrollments(signal?: AbortSignal) {
  return request<Enrollment[]>('/api/enrollments', { signal })
}

export function cancelEnrollment(id: number) {
  return request<Enrollment>(`/api/enrollments/${id}/cancel`, { method: 'PATCH' })
}
