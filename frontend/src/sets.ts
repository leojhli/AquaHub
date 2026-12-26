import type { Block, Course, Kind, SetLine, Stroke, SwimEvent, SwimmerBest } from './api'
import { formatSendOff, strokeNames } from './format'

export const kindNames: Record<Kind, string> = { SWIM: 'Swim', KICK: 'Kick', PULL: 'Pull', DRILL: 'Drill' }

export function blockDistance(block: Block) {
  return block.rounds * block.lines.reduce((sum, line) => sum + line.repeats * line.distance, 0)
}

export function totalDistance(blocks: Block[]) {
  return blocks.reduce((sum, block) => sum + blockDistance(block), 0)
}

/** How long the lines that have a send-off take. Lines without one aren't counted. */
export function timedSeconds(blocks: Block[]) {
  return blocks.reduce(
    (sum, b) => sum + b.rounds * b.lines.reduce((s, l) => s + l.repeats * (l.sendOffSeconds ?? 0), 0),
    0,
  )
}

export function unitOf(course: Course) {
  return course === 'SCY' ? 'yd' : 'm'
}

/** For example "4 × 50 Free drill on 1:10". */
export function describeLine(line: SetLine) {
  const swim = `${line.repeats > 1 ? `${line.repeats} × ` : ''}${line.distance}`
  const stroke = line.stroke ? strokeNames[line.stroke] : 'choice'
  const kind = line.kind === 'SWIM' ? '' : ` ${kindNames[line.kind].toLowerCase()}`
  const sendOff = line.sendOffSeconds ? ` on ${formatSendOff(line.sendOffSeconds)}` : ''
  return `${swim} ${stroke}${kind}${sendOff}`
}

export function describePace(line: SetLine) {
  return line.paceDistance && line.stroke
    ? `${line.pacePercent}% of ${line.paceDistance} ${strokeNames[line.stroke]} speed`
    : ''
}

/**
 * The time to hold for each repeat, in hundredths of a second. A best of 2:10.00 for 200 is 1:05.00 per
 * 100 at full speed, so 90% of that speed is 1:05.00 / 0.9 = 1:12.22 per 100.
 */
export function targetTime(line: SetLine, bestCs: number) {
  if (!line.paceDistance || !line.pacePercent) return null
  return Math.round(((bestCs / line.paceDistance) * line.distance * 100) / line.pacePercent)
}

/** 7222 is written 1:12.2, because nobody reads hundredths off a pace clock. */
export function formatTarget(cs: number) {
  const tenths = Math.round(cs / 10)
  const minutes = Math.floor(tenths / 600)
  const seconds = Math.floor(tenths / 10) % 60
  return minutes > 0
    ? `${minutes}:${String(seconds).padStart(2, '0')}.${tenths % 10}`
    : `${seconds}.${tenths % 10}`
}

function paceEvent(events: SwimEvent[], line: SetLine, course: Course) {
  return events.find((e) => e.distance === line.paceDistance && e.stroke === line.stroke && e.course === course)
}

export type PaceRow = { swimmerId: number; swimmerName: string; targets: (number | null)[] }

/** Each swimmer's target for each line that has a pace. A target is null without a best in that race. */
export function paceTable(lines: SetLine[], course: Course, events: SwimEvent[], bests: SwimmerBest[]): PaceRow[] {
  const swimmers = new Map(bests.map((b) => [b.swimmerId, b.swimmerName]))
  return [...swimmers].map(([swimmerId, swimmerName]) => ({
    swimmerId,
    swimmerName,
    targets: lines.map((line) => {
      const event = paceEvent(events, line, course)
      const best = bests.find((b) => b.swimmerId === swimmerId && b.eventId === event?.id)
      return best ? targetTime(line, best.timeCs) : null
    }),
  }))
}

/** The races that a stroke's pace can be based on. */
export function paceDistances(events: SwimEvent[], stroke: Stroke, course: Course) {
  return events.filter((e) => e.stroke === stroke && e.course === course).map((e) => e.distance)
}
