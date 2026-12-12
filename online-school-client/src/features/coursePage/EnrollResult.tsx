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

  const { title, message, details } = outcome.failure

  return (
    <Alert variant="destructive" data-testid="enroll-error">
      <p className="font-medium">{title}</p>
      <p>{message}</p>
      {details.length > 0 && (
        <ul className="mt-1 list-disc pl-5">
          {details.map((detail) => (
            <li key={detail}>{detail}</li>
          ))}
        </ul>
      )}
    </Alert>
  )
}
