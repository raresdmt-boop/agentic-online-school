import type { Course } from '@/features/catalog/types'

export interface CourseLookup {
  course: Course | null
  notFound: string | null
}
