const { expect } = require('@playwright/test');

// The canvas receives the click. Compose puts the keyboard input over the active field.
async function focus(page, field) {
  await expect(field).toBeInViewport();
  const input = page.locator('.compose-backing-field:focus');
  await expect(async () => {
    await field.click({ force: true });
    const box = await field.boundingBox();
    const cursor = await input.boundingBox({ timeout: 1000 });
    expect(cursor.x).toBeGreaterThanOrEqual(box.x);
    expect(cursor.x).toBeLessThan(box.x + box.width);
    expect(cursor.y).toBeGreaterThanOrEqual(box.y);
    expect(cursor.y).toBeLessThan(box.y + box.height);
  }).toPass({ timeout: 15000 });
  return input;
}

async function enter(page, field, value, { masked = false } = {}) {
  const input = await focus(page, field);
  const previous = await input.evaluate(node => node.textContent.length);
  if (previous) {
    await page.keyboard.press('ControlOrMeta+a');
    await expect.poll(() => input.evaluate(async node => {
      await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
      return node.matches(':focus') ? window.getSelection().toString().length : 0;
    })).toBe(previous);
  }
  await page.keyboard.insertText(value);
  if (masked) {
    await expect.poll(() => input.evaluate(node => node.textContent.length)).toBe(value.length);
  } else {
    await expect(field).toHaveText(value);
  }
}

module.exports = { enter };
