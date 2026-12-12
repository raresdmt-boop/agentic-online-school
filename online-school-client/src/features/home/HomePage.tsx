import { useAuth } from '@/features/auth/useAuth'

// Locul catalogului (U-a, partea a doua); deocamdată doar bun venit.
export function HomePage() {
  const { user } = useAuth()

  return (
    <section>
      <h1 className="text-2xl font-semibold">Online School</h1>
      <p className="mt-2 text-sm text-muted-foreground">
        {user ? `Bine ai venit, ${user.fullName}.` : 'Autentifică-te pentru a continua.'}
      </p>
    </section>
  )
}
