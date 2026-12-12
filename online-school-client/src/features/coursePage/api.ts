import { request } from '@/lib/api'
import type { Enrollment } from './types'

export function enroll(courseId: number) {
  return request<Enrollment>('/api/enrollments', { method: 'POST', body: { courseId } })
}
