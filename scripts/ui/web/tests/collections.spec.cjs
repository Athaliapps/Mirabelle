const { test, expect } = require('@playwright/test');
const { enter } = require('../form.cjs');

const collections = [
  ['wines', 'Ruby Hill', 'Save wine'],
  ['drinks', 'Juniper Gin', 'Save drink'],
  ['cocktails', 'Lime Fizz', 'Save cocktail'],
  ['dinners', 'Sunday Supper', 'Save'],
];

test.use({ viewport: { width: 1400, height: 1000 } });

for (const [section, original, save] of collections) {
  test(`${section} retain an edited name after reload`, async ({ page }) => {
    await page.goto('/#/' + section);
    const card = page.getByRole('button', { name: new RegExp(original) });
    await expect(card).toBeVisible();
    if (section !== 'dinners') await card.click({ force: true });
    const edit = page.getByRole('button', { name: 'Edit', exact: true });
    await edit.click({ force: true });
    const field = page.getByRole('textbox', { name: section === 'dinners' ? 'Dinner name' : 'Name', exact: true });
    await expect(field).toHaveText(original);
    const updated = original + ' Edited';
    await enter(page, field, updated);
    await page.getByRole('button', { name: save, exact: true }).click({ force: true });
    await expect(edit).toBeVisible();
    await page.reload();
    await expect(page.getByText(updated, { exact: true }).or(
      page.getByRole('button', { name: new RegExp(updated) })
    ).first()).toBeVisible();
    if (section === 'cocktails') {
      await expect(page.getByText('30 ml', { exact: true })).toBeVisible();
      await expect(page.getByText('Stir over ice.', { exact: true })).toBeVisible();
    }
  });
}

test('cellar groups change from region to vintage and can be collapsed', async ({ page }) => {
  await page.goto('/#/wines');
  const group = page.getByRole('button', { name: 'Collapse', exact: true });
  const wine = page.getByRole('button', { name: /Ruby Hill/ });
  await expect(group).toContainText('Bordeaux');
  await page.getByRole('button', { name: 'Vintage', exact: true }).click({ force: true });
  await expect(group).toContainText('2020');
  await group.click({ force: true });
  await expect(wine).toHaveCount(0);
  await page.getByRole('button', { name: 'Expand', exact: true }).click({ force: true });
  await expect(wine).toBeVisible();
});
