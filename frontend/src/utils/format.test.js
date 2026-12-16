import { describe, expect, it } from 'vitest'
import {
  formatBytes,
  formatDuration,
  formatMs,
  formatPercent,
  formatRelative,
  fromLocalInputValue,
  parseDate,
  toLocalInputValue,
} from './format'
import { describeTimelineEntry } from './labels'

describe('format', () => {
  it('süreleri okunur yazar', () => {
    expect(formatDuration(45)).toBe('45 sn')
    expect(formatDuration(95)).toBe('1 dk 35 sn')
    expect(formatDuration(7260)).toBe('2 sa 1 dk')
    expect(formatDuration(3 * 86400 + 3600)).toBe('3 gün 1 sa')
    expect(formatDuration(null)).toBe('-')
  })

  it('milisaniye ve yüzdeyi Türkçe biçimler', () => {
    expect(formatMs(85)).toBe('85 ms')
    expect(formatMs(1500)).toBe('1.50 sn')
    expect(formatPercent(99.5)).toBe('%99,5')
    expect(formatPercent(null)).toBe('-')
  })

  it('bayt boyutlarını çevirir', () => {
    expect(formatBytes(512)).toBe('512 B')
    expect(formatBytes(37596)).toBe('36,7 KB')
    expect(formatBytes(1048576)).toBe('1 MB')
  })

  it('backend zamanlarını (eksiz) UTC olarak okur', () => {
    expect(parseDate('2026-12-10T09:30:00').toISOString()).toBe('2026-12-10T09:30:00.000Z')
    expect(parseDate('2026-12-10T09:30:00.123456').toISOString()).toBe('2026-12-10T09:30:00.123Z')
    // Eki olan zamanlar olduğu gibi
    expect(parseDate('2026-12-10T09:30:00+03:00').toISOString()).toBe('2026-12-10T06:30:00.000Z')
    expect(parseDate('bozuk')).toBeNull()
    expect(parseDate(null)).toBeNull()
  })

  it('göreli zamanı UTC zamanlarla hesaplar', () => {
    const now = Date.parse('2026-12-10T12:00:00Z')
    expect(formatRelative('2026-12-10T11:59:50', now)).toBe('az önce')
    expect(formatRelative('2026-12-10T11:55:00', now)).toBe('5 dakika önce')
    expect(formatRelative('2026-12-09T12:00:00', now)).toBe('dün')
  })

  it('formdaki yerel zamanı UTC olarak gönderir ve geri çevirir', () => {
    const local = '2026-12-10T12:30'
    const utc = fromLocalInputValue(local)
    expect(utc).toBe(new Date(local).toISOString().slice(0, 19))
    expect(toLocalInputValue(utc)).toBe(local)
    expect(fromLocalInputValue('')).toBeNull()
  })
})

describe('describeTimelineEntry', () => {
  it('sistem kayıtlarındaki enum adlarını Türkçeleştirir', () => {
    expect(describeTimelineEntry({ type: 'STATUS_CHANGE', message: 'Durum: IN_PROGRESS -> RESOLVED' })).toBe(
      'Durum: Müdahale ediliyor → Çözüldü',
    )
    expect(describeTimelineEntry({ type: 'CREATED', message: 'Incident açıldı (öncelik: HIGH)' })).toBe('Incident açıldı (öncelik: Yüksek)')
  })

  it('kullanıcı notlarına dokunmaz', () => {
    const note = 'OPEN portu HIGH yük altında -> kapandı'
    expect(describeTimelineEntry({ type: 'NOTE', message: note })).toBe(note)
  })
})
