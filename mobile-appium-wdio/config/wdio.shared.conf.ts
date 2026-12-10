export const sharedConfig: Partial<WebdriverIO.Config> = {
  runner: 'local',
  specs: ['../src/specs/**/*.spec.ts'],
  maxInstances: 1,
  logLevel: 'warn',
  bail: 0,
  waitforTimeout: 10000,
  connectionRetryTimeout: 120000,
  connectionRetryCount: 2,
  framework: 'mocha',
  reporters: ['spec'],
  mochaOpts: {
    ui: 'bdd',
    timeout: 60000
  },
  afterTest: async function (test, _context, { passed }) {
    if (!passed) {
      const safeName = test.title.replace(/[^a-zA-Z0-9_-]/g, '_');
      await browser.saveScreenshot(`../evidence/appium-wdio/${safeName}.png`).catch(() => {});
    }
  }
};
