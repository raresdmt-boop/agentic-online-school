import { useState } from 'react'
import { useAuth } from '@/features/auth/useAuth'
import { CourseList } from '@/features/catalog/CourseList'
import { isApiError } from '@/lib/api'
import { useAsync } from '@/lib/useAsync'
import { getTeachingCourses } from './api'

export function MyCoursesPage() {
  const { login } = useAuth()
  const [pageIndex, setPageIndex] = useState(0)
  const [reloadKey, setReloadKey] = useState(0)

  const courses = useAsync(
    async (signal) => {
      try {
        return await getTeachingCourses(pageIndex, signal)
      } catch (error) {
        if (isApiError(error) && error.status === 401) {
          await login()
        }
        throw error
      }
    },
    [pageIndex, reloadKey],
  )

  return (
    <section className="space-y-4">
      <h1 className="text-2xl font-semibold">Cursurile mele</h1>
      <CourseList
        loading={courses.loading}
        error={courses.error}
        page={courses.data}
        canEdit
        emptyMessage="Nu ai niciun curs de afișat."
        retryLabel="Încearcă din nou"
        onRetry={() => setReloadKey((key) => key + 1)}
        onPageChange={setPageIndex}
      />
    </section>
  )
}
