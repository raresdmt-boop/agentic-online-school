import { Button } from '@/components/ui/button'
import type { PageResponse } from './types'

interface PaginationProps {
  page: PageResponse<unknown>
  noun: string
  onPageChange: (page: number) => void
}

export function Pagination({ page, noun, onPageChange }: PaginationProps) {
  return (
    <nav className="flex items-center justify-between gap-2" aria-label="Paginare">
      <Button variant="outline" size="sm" disabled={page.page <= 0} onClick={() => onPageChange(page.page - 1)}>
        Înapoi
      </Button>
      <span className="text-sm text-muted-foreground" data-testid="page-info">
        Pagina {page.page + 1} din {page.totalPages} ({page.totalElements} {noun})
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
  )
}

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
