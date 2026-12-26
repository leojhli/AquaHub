import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { SwimTime } from './api'
import { formatDay, formatTime, parseDay, timeTicks } from './format'

const ink = '#5b6b76'
const grid = '#e3e9ed'
const series = '#257de0'
const surface = '#ffffff'

type Point = { at: number; cs: number; swim: SwimTime }

/** Times for one event, oldest to newest. The personal best is ringed and labeled. */
export function ProgressChart({ swims, label }: { swims: SwimTime[]; label: string }) {
  const points: Point[] = swims
    .toSorted((a, b) => a.swumOn.localeCompare(b.swumOn) || a.id - b.id)
    .map((swim) => ({ at: parseDay(swim.swumOn).getTime(), cs: swim.timeCs, swim }))
  const best = Math.min(...points.map((p) => p.cs))
  const bestIndex = points.findIndex((p) => p.cs === best)
  const slowest = Math.max(...points.map((p) => p.cs))
  // The room below the best swim holds its label.
  const room = Math.max((slowest - best) * 0.25, 10)
  const ticks = timeTicks(best - room, slowest)

  return (
    <figure className="chart">
      <figcaption className="quiet">Lower is faster.</figcaption>
      <ResponsiveContainer width="100%" height={260}>
        <LineChart data={points} margin={{ top: 12, right: 36, bottom: 16, left: 4 }} title={label}>
          <CartesianGrid vertical={false} stroke={grid} />
          <XAxis
            dataKey="at"
            type="number"
            scale="time"
            domain={['dataMin', 'dataMax']}
            tickFormatter={(at) => new Date(at).toLocaleDateString(undefined, { month: 'short', year: '2-digit' })}
            minTickGap={40}
            tick={{ fill: ink, fontSize: 12 }}
            tickLine={false}
            axisLine={{ stroke: grid }}
            tickMargin={8}
            padding={{ left: 12, right: 12 }}
          />
          <YAxis
            domain={[ticks[0]!, ticks.at(-1)!]}
            ticks={ticks}
            tickFormatter={formatTime}
            width={62}
            tick={{ fill: ink, fontSize: 12 }}
            tickLine={false}
            axisLine={false}
          />
          <Tooltip
            cursor={{ stroke: ink, strokeWidth: 1 }}
            isAnimationActive={false}
            content={({ active, payload }) => {
              const point = active ? (payload[0]?.payload as Point | undefined) : undefined
              if (!point) return null
              return (
                <div className="tooltip">
                  <strong className="time">{formatTime(point.cs)}</strong>
                  <span>{formatDay(point.swim.swumOn)}</span>
                  {point.swim.meet && <span>{point.swim.meet}</span>}
                </div>
              )
            }}
          />
          <Line
            dataKey="cs"
            type="linear"
            stroke={series}
            strokeWidth={2}
            isAnimationActive={false}
            activeDot={{ r: 6, fill: series, stroke: surface, strokeWidth: 2 }}
            dot={({ cx, cy, index }) =>
              index === bestIndex ? (
                <g key={index}>
                  <circle cx={cx} cy={cy} r={6} fill={surface} stroke={series} strokeWidth={3} />
                  <text x={cx} y={cy! + 22} textAnchor="middle" className="best-label">
                    Best {formatTime(best)}
                  </text>
                </g>
              ) : (
                <circle key={index} cx={cx} cy={cy} r={4} fill={series} stroke={surface} strokeWidth={2} />
              )
            }
          />
        </LineChart>
      </ResponsiveContainer>
    </figure>
  )
}
