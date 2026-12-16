import { createContext, useCallback, useContext, useMemo, useState } from 'react'
import Alert from '@mui/material/Alert'
import Snackbar from '@mui/material/Snackbar'

const NotifierContext = createContext(() => {})

// İşlem sonuçları için kısa bildirimler: notify('Alarm onaylandı'), notify(err.message, 'error')
export function NotifierProvider({ children }) {
  const [message, setMessage] = useState(null)

  const notify = useCallback((text, severity = 'success') => {
    setMessage({ text, severity, key: Date.now() })
  }, [])

  const value = useMemo(() => notify, [notify])

  return (
    <NotifierContext.Provider value={value}>
      {children}
      <Snackbar
        key={message?.key}
        open={Boolean(message)}
        autoHideDuration={message?.severity === 'error' ? 6000 : 3000}
        onClose={(_, reason) => reason !== 'clickaway' && setMessage(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}
      >
        {message ? (
          <Alert severity={message.severity} variant="filled" onClose={() => setMessage(null)}>
            {message.text}
          </Alert>
        ) : undefined}
      </Snackbar>
    </NotifierContext.Provider>
  )
}

// eslint-disable-next-line react-refresh/only-export-components
export function useNotify() {
  return useContext(NotifierContext)
}
