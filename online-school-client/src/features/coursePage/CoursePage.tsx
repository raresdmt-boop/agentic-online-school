import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useAuth } from '@/features/auth/useAuth'
import type { Course } from '@/features/catalog/types'
import { getCourse } from '@/features/courseForm/api'
import { describeFailure } from '@/features/courseForm/form'
import { isApiError } from '@/lib/api'
import { useAsync } from '@/lib/useAsync'
import { enroll } from './api'
import { CourseDetails } from './CourseDetails'
import { EnrollResult } from './EnrollResult'
import type { CourseLookup, EnrollOutcome } from './types'

export function CoursePage() {
  const { id } = useParams()
  return <CourseView key={id} courseId={Number(id)} />
}

function CourseView({ courseId }: { courseId: number }) {
  const { can, login } = useAuth()
  const [reloadKey, setReloadKey] = useState(0)
  const [busy, setBusy] = useState(false)
  const [outcome, setOutcome] = useState<EnrollOutcome | null>(null)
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

  const reload = () => setReloadKey((key) => key + 1)

  const enrollIn = async (course: Course) => {
    setBusy(true)
    setOutcome(null)
    try {
      const enrollment = await enroll(course.id)
      setOutcome({ ok: true, courseTitle: enrollment.courseTitle })
    } catch (error) {
      if (!isApiError(error)) {
        setOutcome({ ok: false, failure: { title: 'Eroare', message: 'A apărut o eroare neașteptată.', details: [] } })
      } else if (error.status === 401) {
        await login()
      } else {
        setOutcome({ ok: false, failure: describeFailure(error.status, error.detail, error.errors) })
      }
    } finally {
      setBusy(false)
      reload()
    }
  }

  return (
    <section className="space-y-4">
      <Link to="/" className="text-sm text-primary hover:underline" data-testid="back-to-catalog">
        Înapoi la cursuri
      </Link>
      {outcome && <EnrollResult outcome={outcome} />}
      <CourseDetails
        loading={lookup.loading}
        error={lookup.error}
        lookup={lookup.data}
        canEnroll={can('ENROLLMENT_CREATE')}
        busy={busy}
        onRetry={reload}
        onEnroll={enrollIn}
      />
    </section>
  )
}
