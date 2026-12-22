const { test } = require('@playwright/test');
const { checkRecipeImages } = require('../../../test-recipe-image-review.cjs');

for (const language of ['en', 'fr']) {
  test(`recipe image review covers save, retry, and responsive layout in ${language}`, async ({ page, baseURL }, testInfo) => {
    await checkRecipeImages(page, language, baseURL, testInfo.outputPath('image-review'));
  });
}
