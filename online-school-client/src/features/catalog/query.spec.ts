import { describe, expect, it } from 'vitest'
import { buildCoursesQuery } from './query'

describe('buildCoursesQuery', () => {
  it('trimite doar pagina când nu e niciun filtru', () => {
    expect(buildCoursesQuery({ search: '', teacherId: null, page: 0 })).toBe('page=0')
  })

  it('ignoră textul format doar din spații', () => {
    expect(buildCoursesQuery({ search: '   ', teacherId: null, page: 2 })).toBe('page=2')
  })

  it('trimite căutarea fără spații la capete, codificată, și profesorul ales', () => {
    const query = new URLSearchParams(buildCoursesQuery({ search: ' java & spring ', teacherId: 7, page: 1 }))
    expect(query.get('search')).toBe('java & spring')
    expect(query.get('teacherId')).toBe('7')
    expect(query.get('page')).toBe('1')
  })
})
