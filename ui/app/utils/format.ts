import type { ActionStatus, RunStatus } from '~/type/lolae'

type Tone = 'neutral' | 'positive' | 'warning' | 'danger' | 'accent'

export function formatDate(iso: string | null | undefined): string {
  if (!iso) return '—'
  const date = new Date(iso)
  return Number.isNaN(date.getTime())
    ? '—'
    : date.toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
}

export function titleCase(value: string | null | undefined): string {
  if (!value) return '—'
  return value.replace(/[-_]/g, ' ').replace(/\b\w/g, c => c.toUpperCase())
}

export function dealHealthTone(health: string | null | undefined): Tone {
  switch (health) {
    case 'STRONG': return 'positive'
    case 'PROMISING': return 'accent'
    case 'AT_RISK': return 'warning'
    case 'STALLED': return 'danger'
    default: return 'neutral'
  }
}

export function runStatusTone(status: RunStatus): Tone {
  switch (status) {
    case 'COMPLETED': return 'positive'
    case 'RUNNING':
    case 'PENDING': return 'accent'
    case 'PENDING_MAPPING': return 'warning'
    case 'FAILED': return 'danger'
    default: return 'neutral'
  }
}

export function actionStatusTone(status: ActionStatus): Tone {
  switch (status) {
    case 'SUCCEEDED': return 'positive'
    case 'SKIPPED': return 'warning'
    case 'FAILED': return 'danger'
    default: return 'neutral'
  }
}
