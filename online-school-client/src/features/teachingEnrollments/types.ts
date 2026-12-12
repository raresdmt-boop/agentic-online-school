import type { SaveFailure } from '@/features/courseForm/types'
import type { Enrollment } from '@/features/coursePage/types'

export type EnrollmentStatus = Enrollment['status']

export interface TeachingEnrollmentSearch {
  courseId: number | null
  status: EnrollmentStatus | null
  page: number
}

export type CompleteOutcome =
  | { ok: true; studentName: string; courseTitle: string }
  | { ok: false; failure: SaveFailure }
