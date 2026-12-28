import { test, expect, type Page } from '@playwright/test'
import { slide, stuck } from '../src/merge'

async function capture(page: Page, name: string) {
  await expect.poll(() => page.evaluate(() => document.body.scrollWidth <= window.innerWidth)).toBe(true)
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/' + name + '.png', fullPage: true })
}

test('飞船操控、暂停续玩与手机布局', async ({ page }) => {
  await page.goto('/')
  await page.locator('a[href="/apps/arcade"]').click()
  await expect(page.locator('canvas')).toBeVisible()
  await capture(page, 'arcade')
  await page.keyboard.press('Space')
  await page.keyboard.down('ArrowRight')
  await expect(page.locator('.hud')).toContainText('59 秒')
  await page.keyboard.up('ArrowRight')
  await page.keyboard.press('Escape')
  await expect(page.getByText('已暂停')).toBeVisible()
  const time = await page.locator('.hud').innerText()
  await page.waitForTimeout(1050)
  await expect(page.locator('.hud')).toHaveText(time)
  await page.locator('.overlay button').click()
  await page.setViewportSize({ width: 375, height: 812 })
  await capture(page, 'arcade-mobile')
  await page.evaluate(() => window.dispatchEvent(new Event('blur')))
  await expect(page.getByText('已暂停')).toBeVisible()
  await page.getByRole('link', { name: '应用中心' }).click()
  await expect(page.locator('.app-tile')).toHaveCount(6)
})

test('记忆翻牌完成后在本机保留最高分', async ({ page }) => {
  await page.addInitScript(() => {
    Math.random = () => 0.999
  })
  await page.goto('/apps/arcade')
  await page.getByRole('button', { name: /记忆翻牌/ }).click()
  await page.getByRole('button', { name: '开始游戏' }).click()
  const cards = page.locator('.board button')
  await cards.nth(0).click()
  await cards.nth(1).click()
  await expect(page.locator('.board .open')).toHaveCount(0)
  for (let i = 0; i < 8; i++) {
    await cards.nth(i).click()
    await cards.nth(i + 8).click()
  }
  await expect(page.getByText('全部配对成功')).toBeVisible()
  await expect(page.locator('.overlay')).toContainText('1120')
  await page.reload()
  await expect(page.getByRole('button', { name: /记忆翻牌/ })).toContainText('1120')
})

test('数字合成单次移动只合并一次，支持滑动与键盘', async ({ page }) => {
  expect(slide([2, 2, 2, 2, ...Array(12).fill(0)], 'left').grid.slice(0, 4)).toEqual([4, 4, 0, 0])
  expect(slide([2, 2, 4, 0, ...Array(12).fill(0)], 'right').grid.slice(0, 4)).toEqual([0, 0, 4, 4])
  expect(stuck([2, 4, 2, 4, 4, 2, 4, 2, 2, 4, 2, 4, 4, 2, 4, 2])).toBe(true)
  await page.addInitScript(() => {
    Math.random = () => 0
  })
  await page.goto('/apps/arcade')
  await page.getByRole('button', { name: /数字合成/ }).click()
  await page.getByRole('button', { name: '开始游戏' }).click()
  await page.keyboard.press('ArrowLeft')
  await expect(page.locator('.merge .stats')).toContainText('最大数字 4')
  const box = (await page.locator('.board').boundingBox())!
  await page.mouse.move(box.x + 60, box.y + 60)
  await page.mouse.down()
  await page.mouse.move(box.x + 180, box.y + 60)
  await page.mouse.up()
  await expect(page.locator('.merge .stats')).toContainText('移动 2 次')
  await capture(page, 'merge')
  await page.getByRole('button', { name: '下移' }).click()
  await expect(page.locator('.merge .stats')).toContainText('移动 3 次')
  const best = await page.locator('.readout strong').first().innerText()
  await page.getByRole('link', { name: '应用中心' }).click()
  await page.locator('a[href="/apps/arcade"]').click()
  await expect(page.getByRole('button', { name: /数字合成/ })).toContainText('最佳 ' + best)
})
