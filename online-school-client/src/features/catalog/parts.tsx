import { Button } from '@/components/ui/button'

export function CatalogSkeleton() {
  return (
    <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3" data-testid="catalog-loading" aria-busy="true">
      {Array.from({ length: 6 }, (_, index) => (
        <li key={index} className="h-44 animate-pulse rounded-lg border border-border bg-muted" />
      ))}
    </ul>
  )
}

interface ReadErrorProps {
  message: string
  onRetry: () => void
  retryLabel?: string
}

export function ReadError({ message, onRetry, retryLabel = 'Reîncearcă' }: ReadErrorProps) {
  return (
    <div className="flex flex-wrap items-center gap-3" data-testid="catalog-error">
      <p role="alert" className="text-sm text-destructive">
        {message}
      </p>
      <Button variant="outline" size="sm" onClick={onRetry}>
        {retryLabel}
      </Button>
    </div>
  )
}

export function EmptyBox({ children }: { children: string }) {
  return (
    <div
      className="rounded-lg border border-dashed border-border p-10 text-center text-sm text-muted-foreground"
      data-testid="catalog-empty"
    >
      {children}
    </div>
  )
}
