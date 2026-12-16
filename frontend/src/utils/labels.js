/**
 * Backend enum değerlerinin Türkçe karşılıkları ve durum tonları.
 * tone: good | warning | serious | critical | neutral | info
 */

export const healthStatus = {
  HEALTHY: { label: 'Sağlıklı', tone: 'good' },
  DEGRADED: { label: 'Yavaş', tone: 'warning' },
  DOWN: { label: 'Erişilemiyor', tone: 'critical' },
  UNKNOWN: { label: 'Bilinmiyor', tone: 'neutral' },
}

export const alertSeverity = {
  CRITICAL: { label: 'Kritik', tone: 'critical' },
  WARNING: { label: 'Uyarı', tone: 'warning' },
  INFO: { label: 'Bilgi', tone: 'info' },
}

export const alertStatus = {
  OPEN: { label: 'Açık', tone: 'critical' },
  ACKNOWLEDGED: { label: 'Onaylandı', tone: 'warning' },
  RESOLVED: { label: 'Çözüldü', tone: 'good' },
}

export const alertSource = {
  HEALTH_CHECK: 'Sağlık kontrolü',
  PROMETHEUS: 'Prometheus',
}

export const incidentStatus = {
  OPEN: { label: 'Açık', tone: 'critical' },
  ACKNOWLEDGED: { label: 'Onaylandı', tone: 'serious' },
  IN_PROGRESS: { label: 'Müdahale ediliyor', tone: 'warning' },
  RESOLVED: { label: 'Çözüldü', tone: 'good' },
  CLOSED: { label: 'Kapatıldı', tone: 'neutral' },
}

export const incidentPriority = {
  CRITICAL: { label: 'Kritik', tone: 'critical' },
  HIGH: { label: 'Yüksek', tone: 'serious' },
  MEDIUM: { label: 'Orta', tone: 'warning' },
  LOW: { label: 'Düşük', tone: 'neutral' },
}

export const environment = {
  PRODUCTION: 'Production',
  STAGING: 'Staging',
  DEVELOPMENT: 'Development',
}

export const role = {
  ADMIN: 'Admin',
  OPERATOR: 'Operator',
  VIEWER: 'Viewer',
}

export const sliType = {
  AVAILABILITY: 'Erişilebilirlik',
  LATENCY: 'Gecikme',
}

export const sloState = {
  MET: { label: 'Hedefte', tone: 'good' },
  AT_RISK: { label: 'Risk altında', tone: 'warning' },
  BREACHED: { label: 'Hedef aşıldı', tone: 'critical' },
  NO_DATA: { label: 'Veri yok', tone: 'neutral' },
}

export const backupStatus = {
  SUCCEEDED: { label: 'Başarılı', tone: 'good' },
  RUNNING: { label: 'Sürüyor', tone: 'info' },
  FAILED: { label: 'Başarısız', tone: 'critical' },
}

export const incidentUpdateType = {
  CREATED: 'Açıldı',
  NOTE: 'Not',
  STATUS_CHANGE: 'Durum',
  PRIORITY_CHANGE: 'Öncelik',
  ASSIGNMENT: 'Atama',
}

export const auditAction = {
  LOGIN_SUCCEEDED: 'Giriş yapıldı',
  LOGIN_FAILED: 'Hatalı giriş',
  USER_CREATED: 'Kullanıcı eklendi',
  USER_UPDATED: 'Kullanıcı güncellendi',
  INCIDENT_CREATED: 'Incident açıldı',
  INCIDENT_UPDATED: 'Incident güncellendi',
  INCIDENT_DELETED: 'Incident silindi',
  INCIDENT_NOTE_ADDED: 'Not eklendi',
  POSTMORTEM_SAVED: 'Post-mortem kaydedildi',
  SERVICE_CREATED: 'Servis eklendi',
  SERVICE_UPDATED: 'Servis güncellendi',
  ALERT_ACKNOWLEDGED: 'Alarm onaylandı',
  ALERT_RESOLVED: 'Alarm çözüldü',
  ALERT_INCIDENT_CREATED: 'Alarmdan incident açıldı',
  SLO_CREATED: 'SLO eklendi',
  SLO_UPDATED: 'SLO güncellendi',
  SLO_DELETED: 'SLO silindi',
  BACKUP_RECORDED: 'Yedek kaydedildi',
  BACKUP_UPDATED: 'Yedek güncellendi',
}

// Select bileşenleri için [{value, label}]
export function options(map) {
  return Object.entries(map).map(([value, entry]) => ({
    value,
    label: typeof entry === 'string' ? entry : entry.label,
  }))
}

export function labelOf(map, value) {
  const entry = map[value]
  if (!entry) {
    return value ?? '-'
  }
  return typeof entry === 'string' ? entry : entry.label
}

/**
 * Backend zaman çizelgesi sistem kayıtlarını "Durum: OPEN -> RESOLVED" biçiminde yazar.
 * Ekranda enum adları Türkçe etiketlere çevrilir; kullanıcı notlarına dokunulmaz.
 * (Durum ve öncelik değerleri çakışmadığı için tek tablo yeterli.)
 */
const timelineValues = { ...incidentStatus, ...incidentPriority }

export function describeTimelineEntry(entry) {
  if (entry.type === 'NOTE') {
    return entry.message
  }
  return entry.message
    .replace(/\b(OPEN|ACKNOWLEDGED|IN_PROGRESS|RESOLVED|CLOSED|LOW|MEDIUM|HIGH|CRITICAL)\b/g, (value) => timelineValues[value].label)
    .replace(/ -> /g, ' → ')
}
