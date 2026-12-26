import { expect, test } from 'vitest'
import { addDays, formatSendOff, formatTime, isoDay, mondayOf, parseDay, parseSendOff, timeTicks } from './format'

test('writes times as swimmers do', () => {
  expect(formatTime(2831)).toBe('28.31')
  expect(formatTime(6245)).toBe('1:02.45')
  expect(formatTime(6205)).toBe('1:02.05')
  expect(formatTime(102500)).toBe('17:05.00')
})

test('keeps a day the same day', () => {
  expect(isoDay(parseDay('2026-03-01'))).toBe('2026-03-01')
  expect(isoDay(addDays(parseDay('2026-02-28'), 1))).toBe('2026-03-01')
})

test('starts weeks on Monday', () => {
  expect(isoDay(mondayOf(parseDay('2026-03-15')))).toBe('2026-03-09')
  expect(isoDay(mondayOf(parseDay('2026-03-16')))).toBe('2026-03-16')
})

test('covers the range with round ticks', () => {
  expect(timeTicks(6245, 6510)).toEqual([6200, 6300, 6400, 6500, 6600])
  expect(timeTicks(3000, 3000)).toEqual([3000, 3010])
})

test('reads send-offs the way coaches write them', () => {
  expect(parseSendOff('1:40')).toBe(100)
  expect(parseSendOff(':45')).toBe(45)
  expect(parseSendOff('90')).toBe(90)
  expect(parseSendOff('1:75')).toBeNull()
  expect(parseSendOff('soon')).toBeNull()
  expect(formatSendOff(100)).toBe('1:40')
  expect(formatSendOff(45)).toBe('0:45')
})
