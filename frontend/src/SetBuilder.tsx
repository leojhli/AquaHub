import { ApiError, type Block, type Course, type Kind, type SetLine, type Stroke, type SwimEvent } from './api'
import { formatSendOff, parseSendOff, strokeNames } from './format'
import { blockDistance, kindNames, paceDistances, timedSeconds, totalDistance, unitOf } from './sets'

/** While a coach is typing, number boxes hold text, which may be empty or half finished. */
export type DraftLine = {
  key: string
  repeats: string
  distance: string
  stroke: Stroke | ''
  kind: Kind
  sendOff: string
  paceDistance: string
  pacePercent: string
  note: string
}
export type DraftBlock = { key: string; name: string; rounds: string; lines: DraftLine[] }

const newKey = () => Math.random().toString(36).slice(2)

function newLine(): DraftLine {
  return {
    key: newKey(),
    repeats: '1',
    distance: '100',
    stroke: 'FREE',
    kind: 'SWIM',
    sendOff: '',
    paceDistance: '',
    pacePercent: '85',
    note: '',
  }
}

export function newBlock(name: string): DraftBlock {
  return { key: newKey(), name, rounds: '1', lines: [newLine()] }
}

export function draftOf(blocks: Block[]): DraftBlock[] {
  return blocks.map((block) => ({
    key: newKey(),
    name: block.name,
    rounds: String(block.rounds),
    lines: block.lines.map((line) => ({
      key: newKey(),
      repeats: String(line.repeats),
      distance: String(line.distance),
      stroke: line.stroke ?? '',
      kind: line.kind,
      sendOff: line.sendOffSeconds ? formatSendOff(line.sendOffSeconds) : '',
      paceDistance: line.paceDistance ? String(line.paceDistance) : '',
      pacePercent: line.pacePercent ? String(line.pacePercent) : '85',
      note: line.note,
    })),
  }))
}

const canHavePace = (line: DraftLine) => line.stroke !== '' && line.kind === 'SWIM'

function toLine(line: DraftLine): SetLine {
  const paced = canHavePace(line) && line.paceDistance !== ''
  return {
    repeats: Number(line.repeats),
    distance: Number(line.distance),
    stroke: line.stroke || null,
    kind: line.kind,
    sendOffSeconds: line.sendOff.trim() ? parseSendOff(line.sendOff) : null,
    paceDistance: paced ? Number(line.paceDistance) : null,
    pacePercent: paced ? Number(line.pacePercent) : null,
    note: line.note.trim(),
  }
}

function toBlocks(draft: DraftBlock[]): Block[] {
  return draft.map((b) => ({ name: b.name.trim(), rounds: Number(b.rounds), lines: b.lines.map(toLine) }))
}

/** Turns the draft into sets to save, or says what is wrong with it. */
export function readDraft(draft: DraftBlock[]): Block[] {
  for (const line of draft.flatMap((b) => b.lines)) {
    if (line.sendOff.trim() && parseSendOff(line.sendOff) === null)
      throw new ApiError(`Write the send-off "${line.sendOff}" like 1:40 or :45.`, 400)
  }
  return toBlocks(draft)
}

/** Clears any pace based on a race that the line's stroke doesn't have in this pool, such as a 400 fly. */
export function fitPaces(draft: DraftBlock[], events: SwimEvent[], course: Course): DraftBlock[] {
  const fits = (line: DraftLine) =>
    line.stroke !== '' && paceDistances(events, line.stroke, course).includes(Number(line.paceDistance))
  return draft.map((b) => ({ ...b, lines: b.lines.map((l) => (fits(l) ? l : { ...l, paceDistance: '' })) }))
}

/** Moves one item of a list by one place, or returns the list as it was at either end. */
function move<T>(list: T[], index: number, by: -1 | 1) {
  const target = index + by
  if (target < 0 || target >= list.length) return list
  const moved = list.toSpliced(index, 1)
  moved.splice(target, 0, list[index]!)
  return moved
}

