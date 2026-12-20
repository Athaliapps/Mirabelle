const { test, expect } = require('@playwright/test');
const { enter } = require('../form.cjs');

test.use({ viewport: { width: 1400, height: 1000 } });

async function createRecipe(request, name, ingredient, steps) {
  const response = await request.post('/api/recipes', {
    data: {
      name,
      time: 15,
      servings: 2,
      ingredients: [{ name: ingredient, qty: 100, unit: 'g' }],
      steps: steps.map(text => ({ text })),
    },
  });
  expect(response.status()).toBe(201);
  return response.json();
}

async function chooseIngredient(page, label, name) {
  await page.getByRole('textbox', { name: label }).first().click({ force: true });
  const option = page.getByRole('button', { name, exact: true });
  await option.click({ force: true });
  await expect(option).toBeHidden();
}

test('ingredient settings rename and merge isolated recipe ingredients', async ({ page, request }) => {
  const suffix = Date.now();
  const source = `UI Source ${suffix}`;
  const target = `UI Target ${suffix}`;
  const renamed = `UI Renamed ${suffix}`;
  await createRecipe(request, `UI Source Recipe ${suffix}`, source, ['Prepare source.']);
  await createRecipe(request, `UI Target Recipe ${suffix}`, target, ['Prepare target.']);

  await page.goto('/#/settings/ingredients');
  await expect(page.getByText(source, { exact: true })).toBeVisible();
  await chooseIngredient(page, 'Display name', source);
  const nameField = page.getByRole('textbox', { name: 'Display name' }).last();
  await enter(page, nameField, renamed);
  await page.getByRole('button', { name: 'Save', exact: true }).click({ force: true });
  await expect(page.getByText(/Display name updated to/)).toBeVisible();
  await page.reload();
  await expect(page.getByText(renamed, { exact: true })).toBeVisible();

  await chooseIngredient(page, 'Merge from', renamed);
  await chooseIngredient(page, 'Merge into', target);
  await page.getByRole('button', { name: 'Merge', exact: true }).click({ force: true });
  await expect(page.getByText(/Merged into/)).toBeVisible();
  await page.reload();
  await expect(page.getByText(target, { exact: true })).toBeVisible();
  await expect(page.getByText(renamed, { exact: true })).toHaveCount(0);
});

test('dinner cooking resumes the saved step after reload', async ({ page, request }) => {
  const suffix = Date.now();
  const firstStep = `Prepare UI dinner ${suffix}.`;
  const secondStep = `Serve UI dinner ${suffix}.`;
  const recipe = await createRecipe(
    request,
    `UI Dinner Recipe ${suffix}`,
    `UI Dinner Ingredient ${suffix}`,
    [firstStep, secondStep],
  );
  const dinnerName = `UI Dinner ${suffix}`;
  const response = await request.post('/api/dinners', {
    data: { name: dinnerName, servings: 2, courses: [{ recipeId: recipe.id }] },
  });
  expect(response.status()).toBe(201);

  await page.goto('/#/dinners');
  await page.getByRole('button', { name: new RegExp(dinnerName) }).first().click({ force: true });
  await page.getByRole('button', { name: 'Cook', exact: true }).click({ force: true });
  await expect(page.getByText(firstStep, { exact: true })).toBeVisible();
  const saved = page.waitForResponse(response =>
    response.url().includes('/api/cooking-sessions/') &&
    response.request().method() === 'PUT' &&
    response.ok()
  );
  await page.getByRole('button', { name: 'Next', exact: true }).click({ force: true });
  await saved;
  await expect(page.getByText(secondStep, { exact: true })).toBeVisible();

  await page.reload();
  await expect(page.getByText(secondStep, { exact: true })).toBeVisible();
});
