import { useCallback, useEffect, useState } from 'react'

export type Role = 'COACH' | 'SWIMMER'
export type Me = {
  username: string
  displayName: string
  role: Role
  swimmerId: number | null
  mustChangePassword: boolean
}
export type Group = { id: number; name: string; description: string; swimmerCount: number }
export type Swimmer = {
  id: number
  firstName: string
  lastName: string
  birthYear: number
  groupId: number | null
  groupName: string | null
  username: string | null
  consentOn: string | null
  consentBy: string
  leftOn: string | null
}
export type Coach = { id: number; displayName: string; username: string; you: boolean }
export type IssuedLogin = { username: string; temporaryPassword: string }
export type Kind = 'SWIM' | 'KICK' | 'PULL' | 'DRILL'
/** One line of a set. A null stroke is the swimmer's choice. */
export type SetLine = {
  repeats: number
  distance: number
  stroke: Stroke | null
  kind: Kind
  sendOffSeconds: number | null
  paceDistance: number | null
  pacePercent: number | null
  note: string
}
export type Block = { name: string; rounds: number; lines: SetLine[] }
export type Practice = {
  id: number
  groupId: number
  groupName: string
  title: string
  practiceDate: string
  startTime: string
  durationMinutes: number
  location: string
  notes: string
  course: Course
  sets: Block[]
  distance: number
}
export type Attendance = { swimmerId: number; swimmerName: string; present: boolean | null }
export type AttendanceCount = { marked: number; present: number }
export type Course = 'SCM' | 'LCM' | 'SCY'
export type Stroke = 'FREE' | 'BACK' | 'BREAST' | 'FLY' | 'IM'
export type SwimEvent = { id: number; distance: number; stroke: Stroke; course: Course }
export type SwimTime = {
  id: number
  eventId: number
  timeCs: number
  swumOn: string
  meet: string
  previousBestCs: number | null
}
export type PersonalBest = {
  eventId: number
  timeCs: number
  swumOn: string
  meet: string
  swims: number
  firstCs: number
}
export type RecentBest = {
  id: number
  swimmerId: number
  swimmerName: string
  eventId: number
  timeCs: number
  previousBestCs: number
  swumOn: string
}
export type SwimmerBest = {
  swimmerId: number
  swimmerName: string
  birthYear: number
  eventId: number
  timeCs: number
  swumOn: string
}
export type ActivityEntry = {
  id: number
  at: string
  coach: string
  action: string
  swimmerId: number | null
  swimmerName: string | null
}
export type RosterRow = {
  line: number
  swimmerName: string
  birthYear: string
  groupName: string
  status: 'OK' | 'DUPLICATE' | 'PROBLEM'
  problem: string | null
}
export type ImportRow = {
  line: number
  swimmerName: string
  eventId: number | null
  time: string | null
  swumOn: string | null
  status: 'OK' | 'DUPLICATE' | 'PROBLEM'
  problem: string | null
}
export type ImportResult = { importId: number | null; rows: ImportRow[] }
export type PastImport = {
  id: number
  fileName: string
  importedAt: string
  importedBy: string | null
  timeCount: number
}

/** An error whose message can be shown to the person as it is. */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message)
  }
}

let onSignedOut = () => {}

/** Registers what to do when the server says the session has ended. */
export function whenSignedOut(callback: () => void) {
  onSignedOut = callback
}

function csrfToken() {
  return document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1] ?? ''
}

export async function api<T>(method: 'GET' | 'POST' | 'PUT' | 'DELETE', path: string, body?: object): Promise<T> {
  const headers: Record<string, string> = {}
  if (method !== 'GET') headers['X-XSRF-TOKEN'] = decodeURIComponent(csrfToken())
  if (body && !(body instanceof FormData)) headers['Content-Type'] = 'application/json'

  let response: Response
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers,
      body: body instanceof FormData ? body : body && JSON.stringify(body),
    })
  } catch {
    throw new ApiError("Can't reach the server. Check your connection and try again.", 0)
  }
  if (!response.ok) {
    if (response.status === 401 && !path.startsWith('/auth/')) onSignedOut()
    const problem = await response.json().catch(() => null)
    const fallback =
      response.status === 413 ? 'That file is over 1 MB. Split it into smaller files.' : 'Something went wrong. Try again.'
    throw new ApiError((response.status < 500 && response.status !== 413 && problem?.detail) || fallback, response.status)
  }
  const text = await response.text()
  return (text ? JSON.parse(text) : undefined) as T
}

export function messageOf(error: unknown) {
  return error instanceof ApiError ? error.message : 'Something went wrong. Try again.'
}

/**
 * Loads a path, and loads it again on reload(). Nothing is shown from a path that is no longer wanted.
 * A null path loads nothing, for when the path isn't known yet.
 */
export function useLoad<T>(path: string | null) {
  const [state, setState] = useState<{ path: string | null; data?: T; error?: string }>({ path })
  const [version, setVersion] = useState(0)

  useEffect(() => {
    if (path === null) return
    let wanted = true
    api<T>('GET', path).then(
      (data) => wanted && setState({ path, data }),
      (error) => wanted && setState({ path, error: messageOf(error) }),
    )
    return () => {
      wanted = false
    }
  }, [path, version])

  const reload = useCallback(() => setVersion((v) => v + 1), [])
  const current = state.path === path ? state : undefined
  return { data: current?.data, error: current?.error, reload }
}
