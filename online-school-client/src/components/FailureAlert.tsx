import { Alert } from '@/components/ui/alert'
import type { SaveFailure } from '@/features/courseForm/types'

export function FailureAlert({ failure, testId }: { failure: SaveFailure; testId: string }) {
  const { title, message, details } = failure

  return (
    <Alert variant="destructive" data-testid={testId}>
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
