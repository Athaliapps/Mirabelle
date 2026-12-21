const { test, expect } = require('@playwright/test');
const { enter } = require('../form.cjs');

async function open(page, tab, item) {
  await page.getByRole('tab', { name: tab, exact: true })
    .or(page.getByRole('button', { name: tab, exact: true })).first().click({ force: true });
  if (item) await expect(page.getByRole('button', { name: new RegExp(item) }).or(page.getByText(item, { exact: true })).first()).toBeVisible();
}

async function start(page, viewport) {
  await page.setViewportSize(viewport);
  await page.goto('/#/recipes');
  await expect(page.getByRole('button', { name: /Lemon Rice/ })).toBeVisible();
}

for (const [name, viewport] of Object.entries({
  desktop: { width: 1360, height: 900 },
  mobile: { width: 390, height: 844 },
})) {
  test(`${name} navigation reaches every seeded collection and survives reload`, async ({ page }) => {
    await start(page, viewport);
    for (const [tab, item, hash] of [
      ['Wine Cellar', 'Ruby Hill', '#/wines'],
      ['Drinks', 'Juniper Gin', '#/drinks'],
      ['Cocktails', 'Lime Fizz', '#/cocktails'],
      ['Dinners', 'Sunday Supper', '#/dinners'],
      ['Recipes', 'Lemon Rice', '#/recipes'],
    ]) {
      await open(page, tab, item);
      await expect(page).toHaveURL(new RegExp(hash.replace('/', '\/')));
    }
    await expect(page.getByRole('button', { name: 'New recipe' })).toBeVisible();
    await page.getByRole('button', { name: /Lemon Rice/ }).click({ force: true });
    await expect(page).toHaveURL(/#\/recipes\//);
    await page.reload();
    await expect(page.getByText('Rinse the rice.', { exact: true })).toBeVisible();
    await page.goto('/#/wines');
    await expect(page.getByRole('button', { name: /Ruby Hill/ })).toBeVisible();
    await page.goBack();
    await expect(page.getByText('Rinse the rice.', { exact: true })).toBeVisible();
  });
}

test('recipe form validates, saves, reopens, edits, and adds to shopping', async ({ page }) => {
  await start(page, { width: 1400, height: 2100 });
  await page.getByRole('button', { name: 'New recipe' }).click({ force: true });
  await expect(page.getByText('New Recipe', { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Save recipe' }).click({ force: true });
  await expect(page.getByText('Name is required', { exact: true })).toBeVisible();
  const name = `UI Test Rice ${Date.now()}`;
  await enter(page, page.getByRole('textbox', { name: 'Name', exact: true }), name);
  await enter(page, page.getByRole('textbox', { name: 'Minutes', exact: true }), '20');
  await enter(page, page.getByRole('textbox', { name: 'Servings', exact: true }), '2');
  await enter(page, page.getByRole('textbox', { name: 'Ingredient', exact: true }).first(), 'rice');
  await enter(page, page.getByRole('textbox', { name: 'Qty', exact: true }).first(), '100');
  await enter(page, page.getByRole('textbox', { name: 'Unit', exact: true }).first(), 'g');
  await enter(page, page.getByRole('textbox', { name: 'Step 1', exact: true }), 'Boil the rice.');
  await page.getByRole('button', { name: 'Save recipe' }).click({ force: true });
  await expect(page.getByRole('button', { name: 'Save recipe' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: new RegExp(name) })).toBeVisible();
  await page.getByRole('button', { name: new RegExp(name) }).click({ force: true });
  await expect(page.getByRole('button', { name: new RegExp(name) })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Add to shopping list' })).toBeVisible();
  await expect(page.getByText(name, { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Edit', exact: true }).first().click({ force: true });
  await expect(page.getByText('Edit Recipe', { exact: true })).toBeVisible();
  const edited = `${name} Edited`;
  const nameField = page.getByRole('textbox', { name: 'Name', exact: true });
  await expect(nameField).toHaveText(name);
  await enter(page, nameField, edited);
  await page.getByRole('button', { name: 'Save recipe' }).click({ force: true });
  await expect(page.getByRole('button', { name: 'Save recipe' })).toHaveCount(0);
  await expect(nameField).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Add to shopping list' })).toBeVisible();
  await expect(page.getByText(edited, { exact: true })).toBeVisible();
  await page.reload();
  await expect(page.getByRole('button', { name: 'Add to shopping list' })).toBeVisible();
  await expect(page.getByText(edited, { exact: true })).toBeVisible();
  await expect(page.getByText('Boil the rice.', { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Add to shopping list' }).click({ force: true });
  await expect(page.getByText('Added to shopping list')).toBeVisible();
  await open(page, 'Shopping', 'Shopping list');
  await expect(page.getByText(/rice/i).first()).toBeVisible();
  await expect(page.getByText(/100 g/).first()).toBeVisible();
});

test('cooking shows seeded steps and advances', async ({ page }) => {
  await start(page, { width: 1360, height: 900 });
  await page.getByRole('button', { name: /Lemon Rice/ }).click({ force: true });
  await page.getByRole('button', { name: 'Cook' }).click({ force: true });
  await expect(page.getByText('Rinse the rice.', { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Next' }).click({ force: true });
  await expect(page.getByText('Cook the rice.', { exact: true })).toBeVisible();
});

test('settings exposes import and export without changing data', async ({ page }) => {
  await start(page, { width: 1360, height: 900 });
  await open(page, 'Settings', 'Import / Export');
  await expect(page.getByRole('button', { name: 'Export archive' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Import archive' })).toBeVisible();
});

test('a failed recipe request can recover with Retry', async ({ page }) => {
  let failed = false;
  await page.route('**/api/recipes', async route => {
    if (!failed) {
      failed = true;
      await route.fulfill({ status: 503, contentType: 'application/json', body: '{"error":"test_failure"}' });
    } else {
      await route.continue();
    }
  });
  await page.goto('/#/recipes');
  await expect(page.getByRole('button', { name: 'Retry' })).toBeVisible();
  await page.getByRole('button', { name: 'Retry' }).click({ force: true });
  await expect(page.getByRole('button', { name: /Lemon Rice/ })).toBeVisible();
  expect(failed).toBe(true);
});
