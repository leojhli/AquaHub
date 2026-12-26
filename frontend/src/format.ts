import type { Course, Stroke, SwimEvent } from './api'

/** 6245 hundredths of a second is written 1:02.45. */
export function formatTime(cs: number) {
  const minutes = Math.floor(cs / 6000)
  const seconds = Math.floor(cs / 100) % 60
  const hundredths = String(cs % 100).padStart(2, '0')
  return minutes > 0
    ? `${minutes}:${String(seconds).padStart(2, '0')}.${hundredths}`
    : `${seconds}.${hundredths}`
}

export const strokeNames: Record<Stroke, string> = {
  FREE: 'Free',
  BACK: 'Back',
  BREAST: 'Breast',
  FLY: 'Fly',
  IM: 'IM',
}

export const courseNames: Record<Course, string> = {
  SCM: '25 m pool',
  LCM: '50 m pool',
  SCY: '25 yd pool',
}

export function eventName(event: SwimEvent) {
  return `${event.distance} ${strokeNames[event.stroke]}`
}

/** Reads 2026-03-14 as that day on this device, not as midnight UTC, which can be the day before. */
export function parseDay(iso: string) {
  const [year = 0, month = 1, day = 1] = iso.split('-').map(Number)
  return new Date(year, month - 1, day)
}

export function isoDay(date: Date) {
  return [
    date.getFullYear(),
    String(date.getMonth() + 1).padStart(2, '0'),
    String(date.getDate()).padStart(2, '0'),
  ].join('-')
}

export function addDays(date: Date, days: number) {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate() + days)
}

export function mondayOf(date: Date) {
  return addDays(date, -((date.getDay() + 6) % 7))
}

export function formatDay(iso: string) {
  return parseDay(iso).toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' })
}

export function formatWeekday(iso: string) {
  return parseDay(iso).toLocaleDateString(undefined, { weekday: 'long', month: 'short', day: 'numeric' })
}

/** 05:45:00 is written the way this device writes times of day. */
export function formatClock(time: string) {
  const [hours = 0, minutes = 0] = time.split(':').map(Number)
  return new Date(2000, 0, 1, hours, minutes).toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' })
}

export function count(n: number, one: string, many = `${one}s`) {
  return `${n.toLocaleString()} ${n === 1 ? one : many}`
}

/** Evenly spaced round times that cover the range, for a chart's axis. */
export function timeTicks(min: number, max: number) {
  const steps = [10, 20, 50, 100, 200, 500, 1000, 2000, 3000, 6000, 12000]
  const step = steps.find((s) => (max - min) / s <= 4) ?? 30000
  const first = Math.floor(min / step) * step
  const last = Math.max(Math.ceil(max / step) * step, first + step)
  return Array.from({ length: Math.round((last - first) / step) + 1 }, (_, i) => first + i * step)
}

/** 100 seconds is written 1:40, as on a pace clock. */
export function formatSendOff(seconds: number) {
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`
}

/** Reads 1:40, :40 or 100 as seconds. Returns null for anything else. */
export function parseSendOff(text: string) {
  const match = text.trim().match(/^(?:(\d{0,2}):(\d{2})|(\d{1,4}))$/)
  if (!match) return null
  if (match[3]) return Number(match[3])
  const seconds = Number(match[2])
  return seconds < 60 ? Number(match[1] || 0) * 60 + seconds : null
}
