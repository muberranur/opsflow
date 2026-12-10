/**
 * Backend zamanları UTC olarak ve saat dilimi eki olmadan gönderir
 * ("2026-12-10T09:30:00"). Burada UTC olarak okunur ve kullanıcının yerel
 * saatinde gösterilir. Backend'e gönderilen zamanlar da UTC'ye çevrilir.
 */

const dateTime = new Intl.DateTimeFormat('tr-TR', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
})

const time = new Intl.DateTimeFormat('tr-TR', { hour: '2-digit', minute: '2-digit', second: '2-digit' })

const relative = new Intl.RelativeTimeFormat('tr-TR', { numeric: 'auto' })

// Saat dilimi eki olmayan tarih-saat (backend LocalDateTime)
const NAIVE_DATE_TIME = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2}(\.\d+)?)?$/

export function parseDate(value) {
  if (value === null || value === undefined || value === '') {
    return null
  }
  let date
  if (value instanceof Date) {
    date = value
  } else if (typeof value === 'string' && NAIVE_DATE_TIME.test(value)) {
    date = new Date(`${value}Z`)
  } else {
    date = new Date(value)
  }
  return Number.isNaN(date.getTime()) ? null : date
}

export function formatDateTime(value) {
  const date = parseDate(value)
  return date ? dateTime.format(date) : '-'
}

export function formatTime(value) {
  const date = parseDate(value)
  return date ? time.format(date) : '-'
}

// "3 dakika önce", "dün"
export function formatRelative(value, now = Date.now()) {
  const date = parseDate(value)
  if (!date) {
    return '-'
  }
  const seconds = Math.round((date.getTime() - now) / 1000)
  const abs = Math.abs(seconds)
  if (abs < 45) {
    return 'az önce'
  }
  if (abs < 3600) {
    return relative.format(Math.round(seconds / 60), 'minute')
  }
  if (abs < 86400) {
    return relative.format(Math.round(seconds / 3600), 'hour')
  }
  return relative.format(Math.round(seconds / 86400), 'day')
}

// 95 -> "1 dk 35 sn", 7260 -> "2 sa 1 dk"
export function formatDuration(seconds) {
  if (seconds === null || seconds === undefined) {
    return '-'
  }
  const s = Math.max(0, Math.round(seconds))
  if (s < 60) {
    return `${s} sn`
  }
  const minutes = Math.floor(s / 60)
  if (minutes < 60) {
    const rest = s % 60
    return rest ? `${minutes} dk ${rest} sn` : `${minutes} dk`
  }
  const hours = Math.floor(minutes / 60)
  if (hours < 48) {
    const rest = minutes % 60
    return rest ? `${hours} sa ${rest} dk` : `${hours} sa`
  }
  return `${Math.floor(hours / 24)} gün ${hours % 24} sa`
}

export function durationBetween(start, end = new Date()) {
  const a = parseDate(start)
  const b = parseDate(end)
  return a && b ? formatDuration((b.getTime() - a.getTime()) / 1000) : '-'
}

export function formatMs(ms) {
  if (ms === null || ms === undefined) {
    return '-'
  }
  return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(2)} sn`
}

const number = new Intl.NumberFormat('tr-TR', { maximumFractionDigits: 3 })

export function formatPercent(value, digits = 2) {
  if (value === null || value === undefined) {
    return '-'
  }
  return `%${new Intl.NumberFormat('tr-TR', { maximumFractionDigits: digits }).format(value)}`
}

export function formatNumber(value) {
  return value === null || value === undefined ? '-' : number.format(value)
}

export function formatBytes(bytes) {
  if (bytes === null || bytes === undefined) {
    return '-'
  }
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  let value = bytes
  let unit = 0
  while (value >= 1024 && unit < units.length - 1) {
    value /= 1024
    unit += 1
  }
  return `${number.format(unit === 0 ? value : Number(value.toFixed(1)))} ${units[unit]}`
}

// <input type="datetime-local"> (yerel saat) <-> backend (UTC, eksiz)
export function toLocalInputValue(value) {
  const date = parseDate(value)
  if (!date) {
    return ''
  }
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function fromLocalInputValue(value) {
  if (!value) {
    return null
  }
  // "2026-12-10T12:30" yerel saattir; new Date onu yerel olarak okur
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? null : date.toISOString().slice(0, 19)
}
