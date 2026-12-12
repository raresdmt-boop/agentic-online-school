import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { Alert } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import type { Teacher } from '@/features/catalog/types'
import { parseCourseForm } from './form'
import type { CourseFormField, CourseFormValues, CourseRequest, SaveFailure } from './types'

interface CourseFormProps {
  initial: CourseFormValues
  teachers: Teacher[] | null
  teachersError: string | null
  teachersLoading: boolean
  busy: boolean
  failure: SaveFailure | null
  submitLabel: string
  onSubmit: (request: CourseRequest) => void
}

const INPUT_CLASS = 'h-9 w-full rounded-md border border-border bg-background px-3'

export function CourseForm({
  initial,
  teachers,
  teachersError,
  teachersLoading,
  busy,
  failure,
  submitLabel,
  onSubmit,
}: CourseFormProps) {
  const [values, setValues] = useState<CourseFormValues>(initial)
  const [errors, setErrors] = useState<Partial<Record<CourseFormField, string>>>({})

  const change = (field: CourseFormField, value: string) => {
    setValues((current) => ({ ...current, [field]: value }))
  }

  const submit = (event: FormEvent) => {
    event.preventDefault()
    const result = parseCourseForm(values)
    if (!result.ok) {
      setErrors(result.errors)
      return
    }
    setErrors({})
    onSubmit(result.request)
  }

  return (
    <form className="max-w-xl space-y-4" onSubmit={submit} noValidate data-testid="course-form">
      <label className="flex flex-col gap-1 text-sm">
        Titlu
        <input
          type="text"
          value={values.title}
          onChange={(event) => change('title', event.target.value)}
          className={INPUT_CLASS}
          aria-invalid={errors.title !== undefined}
          data-testid="course-title"
        />
        {errors.title && <FieldError message={errors.title} />}
      </label>
      <label className="flex flex-col gap-1 text-sm">
        Descriere
        <textarea
          value={values.description}
          onChange={(event) => change('description', event.target.value)}
          rows={5}
          className="w-full rounded-md border border-border bg-background px-3 py-2"
          aria-invalid={errors.description !== undefined}
          data-testid="course-description"
        />
        {errors.description && <FieldError message={errors.description} />}
      </label>
      <div className="grid gap-4 sm:grid-cols-2">
        <label className="flex flex-col gap-1 text-sm">
          Preț
          <input
            type="number"
            inputMode="decimal"
            step="0.01"
            min="0"
            value={values.price}
            onChange={(event) => change('price', event.target.value)}
            className={INPUT_CLASS}
            aria-invalid={errors.price !== undefined}
            data-testid="course-price"
          />
          {errors.price && <FieldError message={errors.price} />}
        </label>
        <label className="flex flex-col gap-1 text-sm">
          Capacitate
          <input
            type="number"
            inputMode="numeric"
            step="1"
            min="1"
            value={values.capacity}
            onChange={(event) => change('capacity', event.target.value)}
            className={INPUT_CLASS}
            aria-invalid={errors.capacity !== undefined}
            data-testid="course-capacity"
          />
          {errors.capacity && <FieldError message={errors.capacity} />}
        </label>
      </div>
      {teachers !== null && (
        <label className="flex flex-col gap-1 text-sm">
          Profesor
          <select
            value={values.teacherId}
            onChange={(event) => change('teacherId', event.target.value)}
            className={INPUT_CLASS}
            aria-invalid={errors.teacherId !== undefined}
            data-testid="course-teacher"
          >
            <option value="">{teachersLoading ? 'Se încarcă profesorii...' : 'Alege profesorul'}</option>
            {teachers.map((teacher) => (
              <option key={teacher.id} value={teacher.id}>
                {teacher.fullName}
              </option>
            ))}
          </select>
          {teachersLoading && (
            <span className="text-sm text-muted-foreground" role="status" data-testid="course-teachers-loading">
              Se încarcă lista de profesori...
            </span>
          )}
          {errors.teacherId && <FieldError message={errors.teacherId} />}
        </label>
      )}
      {teachersError !== null && (
        <p role="alert" className="text-sm text-destructive">
          Profesorii nu au putut fi încărcați: {teachersError}
        </p>
      )}
      {failure && (
        <Alert variant="destructive" data-testid="course-save-error">
          <p className="font-medium">{failure.title}</p>
          <p>{failure.message}</p>
          {failure.details.length > 0 && (
            <ul className="mt-1 list-disc pl-5">
              {failure.details.map((detail) => (
                <li key={detail}>{detail}</li>
              ))}
            </ul>
          )}
        </Alert>
      )}
      <div className="flex items-center gap-2">
        <Button type="submit" disabled={busy} data-testid="course-save">
          {submitLabel}
        </Button>
        <Button variant="outline" asChild>
          <Link to="/">Renunță</Link>
        </Button>
      </div>
    </form>
  )
}

function FieldError({ message }: { message: string }) {
  return (
    <span role="alert" className="text-sm text-destructive">
      {message}
    </span>
  )
}
