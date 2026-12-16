import { useEffect, useState } from 'react'
import { request } from './client'

// Bu süre içinde yanıt gelmezse "sunucu uyanıyor" mesajı gösterilir
const WAKING_AFTER_MS = 2500
const RETRY_EVERY_MS = 3000
const GIVE_UP_AFTER_MS = 3 * 60 * 1000

/**
 * Giriş ekranında backend'e ping atar (GET /api/health).
 *
 * Ücretsiz sunucular (ör. Render) bir süre kullanılmayınca uykuya geçer; ilk istek
 * sunucu açılana kadar bekler veya 502/503 döner. Bu hook o sırada kullanıcıya bilgi
 * verilebilmesi için durumu ve demo modunun açık olup olmadığını döner:
 *   status: 'checking' | 'waking' | 'ready' | 'unreachable'
 */
export function useServerStatus() {
  const [state, setState] = useState({ status: 'checking', demo: false })

  useEffect(() => {
    let cancelled = false
    let retryTimer
    const startedAt = Date.now()
    const wakingTimer = setTimeout(() => {
      setState((current) => (current.status === 'checking' ? { ...current, status: 'waking' } : current))
    }, WAKING_AFTER_MS)

    async function ping() {
      try {
        const data = await request('/health')
        if (!cancelled) {
          setState({ status: 'ready', demo: data?.demo === true })
        }
        return
      } catch (error) {
        // 0: ağ hatası; 502/503/504: sunucu açılıyor. Diğer HTTP yanıtları sunucunun
        // ayakta olduğunu gösterir (ör. eski bir backend sürümünde /health yoksa 404).
        const starting = error.status === 0 || error.status >= 502
        if (!starting) {
          if (!cancelled) {
            setState({ status: 'ready', demo: false })
          }
          return
        }
      }
      if (cancelled) {
        return
      }
      if (Date.now() - startedAt > GIVE_UP_AFTER_MS) {
        setState({ status: 'unreachable', demo: false })
        return
      }
      setState((current) => ({ ...current, status: 'waking' }))
      retryTimer = setTimeout(ping, RETRY_EVERY_MS)
    }

    ping()
    return () => {
      cancelled = true
      clearTimeout(wakingTimer)
      clearTimeout(retryTimer)
    }
  }, [])

  return state
}
