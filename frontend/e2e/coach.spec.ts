import { expect, type Page, test } from '@playwright/test'

// Tests can be run again on the same demo, so whatever they add has a new name each time.
const run = Date.now().toString(36)

async function signIn(page: Page, as: 'coach' | 'swimmer') {
  await page.goto('/')
  await page.getByRole('button', { name: `Try it as a ${as}` }).click()
  await expect(page.getByRole('button', { name: 'Sign out' })).toBeVisible()
}

function csv(name: string, lines: string[]) {
  return { name, mimeType: 'text/csv', buffer: Buffer.from(lines.join('\n')) }
}

test('a wrong password is explained', async ({ page }) => {
  await page.goto('/')
  await page.getByLabel('Username').fill('coach')
  await page.getByLabel('Password').fill('nope')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('alert')).toHaveText("That username and password don't match.")
})

test('a coach builds a practice and sees times to hold', async ({ page }) => {
  await signIn(page, 'coach')
  await page.getByRole('link', { name: 'Practices' }).click()
  await page.getByRole('link', { name: 'Plan practice' }).click()
  await page.getByLabel('Title').fill(`Pace work ${run}`)
  await page.getByLabel('Group').selectOption('Senior')

  const main = page.getByRole('group', { name: 'Main set line 1' })
  await main.getByLabel('Repeats').fill('6')
  await main.getByLabel('Distance').fill('100')
  await main.getByLabel('Send-off').fill('1:30')
  await main.getByLabel('Pace from').selectOption('200')
  await main.getByLabel('% speed').fill('90')
  await page.getByLabel('Rounds').nth(1).fill('2')
  await expect(page.getByText('1,400 m', { exact: true })).toBeVisible()
  await expect(page.getByText('Send-offs add up to 18 min')).toBeVisible()

  await page.getByRole('button', { name: 'Save practice' }).click()
  await expect(page.getByRole('heading', { name: `Pace work ${run}` })).toBeVisible()
  await expect(page.getByText('6 × 100 Free on 1:30')).toBeVisible()
  await expect(page.getByRole('row', { name: /Maren Oduya/ })).toContainText(/1:\d\d\.\d/)

  await page.getByRole('checkbox', { name: 'Theo Lindqvist' }).uncheck()
  await page.getByRole('button', { name: 'Save attendance' }).click()
  await expect(page.getByText(/Saved\. \d+ of \d+ came\./)).toBeVisible()

  await page.getByRole('link', { name: 'Edit' }).click()
  await page.getByRole('button', { name: 'Remove Cool-down', exact: true }).click()
  await page.getByRole('button', { name: 'Save practice' }).click()
  await expect(page.getByRole('heading', { name: /1,300 m/ })).toBeVisible()
})

test('a coach copies a week', async ({ page }) => {
  await signIn(page, 'coach')
  await page.goto('/practices?week=2031-01-06')
  await expect(page.getByText('No practices planned this week.')).toBeVisible()
  await page.goto('/practices')
  await page.getByRole('button', { name: 'Copy to next week' }).click()
  await page.getByRole('button', { name: 'Copy practices' }).click()
  await expect(page).toHaveURL(/week=/)
  await expect(page.getByRole('listitem').first()).toBeVisible()
})

