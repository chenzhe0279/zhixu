export type Direction = 'up' | 'down' | 'left' | 'right'

export function addTile(grid: number[]) {
  const free = grid.map((n, i) => (n === 0 ? i : -1)).filter((i) => i >= 0)
  if (free.length) grid[free[Math.floor(Math.random() * free.length)]] = Math.random() < 0.9 ? 2 : 4
}

export function slide(grid: number[], direction: Direction) {
  const next = Array<number>(16).fill(0)
  let points = 0
  for (let row = 0; row < 4; row++) {
    const positions = Array.from({ length: 4 }, (_, col) => {
      if (direction === 'left') return row * 4 + col
      if (direction === 'right') return row * 4 + 3 - col
      if (direction === 'up') return col * 4 + row
      return (3 - col) * 4 + row
    })
    const values = positions.map((index) => grid[index]).filter(Boolean)
    let dest = 0
    for (let i = 0; i < values.length; i++) {
      let value = values[i]
      if (value === values[i + 1]) {
        i++
        value *= 2
        points += value
      }
      next[positions[dest++]] = value
    }
  }
  return { grid: next, points, changed: next.some((value, i) => value !== grid[i]) }
}

export function stuck(grid: number[]) {
  return grid.every((n, i) => n !== 0 && (i % 4 === 3 || n !== grid[i + 1]) && n !== grid[i + 4])
}
