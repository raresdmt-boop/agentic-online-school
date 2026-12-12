import { PRICE_FORMAT } from '@/features/catalog/format'
import { EmptyBox, ReadError } from '@/features/catalog/parts'
import { CoursePageSkeleton } from './parts'
import type { CourseLookup } from './types'

interface CourseDetailsProps {
  loading: boolean
  error: string | null
  lookup: CourseLookup | null
  onRetry: () => void
}

export function CourseDetails({ loading, error, lookup, onRetry }: CourseDetailsProps) {
  if (loading) {
    return <CoursePageSkeleton />
  }
  if (error !== null) {
    return <ReadError message={error} onRetry={onRetry} retryLabel="Încearcă din nou" />
  }
  if (lookup === null || lookup.course === null) {
    return <EmptyBox>{lookup?.notFound ?? 'Cursul cerut nu există.'}</EmptyBox>
  }

  const { course } = lookup

  return (
    <article className="max-w-2xl space-y-3" data-testid="course-details">
      <h1 className="text-2xl font-semibold">{course.title}</h1>
      <p className="text-sm text-muted-foreground">{course.teacher.fullName}</p>
      {course.description && <p className="text-sm whitespace-pre-line">{course.description}</p>}
      <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
        <span className="font-medium">{PRICE_FORMAT.format(course.price)}</span>
        <span data-testid="available-seats">
          Locuri libere: {course.availableSeats} din {course.capacity}
        </span>
      </div>
    </article>
  )
}
