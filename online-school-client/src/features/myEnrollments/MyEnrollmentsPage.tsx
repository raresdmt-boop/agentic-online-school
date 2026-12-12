import { useState } from 'react'
import { FailureAlert } from '@/components/FailureAlert'
import { Alert } from '@/components/ui/alert'
import { useAuth } from '@/features/auth/useAuth'
import { describeFailure } from '@/features/courseForm/form'
import type { Enrollment } from '@/features/coursePage/types'
import { errorMessage, isApiError } from '@/lib/api'
import { useAsync } from '@/lib/useAsync'
import { cancelEnrollment, getMyEnrollments } from './api'
import { EnrollmentList } from './EnrollmentList'
import type { CancelOutcome } from './types'

export function MyEnrollmentsPage() {
  const { can, login } = useAuth()
  const [reloadKey, setReloadKey] = useState(0)
  const [busy, setBusy] = useState(false)
  const [outcome, setOutcome] = useState<CancelOutcome | null>(null)

  const enrollments = useAsync(
    async (signal) => {
      try {
        return await getMyEnrollments(signal)
      } catch (error) {
        if (isApiError(error) && error.status === 401) {
          await login()
        }
        throw error
      }
    },
    [reloadKey],
  )

  const reload = () => setReloadKey((key) => key + 1)

  const cancel = async (enrollment: Enrollment) => {
    setBusy(true)
    setOutcome(null)
    try {
      const cancelled = await cancelEnrollment(enrollment.id)
      setOutcome({ ok: true, courseTitle: cancelled.courseTitle })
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
      <h1 className="text-2xl font-semibold">Înscrierile mele</h1>
      {outcome?.ok === true && (
        <Alert role="status" data-testid="cancel-success">
          Înscrierea la cursul „{outcome.courseTitle}” a fost anulată.
        </Alert>
      )}
      {outcome?.ok === false && <FailureAlert failure={outcome.failure} testId="cancel-error" />}
      <EnrollmentList
        loading={enrollments.loading}
        error={enrollments.error}
        enrollments={enrollments.data}
        canCancel={can('ENROLLMENT_CREATE')}
        busy={busy}
        onRetry={reload}
        onCancel={cancel}
      />
    </section>
  )
}
