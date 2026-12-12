import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useAuth } from '@/features/auth/useAuth'
import { getCourse } from '@/features/courseForm/api'
import { isApiError } from '@/lib/api'
import { useAsync } from '@/lib/useAsync'
import { CourseDetails } from './CourseDetails'
import type { CourseLookup } from './types'

export function CoursePage() {
  const { id } = useParams()
  return <CourseView key={id} courseId={Number(id)} />
}

function CourseView({ courseId }: { courseId: number }) {
  const { login } = useAuth()
  const [reloadKey, setReloadKey] = useState(0)
  const validId = Number.isInteger(courseId) && courseId > 0

  const lookup = useAsync<CourseLookup>(
    validId
      ? async (signal) => {
          try {
            return { course: await getCourse(courseId, signal), notFound: null }
          } catch (error) {
            if (isApiError(error) && error.status === 404) {
              return { course: null, notFound: error.detail }
            }
            if (isApiError(error) && error.status === 401) {
              await login()
            }
            throw error
          }
        }
      : null,
    [courseId, reloadKey],
  )

  return (
    <section className="space-y-4">
      <Link to="/" className="text-sm text-primary hover:underline" data-testid="back-to-catalog">
        Înapoi la cursuri
      </Link>
      <CourseDetails
        loading={lookup.loading}
        error={lookup.error}
        lookup={lookup.data}
        onRetry={() => setReloadKey((key) => key + 1)}
      />
    </section>
  )
}
