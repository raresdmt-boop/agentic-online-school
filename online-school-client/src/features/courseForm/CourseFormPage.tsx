import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { useAuth } from '@/features/auth/useAuth'
import { getTeachers } from '@/features/catalog/api'
import { EmptyBox, ReadError } from '@/features/catalog/parts'
import { isApiError } from '@/lib/api'
import { useAsync } from '@/lib/useAsync'
import { createCourse, getCourse, updateCourse } from './api'
import { CourseForm } from './CourseForm'
import { describeFailure, EMPTY_VALUES, valuesFromCourse } from './form'
import { FormSkeleton } from './parts'
import type { CourseRequest, SaveFailure } from './types'

export function CourseFormPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { can, login } = useAuth()
  const [reloadKey, setReloadKey] = useState(0)
  const [busy, setBusy] = useState(false)
  const [failure, setFailure] = useState<SaveFailure | null>(null)

  const courseId = id === undefined ? null : Number(id)
  const editing = courseId !== null
  const validId = courseId !== null && Number.isInteger(courseId) && courseId > 0
  const chooseTeacher = can('COURSE_WRITE')

  const guardRead =
    <T,>(read: (signal: AbortSignal) => Promise<T>) =>
    async (signal: AbortSignal) => {
      try {
        return await read(signal)
      } catch (error) {
        if (isApiError(error) && error.status === 401) {
          await login()
        }
        throw error
      }
    }

  const course = useAsync(validId ? guardRead((signal) => getCourse(courseId, signal)) : null, [courseId, reloadKey])
  const teachers = useAsync(chooseTeacher ? guardRead((signal) => getTeachers(signal)) : null, [chooseTeacher, reloadKey])

  const save = async (request: CourseRequest) => {
    setBusy(true)
    setFailure(null)
    try {
      if (editing) {
        await updateCourse(courseId, request)
      } else {
        await createCourse(request)
      }
      navigate('/')
    } catch (error) {
      if (!isApiError(error)) {
        setFailure({ title: 'Eroare', message: 'A apărut o eroare neașteptată.', details: [] })
      } else if (error.status === 401) {
        await login()
      } else {
        setFailure(describeFailure(error.status, error.detail, error.errors))
      }
    } finally {
      setBusy(false)
    }
  }

  const reload = () => setReloadKey((key) => key + 1)

  let body
  if (editing && !validId) {
    body = <EmptyBox>Cursul cerut nu există.</EmptyBox>
  } else if (editing && course.loading) {
    body = <FormSkeleton />
  } else if (editing && course.error !== null) {
    body = <ReadError message={course.error} onRetry={reload} />
  } else if (editing && course.data === null) {
    body = <FormSkeleton />
  } else {
    body = (
      <CourseForm
        key={course.data?.id ?? 'new'}
        initial={course.data === null ? EMPTY_VALUES : valuesFromCourse(course.data)}
        teachers={chooseTeacher ? (teachers.data ?? []) : null}
        teachersError={teachers.error}
        teachersLoading={teachers.loading}
        busy={busy}
        failure={failure}
        submitLabel={editing ? 'Salvează' : 'Creează cursul'}
        onSubmit={save}
      />
    )
  }

  return (
    <section className="space-y-4">
      <h1 className="text-2xl font-semibold">{editing ? 'Editează cursul' : 'Curs nou'}</h1>
      {body}
    </section>
  )
}
