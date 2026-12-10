import { sharedConfig } from './wdio.shared.conf';

export const config: WebdriverIO.Config = {
  ...sharedConfig,
  port: 4723,
  services: ['appium'],
  capabilities: [
    {
      platformName: 'iOS',
      'appium:automationName': 'XCUITest',
      'appium:deviceName': process.env.IOS_DEVICE_NAME || 'iPhone 15',
      'appium:platformVersion': process.env.IOS_PLATFORM_VERSION || '17.4',
      'appium:app': process.env.IOS_APP_PATH || './apps/MobileBankQA.app',
      'appium:autoAcceptAlerts': true,
      'appium:useNewWDA': false
    }
  ]
};
