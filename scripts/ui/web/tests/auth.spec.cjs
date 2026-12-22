const { test, expect } = require('@playwright/test');
const { enter } = require('../form.cjs');

const username = process.env.MIRABELLE_UI_USER;
const password = process.env.MIRABELLE_UI_PASSWORD;
test.use({ trace: 'off', screenshot: 'off' });

test('invalid sign-in, valid sign-in, reload, and log out', async ({ page, baseURL }) => {
  if (!username || !password) throw new Error('Set MIRABELLE_UI_USER and MIRABELLE_UI_PASSWORD.');

  const authorization = `Basic ${Buffer.from(`${username}:${password}`).toString('base64')}`;
  const origin = new URL(baseURL).origin;
  await page.route('**/*', async route => {
    const url = new URL(route.request().url());
    if (url.origin !== origin) return route.abort();
    if (url.pathname === '/' || (!url.pathname.startsWith('/api/') && !url.pathname.startsWith('/auth/') && !url.pathname.startsWith('/media/') && url.pathname !== '/health' && url.pathname !== '/ready')) {
      await route.continue({ headers: { ...route.request().headers(), authorization } });
    } else {
      await route.continue();
    }
  });
  await page.route('**/auth/session', async route => {
    if (new URL(route.request().url()).origin !== origin) return route.abort();
    const response = await route.fetch();
    const headers = response.headers();
    delete headers['www-authenticate'];
    await route.fulfill({ response, headers });
  });

  await page.goto('/#/recipes');
  await expect(page.getByRole('textbox', { name: 'Username' })).toBeVisible();
  await enter(page, page.getByRole('textbox', { name: 'Username', exact: true }), username);
  const passwordField = page.getByRole('textbox', { name: 'Password', exact: true });
  const signIn = page.getByRole('button', { name: 'Sign in', exact: true });
  const error = page.getByText('Invalid credentials.', { exact: true });
  async function submit() {
    await expect(signIn).toBeEnabled();
    await (await signIn.elementHandle()).waitForElementState('stable');
    const response = page.waitForResponse(item => item.url().endsWith('/auth/session'));
    await signIn.click({ force: true });
    return (await response).json();
  }
  await enter(page, passwordField, 'invalid-password', { masked: true });
  expect((await submit()).authenticated).toBe(false);
  await expect(error).toBeVisible();
  await expect(page.getByRole('textbox', { name: 'Username' })).toBeVisible();
  await expect(page.getByText('Recipes', { exact: true })).toHaveCount(0);

  await enter(page, passwordField, password, { masked: true });
  await expect(error).toHaveCount(0);
  expect((await submit()).authenticated).toBe(true);
  await expect(page.getByRole('button', { name: /Lemon Rice/ })).toBeVisible();
  await page.reload();
  await expect(page.getByRole('button', { name: /Lemon Rice/ })).toBeVisible();
  await page.getByRole('button', { name: 'Settings', exact: true }).click({ force: true });
  await page.getByRole('button', { name: 'Log out' }).click({ force: true });
  await expect(page.getByRole('textbox', { name: 'Username' })).toBeVisible();
  await page.reload();
  await expect(page.getByRole('textbox', { name: 'Username' })).toBeVisible();
  await expect(page.getByText('Lemon Rice', { exact: true })).toHaveCount(0);
});
