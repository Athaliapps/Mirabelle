module.exports = async function verifyFixture(config) {
  const { baseURL } = config.projects[0].use;
  const headers = {};
  if (process.env.MIRABELLE_UI_MODE === 'auth') {
    const account = process.env.MIRABELLE_UI_USER + ':' + process.env.MIRABELLE_UI_PASSWORD;
    headers.authorization = 'Basic ' + Buffer.from(account).toString('base64');
  }
  const response = await fetch(new URL('/ui-run.txt', baseURL), {
    headers,
    redirect: 'error',
    signal: AbortSignal.timeout(10000),
  });
  const marker = await response.text();
  if (!response.ok || !/^[a-f0-9]{32}$/.test(marker) ||
      (process.env.MIRABELLE_UI_RUN_ID && marker !== process.env.MIRABELLE_UI_RUN_ID)) {
    throw new Error('Start a disposable test server with scripts/ui/run.py.');
  }
};
