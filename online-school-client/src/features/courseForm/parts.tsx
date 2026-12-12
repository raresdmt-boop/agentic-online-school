export function FormSkeleton() {
  return (
    <div className="max-w-xl space-y-4" data-testid="course-form-loading" aria-busy="true">
      {Array.from({ length: 5 }, (_, index) => (
        <div key={index} className="h-10 animate-pulse rounded-md border border-border bg-muted" />
      ))}
    </div>
  )
}
