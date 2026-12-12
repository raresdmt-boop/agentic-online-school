import { useState } from 'react'
import { FailureAlert } from '@/components/FailureAlert'
import { Alert } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/features/auth/useAuth'
import { describeFailure } from '@/features/courseForm/form'
import type { Enrollment } from '@/features/coursePage/types'
import { errorMessage, isApiError } from '@/lib/api'
import { useAsync } from '@/lib/useAsync'
import { completeTeachingEnrollment, getAllTeachingCourses, getTeachingEnrollments } from './api'
import { TeachingEnrollmentList } from './TeachingEnrollmentList'
import type { CompleteOutcome, EnrollmentStatus } from './types'

const STATUSES: EnrollmentStatus[] = ['ACTIVE', 'COMPLETED', 'CANCELLED']

export function TeachingEnrollmentsPage() {
  const { can, login } = useAuth()
  const [courseId, setCourseId] = useState<number | null>(null)
  const [status, setStatus] = useState<EnrollmentStatus | null>(null)
  const [pageIndex, setPageIndex] = useState(0)
  const [reloadKey, setReloadKey] = useState(0)
  const [coursesKey, setCoursesKey] = useState(0)
  const [busy, setBusy] = useState(false)
  const [outcome, setOutcome] = useState<CompleteOutcome | null>(null)

  const loginOn401 = async <T,>(read: Promise<T>) => {
    try {
      return await read
    } catch (error) {
      if (isApiError(error) && error.status === 401) {
        await login()
      }
      throw error
    }
  }

  const enrollments = useAsync(
    (signal) => loginOn401(getTeachingEnrollments({ courseId, status, page: pageIndex }, signal)),
    [courseId, status, pageIndex, reloadKey],
  )
  const courses = useAsync((signal) => loginOn401(getAllTeachingCourses(signal)), [coursesKey])

  const loaded = enrollments.data
  if (loaded !== null && loaded.page > 0 && loaded.page >= loaded.totalPages) {
    setPageIndex(Math.max(loaded.totalPages - 1, 0))
  }

  const reload = () => setReloadKey((key) => key + 1)

  const choosePage = (index: number) => {
    setOutcome(null)
    setPageIndex(index)
  }

  const chooseCourse = (value: string) => {
    setCourseId(value === '' ? null : Number(value))
    choosePage(0)
  }

  const chooseStatus = (value: string) => {
    setStatus(STATUSES.find((candidate) => candidate === value) ?? null)
    choosePage(0)
  }

  const complete = async (enrollment: Enrollment) => {
    setBusy(true)
    setOutcome(null)
    try {
      const completed = await completeTeachingEnrollment(enrollment.id)
      setOutcome({ ok: true, studentName: completed.studentName, courseTitle: completed.courseTitle })
    } catch (error) {
      if (!isApiError(error)) {
        setOutcome({ ok: false, failure: { title: 'Eroare', message: errorMessage(error), details: [] } })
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
      <h1 className="text-2xl font-semibold">Cursanții mei</h1>
      <div className="flex flex-wrap items-end gap-3">
        <label className="flex max-w-full flex-col gap-1 text-sm">
          Curs
          <select
            value={courseId === null ? '' : String(courseId)}
            onChange={(event) => chooseCourse(event.target.value)}
            className="h-9 max-w-full rounded-md border border-border bg-background px-3"
            data-testid="course-filter"
          >
            <option value="">Toate cursurile</option>
            {courses.data?.map((course) => (
              <option key={course.id} value={course.id}>
                {course.title}
              </option>
            ))}
          </select>
        </label>
        <label className="flex flex-col gap-1 text-sm">
          Stare
          <select
            value={status ?? ''}
            onChange={(event) => chooseStatus(event.target.value)}
            className="h-9 rounded-md border border-border bg-background px-3"
            data-testid="status-filter"
          >
            <option value="">Toate stările</option>
            {STATUSES.map((value) => (
              <option key={value} value={value}>
                {value}
              </option>
            ))}
          </select>
        </label>
      </div>
      {courses.error !== null && (
        <div className="flex flex-wrap items-center gap-3" data-testid="course-filter-error">
          <p role="alert" className="text-sm text-destructive">
            Cursurile nu au putut fi încărcate: {courses.error}
          </p>
          <Button variant="outline" size="sm" onClick={() => setCoursesKey((key) => key + 1)}>
            Încearcă din nou
          </Button>
        </div>
      )}
      {outcome?.ok === true && (
        <Alert role="status" data-testid="complete-success">
          Înscrierea lui {outcome.studentName} la cursul „{outcome.courseTitle}” a fost finalizată.
        </Alert>
      )}
      {outcome?.ok === false && <FailureAlert failure={outcome.failure} testId="complete-error" />}
      <TeachingEnrollmentList
        loading={enrollments.loading}
        error={enrollments.error}
        page={enrollments.data}
        canComplete={can('ENROLLMENT_COMPLETE_TEACHING')}
        busy={busy}
        onRetry={reload}
        onPageChange={choosePage}
        onComplete={complete}
      />
    </section>
  )
}
