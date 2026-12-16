import { useQuery } from '@tanstack/react-query'
import { usersQuery } from '../api/queries'
import { useAuth } from '../auth/AuthContext'

/**
 * Kullanıcı ID -> ad eşlemesi. Kullanıcı listesi Viewer'a kapalı olduğu için
 * Viewer'da ad yerine "#id" gösterilir.
 */
export function useUserNames() {
  const { canOperate, user: me } = useAuth()
  const { data = [] } = useQuery(usersQuery(canOperate))
  const names = new Map(data.map((user) => [user.id, user.name]))
  if (me) {
    names.set(me.id, me.name)
  }
  return (id) => (id === null || id === undefined ? null : names.get(id) ?? `#${id}`)
}
