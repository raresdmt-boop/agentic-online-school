export interface CourseRequest {
  title: string
  description: string
  price: number
  capacity: number
  teacherId: number
}

export interface CourseFormValues {
  title: string
  description: string
  price: string
  capacity: string
  teacherId: string
}

export type CourseFormField = keyof CourseFormValues

export interface SaveFailure {
  title: string
  message: string
  details: string[]
}
