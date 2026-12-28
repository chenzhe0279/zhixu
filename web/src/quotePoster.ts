export const styles = [
  { id: 'cartoon', title: '卡通' },
  { id: 'comic', title: '漫画' },
  { id: 'landscape', title: '风景' },
  { id: 'humanities', title: '人文' },
  { id: 'portrait', title: '人物' },
] as const

export type Style = (typeof styles)[number]['id']
export const themes = { dawn: '启程', trail: '坚持', desk: '积累', sprout: '成长' }
export type Quote = { day: string; theme: keyof typeof themes; firstLine: string; secondLine: string }

export function artPath(style: Style) {
  return '/quotes/' + style + '.webp'
}

// The four scenes occupy equal quadrants in every style sheet.
export function quadrant(quote: Quote) {
  const index = Object.keys(themes).indexOf(quote.theme)
  return { x: index % 2, y: Math.floor(index / 2) }
}

export async function poster(quote: Quote, style: Style) {
  const image = new Image()
  image.src = artPath(style)
  await image.decode()
  const canvas = document.createElement('canvas')
  const width = 1080,
    height = 1350
  canvas.width = width
  canvas.height = height
  const ctx = canvas.getContext('2d')!
  const { x, y } = quadrant(quote)
  const w = image.naturalWidth / 2,
    h = image.naturalHeight / 2
  ctx.drawImage(image, x * w + 3, y * h + 3, w - 6, h - 6, 0, 0, width, height)
  const shade = ctx.createLinearGradient(0, 0, 0, 560)
  shade.addColorStop(0, 'rgba(255,250,235,.77)')
  shade.addColorStop(0.6, 'rgba(255,250,235,.62)')
  shade.addColorStop(1, 'rgba(255,250,235,0)')
  ctx.fillStyle = shade
  ctx.fillRect(0, 0, width, 560)
  ctx.fillStyle = '#222e29'
  ctx.textAlign = 'center'
  ctx.textBaseline = 'middle'
  ctx.font = '500 28px "Microsoft YaHei", "PingFang SC", sans-serif'
  ctx.fillText(quote.day.replaceAll('-', '  /  ') + '    ·    ' + themes[quote.theme], width / 2, 96)
  const font = '"Songti SC", "STSong", "SimSun", "Noto Serif CJK SC", serif'
  ctx.font = 'bold 62px ' + font
  const longest = Math.max(ctx.measureText(quote.firstLine).width, ctx.measureText(quote.secondLine).width)
  ctx.font = 'bold ' + Math.min(62, Math.floor((915 * 62) / longest)) + 'px ' + font
  ctx.fillText(quote.firstLine, width / 2, 225)
  ctx.fillText(quote.secondLine, width / 2, 318)
  return canvas
}

export async function download(canvas: HTMLCanvasElement, name: string) {
  const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, 'image/png'))
  if (!blob) throw new Error('导出失败，请重试')
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = name + '.png'
  link.click()
  window.setTimeout(() => URL.revokeObjectURL(url), 30000)
}
