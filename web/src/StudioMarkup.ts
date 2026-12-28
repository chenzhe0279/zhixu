export type Format = 'title' | 'bold' | 'italic' | 'quote' | 'list' | 'link' | 'code'
const lineMarkers = { title: '## ', quote: '> ', list: '- ' }

// Return the replacement range and the intended selection after an edit.
export function formatMarkdown(text: string, start: number, end: number, kind: Format) {
  const selection = text.slice(start, end)
  if (kind === 'title' || kind === 'quote' || kind === 'list') {
    const prefix = lineMarkers[kind]
    const from = start ? text.lastIndexOf('\n', start - 1) + 1 : 0
    const until = text.indexOf('\n', end > start && text[end - 1] === '\n' ? end - 1 : end)
    const to = until === -1 ? text.length : until
    const lines = text.slice(from, to).split('\n')
    const remove = lines.every((line) => line.startsWith(prefix))
    const replacement = lines.map((line) => (remove ? line.slice(prefix.length) : prefix + line)).join('\n')
    const caret = Math.max(from, start + (remove ? -prefix.length : prefix.length))
    return {
      from,
      to,
      replacement,
      anchor: selection ? from : caret,
      focus: selection ? from + replacement.length : caret,
    }
  }
  const inline = {
    bold: ['**', '加粗文字', '**'],
    italic: ['*', '斜体文字', '*'],
    link: ['[', '链接文字', '](https://example.com)'],
    code: selection.includes('\n') ? ['```\n', '代码', '\n```'] : ['`', '代码', '`'],
  }
  const [before, placeholder, after] = inline[kind]
  const body = selection || placeholder
  const replacement = before + body + after
  const anchor = start + before.length
  if (kind === 'link' && selection) {
    return {
      from: start,
      to: end,
      replacement,
      anchor: anchor + selection.length + 2,
      focus: start + replacement.length - 1,
    }
  }
  return { from: start, to: end, replacement, anchor, focus: anchor + body.length }
}