test('a swimmer joins, gets times and signs in', async ({ page }) => {
  await signIn(page, 'coach')
  await page.getByRole('link', { name: 'Swimmers' }).click()
  await page.getByRole('button', { name: 'Add swimmer' }).click()
  await page.getByLabel('First name').fill('Test')
  await page.getByLabel('Last name').fill(run)
  await page.getByLabel('Birth year').fill('2009')
  await page.getByRole('dialog').getByLabel('Group').selectOption('Junior')
  await page.getByRole('dialog').getByRole('button', { name: 'Add swimmer' }).click()
  await expect(page.getByRole('heading', { name: `Test ${run}` })).toBeVisible()
  await expect(page.getByText('No consent recorded')).toBeVisible()

  await page.getByRole('button', { name: 'Create login' }).click()
  await expect(page.getByText('First record who agreed')).toBeVisible()
  await page.getByRole('button', { name: 'Close' }).click()
  await page.getByRole('button', { name: 'Edit' }).click()
  await page.getByLabel('Consent given on').fill('2026-01-05')
  await page.getByLabel('Consent given by').fill('A parent')
  await page.getByRole('button', { name: 'Save swimmer' }).click()
  await expect(page.getByText('No consent recorded')).toBeHidden()

  for (const [time, date] of [
    ['1:05.10', '2026-10-01'],
    ['1:03.20', '2026-11-01'],
  ] as const) {
    await page.getByRole('button', { name: 'Add time' }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByLabel('Event').selectOption('100 Free')
    await dialog.getByLabel('Time', { exact: true }).fill(time)
    await dialog.getByLabel('Date swum').fill(date)
    await dialog.getByRole('button', { name: 'Add time' }).click()
    await expect(dialog).toBeHidden()
  }
  await expect(page.getByText('−1.90 New best')).toBeVisible()

  await page.getByRole('button', { name: 'Create login' }).click()
  await page.getByRole('dialog').getByRole('button', { name: 'Create login' }).click()
  await expect(page.getByRole('definition')).toHaveCount(2)
  const [username, temporary] = await page.getByRole('definition').allInnerTexts()
  await page.getByRole('button', { name: 'Done' }).click()
  await page.getByRole('button', { name: 'Sign out' }).click()

  await page.getByLabel('Username').fill(username!)
  await page.getByLabel('Password').fill(temporary!)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await page.getByLabel('Password from your coach').fill(temporary!)
  await page.getByLabel('New password').fill('my-own-password')
  await page.getByRole('button', { name: 'Save password' }).click()
  await expect(page.getByRole('heading', { name: `Test ${run}` })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Add time' })).toBeHidden()

  const download = page.waitForEvent('download')
  await page.getByRole('link', { name: 'Download data' }).click()
  expect((await download).suggestedFilename()).toBe('aquahub-data.txt')
})

test('a coach imports results and swimmers, and can undo', async ({ page }) => {
  await signIn(page, 'coach')
  await page.getByRole('link', { name: 'Import' }).click()
  const meet = `Meet ${run}`
  const file = csv(`results-${run}.csv`, [
    'First name,Last name,Date,Distance,Stroke,Course,Time,Meet',
    `Maren,Oduya,2026-12-01,100,Free,SCM,59.99,${meet}`,
    `Maren,Oduya,2026-12-01,100,Free,SCM,59.99,${meet}`,
    `No,One,2026-12-01,100,Free,SCM,1:02.00,${meet}`,
  ])
  await page.getByLabel('CSV file').setInputFiles(file)
  await expect(page.getByText('1 new time, 1 already saved, 1 row with a problem')).toBeVisible()
  await page.getByRole('button', { name: 'Save 1 time' }).click()
  await expect(page.getByText(`Saved 1 time from results-${run}.csv.`)).toBeVisible()
  await page.getByRole('button', { name: `Undo results-${run}.csv` }).click()
  await page.getByRole('button', { name: 'Delete 1 time' }).click()
  await expect(page.getByRole('button', { name: `Undo results-${run}.csv` })).toBeHidden()

  await page.getByRole('button', { name: 'Swimmers' }).click()
  await expect(page.getByText('one swimmer per row')).toBeVisible()
  await page
    .getByLabel('CSV file')
    .setInputFiles(csv('swimmers.csv', ['First name,Last name,Birth year,Group', `Roster,${run},2012,Junior`]))
  await page.getByRole('button', { name: 'Save 1 swimmer' }).click()
  await expect(page.getByText('Saved 1 swimmer from swimmers.csv.')).toBeVisible()
})

test('rankings, coaches and the activity log', async ({ page }) => {
  await signIn(page, 'coach')
  await page.getByRole('link', { name: 'Rankings' }).click()
  await page.getByLabel('Event').selectOption('50 Free')
  await page.getByLabel('Age on December 31').selectOption('12')
  await expect(page.getByRole('row').nth(1)).toContainText('Junior')

  await page.getByRole('link', { name: 'Coaches' }).click()
  await page.getByRole('button', { name: 'Add coach' }).click()
  await page.getByLabel('Name', { exact: true }).fill(`Coach ${run}`)
  await page.getByLabel('Username').fill(`c.${run}`)
  await page.getByRole('dialog').getByRole('button', { name: 'Add coach' }).click()
  await expect(page.getByText('Temporary password')).toBeVisible()
  await page.getByRole('button', { name: 'Done' }).click()
  await page.getByRole('button', { name: `Remove Coach ${run}` }).click()
  await page.getByRole('button', { name: 'Remove coach', exact: true }).click()
  await expect(page.getByText(`c.${run}`)).toBeHidden()

  await page.getByRole('link', { name: 'Activity log' }).click()
  await expect(page.getByRole('row').nth(1)).toContainText('Removed a coach')
})

test('a swimmer sees only their own pages, and they fit a phone', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 800 })
  await signIn(page, 'swimmer')
  await expect(page.getByText('Best ', { exact: false }).first()).toBeVisible()
  await page.getByRole('link', { name: 'Practices' }).click()
  await page.getByRole('main').getByRole('listitem').getByRole('link').first().click()
  await expect(page.getByRole('heading', { name: 'Attendance' })).toBeHidden()
  await expect(page.getByRole('button', { name: 'Print' })).toBeVisible()
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375)
  await page.goto('/swimmers/2')
  await expect(page.getByRole('heading', { name: 'Page not found' })).toBeVisible()
})

test('anyone can read the privacy page', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('link', { name: 'Privacy' }).click()
  await expect(page.getByRole('heading', { name: 'What is stored about a swimmer' })).toBeVisible()
})
