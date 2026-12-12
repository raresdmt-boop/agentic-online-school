export interface Teacher {
  id: number
  fullName: string
  email: string
}

export interface Course {
  id: number
  title: string
  description: string
  price: number
  capacity: number
  availableSeats: number
  createdAt: string
  teacher: Teacher
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}
