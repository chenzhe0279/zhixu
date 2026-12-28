import { test, expect, type Page } from '@playwright/test'

async function start(page: Page, name: string) {
  await page.goto('/apps/arcade')
  await expect(page.locator('.arcade-menu button')).toHaveCount(8)
  await page.getByRole('button', { name: new RegExp(name) }).click()
  await page.getByRole('button', { name: '开始游戏' }).click()
  await expect(page.getByRole('button', { name: '暂停', exact: true })).toBeVisible()
}
async function capture(page: Page, name: string) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true)
  if (process.env.ZX_CAPTURE) await page.screenshot({ path: '../.local/' + name + '.png', fullPage: true })
}
test('贪吃蛇吃到樱桃、暂停与碰壁结算', async ({ page }) => {
  await start(page, '贪吃蛇')
  await expect(page.locator('.snake-board .segment')).toHaveCount(5)
  await page.keyboard.press('Escape')
  await expect(page.locator('.overlay')).toContainText('10')
  await page.locator('.overlay button').click()
  await expect(page.locator('.overlay')).toContainText('碰撞结束')
  await expect(page.getByRole('button', { name: /贪吃蛇/ })).toContainText('最佳 10')
})
test('扫雷首格安全、插旗、踩雷，手机触控', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 830 })
  await page.addInitScript(() => {
    Math.random = () => 0
  })
  await start(page, '扫雷')
  const cells = page.locator('.mine-board button')
  // With the first ten available cells mined, a center click clears the whole board.
  await cells.nth(40).click()
  await expect(page.locator('.overlay')).toContainText('排雷成功')
  // The next board has a band of mines across the middle, so the corner cannot win immediately.
  await page.evaluate(() => {
    Math.random = () => 0.5
  })
  await page.locator('.overlay button').click()
  await cells.nth(0).click()
  await expect(cells.nth(0)).toHaveClass(/open/)
  await expect(page.locator('.mines .stats')).toContainText('已打开 38 / 71')
  await page.getByRole('button', { name: '插旗' }).click()
  await cells.nth(42).click()
  await expect(page.locator('.mines .stats')).toContainText('剩余雷数 9')
  await capture(page, 'mines')
  await cells.nth(42).click()
  await page.getByRole('button', { name: '打开', exact: true }).click()
  await cells.nth(42).click()
  await expect(page.locator('.overlay')).toContainText('踩到地雷')
})
test('叠高塔放置方块，暂停和重开', async ({ page }) => {
  await start(page, '叠高塔')
  await page.waitForTimeout(420)
  await page.locator('.tower').click()
  await expect(page.locator('.stack .stats')).toContainText('高度 1 层')
  await capture(page, 'stack')
  await page.keyboard.press('Escape')
  page.once('dialog', (dialog) => dialog.accept())
  await page.getByRole('button', { name: '重新开始' }).click()
  await expect(page.locator('.stack .stats')).toContainText('高度 0 层')
})
test('打砖块撞击与积分', async ({ page }) => {
  await start(page, '打砖块')
  await expect(page.locator('.breakout .stats')).toContainText('剩余砖块 39')
  await expect(page.locator('.readout strong').first()).toHaveText('10')
  await capture(page, 'breakout')
})
test('落块消行旋转、直落与计分', async ({ page }) => {
  await page.addInitScript(() => {
    Math.random = () => 0
  })
  await start(page, '落块消行')
  await page.keyboard.press('ArrowUp')
  await page.keyboard.press('ArrowRight')
  await page.keyboard.press('Enter')
  await expect(page.locator('.readout strong').first()).toHaveText('5')
  await expect(page.locator('.well .solid')).toHaveCount(8)
  await capture(page, 'blocks')
})
