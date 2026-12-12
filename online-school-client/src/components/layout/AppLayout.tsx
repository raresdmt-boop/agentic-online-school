import { NavLink, Outlet } from 'react-router-dom'
import { Alert } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/features/auth/useAuth'

export function AppLayout() {
  const { user, profileError, authFailed, login, logout, can } = useAuth()

  return (
    <div className="min-h-screen">
      <header className="border-b border-border">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3">
          <span className="text-lg font-bold text-primary">Online School</span>
          <nav className="flex flex-wrap items-center gap-3 text-sm" aria-label="Navigare">
            <NavLink to="/" end className="hover:underline" data-testid="nav-catalog">
              Cursuri
            </NavLink>
            {can('ENROLLMENT_READ_OWN') && (
              <NavLink to="/enrollments" className="hover:underline" data-testid="nav-my-enrollments">
                Înscrierile mele
              </NavLink>
            )}
            {can('COURSE_WRITE_OWN') && (
              <NavLink to="/teaching/courses" className="hover:underline" data-testid="nav-my-courses">
                Cursurile mele
              </NavLink>
            )}
            {can('ENROLLMENT_READ_TEACHING') && (
              <NavLink to="/teaching/enrollments" className="hover:underline" data-testid="nav-my-learners">
                Cursanții mei
              </NavLink>
            )}
            {can('COURSE_WRITE') && (
              <NavLink to="/courses/new" className="hover:underline" data-testid="nav-new-course">
                Curs nou
              </NavLink>
            )}
          </nav>
          <div className="ml-auto flex items-center gap-2">
            {user ? (
              <>
                <span className="text-sm text-muted-foreground" data-testid="user-name">
                  {user.fullName}
                </span>
                <Button variant="outline" size="sm" onClick={logout} data-testid="logout">
                  Ieși din cont
                </Button>
              </>
            ) : (
              <Button size="sm" onClick={() => login()} data-testid="login-link">
                Autentificare
              </Button>
            )}
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-4 py-6">
        {authFailed && (
          <Alert
            variant="destructive"
            className="mb-4 flex flex-wrap items-center justify-between gap-2"
            data-testid="auth-error"
          >
            <span>Autentificarea a eșuat.</span>
            <Button variant="outline" size="sm" onClick={() => login()}>
              Încearcă din nou
            </Button>
          </Alert>
        )}
        {profileError && (
          <Alert variant="destructive" className="mb-4">
            {profileError}
          </Alert>
        )}
        <Outlet />
      </main>
    </div>
  )
}
