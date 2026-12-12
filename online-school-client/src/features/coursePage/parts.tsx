export function CoursePageSkeleton() {
  return (
    <div className="max-w-2xl space-y-3" data-testid="course-page-loading" aria-busy="true">
      <div className="h-8 w-2/3 animate-pulse rounded-md border border-border bg-muted" />
      <div className="h-32 animate-pulse rounded-lg border border-border bg-muted" />
    </div>
  )
}
