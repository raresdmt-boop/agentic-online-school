import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { PRICE_FORMAT } from '@/features/catalog/format'
import { CatalogSkeleton, EmptyBox, ReadError } from '@/features/catalog/parts'
import type { Enrollment } from '@/features/coursePage/types'

interface EnrollmentListProps {
  loading: boolean
  error: string | null
  enrollments: Enrollment[] | null
  canCancel: boolean
  busy: boolean
  onRetry: () => void
  onCancel: (enrollment: Enrollment) => void
}

export function EnrollmentList({
  loading,
  error,
  enrollments,
  canCancel,
  busy,
  onRetry,
  onCancel,
}: EnrollmentListProps) {
  if (loading) {
    return <CatalogSkeleton />
  }
  if (error !== null) {
    return <ReadError message={error} onRetry={onRetry} retryLabel="Încearcă din nou" />
  }
  if (enrollments === null || enrollments.length === 0) {
    return <EmptyBox>Nu ai nicio înscriere.</EmptyBox>
  }

  return (
    <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3" data-testid="enrollment-list">
      {enrollments.map((enrollment) => (
        <li
          key={enrollment.id}
          className="flex flex-col gap-2 rounded-lg border border-border p-4"
          data-testid="enrollment-card"
        >
          <h2 className="text-base font-semibold">
            <Link to={`/courses/${enrollment.courseId}`} className="hover:underline">
              {enrollment.courseTitle}
            </Link>
          </h2>
          <div className="mt-auto flex flex-wrap items-center justify-between gap-2 pt-2 text-sm">
            <span data-testid="enrollment-status">Stare: {enrollment.status}</span>
            <span className="font-medium" data-testid="price-paid">
              Plătit: {PRICE_FORMAT.format(enrollment.pricePaid)}
            </span>
          </div>
          {canCancel && enrollment.status === 'ACTIVE' && (
            <Button
              variant="outline"
              size="sm"
              disabled={busy}
              onClick={() => onCancel(enrollment)}
              data-testid="cancel-enrollment"
            >
              Anulează înscrierea
            </Button>
          )}
        </li>
      ))}
    </ul>
  )
}
