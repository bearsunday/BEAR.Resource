// Takes a picture of each page of a job file: {"publicDir": "...", "screens": [{"uri", "html", "png"}]}.
// The pages are the logged ones, given back at their own address with the files beside them; the application does not run.
const fs = require('fs');
const path = require('path');
const { chromium } = require(require.resolve('playwright', { paths: [process.cwd(), __dirname] }));

const TYPES = { '.css': 'text/css', '.js': 'text/javascript', '.svg': 'image/svg+xml', '.png': 'image/png', '.jpg': 'image/jpeg', '.webp': 'image/webp', '.woff2': 'font/woff2' };

(async () => {
  const job = JSON.parse(fs.readFileSync(process.argv[2], 'utf8'));
  const publicDir = path.resolve(job.publicDir);
  const browser = await chromium.launch();
  try {
    const context = await browser.newContext({ viewport: { width: 1280, height: 900 }, deviceScaleFactor: 2 });
    const page = await context.newPage();
    let current;
    await page.route('**/*', (route) => {
      const request = route.request();
      if (request.isNavigationRequest()) {
        return route.fulfill({ contentType: 'text/html; charset=UTF-8', body: fs.readFileSync(current.html, 'utf8') });
      }

      const file = path.join(publicDir, decodeURIComponent(new URL(request.url()).pathname));
      if (!file.startsWith(publicDir + path.sep) || !fs.existsSync(file)) {
        return route.abort();
      }

      return route.fulfill({ contentType: TYPES[path.extname(file)] || 'application/octet-stream', body: fs.readFileSync(file) });
    });
    for (current of job.screens) {
      await page.goto(current.uri, { waitUntil: 'load' });
      await page.evaluate(() => document.fonts.ready.then(() => true));
      fs.mkdirSync(path.dirname(current.png), { recursive: true });
      await page.screenshot({ path: current.png, fullPage: true, animations: 'disabled' });
    }
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
