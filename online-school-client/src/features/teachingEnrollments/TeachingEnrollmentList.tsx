import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { CatalogSkeleton, EmptyBox, Pagination, ReadError } from '@/features/catalog/parts'
import type { PageResponse } from '@/features/catalog/types'
import type { Enrollment } from '@/features/coursePage/types'

interface TeachingEnrollmentListProps {
  loading: boolean
  error: string | null
  page: PageResponse<Enrollment> | null
  canComplete: boolean
  busy: boolean
  onRetry: () => void
  onPageChange: (page: number) => void
  onComplete: (enrollment: Enrollment) => void
}

const EMPTY_MESSAGE = 'Nu există înscrieri pentru criteriile alese.'

export function TeachingEnrollmentList({
  loading,
  error,
  page,
  canComplete,
  busy,
  onRetry,
  onPageChange,
  onComplete,
}: TeachingEnrollmentListProps) {
  if (loading) {
    return <CatalogSkeleton />
  }
  if (error !== null) {
    return <ReadError message={error} onRetry={onRetry} retryLabel="Încearcă din nou" />
  }
  if (page === null) {
    return <EmptyBox>{EMPTY_MESSAGE}</EmptyBox>
  }

  return (
    <div className="space-y-4">
      {page.content.length === 0 && <EmptyBox>{EMPTY_MESSAGE}</EmptyBox>}
      {page.content.length > 0 && (
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3" data-testid="teaching-enrollment-list">
          {page.content.map((enrollment) => (
            <li
              key={enrollment.id}
              className="flex flex-col gap-2 rounded-lg border border-border p-4"
              data-testid="teaching-enrollment-card"
            >
              <h2 className="text-base font-semibold">{enrollment.studentName}</h2>
              <p className="text-sm break-all text-muted-foreground">{enrollment.studentEmail}</p>
              <p className="text-sm">
                <Link to={`/courses/${enrollment.courseId}`} className="hover:underline">
                  {enrollment.courseTitle}
                </Link>
              </p>
              <span className="mt-auto pt-2 text-sm" data-testid="enrollment-status">
                Stare: {enrollment.status}
              </span>
              {canComplete && enrollment.status === 'ACTIVE' && (
                <Button
                  variant="outline"
                  size="sm"
                  disabled={busy}
                  onClick={() => onComplete(enrollment)}
                  data-testid="complete-enrollment"
                >
                  Finalizat
                </Button>
              )}
            </li>
          ))}
        </ul>
      )}
      {(page.content.length > 0 || page.page > 0) && (
        <Pagination page={page} noun="înscrieri" onPageChange={onPageChange} />
      )}
    </div>
  )
}
