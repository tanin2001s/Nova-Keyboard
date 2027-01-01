import { chromium } from 'playwright';

const browser = await chromium.launch({
  headless: true,
  args: [
    '--enable-webgl',
    '--ignore-gpu-blocklist',
    '--use-gl=angle',
    '--use-angle=swiftshader',
    '--enable-unsafe-swiftshader'
  ]
});
const page = await browser.newPage({ viewport: { width: 1280, height: 720 } });
const pageErrors = [];
page.on('pageerror', error => pageErrors.push(error.message));

try {
  await page.goto('http://127.0.0.1:8765/app/src/main/assets/game.html', { waitUntil: 'domcontentloaded' });
  await page.waitForFunction(() => window.__GAD_READY === true, undefined, { timeout: 30000 });
  await page.waitForFunction(() => (window.__GAD_MODELS || []).length >= 7, undefined, { timeout: 45000 });
  const stats = await page.evaluate(() => window.__GAD_STATS());
  if (!stats.webgl2) throw new Error('WebGL 2 context was not created');
  const expected = ['fighter','drone','heli','bomber','carrier','barracks','armyBase'];
  const missing = expected.filter(name => !stats.loadedModels.includes(name));
  if (missing.length) throw new Error('Missing GLB models: ' + missing.join(', '));

  const audio = await page.evaluate(async () => {
    const names = ['minigun.mp3','explosion.mp3','jet-flyby.mp3','rocket-launch.mp3'];
    return await Promise.all(names.map(async name => {
      const response = await fetch('./audio/' + name, { method: 'HEAD' });
      return { name, ok: response.ok, size: Number(response.headers.get('content-length') || 0) };
    }));
  });
  const missingAudio = audio.filter(item => !item.ok || item.size < 5000);
  if (missingAudio.length) throw new Error('Missing recorded audio assets: ' + JSON.stringify(missingAudio));

  await page.locator('#environment').selectOption({ index: 2 });
  await page.locator('#weapon').selectOption({ index: 3 });
  await page.locator('#track').click();
  await page.locator('#shop').click();
  const shopVisible = await page.locator('#shopPanel').evaluate(el => getComputedStyle(el).display !== 'none');
  if (!shopVisible) throw new Error('Upgrade shop did not open');
  await page.locator('#closeShop').click();
  await page.locator('#camera').click();
  await page.locator('#fire').click();
  await page.locator('#fire').click();
  await page.locator('#restart').click();

  if (pageErrors.length) throw new Error('Browser runtime errors: ' + pageErrors.join(' | '));
  console.log(JSON.stringify({ result: 'PASS', stats, audio }, null, 2));
} finally {
  await browser.close();
}
