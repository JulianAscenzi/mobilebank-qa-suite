import { sharedConfig } from './wdio.shared.conf';

export const config: WebdriverIO.Config = {
  ...sharedConfig,
  port: 4723,
  services: [
    [
      'appium',
      {
        args: {
          relaxedSecurity: true
        }
      }
    ]
  ],
  capabilities: [
    {
      platformName: 'Android',
      'appium:automationName': 'UiAutomator2',
      'appium:deviceName': process.env.ANDROID_DEVICE_NAME || 'Pixel_7_API_34',
      'appium:platformVersion': process.env.ANDROID_PLATFORM_VERSION || '14.0',
      'appium:app': process.env.ANDROID_APP_PATH || './apps/mobilebank-qa.apk',
      'appium:autoGrantPermissions': true,
      'appium:noReset': false
    }
  ]
};
