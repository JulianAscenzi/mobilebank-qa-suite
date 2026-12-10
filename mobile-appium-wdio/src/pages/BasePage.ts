export class BasePage {
  protected get isNativeContext(): boolean {
    return driver.isMobile && !driver.capabilities.browserName;
  }

  protected selector(testId: string, accessibilityId?: string): string {
    if (this.isNativeContext) {
      return `~${accessibilityId ?? testId}`;
    }
    return `[data-testid="${testId}"]`;
  }

  protected async tap(testId: string, accessibilityId?: string): Promise<void> {
    const el = await $(this.selector(testId, accessibilityId));
    await el.waitForDisplayed({ timeout: 10000 });
    await el.click();
  }

  protected async typeValue(testId: string, value: string, accessibilityId?: string): Promise<void> {
    const el = await $(this.selector(testId, accessibilityId));
    await el.waitForDisplayed({ timeout: 10000 });
    await el.setValue(value);
  }

  protected async readText(testId: string, accessibilityId?: string): Promise<string> {
    const el = await $(this.selector(testId, accessibilityId));
    await el.waitForDisplayed({ timeout: 10000 });
    return el.getText();
  }

  public async simulateHardwareBiometric(succeed: boolean): Promise<void> {
    if (this.isNativeContext) {
      if (driver.isAndroid) {
        await driver.fingerPrint(succeed ? 1 : 99);
        return;
      }
      if (driver.isIOS) {
        await driver.touchId(succeed);
        return;
      }
    }
    await this.tap(succeed ? 'btn-biometric-confirm' : 'btn-biometric-fail');
  }
}
