import { describe, expect, it } from 'vitest'
import { describeFailure, parseCourseForm } from './form'
import type { CourseFormValues } from './types'

const VALID: CourseFormValues = {
  title: 'Spring',
  description: '',
  price: '99.5',
  capacity: '10',
  teacherId: '3',
}

describe('parseCourseForm', () => {
  it('construiește cererea din valori valide', () => {
    expect(parseCourseForm(VALID)).toEqual({
      ok: true,
      request: { title: 'Spring', description: '', price: 99.5, capacity: 10, teacherId: 3 },
    })
  })

  it('acceptă prețul 0 și capacitatea 1', () => {
    const result = parseCourseForm({ ...VALID, price: '0', capacity: '1' })
    expect(result.ok).toBe(true)
  })

  it('respinge titlul gol sau format din spații', () => {
    const result = parseCourseForm({ ...VALID, title: '   ' })
    expect(result).toMatchObject({ ok: false, errors: { title: expect.any(String) } })
  })

  it('respinge titlul de peste 120 de caractere, dar acceptă exact 120', () => {
    expect(parseCourseForm({ ...VALID, title: 'a'.repeat(121) }).ok).toBe(false)
    expect(parseCourseForm({ ...VALID, title: 'a'.repeat(120) }).ok).toBe(true)
  })

  it('respinge descrierea de peste 2000 de caractere', () => {
    expect(parseCourseForm({ ...VALID, description: 'a'.repeat(2001) }).ok).toBe(false)
    expect(parseCourseForm({ ...VALID, description: 'a'.repeat(2000) }).ok).toBe(true)
  })

  it('respinge prețul gol, negativ sau nenumeric', () => {
    for (const price of ['', '-1', 'abc']) {
      expect(parseCourseForm({ ...VALID, price })).toMatchObject({ ok: false, errors: { price: expect.any(String) } })
    }
  })

  it('respinge capacitatea sub 1 sau neîntreagă', () => {
    for (const capacity of ['', '0', '2.5', 'x']) {
      expect(parseCourseForm({ ...VALID, capacity })).toMatchObject({
        ok: false,
        errors: { capacity: expect.any(String) },
      })
    }
  })

  it('cere profesorul', () => {
    expect(parseCourseForm({ ...VALID, teacherId: '' })).toMatchObject({
      ok: false,
      errors: { teacherId: expect.any(String) },
    })
  })
})

describe('describeFailure', () => {
  it('păstrează mesajul serverului și listează erorile pe câmpuri', () => {
    expect(describeFailure(400, 'Request validation failed', { title: 'must not be blank' })).toEqual({
      title: 'Date invalide',
      message: 'Request validation failed',
      details: ['title: must not be blank'],
    })
  })

  it('dă titlu pentru 403, 404 și 409 și unul generic pentru restul', () => {
    expect(describeFailure(403, 'x', {}).title).toBe('Acces interzis')
    expect(describeFailure(404, 'x', {}).title).toBe('Nu a fost găsit')
    expect(describeFailure(409, 'x', {}).title).toBe('Conflict')
    expect(describeFailure(500, 'x', {}).title).toBe('Eroare')
  })
})
