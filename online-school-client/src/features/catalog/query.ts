export interface CourseSearch {
  search: string
  teacherId: number | null
  page: number
}

// Doar parametrii din contract (GET /api/courses); sort, direction și size rămân la valorile implicite ale serverului.
export function buildCoursesQuery({ search, teacherId, page }: CourseSearch) {
  const params = new URLSearchParams()
  const text = search.trim()
  if (text !== '') {
    params.set('search', text)
  }
  if (teacherId !== null) {
    params.set('teacherId', String(teacherId))
  }
  params.set('page', String(page))
  return params.toString()
}
