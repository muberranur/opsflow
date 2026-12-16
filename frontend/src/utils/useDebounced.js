import { useEffect, useState } from 'react'

// Arama kutusu: her tuşta değil, yazma durunca istek atılsın
export function useDebounced(value, delay = 300) {
  const [debounced, setDebounced] = useState(value)
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delay)
    return () => clearTimeout(timer)
  }, [value, delay])
  return debounced
}
