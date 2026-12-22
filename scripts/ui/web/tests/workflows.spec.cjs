const { test, expect } = require('@playwright/test');
const { enter: enterField } = require('../form.cjs');

test.use({ viewport: { width: 1400, height: 1000 } });

function button(page, name) {
  return page.getByRole('button', { name, exact: true });
}

async function click(page, name) {
  await button(page, name).click({ force: true });
}

async function enter(page, name, value) {
  const field = page.getByRole('textbox', { name, exact: true });
  await enterField(page, field, value);
}

async function recipes(request) {
  const response = await request.get('/api/recipes');
  expect(response.ok()).toBe(true);
  return response.json();
}

test('adding and removing a measurement unit survives reload', async ({ page }) => {
  await page.goto('/#/settings');
  await click(page, /^Import measurement units/);
  const defaults = page.getByText('tsp', { exact: true });
  await expect(defaults).toBeVisible();
  await enter(page, 'Unit token', 'abox');
  await click(page, 'Add');
  const token = page.getByText('abox', { exact: true });
  await expect(token).toBeVisible();
  await page.reload();
  await expect(token).toBeVisible();
  await page.locator('#unit-delete-abox').click({ force: true });
  await expect(token).toHaveCount(0);
  await page.reload();
  await expect(defaults).toBeVisible();
  await expect(token).toHaveCount(0);
});

test('the language selection updates navigation and persists', async ({ page }) => {
  await page.goto('/#/settings');
  await expect(button(page, 'Recipes')).toBeVisible();
  try {
    await click(page, 'Français');
    await expect(button(page, 'Recettes')).toBeVisible();
    await page.reload();
    await expect(button(page, 'Réglages')).toBeVisible();
    await expect(button(page, 'Recettes')).toBeVisible();
  } finally {
    await click(page, 'English');
    await expect(button(page, 'Recipes')).toBeVisible();
  }
});

test('cancelling an edit keeps the recipe and deleting it removes it', async ({ page, request }) => {
  const name = 'Disposable broth ' + Date.now();
  const create = await request.post('/api/recipes', {
    data: { name, time: 20, servings: 2, ingredients: [{ name: 'leek', qty: 100, unit: 'g' }],
      steps: [{ text: 'Simmer the leek.' }] },
  });
  expect(create.ok()).toBe(true);
  const { id } = await create.json();
  const detail = '/#/recipes/' + id;
  await page.goto(detail);
  await click(page, 'Edit');
  await expect(page.getByRole('textbox', { name: 'Step 1' })).toHaveText('Simmer the leek.');
  await expect(page.getByRole('textbox', { name: 'Name', exact: true })).toHaveText(name);
  await enter(page, 'Name', 'Discard this change');
  await click(page, 'Cancel');
  await expect(button(page, 'Save recipe')).toHaveCount(0);
  await page.goto(detail);
  await expect(page.getByText(name, { exact: true })).toBeVisible();
  await click(page, 'Edit');
  await click(page, 'Delete');
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByText(new RegExp(name))).toBeVisible();
  await click(dialog, 'Delete');
  await expect(button(page, /Lemon Rice/)).toBeVisible();
  await page.reload();
  await expect(button(page, /Lemon Rice/)).toBeVisible();
  await expect(button(page, new RegExp(name))).toHaveCount(0);
  expect((await recipes(request)).map(recipe => recipe.id)).not.toContain(id);
});

test('changing servings scales quantities and the shopping check survives reload', async ({ page }) => {
  await page.goto('/#/recipes');
  await click(page, /Carrot Soup/);
  await expect(page.getByText('100 g', { exact: true })).toBeVisible();
  await click(page, 'Increase servings');
  await expect(page.getByText('150 g', { exact: true })).toBeVisible();
  await click(page, 'Add to shopping list');
  await expect(page.getByText('Added to shopping list')).toBeVisible();
  await click(page, 'Shopping');
  const saved = page.waitForResponse(response =>
    response.url().endsWith('/api/shopping/state') &&
    response.request().method() === 'PUT' &&
    response.request().postDataJSON().checkedItems?.includes('ingredient|merged|carrot|g')
  );
  await click(page, /Carrot 150 g/);
  expect((await saved).ok()).toBe(true);
  await expect(button(page, 'Remove bought')).toBeVisible();
  await page.reload();
  await expect(button(page, /Carrot 150 g/)).toBeVisible();
  await expect(button(page, 'Remove bought')).toBeVisible();
});

test('pasted text creates a draft that can be reviewed and cancelled', async ({ page, request }) => {
  const text = 'Toast 50 g of oats in a pan for five minutes.';
  const recipe = { name: 'Toasted Oats', servings: 2, time: 5,
    ingredients: [{ name: 'oats', qty: 50, unit: 'g' }], steps: ['Toast in a pan.'] };
  await page.route('**/api/recipe-video-imports/capabilities', route =>
    route.fulfill({ json: { enabled: true, acceptsDeviceEvidence: true } }));
  await page.route('**/api/recipe-video-imports', route =>
    route.fulfill({ json: { id: 'test-job', stage: 'ready', result: { recipes: [recipe] } } }));
  await page.goto('/#/recipes');
  await click(page, 'New recipe');
  await click(page, 'Paste recipe text');
  await enter(page, 'Recipe text', text);
  const submission = page.waitForRequest('**/api/recipe-video-imports');
  await click(page, 'Import');
  expect((await submission).postDataJSON().pastedText).toBe(text);
  await expect(page.getByRole('textbox', { name: 'Name', exact: true })).toHaveText(recipe.name);
  await expect(page.getByRole('textbox', { name: 'Step 1' })).toHaveText(recipe.steps[0]);
  await page.getByRole('button', { name: 'Cancel', exact: true }).first().click({ force: true });
  await expect(button(page, /Lemon Rice/)).toBeVisible();
  await page.reload();
  await expect(button(page, /Lemon Rice/)).toBeVisible();
  await expect(button(page, /Toasted Oats/)).toHaveCount(0);
  expect((await recipes(request)).map(item => item.name)).not.toContain(recipe.name);
});

test('an unavailable video provider leaves the draft editable', async ({ page }) => {
  await page.goto('/#/recipes');
  await click(page, 'New recipe');
  await enter(page, 'Recipe or video link', 'https://www.youtube.com/watch?v=test');
  await expect(page.getByText('Video import is not configured on this server.')).toBeVisible();
  await enter(page, 'Name', 'Handwritten recipe');
  await expect(button(page, 'Save recipe')).toBeEnabled();
});

test('an empty recipe list offers creation and reload restores the real list', async ({ page }) => {
  await page.route('**/api/recipes', route => route.fulfill({ json: [] }), { times: 1 });
  await page.goto('/#/recipes');
  await expect(page.getByText('No recipes yet', { exact: true })).toBeVisible();
  await expect(button(page, 'New recipe')).toBeEnabled();
  await expect(button(page, /Lemon Rice/)).toHaveCount(0);
  await page.reload();
  await expect(button(page, /Lemon Rice/)).toBeVisible();
});

test('cancelling an archive selection keeps the recipe list', async ({ page, request }) => {
  const before = await recipes(request);
  await page.goto('/#/settings');
  const chooser = page.waitForEvent('filechooser');
  await click(page, 'Import archive');
  await (await chooser).setFiles([]);
  await expect(button(page, 'Import archive')).toBeEnabled();
  await click(page, 'Recipes');
  await expect(button(page, /Lemon Rice/)).toBeVisible();
  expect(await recipes(request)).toEqual(before);
});
