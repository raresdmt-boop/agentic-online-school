import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { PRICE_FORMAT } from './format'
import { CatalogSkeleton, EmptyBox, ReadError } from './parts'
import type { Course, PageResponse } from './types'

interface CourseListProps {
  loading: boolean
  error: string | null
  page: PageResponse<Course> | null
  canEdit: boolean
  emptyMessage?: string
  retryLabel?: string
  onRetry: () => void
  onPageChange: (page: number) => void
}

export function CourseList({
  loading,
  error,
  page,
  canEdit,
  emptyMessage = 'Nu există cursuri pentru criteriile alese.',
  retryLabel,
  onRetry,
  onPageChange,
}: CourseListProps) {
  if (loading) {
    return <CatalogSkeleton />
  }
  if (error !== null) {
    return <ReadError message={error} onRetry={onRetry} retryLabel={retryLabel} />
  }
  if (page === null) {
    return <EmptyBox>{emptyMessage}</EmptyBox>
  }

  return (
    <div className="space-y-4">
      {page.content.length === 0 && <EmptyBox>{emptyMessage}</EmptyBox>}
      {page.content.length > 0 && (
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3" data-testid="course-list">
          {page.content.map((course) => (
            <li
              key={course.id}
              className="flex flex-col gap-2 rounded-lg border border-border p-4"
              data-testid="course-card"
            >
              <h2 className="text-base font-semibold">
                <Link to={`/courses/${course.id}`} className="hover:underline" data-testid="course-link">
                  {course.title}
                </Link>
              </h2>
              <p className="text-sm text-muted-foreground">{course.teacher.fullName}</p>
              {course.description && <p className="line-clamp-3 text-sm">{course.description}</p>}
              <div className="mt-auto flex flex-wrap items-center justify-between gap-2 pt-2 text-sm">
                <span className="font-medium">{PRICE_FORMAT.format(course.price)}</span>
                <span data-testid="available-seats">
                  Locuri libere: {course.availableSeats} din {course.capacity}
                </span>
              </div>
              {canEdit && (
                <Button variant="outline" size="sm" asChild>
                  <Link to={`/courses/${course.id}/edit`} data-testid="edit-course">
                    Editează
                  </Link>
                </Button>
              )}
            </li>
          ))}
        </ul>
      )}
      {(page.content.length > 0 || page.page > 0) && (
        <nav className="flex items-center justify-between gap-2" aria-label="Paginare">
          <Button
            variant="outline"
            size="sm"
            disabled={page.page <= 0}
            onClick={() => onPageChange(page.page - 1)}
          >
            Înapoi
          </Button>
          <span className="text-sm text-muted-foreground" data-testid="page-info">
            Pagina {page.page + 1} din {page.totalPages} ({page.totalElements} cursuri)
          </span>
          <Button
            variant="outline"
            size="sm"
            disabled={page.page + 1 >= page.totalPages}
            onClick={() => onPageChange(page.page + 1)}
          >
            Înainte
          </Button>
        </nav>
      )}
    </div>
  )
}
