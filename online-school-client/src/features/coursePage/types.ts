import type { Course } from '@/features/catalog/types'
import type { SaveFailure } from '@/features/courseForm/types'

export interface Enrollment {
  id: number
  status: 'ACTIVE' | 'COMPLETED' | 'CANCELLED'
  pricePaid: number
  createdAt: string
  studentEmail: string
  studentName: string
  courseId: number
  courseTitle: string
}

export type EnrollOutcome = { ok: true; courseTitle: string } | { ok: false; failure: SaveFailure }

export interface CourseLookup {
  course: Course | null
  notFound: string | null
}
