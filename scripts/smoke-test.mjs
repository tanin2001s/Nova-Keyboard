import { chromium } from 'playwright';
import { createServer } from 'node:http';
import { createReadStream, statSync, mkdirSync } from 'node:fs';
import { resolve, extname } from 'node:path';

const root = process.cwd();
const mime = { '.html':'text/html', '.js':'text/javascript', '.glb':'model/gltf-binary', '.mp3':'audio/mpeg', '.ogg':'audio/ogg', '.webm':'video/webm', '.ogv':'video/ogg' };
const server = createServer((req,res)=>{
  const pathname = decodeURIComponent(new URL(req.url,'http://127.0.0.1').pathname);
  const file = resolve(root, '.' + pathname);
  if (!file.startsWith(root)) { res.writeHead(403); res.end(); return; }
  try {
    const st = statSync(file);
    res.writeHead(200, { 'Content-Type': mime[extname(file)] || 'application/octet-stream', 'Content-Length': st.size, 'Access-Control-Allow-Origin':'*' });
    if (req.method === 'HEAD') res.end(); else createReadStream(file).pipe(res);
  } catch { res.writeHead(404); res.end('not found'); }
});
await new Promise(resolveListen => server.listen(8765,'127.0.0.1',resolveListen));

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
const consoleErrors = [];
const requestFailures = [];
page.on('pageerror', error => pageErrors.push(error.message));
page.on('console', message => { if (message.type() === 'error') consoleErrors.push(message.text()); });
page.on('requestfailed', request => requestFailures.push(request.url() + ' :: ' + request.failure()?.errorText));

try {
  const response = await page.goto('http://127.0.0.1:8765/app/src/main/assets/game.html', { waitUntil: 'domcontentloaded' });
  if (!response?.ok()) throw new Error('Game HTML failed to load: ' + response?.status());
  try {
    await page.waitForFunction(() => window.__GAD_READY === true, undefined, { timeout: 30000 });
  } catch (error) {
    throw new Error('Game module did not initialize. pageErrors=' + JSON.stringify(pageErrors) + ' consoleErrors=' + JSON.stringify(consoleErrors) + ' requestFailures=' + JSON.stringify(requestFailures));
  }
  await page.waitForFunction(() => (window.__GAD_MODELS || []).length >= 9, undefined, { timeout: 45000 });
  const stats = await page.evaluate(() => window.__GAD_STATS());
  mkdirSync('dist', { recursive: true });
  await page.screenshot({ path: 'dist/GLOBAL-AIR-DEFENSE-preview.png' });
  if (!stats.webgl2) throw new Error('WebGL 2 context was not created');
  const expected = ['fighter','drone','heli','bomber','carrier','barracks','armyBase','utility4x4','apc'];
  const missing = expected.filter(name => !stats.loadedModels.includes(name));
  if (missing.length) throw new Error('Missing GLB models: ' + missing.join(', '));

  const audio = await page.evaluate(async () => {
    const names = ['minigun.mp3','explosion.mp3','jet-flyby.mp3','rocket-launch.mp3','motor.mp3','radar.mp3','ambient.mp3'];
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
  await page.locator('#track').click(); // Return to manual traverse after testing auto-track.
  const beforeDrag = await page.evaluate(() => window.__GAD_STATS().yaw);
  const canvas = page.locator('#scene');
  const bounds = await canvas.boundingBox();
  await page.mouse.move(bounds.x + bounds.width * .5, bounds.y + bounds.height * .6);
  await page.mouse.down();
  await page.mouse.move(bounds.x + bounds.width * .35, bounds.y + bounds.height * .6, { steps: 5 });
  await page.mouse.up();
  const afterDrag = await page.evaluate(() => window.__GAD_STATS().yaw);
  if (!(afterDrag > beforeDrag)) throw new Error('Dragging left did not traverse turret left (yaw should increase): ' + beforeDrag + ' -> ' + afterDrag);
  await page.locator('#fire').click();
  await page.locator('#fire').click();
  await page.locator('#restart').click();

  if (pageErrors.length || consoleErrors.length) throw new Error('Browser runtime errors: ' + JSON.stringify({pageErrors,consoleErrors,requestFailures}));
  console.log(JSON.stringify({ result: 'PASS', stats, audio }, null, 2));
} finally {
  await browser.close();
  await new Promise(resolveClose => server.close(resolveClose));
}
