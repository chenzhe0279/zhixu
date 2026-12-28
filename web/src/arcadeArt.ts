// Pixel artwork drawn once at the game's native resolution.
export const width = 320
export const height = 180
type Brush = CanvasRenderingContext2D

function block(ctx: Brush, color: string, x: number, y: number, w: number, h: number) {
  ctx.fillStyle = color
  ctx.fillRect(Math.round(x), Math.round(y), w, h)
}
function sprite(
  ctx: Brush,
  art: string[],
  palette: Record<string, string>,
  x: number,
  y: number,
  size: number,
) {
  const left = Math.round(x - (art[0].length * size) / 2)
  const top = Math.round(y - (art.length * size) / 2)
  art.forEach((row, j) => {
    for (let i = 0; i < row.length; i++) {
      const color = palette[row[i]]
      if (color) block(ctx, color, left + i * size, top + j * size, size, size)
    }
  })
}

export function ship(ctx: Brush, x: number, y: number, size = 2) {
  sprite(
    ctx,
    [
      '......w......',
      '.....www.....',
      '.....wgw.....',
      '....wwgww....',
      '....wcccw....',
      '...wwcbcww...',
      '..wwwcbcwww..',
      '.wwwwcccwwww.',
      '.wwwwgggwwww.',
      'wrwwgggggwwrw',
      'rrrwgwwwgwrrr',
      '...rg...gr...',
      '....o.y.o....',
      '.....oyo.....',
      '......o......',
    ],
    { w: '#fffbf8', g: '#afadfa', c: '#55f9f4', b: '#30356f', r: '#f04484', o: '#ff713e', y: '#ffef81' },
    x,
    y,
    size,
  )
}

export function star(ctx: Brush, x: number, y: number, size = 2) {
  sprite(
    ctx,
    ['....w....', '....y....', '...yyy...', 'yyyywyyyy', '.yywwwyy.', '..yyyyy..', '..yyoyy..', '.yo...oy.'],
    {
      w: '#fffee6',
      y: '#ffdf56',
      o: '#ff9b2f',
    },
    x,
    y,
    size,
  )
}

export function rock(ctx: Brush, x: number, y: number) {
  sprite(
    ctx,
    ['...rrrr..', '..rrpppr.', '.rpbbpppr', 'rrpbbpprr', 'rppppbppr', 'rpprppbr.', '.rrprrrr.', '..rrrrr..'],
    {
      r: '#cf4573',
      p: '#ff8e89',
      b: '#6a366a',
    },
    x,
    y,
    2,
  )
}

export function paintSky(ctx: Brush, cover = false) {
  let seed = 79
  function roll() {
    seed = (seed * 16807) % 2147483647
    return seed / 2147483647
  }
  const sky = ctx.createLinearGradient(0, 0, 0, height)
  sky.addColorStop(0, '#101338')
  sky.addColorStop(0.42, '#302464')
  sky.addColorStop(0.8, '#86439d')
  sky.addColorStop(1, '#ff889c')
  ctx.fillStyle = sky
  ctx.fillRect(0, 0, width, height)
  for (let i = 0; i < 185; i++) {
    const x = roll() * width
    const y = roll() * 146
    const color = roll() > 0.5 ? '#afbcff' : '#d888ff'
    block(ctx, color, x, y, 1, 1)
    if (i % 13 === 0) {
      block(ctx, color, x - 2, y, 5, 1)
      block(ctx, color, x, y - 2, 1, 5)
      block(ctx, '#fff', x, y, 1, 1)
    }
  }
  const center = cover ? 224 : 260
  const radius = cover ? 42 : 26
  const planet = ctx.createLinearGradient(0, 36, 0, 100)
  planet.addColorStop(0, '#fff5ad')
  planet.addColorStop(0.5, '#ff91b5')
  planet.addColorStop(1, '#fe509c')
  for (let y = -radius; y <= radius; y++) {
    if (y > 0 && y % 6 < 2) continue
    const w = Math.round(Math.sqrt(radius ** 2 - y ** 2))
    ctx.fillStyle = planet
    ctx.fillRect(center - w, 68 + y, w * 2, 1)
  }
  for (let x = -radius - 18; x < radius + 18; x++) {
    if (x > -radius && x < radius && !cover) continue
    const y = 70 - x * 0.31 + Math.sin(((x + radius) / radius) * 1.4) * 6
    block(ctx, '#ffbbd6', center + x, y, 1, 2)
  }
  for (let layer = 0; layer < 2; layer++) {
    const color = layer ? '#181e48' : '#453386'
    for (let x = 0; x < width;) {
      const w = 4 + Math.floor(roll() * 15)
      const h = 8 + Math.floor(roll() * 25) + (layer ? 0 : 12)
      const y = 154 - h
      block(ctx, color, x, y, w, h)
      if (roll() > 0.6) block(ctx, color, x + 2, y - 8, 1, 8)
      for (let i = 2; i < w - 1; i += 3) {
        for (let j = 3; j < h - 3; j += 5) {
          if (roll() > 0.62) block(ctx, roll() > 0.4 ? '#fa74b7' : '#55c8e4', x + i, y + j, 1, 2)
        }
      }
      x += w
    }
  }
  block(ctx, '#100f30', 0, 154, width, 26)
  ctx.strokeStyle = '#6e3995'
  ctx.lineWidth = 1
  for (let i = -8; i < 9; i++) {
    ctx.beginPath()
    ctx.moveTo(160 + i * 15, 154)
    ctx.lineTo(160 + i * 36, 180)
    ctx.stroke()
  }
  for (const y of [154, 158, 165, 177]) block(ctx, '#a64bba', 0, y, width, 1)
}

export function drawCover(ctx: Brush) {
  paintSky(ctx, true)
  ctx.save()
  ctx.translate(114, 92)
  ctx.rotate(0.64)
  for (let i = 0; i < 40; i++) block(ctx, '#46f3f9', -24, 35 + i * 2, 2, 2)
  for (let i = 0; i < 40; i++) block(ctx, '#fe71af', 22, 35 + i * 2, 2, 2)
  ship(ctx, 0, 0, 5)
  ctx.restore()
  star(ctx, 175, 52, 2)
  star(ctx, 57, 64, 2)
  star(ctx, 252, 112, 2)
}
