import { Navigate, Outlet } from 'react-router-dom'
import { useAuth } from '@/features/auth/useAuth'

export function RequireAuthority({ anyOf }: { anyOf: string[] }) {
  const { can } = useAuth()
  return anyOf.some(can) ? <Outlet /> : <Navigate to="/" replace />
}
