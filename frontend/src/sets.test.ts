import { expect, test } from 'vitest'
import type { Block, SetLine } from './api'
import { describeLine, formatTarget, paceTable, targetTime, timedSeconds, totalDistance } from './sets'

const line = (changes: Partial<SetLine>): SetLine => ({
  repeats: 1,
  distance: 100,
  stroke: 'FREE',
  kind: 'SWIM',
  sendOffSeconds: null,
  paceDistance: null,
  pacePercent: null,
  note: '',
  ...changes,
})

const blocks: Block[] = [
  { name: 'Warm-up', rounds: 1, lines: [line({ distance: 400 })] },
  {
    name: 'Main set',
    rounds: 3,
    lines: [line({ repeats: 4, distance: 50, sendOffSeconds: 60 }), line({ distance: 100, sendOffSeconds: 120 })],
  },
]

test('adds up distance and time across rounds', () => {
  expect(totalDistance(blocks)).toBe(1300)
  expect(timedSeconds(blocks)).toBe(3 * (4 * 60 + 120))
})

test('works out the time to hold from a race best', () => {
  const at90 = line({ paceDistance: 200, pacePercent: 90 })
  expect(targetTime(at90, 13000)).toBe(7222)
  expect(formatTarget(7222)).toBe('1:12.2')
  expect(formatTarget(5996)).toBe('1:00.0')
  expect(formatTarget(3305)).toBe('33.1')
  expect(targetTime(line({}), 13000)).toBeNull()
})

test('leaves a gap for a swimmer with no best in the race', () => {
  const lines = [line({ paceDistance: 200, pacePercent: 100 }), line({ paceDistance: 100, pacePercent: 100 })]
  const events = [
    { id: 1, distance: 200, stroke: 'FREE', course: 'SCM' },
    { id: 2, distance: 100, stroke: 'FREE', course: 'SCM' },
  ] as const
  const best = { swimmerId: 7, swimmerName: 'Ada Reef', birthYear: 2010, eventId: 1, timeCs: 13000, swumOn: '' }
  expect(paceTable(lines, 'SCM', [...events], [best])).toEqual([
    { swimmerId: 7, swimmerName: 'Ada Reef', targets: [6500, null] },
  ])
})

test('describes a line as a coach would write it', () => {
  expect(describeLine(line({ repeats: 4, distance: 50, kind: 'DRILL', sendOffSeconds: 70 }))).toBe(
    '4 × 50 Free drill on 1:10',
  )
  expect(describeLine(line({ distance: 200, stroke: null }))).toBe('200 choice')
})
