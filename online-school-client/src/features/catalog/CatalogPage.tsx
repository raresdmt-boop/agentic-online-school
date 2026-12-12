import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { useAsync } from '@/lib/useAsync'
import { getCourses, getTeachers } from './api'
import { CourseList } from './CourseList'

// Pagina ține filtrele și cererile; lista doar afișează. Vizibilă fără cont: rutele sunt publice.
export function CatalogPage() {
  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [teacherId, setTeacherId] = useState<number | null>(null)
  const [pageIndex, setPageIndex] = useState(0)
  const [reloadKey, setReloadKey] = useState(0)

  const courses = useAsync((signal) => getCourses({ search, teacherId, page: pageIndex }, signal), [
    search,
    teacherId,
    pageIndex,
    reloadKey,
  ])
  const teachers = useAsync((signal) => getTeachers(signal), [reloadKey])

  // Un filtru nou invalidează pagina curentă: se revine la prima.
  const submitSearch = (event: FormEvent) => {
    event.preventDefault()
    setSearch(searchInput)
    setPageIndex(0)
  }

  const chooseTeacher = (value: string) => {
    setTeacherId(value === '' ? null : Number(value))
    setPageIndex(0)
  }

  const reload = () => setReloadKey((key) => key + 1)

  return (
    <section className="space-y-4">
      <h1 className="text-2xl font-semibold">Cursuri</h1>
      <form className="flex flex-wrap items-end gap-3" onSubmit={submitSearch} role="search">
        <label className="flex flex-col gap-1 text-sm">
          Caută în titlu
          <input
            type="search"
            value={searchInput}
            onChange={(event) => setSearchInput(event.target.value)}
            className="h-9 w-64 max-w-full rounded-md border border-border bg-background px-3"
            data-testid="search-input"
          />
        </label>
        <label className="flex flex-col gap-1 text-sm">
          Profesor
          <select
            value={teacherId === null ? '' : String(teacherId)}
            onChange={(event) => chooseTeacher(event.target.value)}
            className="h-9 rounded-md border border-border bg-background px-3"
            data-testid="teacher-filter"
          >
            <option value="">Toți profesorii</option>
            {teachers.data?.map((teacher) => (
              <option key={teacher.id} value={teacher.id}>
                {teacher.fullName}
              </option>
            ))}
          </select>
        </label>
        <Button type="submit" size="sm" data-testid="search-submit">
          Caută
        </Button>
      </form>
      {teachers.error !== null && (
        <p role="alert" className="text-sm text-destructive">
          Profesorii nu au putut fi încărcați: {teachers.error}
        </p>
      )}
      <CourseList
        loading={courses.loading}
        error={courses.error}
        page={courses.data}
        onRetry={reload}
        onPageChange={setPageIndex}
      />
    </section>
  )
}
