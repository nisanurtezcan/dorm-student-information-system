import type { MaintenanceItem, PaymentMethod, Roommate } from './types'

export const METHOD_LABEL: Record<PaymentMethod, string> = {
  CASH: 'Cash',
  CARD: 'Card',
  BANK_TRANSFER: 'Bank transfer',
  POST_OFFICE: 'Post office',
}

export function locationText(m: MaintenanceItem): string {
  return [m.roomLabel && `Room ${m.roomLabel}`, m.location].filter(Boolean).join(' · ') || '-'
}

export const formatDateTime = (iso: string) =>
  new Date(iso).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' })

export function roommatesText(list: Roommate[] | undefined): string {
  if (!list || list.length === 0) return '-'
  return list.map((r) => `${r.name} (${r.startDate} to ${r.endDate})`).join(', ')
}

export const levelLabel = (level: number | null): string =>
  level === null ? 'Standard' : level === 1 ? 'Alone (1)' : `${level} per room`

export const formatDate = (iso: string) =>
  new Date(iso + 'T00:00:00').toLocaleDateString('en-GB', {
    weekday: 'short', day: 'numeric', month: 'short', year: 'numeric',
  })
