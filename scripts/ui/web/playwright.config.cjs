const { defineConfig, devices } = require('@playwright/test');
const path = require('node:path');

const mode = process.env.MIRABELLE_UI_MODE;
if (!['main', 'auth'].includes(mode)) {
  throw new Error('Set MIRABELLE_UI_MODE to main or auth.');
}
const baseURL = process.env.MIRABELLE_TEST_BASE_URL || 'http://127.0.0.1:18080';
const target = new URL(baseURL);
if (target.protocol !== 'http:' || !['127.0.0.1', 'localhost', '[::1]'].includes(target.hostname)) {
  throw new Error('Web UI tests require a local HTTP server.');
}

const output = path.resolve(__dirname, '../../../outputs/ui/web', mode);

module.exports = defineConfig({
  testDir: path.join(__dirname, 'tests'),
  globalSetup: require.resolve('./verify-fixture.cjs'),
  testMatch: mode === 'auth' ? 'auth.spec.cjs' : ['main.spec.cjs', 'image.spec.cjs', 'collections.spec.cjs', 'management.spec.cjs', 'workflows.spec.cjs'],
  fullyParallel: false,
  forbidOnly: Boolean(process.env.CI),
  workers: 1,
  retries: 0,
  timeout: 90000,
  expect: { timeout: 15000 },
  reporter: [
    ['list'],
    ...(process.env.GITHUB_ACTIONS === 'true' ? [['github']] : []),
    ['junit', { outputFile: path.join(output, 'junit.xml') }],
    ['html', { outputFolder: path.join(output, 'report'), open: 'never' }],
  ],
  outputDir: path.join(output, 'artifacts'),
  use: {
    ...devices['Desktop Chrome'],
    baseURL,
    launchOptions: {
      args: ['--use-angle=swiftshader'],
      executablePath: process.env.MIRABELLE_CHROME_PATH,
    },
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
});
