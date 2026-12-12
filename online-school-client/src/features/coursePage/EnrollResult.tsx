import { FailureAlert } from '@/components/FailureAlert'
import { Alert } from '@/components/ui/alert'
import type { EnrollOutcome } from './types'

export function EnrollResult({ outcome }: { outcome: EnrollOutcome }) {
  if (outcome.ok) {
    return (
      <Alert role="status" data-testid="enroll-success">
        Te-ai înscris la cursul „{outcome.courseTitle}”.
      </Alert>
    )
  }

  return <FailureAlert failure={outcome.failure} testId="enroll-error" />
}