export function SetBuilder({
  blocks,
  onChange,
  course,
  events,
}: {
  blocks: DraftBlock[]
  onChange: (blocks: DraftBlock[]) => void
  course: Course
  events: SwimEvent[]
}) {
  const current = toBlocks(blocks)
  const unit = unitOf(course)
  const minutes = Math.round(timedSeconds(current) / 60)
  const changeBlock = (index: number, changes: Partial<DraftBlock>) =>
    onChange(fitPaces(blocks.map((b, i) => (i === index ? { ...b, ...changes } : b)), events, course))

  return (
    <section>
      <div className="title total">
        <h2>Sets</h2>
        <p role="status">
          <strong>
            {totalDistance(current).toLocaleString()} {unit}
          </strong>
          {minutes > 0 && <span className="quiet"> Send-offs add up to {minutes} min</span>}
        </p>
      </div>
      {blocks.map((block, i) => (
        <fieldset key={block.key}>
          <legend className="hidden">{block.name || `Part ${i + 1}`}</legend>
          <div className="block-head">
            <label>
              Part
              <input
                value={block.name}
                maxLength={60}
                required
                onChange={(e) => changeBlock(i, { name: e.target.value })}
              />
            </label>
            <label>
              Rounds
              <input
                type="number"
                min={1}
                max={50}
                required
                value={block.rounds}
                onChange={(e) => changeBlock(i, { rounds: e.target.value })}
              />
            </label>
            <span className="quiet time">
              {blockDistance(current[i]!).toLocaleString()} {unit}
            </span>
            <ItemButtons
              name={block.name || 'part'}
              first={i === 0}
              last={i === blocks.length - 1}
              onMove={(by) => onChange(move(blocks, i, by))}
              onRemove={() => onChange(blocks.toSpliced(i, 1))}
            />
          </div>
          {block.lines.map((line, j) => (
            <LineEditor
              key={line.key}
              line={line}
              name={`${block.name || 'part'} line ${j + 1}`}
              races={line.stroke ? paceDistances(events, line.stroke, course) : []}
              first={j === 0}
              last={j === block.lines.length - 1}
              onChange={(changes) =>
                changeBlock(i, { lines: block.lines.map((l, k) => (k === j ? { ...l, ...changes } : l)) })
              }
              onMove={(by) => changeBlock(i, { lines: move(block.lines, j, by) })}
              onRemove={block.lines.length > 1 ? () => changeBlock(i, { lines: block.lines.toSpliced(j, 1) }) : undefined}
            />
          ))}
          <button
            type="button"
            className="small"
            onClick={() =>
              // The next line usually resembles the one above it.
              changeBlock(i, { lines: [...block.lines, { ...(block.lines.at(-1) ?? newLine()), key: newKey(), note: '' }] })
            }
          >
            Add line
          </button>
        </fieldset>
      ))}
      <div className="actions">
        <button type="button" onClick={() => onChange([...blocks, newBlock('')])}>
          Add part
        </button>
      </div>
    </section>
  )
}

function LineEditor({
  line,
  name,
  races,
  first,
  last,
  onChange,
  onMove,
  onRemove,
}: {
  line: DraftLine
  name: string
  races: number[]
  first: boolean
  last: boolean
  onChange: (changes: Partial<DraftLine>) => void
  onMove: (by: -1 | 1) => void
  onRemove?: () => void
}) {
  return (
    <div className="line" role="group" aria-label={name}>
      <label className="number">
        Repeats
        <input
          type="number"
          min={1}
          max={100}
          required
          value={line.repeats}
          onChange={(e) => onChange({ repeats: e.target.value })}
        />
      </label>
      <label className="number">
        Distance
        <input
          type="number"
          min={5}
          max={5000}
          step={5}
          required
          value={line.distance}
          onChange={(e) => onChange({ distance: e.target.value })}
        />
      </label>
      <label>
        Stroke
        <select value={line.stroke} onChange={(e) => onChange({ stroke: e.target.value as Stroke | '' })}>
          {Object.entries(strokeNames).map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
          <option value="">Choice</option>
        </select>
      </label>
      <label>
        Type
        <select value={line.kind} onChange={(e) => onChange({ kind: e.target.value as Kind })}>
          {Object.entries(kindNames).map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </select>
      </label>
      <label className="number">
        Send-off
        <input value={line.sendOff} placeholder="1:40" onChange={(e) => onChange({ sendOff: e.target.value })} />
      </label>
      {canHavePace(line) && (
        <label>
          Pace from
          <select value={line.paceDistance} onChange={(e) => onChange({ paceDistance: e.target.value })}>
            <option value="">No pace</option>
            {races.map((distance) => (
              <option key={distance} value={distance}>
                {distance} best
              </option>
            ))}
          </select>
        </label>
      )}
      {canHavePace(line) && line.paceDistance && (
        <label className="number">
          % speed
          <input
            type="number"
            min={50}
            max={120}
            required
            value={line.pacePercent}
            onChange={(e) => onChange({ pacePercent: e.target.value })}
          />
        </label>
      )}
      <label className="note">
        Note
        <input value={line.note} maxLength={200} onChange={(e) => onChange({ note: e.target.value })} />
      </label>
      <ItemButtons name={name} first={first} last={last} onMove={onMove} onRemove={onRemove} />
    </div>
  )
}

function ItemButtons({
  name,
  first,
  last,
  onMove,
  onRemove,
}: {
  name: string
  first: boolean
  last: boolean
  onMove: (by: -1 | 1) => void
  onRemove?: () => void
}) {
  return (
    <span className="item-buttons">
      <button type="button" className="small" disabled={first} aria-label={`Move ${name} up`} onClick={() => onMove(-1)}>
        ↑
      </button>
      <button type="button" className="small" disabled={last} aria-label={`Move ${name} down`} onClick={() => onMove(1)}>
        ↓
      </button>
      <button type="button" className="small" disabled={!onRemove} aria-label={`Remove ${name}`} onClick={onRemove}>
        ×
      </button>
    </span>
  )
}
