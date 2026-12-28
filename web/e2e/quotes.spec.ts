import { test, expect } from '@playwright/test'
import { readFile } from 'node:fs/promises'

test('每日语录切换五种画风、导出、回看和刷新', async ({ page }) => {
  const errors: string[] = []
  page.on('pageerror', (err) => errors.push(err.message))
  await page.goto('/')
  await page.locator('.app-tile[href="/apps/quotes"]').click()
  const save = page.getByRole('button', { name: '保存海报' })
  await expect(save).toBeEnabled()
  const text = await page.locator('blockquote').textContent()
  const day = await page.locator('time').getAttribute('datetime')
  await page.context().grantPermissions(['clipboard-read', 'clipboard-write'])
  await page.getByText('复制语录').click()
  expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(text?.replace(/\s+/g, ''))
  const pictures = new Set<string>()
  for (const label of ['卡通', '漫画', '风景', '人文', '人物']) {
    await page.getByRole('button', { name: label, exact: true }).click()
    await expect(save).toBeEnabled()
    await expect(page.locator('blockquote')).toHaveText(text!)
    pictures.add(
      await page.locator('canvas').evaluate((c: HTMLCanvasElement) => c.toDataURL('image/webp', 0.5)),
    )
    if (process.env.ZX_CAPTURE && label === '卡通')
      await page.screenshot({ path: '../.local/quotes.png', fullPage: true })
  }
  expect(pictures.size).toBe(5)
  const event = page.waitForEvent('download')
  await save.click()
  const file = await event
  expect(file.suggestedFilename()).toBe('每日一笺-' + day + '-人物.png')
  const png = await readFile(await file.path())
  expect(png.readUInt32BE(16)).toBe(1080)
  expect(png.readUInt32BE(20)).toBe(1350)
  if (process.env.ZX_CAPTURE) await file.saveAs('../.local/quotes-poster.png')
  await page.reload()
  await expect(page.getByRole('button', { name: '人物', exact: true })).toHaveAttribute(
    'aria-pressed',
    'true',
  )
  await expect(page.locator('blockquote')).toHaveText(text!)
  await page.getByLabel('前一天').click()
  await expect(page.locator('blockquote')).not.toHaveText(text!)
  await page.getByText('回到今天').click()
  await expect(page.locator('blockquote')).toHaveText(text!)
  await expect(page.getByLabel('后一天')).toBeDisabled()
  await page.setViewportSize({ width: 375, height: 812 })
  await expect(save).toBeEnabled()
  await expect
    .poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth))
    .toBe(true)
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/quotes-mobile.png', fullPage: true })
  expect(errors).toEqual([])
})
