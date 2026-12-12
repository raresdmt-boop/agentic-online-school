import { Navigate, Route, Routes } from 'react-router-dom'
import { AppLayout } from '@/components/layout/AppLayout'
import { RequireAuthority } from '@/components/layout/RequireAuthority'
import { CatalogPage } from '@/features/catalog/CatalogPage'
import { CourseFormPage } from '@/features/courseForm/CourseFormPage'
import { CoursePage } from '@/features/coursePage/CoursePage'
import { MyCoursesPage } from '@/features/myCourses/MyCoursesPage'

export function App() {
  return (
    <Routes>
      <Route element={<AppLayout />}>
        <Route index element={<CatalogPage />} />
        <Route path="courses/:id" element={<CoursePage />} />
        <Route element={<RequireAuthority anyOf={['COURSE_WRITE']} />}>
          <Route path="courses/new" element={<CourseFormPage />} />
        </Route>
        <Route element={<RequireAuthority anyOf={['COURSE_WRITE_OWN']} />}>
          <Route path="teaching/courses" element={<MyCoursesPage />} />
        </Route>
        <Route element={<RequireAuthority anyOf={['COURSE_WRITE', 'COURSE_WRITE_OWN']} />}>
          <Route path="courses/:id/edit" element={<CourseFormPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
